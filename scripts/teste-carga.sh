#!/usr/bin/env bash
# Gera carga na API de dentro do cluster para o HPA escalar os pods.
# Uso: scripts/teste-carga.sh [iniciar|parar|acompanhar]
set -euo pipefail

NAMESPACE="${NAMESPACE:-oficina}"
GERADORES="${GERADORES:-6}"
ALVO="http://oficina-app.${NAMESPACE}.svc.cluster.local"

iniciar() {
    # a senha vem do Secret da aplicação, para ser sempre a que o cluster usa
    segredo=$(kubectl -n "$NAMESPACE" get deployment oficina-app \
        -o jsonpath='{.spec.template.spec.containers[0].envFrom[*].secretRef.name}')
    kubectl -n "$NAMESPACE" delete deployment carga --ignore-not-found > /dev/null
    kubectl -n "$NAMESPACE" create deployment carga --image=curlimages/curl:8.11.1 --replicas=0 -- sh -c "
        while true; do
            TOKEN=\$(curl -s -X POST $ALVO/api/auth/login -H 'Content-Type: application/json' \
                -d \"{\\\"login\\\":\\\"admin\\\",\\\"senha\\\":\\\"\$DEMO_PASSWORD\\\"}\" | sed -n 's/.*\"accessToken\":\"\([^\"]*\)\".*/\1/p')
            if [ -z \"\$TOKEN\" ]; then sleep 5; continue; fi
            for i in \$(seq 1 2000); do
                curl -s -o /dev/null -H \"Authorization: Bearer \$TOKEN\" $ALVO/api/ordens-servico
            done
        done"
    kubectl -n "$NAMESPACE" set env deployment/carga --from="secret/$segredo" --keys=DEMO_PASSWORD > /dev/null
    kubectl -n "$NAMESPACE" scale deployment carga --replicas="$GERADORES" > /dev/null
    echo "Carga iniciada com $GERADORES geradores. Acompanhe: $0 acompanhar"
}

parar() {
    kubectl -n "$NAMESPACE" delete deployment carga --ignore-not-found
    echo "Carga encerrada. O HPA reduz os pods depois da janela de estabilização (2 min)."
}

acompanhar() {
    kubectl -n "$NAMESPACE" get hpa oficina-app --watch
}

case "${1:-iniciar}" in
    iniciar)    iniciar ;;
    parar)      parar ;;
    acompanhar) acompanhar ;;
    *) echo "Uso: $0 [iniciar|parar|acompanhar]"; exit 1 ;;
esac
