resource "aws_db_subnet_group" "mysql" {
  count       = var.enable_rds ? 1 : 0
  name        = "${local.name_prefix}-mysql-subnets"
  subnet_ids  = module.vpc.private_subnets
  description = "Private subnets for ${local.name_prefix} RDS MySQL"
}

resource "aws_security_group" "rds" {
  count       = var.enable_rds ? 1 : 0
  name        = "${local.name_prefix}-rds-sg"
  description = "Allow MySQL 3306 only from EKS worker nodes"
  vpc_id      = module.vpc.vpc_id

  ingress {
    description     = "MySQL from EKS nodes"
    from_port       = 3306
    to_port         = 3306
    protocol        = "tcp"
    security_groups = [module.eks.node_security_group_id]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_db_instance" "mysql" {
  count = var.enable_rds ? 1 : 0

  identifier            = "${local.name_prefix}-mysql"
  engine                = "mysql"
  engine_version        = "8.0"
  instance_class        = var.rds_instance_class
  allocated_storage     = var.rds_allocated_storage
  max_allocated_storage = var.rds_allocated_storage * 3
  storage_type          = "gp3"
  storage_encrypted     = true

  db_name  = "ai_learning_db"
  username = "aiadmin"
  password = random_password.db_password.result

  db_subnet_group_name   = aws_db_subnet_group.mysql[0].name
  vpc_security_group_ids = [aws_security_group.rds[0].id]
  publicly_accessible    = false
  multi_az               = var.rds_multi_az

  backup_retention_period = var.environment == "prod" ? 14 : 3
  deletion_protection     = var.environment == "prod"
  skip_final_snapshot     = var.environment != "prod"
  final_snapshot_identifier = var.environment == "prod" ? "${local.name_prefix}-mysql-final" : null

  enabled_cloudwatch_logs_exports = ["error", "slowquery"]
}
