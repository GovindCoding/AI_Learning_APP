# AWS DevOps Hosting Guide (`dev`, `test`, `prod`)

This guide covers the 3-environment hosting setup (`dev`, `test`, `prod`) implemented in this repository for **AI Learning Tracker** (Angular 22 + 5 Spring Boot 3.3.4 microservices + Node.js Social Image Service + MySQL 8.0).

---

## 1. Recommended AWS Services Architecture

| Layer | Recommended AWS Service | Purpose & Environment Strategy |
|---|---|---|
| **Compute & Orchestration** | **Amazon EKS** (Kubernetes 1.31) + Managed Node Groups | Runs all 7 containers (`frontend`, `gateway-service`, `discovery-server`, `auth-service`, `learning-service`, `tools-news-service`, `social-image-service`). **Dev:** `t3.medium` SPOT nodes; **Test:** `t3.medium` ON_DEMAND; **Prod:** `t3.large` ON_DEMAND + HPA (`2..8` pods) + PDB. |
| **Container Registry** | **Amazon ECR** | Private Docker registries (`ai-learning/<service>`) with scan-on-push vulnerability scanning and lifecycle cleanup policies. |
| **Database** | **Amazon RDS for MySQL 8.0** | **Dev:** In-cluster MySQL (`mysql-db` pod + EBS PVC) to minimize cost; **Test:** Single-AZ `db.t4g.micro`; **Prod:** Multi-AZ `db.t4g.small` (encrypted `gp3`, 14-day backups, deletion protection). |
| **Networking & Isolation** | **Amazon VPC** | Separate VPC per environment (`10.10.0.0/16` dev, `10.20.0.0/16` test, `10.30.0.0/16` prod) with public subnets for ALB and private subnets for EKS nodes & RDS. Single NAT Gateway in `dev`/`test`; per-AZ NAT Gateways in `prod`. |
| **Load Balancing & Routing** | **Application Load Balancer (ALB)** via **AWS Load Balancer Controller** | Path-based routing (`/api/*` -> `gateway-service:8080`, `/*` -> `frontend:80`), health checks on `/healthz`, HTTP->HTTPS redirect in `test`/`prod`. |
| **DNS & TLS Certificates** | **Amazon Route 53** + **AWS Certificate Manager (ACM)** | Maps `dev.ai-learning.<domain>`, `test.ai-learning.<domain>`, and `ai-learning.<domain>` to each ALB with free auto-renewed TLS certificates. |
| **Edge Caching & WAF (Prod)** | **Amazon CloudFront** + **AWS WAFv2** | Optional CDN in front of ALB for static Angular assets + OWASP managed rule groups & rate limiting against `/api/v1/auth/**`. |
| **Secrets Management** | **AWS Secrets Manager** + **KMS** | Stores `SPRING_DATASOURCE_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `APP_JWT_SECRET`, and `MYSQL_HOST` per environment (`ai-learning/<env>/app-secrets`). |
| **CI/CD & Auth** | **GitHub Actions** + **IAM OIDC** | Keyless OIDC federation (`aws-actions/configure-aws-credentials`) — no long-lived AWS IAM access keys stored in GitHub. |
| **Observability & Alerts** | **Amazon CloudWatch** (Logs, Container Insights, Alarms) + **Amazon SNS** | Centralized EKS & RDS logs (`/aws/eks/ai-learning-<env>/applications`) + RDS CPU/storage alarms notifying via SNS email/Slack. |
| **Terraform State** | **Amazon S3** + **Amazon DynamoDB** | Versioned, encrypted remote state backend with DynamoDB state locking per environment. |

---

## 2. Deployment Topology & Branch Promotion

```mermaid
flowchart LR
    DevBranch["Branch: develop"] -->|"Auto Deploy"| DevEKS["EKS Namespace: ai-learning-dev\n(SPOT nodes + In-Cluster MySQL)"]
    TestBranch["Branch: test / staging"] -->|"Auto Deploy"| TestEKS["EKS Namespace: ai-learning-test\n(On-Demand + Single-AZ RDS)"]
    MainBranch["Branch: main / tag v*.*.*"] -->|"Manual Approval Gate"| ProdEKS["EKS Namespace: ai-learning-prod\n(Multi-AZ RDS + HPA + PDB + WAF/TLS)"]
```

---

## 3. Repository Layout Added for Multi-Environment Hosting

- **Frontend environments:** `frontend/src/environments/environment.{ts,dev.ts,test.ts,prod.ts}`, `frontend/angular.json`, `frontend/nginx.conf` (`/api/` reverse proxy + SSE streaming + `/healthz`).
- **Backend environment readiness:** `spring-boot-starter-actuator` health probes (`/actuator/health/readiness` & `liveness`) across all 5 Spring Boot services, externalized `application.yml` variables, and `backend/social-image-service/Dockerfile`.
- **Docker Compose (local / single-VM):** `docker-compose.yml` + `docker-compose.{dev,test,prod}.yml` + `deploy/docker/.env.{dev,test,prod}.example` + `deploy/docker/deploy.{ps1,sh}`.
- **Kubernetes + Kustomize:** `k8s/base/` + `k8s/overlays/{dev,test,prod}/`.
- **AWS Terraform IaC:** `infra/terraform/` + `infra/terraform/environments/{dev,test,prod}.tfvars`.
- **AWS CI/CD Pipeline:** `.github/workflows/aws-deploy.yml`.

---

## 4. Step-by-Step AWS Bootstrap

### Step 1: Provision Infrastructure with Terraform
Run Terraform separately per environment (using separate workspaces or `-backend-config="key=ai-learning/<env>/terraform.tfstate"`):

```bash
cd infra/terraform
terraform init

# 1. Dev (also creates shared ECR repositories & GitHub OIDC provider)
terraform workspace new dev || terraform workspace select dev
terraform apply -var-file="environments/dev.tfvars"

# 2. Test
terraform workspace new test || terraform workspace select test
terraform apply -var-file="environments/test.tfvars" -var="enable_github_actions_eks_access=true"

# 3. Production
terraform workspace new prod || terraform workspace select prod
terraform apply -var-file="environments/prod.tfvars" -var="enable_github_actions_eks_access=true"
```

> Note: After `dev` creates the GitHub OIDC role, re-run `dev` with `-var="enable_github_actions_eks_access=true"` (or enable it in `dev.tfvars` after first apply) so EKS grants cluster-admin access to the role.

### Step 2: Install AWS Load Balancer Controller on Each EKS Cluster
```bash
aws eks update-kubeconfig --region us-east-1 --name ai-learning-prod-eks

helm repo add eks https://aws.github.io/eks-charts
helm repo update

helm upgrade --install aws-load-balancer-controller eks/aws-load-balancer-controller \
  -n kube-system \
  --set clusterName=ai-learning-prod-eks \
  --set serviceAccount.create=true \
  --set serviceAccount.name=aws-load-balancer-controller \
  --set serviceAccount.annotations."eks\.amazonaws\.com/role-arn"="$(terraform output -raw alb_controller_role_arn)"
```

### Step 3: Initialize Databases in RDS (`test` & `prod`)
Because `rds.tf` places RDS in private subnets, initialize schemas from a bastion pod inside EKS (or AWS SSM Session Manager):

```bash
kubectl run mysql-init --rm -it --image=mysql:8.0 --restart=Never -- \
  mysql -h <RDS_ENDPOINT> -u aiadmin -p'<DB_PASSWORD>' < database/schema.sql
```
Run `database/seed.sql` and required `database/*_delta.sql` scripts the same way.

### Step 4: Configure GitHub Repository & Environments
1. In GitHub **Settings -> Environments**, create: `dev`, `test`, and `production` (add **Required reviewers** on `production`).
2. In GitHub **Settings -> Secrets and variables -> Actions**:
   - **Secret:** `AWS_DEPLOY_ROLE_ARN` = `<terraform output github_actions_role_arn>`
   - **Variable:** `AWS_REGION` = `us-east-1`
3. Update `host` and `alb.ingress.kubernetes.io/certificate-arn` in `k8s/overlays/{dev,test,prod}/patch-ingress.yaml` with your domain and ACM ARN.

---

## 5. Running All 3 Environments Locally with Docker Compose

Windows PowerShell:
```powershell
.\deploy\docker\deploy.ps1 -Env dev -Action up    # UI: http://localhost:3000  Gateway: :18080
.\deploy\docker\deploy.ps1 -Env test -Action up   # UI: http://localhost:3001  Gateway: :28080
.\deploy\docker\deploy.ps1 -Env prod -Action up   # UI: http://localhost:80    Gateway: :8080
```

Linux / macOS:
```bash
./deploy/docker/deploy.sh dev up
./deploy/docker/deploy.sh test up
./deploy/docker/deploy.sh prod up
```
