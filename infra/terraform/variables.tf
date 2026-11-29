variable "aws_region" {
  description = "Região AWS onde os recursos serão provisionados."
  type        = string
  nullable    = false
  default     = "us-east-1"

  validation {
    condition = contains([
      "us-east-1",
      "us-east-2",
      "us-west-1",
      "us-west-2",
      "sa-east-1"
    ], var.aws_region)

    error_message = "A região AWS informada não é suportada pelo projeto."
  }
}

variable "project_name" {
  description = "Nome do projeto utilizado para nomenclatura e tags dos recursos."
  type        = string
  nullable    = false
  default     = "oficina-mecanica"

  validation {
    condition     = length(trim(var.project_name, " ")) >= 3
    error_message = "O nome do projeto deve possuir pelo menos 3 caracteres."
  }
}

variable "db_name" {
  description = "Nome do banco de dados PostgreSQL."
  type        = string
  nullable    = false
  default     = "oficina"
}

variable "db_username" {
  description = "Usuário administrador do banco PostgreSQL."
  type        = string
  nullable    = false
  default     = "postgres"
}

variable "db_password" {
  description = "Senha do banco PostgreSQL."
  type        = string
  sensitive   = true
  nullable    = false
}


variable "eks_cluster_name" {
  description = "Nome do cluster EKS."
  type        = string
  nullable    = false
  default     = "oficina-cluster"

  validation {
    condition     = length(var.eks_cluster_name) >= 3
    error_message = "O nome do cluster deve possuir pelo menos 3 caracteres."
  }
}

variable "node_instance_type" {
  description = "Tipo da instância EC2 utilizada pelos nós do EKS."
  type        = string
  nullable    = false
  default     = "t3.medium"

  validation {
    condition = contains([
      "t3.micro",
      "t3.small",
      "t3.medium",
      "t3.large"
    ], var.node_instance_type)

    error_message = "Tipo de instância não suportado."
  }
}

variable "node_desired_size" {
  description = "Quantidade desejada de nós no Node Group."
  type        = number
  nullable    = false
  default     = 2

  validation {
    condition     = var.node_desired_size >= 1 && var.node_desired_size <= 5
    error_message = "O número de nós deve estar entre 1 e 5."
  }
}

variable "node_min_size" {
  description = "Quantidade mínima de nós."
  type        = number
  nullable    = false
  default     = 1
}

variable "node_max_size" {
  description = "Quantidade máxima de nós."
  type        = number
  nullable    = false
  default     = 4

  validation {
    condition     = var.node_max_size >= var.node_min_size
    error_message = "node_max_size deve ser maior ou igual a node_min_size."
  }
}


variable "environment" {
  description = "Ambiente da aplicação."
  type        = string

  validation {
    condition = contains([
      "dev",
      "prod"
    ], var.environment)

    error_message = "environment deve ser dev ou prod."
  }
}