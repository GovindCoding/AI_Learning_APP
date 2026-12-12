locals {
  ecr_services = toset([
    "discovery-server",
    "gateway-service",
    "auth-service",
    "learning-service",
    "tools-news-service",
    "social-image-service",
    "frontend"
  ])
}

resource "aws_ecr_repository" "services" {
  for_each = var.create_shared_ecr ? local.ecr_services : toset([])

  name                 = "${var.project_name}/${each.key}"
  image_tag_mutability = "MUTABLE"

  image_scanning_configuration {
    scan_on_push = true
  }

  encryption_configuration {
    encryption_type = "AES256"
  }
}

resource "aws_ecr_lifecycle_policy" "services" {
  for_each   = aws_ecr_repository.services
  repository = each.value.name

  policy = jsonencode({
    rules = [
      {
        rulePriority = 1
        description  = "Keep last 20 images per repository"
        selection = {
          tagStatus   = "any"
          countType   = "imageCountMoreThan"
          countNumber = 20
        }
        action = {
          type = "expire"
        }
      }
    ]
  })
}
