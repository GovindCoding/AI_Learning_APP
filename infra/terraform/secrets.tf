resource "random_password" "db_password" {
  length           = 24
  special          = true
  override_special = "!#$%&*()-_=+[]{}<>:?"
}

resource "random_password" "jwt_secret" {
  length  = 64
  special = false
}

resource "aws_secretsmanager_secret" "app_secrets" {
  name                    = "${var.project_name}/${var.environment}/app-secrets"
  description             = "Database and JWT credentials for ${local.name_prefix}"
  recovery_window_in_days = var.environment == "prod" ? 30 : 0
}

resource "aws_secretsmanager_secret_version" "app_secrets" {
  secret_id = aws_secretsmanager_secret.app_secrets.id
  secret_string = jsonencode({
    SPRING_DATASOURCE_USERNAME = var.enable_rds ? "aiadmin" : "root"
    SPRING_DATASOURCE_PASSWORD = random_password.db_password.result
    MYSQL_ROOT_PASSWORD        = random_password.db_password.result
    APP_JWT_SECRET             = random_password.jwt_secret.result
    MYSQL_HOST                 = var.enable_rds ? aws_db_instance.mysql[0].address : "mysql-db"
    SPRING_MAIL_USERNAME       = ""
    SPRING_MAIL_PASSWORD       = ""
  })
}
