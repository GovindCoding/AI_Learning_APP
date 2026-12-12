variable "project_name" {
  description = "Base name for all AWS resources"
  type        = string
  default     = "ai-learning"
}

variable "environment" {
  description = "Target environment (dev, test, prod)"
  type        = string
  validation {
    condition     = contains(["dev", "test", "prod"], var.environment)
    error_message = "environment must be one of: dev, test, prod."
  }
}

variable "aws_region" {
  description = "AWS region to deploy into"
  type        = string
  default     = "us-east-1"
}

variable "vpc_cidr" {
  description = "CIDR block for the environment VPC"
  type        = string
}

variable "single_nat_gateway" {
  description = "Use a single NAT Gateway (cost-optimized for dev/test; set false for prod HA)"
  type        = bool
  default     = true
}

variable "kubernetes_version" {
  description = "Amazon EKS Kubernetes version"
  type        = string
  default     = "1.31"
}

variable "eks_node_instance_types" {
  description = "EC2 instance types for the EKS managed node group"
  type        = list(string)
  default     = ["t3.medium"]
}

variable "eks_min_size" {
  type    = number
  default = 2
}

variable "eks_max_size" {
  type    = number
  default = 4
}

variable "eks_desired_size" {
  type    = number
  default = 2
}

variable "enable_rds" {
  description = "Provision Amazon RDS for MySQL 8.0 for this environment"
  type        = bool
  default     = true
}

variable "rds_instance_class" {
  type    = string
  default = "db.t4g.micro"
}

variable "rds_allocated_storage" {
  type    = number
  default = 20
}

variable "rds_multi_az" {
  type    = bool
  default = false
}

variable "create_shared_ecr" {
  description = "Create shared ECR repositories (enable in one primary/shared stack per AWS account)"
  type        = bool
  default     = false
}

variable "create_github_oidc" {
  description = "Create GitHub Actions OIDC provider and deploy IAM role (enable once per AWS account)"
  type        = bool
  default     = false
}

variable "github_repository" {
  description = "GitHub repository in owner/repo format for OIDC trust policy"
  type        = string
  default     = "GovindCoding/AI_Learning_APP"
}

variable "enable_github_actions_eks_access" {
  description = "Grant the GitHub Actions deploy IAM role cluster-admin access on this EKS cluster"
  type        = bool
  default     = false
}

variable "alert_email" {
  description = "Optional email for CloudWatch alarm SNS notifications"
  type        = string
  default     = ""
}
