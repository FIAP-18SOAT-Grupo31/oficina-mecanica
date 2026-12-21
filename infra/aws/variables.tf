variable "aws_region" {
  description = "Região AWS. O AWS Academy só libera us-east-1 e us-west-2."
  type        = string
  default     = "us-east-1"
}

variable "project_name" {
  description = "Nome usado nos recursos e nas tags."
  type        = string
  default     = "oficina-mecanica"
}

variable "environment" {
  description = "Ambiente da aplicação."
  type        = string
  default     = "dev"
}

variable "iam_role_name" {
  description = "Papel IAM já existente usado pelo cluster e pelos nós. O AWS Academy não deixa criar papéis: use o LabRole."
  type        = string
  default     = "LabRole"
}

variable "eks_cluster_name" {
  description = "Nome do cluster EKS."
  type        = string
  default     = "oficina-cluster"
}

variable "eks_version" {
  description = "Versão do Kubernetes. Sem valor, a AWS usa a versão padrão atual."
  type        = string
  default     = null
}

variable "node_instance_type" {
  description = "Tipo da instância EC2 dos nós."
  type        = string
  default     = "t3.medium"
}

variable "node_desired_size" {
  description = "Quantidade desejada de nós."
  type        = number
  default     = 2
}

variable "node_min_size" {
  description = "Quantidade mínima de nós."
  type        = number
  default     = 1
}

variable "node_max_size" {
  description = "Quantidade máxima de nós."
  type        = number
  default     = 3

  validation {
    condition     = var.node_max_size >= var.node_min_size
    error_message = "node_max_size deve ser maior ou igual a node_min_size."
  }
}

variable "db_name" {
  description = "Nome do banco de dados PostgreSQL."
  type        = string
  default     = "oficina_mecanica"
}

variable "db_username" {
  description = "Usuário administrador do banco PostgreSQL."
  type        = string
  default     = "oficina"
}

variable "db_password" {
  description = "Senha do banco. Sem valor, o Terraform gera uma senha aleatória."
  type        = string
  default     = null
  sensitive   = true
}

variable "db_instance_class" {
  description = "Classe da instância do RDS."
  type        = string
  default     = "db.t3.micro"
}
