terraform {
  required_version = ">= 1.6.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.70"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }

  # Recommended for team/CI usage: uncomment after creating your S3 bucket & DynamoDB lock table,
  # and pass -backend-config="key=ai-learning/<env>/terraform.tfstate" per environment.
  # backend "s3" {
  #   bucket         = "ai-learning-terraform-state-<AWS_ACCOUNT_ID>"
  #   region         = "us-east-1"
  #   dynamodb_table = "ai-learning-terraform-locks"
  #   encrypt        = true
  # }
}

provider "aws" {
  region = var.aws_region

  default_tags {
    tags = {
      Project     = var.project_name
      Environment = var.environment
      ManagedBy   = "Terraform"
    }
  }
}
