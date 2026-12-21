output "cluster_name" {
  value = kind_cluster.oficina.name
}

output "kubeconfig" {
  description = "Arquivo de acesso ao cluster: export KUBECONFIG=<valor>."
  value       = abspath(kind_cluster.oficina.kubeconfig_path)
}

output "jdbc_url" {
  value = "jdbc:postgresql://${local.db_host}:5432/${var.db_name}"
}

output "db_username" {
  value = var.db_username
}

output "db_password" {
  value     = local.db_password
  sensitive = true
}

output "url_app" {
  value = "http://localhost:${var.porta_app}"
}

output "url_mailpit" {
  value = "http://localhost:${var.porta_mailpit}"
}
