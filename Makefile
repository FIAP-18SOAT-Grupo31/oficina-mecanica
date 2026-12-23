SHELL        := /bin/bash
PROJETO      ?= oficina-mecanica
TAG          ?= $(shell git rev-parse --short HEAD 2>/dev/null || echo local)
COMPOSE      := docker compose
TODOS_PERFIS := --profile app
INFRA_LOCAL  := infra/local
INFRA_AWS    := infra/aws
OVERLAY      := k8s/overlays/local
CLUSTER      ?= oficina
KUBECONFIG   := $(CURDIR)/$(INFRA_LOCAL)/kubeconfig

-include .env
export

.DEFAULT_GOAL := ajuda
.PHONY: ajuda env run up down logs smoke test verify cobertura image \
        cluster cluster-destroy k8s-segredos k8s-deploy k8s-status carga carga-parar \
        aws-plan aws-apply aws-deploy aws-status aws-destroy

ajuda: ## Lista os alvos disponíveis
	@grep -hE '^[a-zA-Z_-]+:.*?## ' $(firstword $(MAKEFILE_LIST)) | awk 'BEGIN{FS=":.*?## "}{printf "  \033[36m%-16s\033[0m %s\n",$$1,$$2}'

env: ## Cria o .env a partir do .env.example
	@test -f .env || (cp .env.example .env && echo ".env criado: troque as senhas")

run: env ## Roda a aplicação local com o profile dev (o Postgres sobe pelo docker compose)
	./mvnw spring-boot:run

up: env ## Sobe banco e aplicação em containers
	$(COMPOSE) --profile app up --build -d

down: ## Para todos os containers do projeto
	$(COMPOSE) $(TODOS_PERFIS) down

logs: ## Acompanha os logs da aplicação
	$(COMPOSE) logs -f app

smoke: ## Smoke test da aplicação no ar (BASE_URL=http://localhost:8080 por padrão)
	BASE_URL=$${BASE_URL:-http://localhost:8080} bash scripts/smoke-test.sh

test: ## Testes unitários e de integração
	./mvnw -B test

verify: ## Testes e cobertura mínima de 80% de linhas no projeto todo (JaCoCo)
	./mvnw -B verify

cobertura: verify ## Gera o relatório de cobertura
	@echo "Relatório: target/site/jacoco/index.html"

image: ## Constrói a imagem Docker
	docker build -t $(PROJETO):$(TAG) .

cluster: ## Cria o cluster Kubernetes local (kind) e o banco de dados com o Terraform
	terraform -chdir=$(INFRA_LOCAL) init -input=false
	terraform -chdir=$(INFRA_LOCAL) apply -auto-approve -input=false

cluster-destroy: ## Remove o cluster local e o banco de dados
	terraform -chdir=$(INFRA_LOCAL) destroy -auto-approve -input=false
	rm -f $(OVERLAY)/segredos.env

k8s-segredos: ## Gera os segredos do deploy local (senha do banco vem do Terraform)
	@test -f $(OVERLAY)/segredos.env || { \
		terraform -chdir=$(INFRA_LOCAL) output -json db_password > /dev/null 2>&1 || \
			{ echo "banco ainda não criado: rode make cluster" >&2; exit 1; }; \
		usuario=$$(terraform -chdir=$(INFRA_LOCAL) output -raw db_username); \
		senha=$$(terraform -chdir=$(INFRA_LOCAL) output -raw db_password); \
		printf 'DB_USER=%s\nDB_PASSWORD=%s\nJWT_SECRET=%s\nDEMO_PASSWORD=%s\nMAIL_USERNAME=\nMAIL_PASSWORD=\n' \
			"$$usuario" "$$senha" "$$(openssl rand -hex 32)" "$${DEMO_PASSWORD:-dev123}" > $(OVERLAY)/segredos.env; \
		echo "$(OVERLAY)/segredos.env criado"; }

k8s-deploy: k8s-segredos ## Constrói a imagem, carrega no cluster local e aplica os manifestos
	docker build -t $(PROJETO):local .
	kind load docker-image $(PROJETO):local --name $(CLUSTER)
	kubectl apply -k $(OVERLAY)
	kubectl -n oficina rollout restart deployment/oficina-app
	kubectl -n oficina rollout status deployment/oficina-app --timeout=300s

k8s-status: ## Mostra pods, services e HPA no cluster local
	kubectl get nodes
	kubectl -n oficina-db get pods
	kubectl -n oficina get deployments,pods,services,hpa

carga: ## Gera carga na API para o HPA escalar (acompanhe com: make k8s-status)
	bash scripts/teste-carga.sh iniciar

carga-parar: ## Encerra a carga
	bash scripts/teste-carga.sh parar

aws-plan: ## Mostra o que o Terraform criaria na AWS (requer credenciais AWS no ambiente)
	terraform -chdir=$(INFRA_AWS) init -input=false
	terraform -chdir=$(INFRA_AWS) plan -input=false

aws-apply: ## Cria VPC, EKS, RDS e ECR na AWS (leva ~15 min e consome crédito)
	terraform -chdir=$(INFRA_AWS) init -input=false
	terraform -chdir=$(INFRA_AWS) apply -auto-approve -input=false

aws-deploy: ## Publica a imagem no ECR e aplica os manifestos no EKS (exige DEMO_PASSWORD=...)
	KUBECONFIG=$(HOME)/.kube/config bash scripts/deploy-aws.sh

aws-status: ## Mostra nós, pods, services e HPA no EKS
	KUBECONFIG=$(HOME)/.kube/config kubectl get nodes
	KUBECONFIG=$(HOME)/.kube/config kubectl -n oficina get deployments,pods,services,hpa

aws-destroy: ## Remove a aplicação do EKS (libera o balanceador) e destrói a infra da AWS
	KUBECONFIG=$(HOME)/.kube/config bash scripts/destroy-aws.sh
