#!/usr/bin/env bash
# Publica a imagem no ECR e aplica o overlay aws no EKS criado por infra/aws.
# Requer credenciais AWS no ambiente (no AWS Academy: AWS Details > AWS CLI) e terraform apply já feito.
set -euo pipefail

RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
saida() { terraform -chdir="$RAIZ/infra/aws" output -raw "$1"; }

repositorio=$(saida ecr_repository_url)
tag=${TAG:-$(date +%Y%m%d-%H%M%S)}
jdbc=$(saida jdbc_url)

aws ecr get-login-password | docker login --username AWS --password-stdin "${repositorio%%/*}"
docker build -t "$repositorio:$tag" "$RAIZ"
docker push "$repositorio:$tag"

aws eks update-kubeconfig --name "$(saida cluster_name)"

# trabalha numa cópia para não alterar o kustomization.yaml versionado
trabalho=$(mktemp -d)
trap 'rm -rf "$trabalho"' EXIT
cp -r "$RAIZ/k8s" "$trabalho/k8s"
cd "$trabalho/k8s/overlays/aws"

{
  echo "DB_USER=$(saida db_username)"
  echo "DB_PASSWORD=$(saida db_password)"
  echo "JWT_SECRET=${JWT_SECRET:-$(openssl rand -hex 32)}"
  echo "DEMO_PASSWORD=${DEMO_PASSWORD:-dev123}"
  echo "MAIL_USERNAME="
  echo "MAIL_PASSWORD="
} > segredos.env
printf 'DB_URL=%s\nAPP_URL_BASE=http://localhost:8080\n' "$jdbc" > config.env
sed -i "s#newName: oficina-mecanica#newName: $repositorio#; s#newTag: latest#newTag: \"$tag\"#" kustomization.yaml
kubectl apply -k .

# o endereço público só existe depois que a AWS cria o balanceador
endereco=""
for _ in $(seq 1 60); do
  endereco=$(kubectl -n oficina get service oficina-app -o jsonpath='{.status.loadBalancer.ingress[0].hostname}')
  [ -n "$endereco" ] && break
  sleep 10
done
[ -n "$endereco" ] || { echo "o balanceador não recebeu endereço" >&2; exit 1; }

printf 'DB_URL=%s\nAPP_URL_BASE=http://%s\n' "$jdbc" "$endereco" > config.env
kubectl apply -k .
kubectl -n oficina rollout status deployment/oficina-app --timeout=600s

for _ in $(seq 1 40); do
  curl -fs "http://$endereco/actuator/health" > /dev/null && break
  sleep 10
done
echo "Aplicação publicada em http://$endereco"
