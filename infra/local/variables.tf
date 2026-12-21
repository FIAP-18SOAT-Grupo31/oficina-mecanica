variable "cluster_name" {
  description = "Nome do cluster kind."
  type        = string
  default     = "oficina"
}

variable "node_image" {
  description = "Imagem dos nós do kind, que define a versão do Kubernetes."
  type        = string
  default     = "kindest/node:v1.31.2"
}

variable "workers" {
  description = "Quantidade de nós de trabalho, além do control plane."
  type        = number
  default     = 1

  validation {
    condition     = var.workers >= 0 && var.workers <= 3
    error_message = "Use de 0 a 3 nós de trabalho."
  }
}

variable "porta_app" {
  description = "Porta da máquina que expõe a aplicação (NodePort 30080)."
  type        = number
  default     = 8080
}

variable "porta_mailpit" {
  description = "Porta da máquina que expõe a caixa de e-mails de teste (NodePort 30025)."
  type        = number
  default     = 8025
}

variable "db_name" {
  description = "Nome do banco de dados PostgreSQL."
  type        = string
  default     = "oficina_mecanica"
}

variable "db_username" {
  description = "Usuário do banco PostgreSQL."
  type        = string
  default     = "oficina"
}

variable "db_password" {
  description = "Senha do banco. Sem valor, o Terraform gera uma senha aleatória."
  type        = string
  default     = null
  sensitive   = true
}

variable "db_storage" {
  description = "Tamanho do volume do banco."
  type        = string
  default     = "1Gi"
}
