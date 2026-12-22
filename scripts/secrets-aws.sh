#!/usr/bin/env bash
# Grava no repositório as secrets que o workflow "Deploy na AWS" usa.
# As três da AWS valem só enquanto o lab estiver ligado, então precisa rodar de novo
# a cada "Start Lab". Elas saem de um único perfil da AWS CLI (AWS_PROFILE, padrão default).
#
# uso: DEMO_PASSWORD=... bash scripts/secrets-aws.sh
set -euo pipefail

REPO="${REPO:-FIAP-18SOAT-Grupo31/oficina-mecanica}"
PERFIL="${AWS_PROFILE:-default}"

gravar() {
  printf '%s' "$2" | gh secret set "$1" --repo "$REPO"
}

for chave in aws_access_key_id aws_secret_access_key aws_session_token; do
  valor="$(aws configure get "$chave" --profile "$PERFIL" || true)"
  [ -n "$valor" ] || { echo "$chave não está no perfil $PERFIL" >&2; exit 1; }
  gravar "$(echo "$chave" | tr '[:lower:]' '[:upper:]')" "$valor"
done

# estas duas não mudam com o lab: só grava se ainda não existirem
existentes="$(gh secret list --repo "$REPO" --json name -q '.[].name')"

if ! grep -qx JWT_SECRET <<<"$existentes"; then
  gravar JWT_SECRET "$(openssl rand -base64 48)"
fi

# a senha tem que ser informada: o GitHub não mostra a secret depois de gravada
if ! grep -qx DEMO_PASSWORD <<<"$existentes"; then
  [ -n "${DEMO_PASSWORD:-}" ] || { echo "informe DEMO_PASSWORD para o primeiro uso" >&2; exit 1; }
  gravar DEMO_PASSWORD "$DEMO_PASSWORD"
fi

echo "Secrets gravadas em $REPO."
