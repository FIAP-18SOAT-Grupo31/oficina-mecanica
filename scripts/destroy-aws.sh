#!/usr/bin/env bash
# Apaga o namespace da aplicação antes do terraform destroy: sem isso o balanceador
# criado pelo Service fica na VPC e o destroy para nas sub-redes.
set -euo pipefail

RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
saida() { terraform -chdir="$RAIZ/infra/aws" output -raw "$1" 2>/dev/null || true; }

cluster=$(saida cluster_name)
regiao=$(saida ecr_repository_url | cut -d. -f4)

if [ -n "$cluster" ] && aws eks describe-cluster --name "$cluster" --region "$regiao" > /dev/null 2>&1; then
  aws eks update-kubeconfig --name "$cluster" --region "$regiao"
  kubectl delete namespace oficina --ignore-not-found --timeout=300s
fi

terraform -chdir="$RAIZ/infra/aws" destroy -auto-approve -input=false
