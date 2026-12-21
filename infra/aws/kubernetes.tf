# O AWS Academy bloqueia iam:CreateRole, então o cluster e os nós usam o papel
# que a conta já entrega (LabRole) em vez de papéis criados pelo Terraform.
data "aws_iam_role" "lab" {
  name = var.iam_role_name
}

# Exceções conscientes do ambiente de estudo, avaliadas pelo Trivy:
# - endpoint público: a pipeline do GitHub Actions e o kubectl da equipe chegam
#   ao cluster pela internet, e a conta do laboratório não tem VPN nem runner próprio;
# - segredos sem chave KMS própria: seguem cifrados pela chave gerenciada da AWS.
#trivy:ignore:AVD-AWS-0039 trivy:ignore:AVD-AWS-0040 trivy:ignore:AVD-AWS-0041
#trivy:ignore:AWS-0039 trivy:ignore:AWS-0040 trivy:ignore:AWS-0041
resource "aws_eks_cluster" "main" {
  name     = var.eks_cluster_name
  role_arn = data.aws_iam_role.lab.arn
  version  = var.eks_version

  vpc_config {
    subnet_ids              = aws_subnet.public[*].id
    endpoint_public_access  = true
    endpoint_private_access = true
  }

  access_config {
    authentication_mode                         = "API_AND_CONFIG_MAP"
    bootstrap_cluster_creator_admin_permissions = true
  }
}

resource "aws_eks_node_group" "workers" {
  cluster_name    = aws_eks_cluster.main.name
  node_group_name = "${var.project_name}-workers"
  node_role_arn   = data.aws_iam_role.lab.arn
  subnet_ids      = aws_subnet.public[*].id
  instance_types  = [var.node_instance_type]

  scaling_config {
    min_size     = var.node_min_size
    desired_size = var.node_desired_size
    max_size     = var.node_max_size
  }

  # o autoscaling muda a quantidade de nós sem o Terraform desfazer
  lifecycle {
    ignore_changes = [scaling_config[0].desired_size]
  }

  depends_on = [aws_route_table_association.public]
}

# repositório da imagem da aplicação: os nós leem dele com o próprio LabRole
resource "aws_ecr_repository" "app" {
  name                 = var.project_name
  image_tag_mutability = "IMMUTABLE"
  force_delete         = true

  image_scanning_configuration {
    scan_on_push = true
  }
}

# o HPA depende das métricas de CPU e memória que o metrics-server publica
resource "aws_eks_addon" "metrics_server" {
  cluster_name = aws_eks_cluster.main.name
  addon_name   = "metrics-server"

  depends_on = [aws_eks_node_group.workers]
}
