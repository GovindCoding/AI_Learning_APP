output "vpc_id" {
  value = module.vpc.vpc_id
}

output "eks_cluster_name" {
  value = module.eks.cluster_name
}

output "eks_cluster_endpoint" {
  value = module.eks.cluster_endpoint
}

output "kubeconfig_command" {
  value = "aws eks update-kubeconfig --region ${var.aws_region} --name ${module.eks.cluster_name}"
}

output "alb_controller_role_arn" {
  value = module.lb_controller_irsa.iam_role_arn
}

output "rds_endpoint" {
  value = var.enable_rds ? aws_db_instance.mysql[0].address : "in-cluster-mysql"
}

output "secrets_manager_arn" {
  value = aws_secretsmanager_secret.app_secrets.arn
}

output "ecr_repository_urls" {
  value = { for k, v in aws_ecr_repository.services : k => v.repository_url }
}

output "github_actions_role_arn" {
  value = var.create_github_oidc ? aws_iam_role.github_actions[0].arn : "managed-in-primary-stack"
}
