provider "kind" {}

provider "kubernetes" {
  host                   = kind_cluster.oficina.endpoint
  cluster_ca_certificate = kind_cluster.oficina.cluster_ca_certificate
  client_certificate     = kind_cluster.oficina.client_certificate
  client_key             = kind_cluster.oficina.client_key
}

provider "helm" {
  kubernetes {
    host                   = kind_cluster.oficina.endpoint
    cluster_ca_certificate = kind_cluster.oficina.cluster_ca_certificate
    client_certificate     = kind_cluster.oficina.client_certificate
    client_key             = kind_cluster.oficina.client_key
  }
}
