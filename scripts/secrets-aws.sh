#!/usr/bin/env bash
# Grava no repositório as secrets que o workflow "Deploy na AWS" usa.
# As três da AWS saem do arquivo de credenciais e valem só enquanto o lab estiver ligado,
# então precisa rodar de novo a cada "Start Lab".
#
# uso: bash scripts/secrets-aws.sh [arquivo de credenciais]
set -euo pipefail

REPO="${REPO:-FIAP-18SOAT-Grupo31/oficina-mecanica}"
ARQUIVO="${1:-$HOME/.aws/credentials}"

[ -f "$ARQUIVO" ] || { echo "Arquivo de credenciais não encontrado: $ARQUIVO" >&2; exit 1; }

ler() {
  sed -n "s/^[[:space:]]*$1[[:space:]]*=[[:space:]]*//p" "$ARQUIVO" | head -n 1 | tr -d '\r'
}

gravar() {
  printf '%s' "$2" | gh secret set "$1" --repo "$REPO"
}

for chave in aws_access_key_id aws_secret_access_key aws_session_token; do
  valor="$(ler "$chave")"
  [ -n "$valor" ] || { echo "$chave não está em $ARQUIVO" >&2; exit 1; }
  gravar "$(echo "$chave" | tr '[:lower:]' '[:upper:]')" "$valor"
done

# estas duas não mudam com o lab: só grava se ainda não existirem
existentes="$(gh secret list --repo "$REPO" --json name -q '.[].name')"

if ! grep -qx JWT_SECRET <<<"$existentes"; then
  gravar JWT_SECRET "$(openssl rand -base64 48)"
fi

if ! grep -qx DEMO_PASSWORD <<<"$existentes"; then
  gravar DEMO_PASSWORD "${DEMO_PASSWORD:-$(openssl rand -hex 12)}"
fi

echo "Secrets gravadas em $REPO."
