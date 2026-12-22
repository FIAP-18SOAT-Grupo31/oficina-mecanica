#!/usr/bin/env bash
# requer credenciais AWS no ambiente e terraform apply feito
set -euo pipefail

RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
saida() { terraform -chdir="$RAIZ/infra/aws" output -raw "$1"; }

# o endereço fica público: a senha padrão do perfil dev não serve aqui
if [ -z "${DEMO_PASSWORD:-}" ] || [ "$DEMO_PASSWORD" = "dev123" ]; then
  echo "defina a senha dos usuários de demonstração: make aws-deploy DEMO_PASSWORD=..." >&2
  exit 1
fi

repositorio=$(saida ecr_repository_url)
regiao=$(echo "$repositorio" | cut -d. -f4)
tag=$(date +%Y%m%d-%H%M%S)
jdbc=$(saida jdbc_url)

aws ecr get-login-password --region "$regiao" | docker login --username AWS --password-stdin "${repositorio%%/*}"
docker build -t "$repositorio:$tag" "$RAIZ"
docker push "$repositorio:$tag"

aws eks update-kubeconfig --name "$(saida cluster_name)" --region "$regiao"

# copia para não sujar o kustomization.yaml do repo
trabalho=$(mktemp -d)
trap 'rm -rf "$trabalho"' EXIT
cp -r "$RAIZ/k8s" "$trabalho/k8s"
cd "$trabalho/k8s/overlays/aws"

{
  echo "DB_USER=$(saida db_username)"
  echo "DB_PASSWORD=$(saida db_password)"
  echo "JWT_SECRET=$(openssl rand -hex 32)"
  echo "DEMO_PASSWORD=$DEMO_PASSWORD"
  echo "MAIL_USERNAME="
  echo "MAIL_PASSWORD="
} > segredos.env
printf 'DB_URL=%s\nAPP_URL_BASE=http://localhost:8080\n' "$jdbc" > config.env
sed -i "s#newName: oficina-mecanica#newName: $repositorio#; s#newTag: latest#newTag: \"$tag\"#" kustomization.yaml
kubectl apply -k .

# espera o balanceador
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
