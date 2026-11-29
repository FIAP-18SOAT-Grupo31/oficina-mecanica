output "cluster_name" {
  value = module.eks.cluster_name
}

output "cluster_endpoint" {
  value = module.eks.cluster_endpoint
}

output "database_endpoint" {
  value = aws_db_instance.postgres.address
}

output "database_port" {
  value = aws_db_instance.postgres.port
}

output "jdbc_url" {
  value = "jdbc:postgresql://${aws_db_instance.postgres.address}:5432/${var.db_name}"
}