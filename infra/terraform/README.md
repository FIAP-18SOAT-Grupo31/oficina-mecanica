# Terraform - Infraestrutura AWS

## Objetivo

Esta pasta contém toda a infraestrutura como código (IaC) do projeto de Oficina Mecânica utilizando Terraform.

O objetivo é automatizar o provisionamento dos recursos necessários para execução da aplicação em ambiente cloud utilizando a AWS.

---

# Recursos Provisionados

A infraestrutura criada pelo Terraform contempla:

## Rede

- VPC dedicada
- Subnets públicas
- Internet Gateway
- Configurações básicas de conectividade

## Kubernetes

- Cluster Amazon EKS
- Node Group gerenciado
- Configuração de escalabilidade dos nós

## Banco de Dados

- Amazon RDS PostgreSQL
- Security Group para acesso ao banco
- DB Subnet Group

---

# Estrutura do Projeto

```text
terraform/
│
├── dev/
│   └── dev.tfvars
│
├── prod/
│   └── prod.tfvars
│
├── versions.tf
├── providers.tf
├── variables.tf
├── main.tf
├── kubernetes.tf
├── database.tf
└── outputs.tf
```

---

# Descrição dos Arquivos

## versions.tf

Define:

- versão mínima do Terraform
- versões dos Providers utilizados

---

## providers.tf

Configura os Providers necessários:

- AWS Provider

Também define tags padrão aplicadas aos recursos.

---

## variables.tf

Centraliza todas as variáveis utilizadas pelo projeto:

- região AWS
- ambiente
- nome do projeto
- configurações do EKS
- configurações do banco de dados

---

## main.tf

Responsável pela infraestrutura básica da rede:

- VPC
- Subnets
- Internet Gateway

---

## kubernetes.tf

Responsável pelo provisionamento do cluster Kubernetes:

- Amazon EKS
- Node Groups
- Configurações de escalabilidade

---

## database.tf

Responsável pelos recursos de persistência:

- PostgreSQL RDS
- Security Group
- DB Subnet Group

---

## outputs.tf

Exporta informações importantes após o provisionamento:

- Endpoint do cluster
- Endpoint do banco
- Porta do banco
- URL JDBC

---

# Ambientes

O projeto utiliza arquivos separados para cada ambiente.

## Desenvolvimento

Arquivo:

```text
dev/dev.tfvars
```

Aplicação:

```bash
terraform plan \
-var-file=dev/dev.tfvars
```

```bash
terraform apply \
-var-file=dev/dev.tfvars
```

---

## Produção

Arquivo:

```text
prod/prod.tfvars
```

Aplicação:

```bash
terraform plan \
-var-file=prod/prod.tfvars
```

```bash
terraform apply \
-var-file=prod/prod.tfvars
```

---

# Pré-requisitos

Antes da execução é necessário possuir:

- Terraform 1.5+
- AWS CLI instalada
- Conta AWS ativa
- Credenciais configuradas

Verificação:

```bash
terraform --version
```

```bash
aws sts get-caller-identity
```

---

# Inicialização do Projeto

Inicializar os Providers:

```bash
terraform init
```

Validar arquivos:

```bash
terraform validate
```

Visualizar alterações:

```bash
terraform plan \
-var-file=dev/dev.tfvars
```

Provisionar infraestrutura:

```bash
terraform apply \
-var-file=dev/dev.tfvars
```

Remover infraestrutura:

```bash
terraform destroy \
-var-file=dev/dev.tfvars
```

---

# Fluxo de Deploy

```text
GitHub Actions
        │
        ▼
Terraform Apply
        │
        ▼
AWS
├── VPC
├── EKS
└── PostgreSQL RDS
        │
        ▼
Kubectl Apply
        │
        ▼
Aplicação Oficina Mecânica
```

---

# Observações

- As senhas utilizadas nos ambientes devem ser armazenadas em Secrets do GitHub Actions.
- Não realizar commit do arquivo `terraform.tfstate`.
- Não realizar commit de credenciais AWS.
- Recomenda-se utilizar backend remoto (S3) para armazenamento do estado do Terraform em ambientes produtivos.