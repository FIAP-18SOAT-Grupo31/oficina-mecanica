resource "kind_cluster" "oficina" {
  name            = var.cluster_name
  node_image      = var.node_image
  wait_for_ready  = true
  kubeconfig_path = "${path.module}/kubeconfig"

  kind_config {
    kind        = "Cluster"
    api_version = "kind.x-k8s.io/v1alpha4"

    node {
      role = "control-plane"

      extra_port_mappings {
        container_port = 30080
        host_port      = var.porta_app
        listen_address = "127.0.0.1"
      }

      extra_port_mappings {
        container_port = 30025
        host_port      = var.porta_mailpit
        listen_address = "127.0.0.1"
      }
    }

    dynamic "node" {
      for_each = range(var.workers)

      content {
        role = "worker"
      }
    }
  }
}

# o HPA depende das métricas de CPU e memória que o metrics-server publica
resource "helm_release" "metrics_server" {
  name       = "metrics-server"
  namespace  = "kube-system"
  repository = "https://kubernetes-sigs.github.io/metrics-server/"
  chart      = "metrics-server"
  version    = "3.12.2"

  # o kubelet do kind usa certificado autoassinado
  set {
    name  = "args[0]"
    value = "--kubelet-insecure-tls"
  }

  depends_on = [kind_cluster.oficina]
}
