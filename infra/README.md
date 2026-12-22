# Infraestrutura como código

O Terraform desta pasta provisiona o cluster Kubernetes e o banco de dados. Os manifestos da aplicação ficam em [`/k8s`](../k8s) e são aplicados depois, pelo `kubectl` ou pela pipeline.

| Pasta | Onde roda | Para que serve |
|---|---|---|
| [`local`](local) | Docker da própria máquina (kind) | desenvolvimento e pipeline |
| [`aws`](aws) | AWS (EKS e RDS), incluindo o AWS Academy | ambiente em nuvem |

## Ambiente local (`infra/local`)

Pré-requisitos: Docker, Terraform 1.5+, kubectl e kind.

### Recursos criados

| Recurso | Descrição |
|---|---|
| `kind_cluster.oficina` | cluster Kubernetes com um control plane e um nó de trabalho; publica na máquina as portas da aplicação (8080) e da caixa de e-mails de teste (8025) |
| `helm_release.metrics_server` | metrics-server, que fornece ao HPA o consumo de CPU e memória dos pods |
| `kubernetes_namespace.banco` | namespace `oficina-db` |
| `kubernetes_secret.postgres` | usuário, senha e nome do banco |
| `kubernetes_stateful_set.postgres` | PostgreSQL 16 com volume persistente |
| `kubernetes_service.postgres` | endereço interno do banco: `postgres.oficina-db.svc.cluster.local:5432` |
| `random_password.db` | senha do banco, gerada quando `db_password` não é informada |

### Como aplicar

```bash
make cluster        # terraform init + apply em infra/local
make k8s-deploy     # constrói a imagem, carrega no cluster e aplica k8s/overlays/local
make k8s-status     # pods, services e HPA
```

A aplicação responde em http://localhost:8080 e os e-mails enviados aparecem em http://localhost:8025.

Se a porta 8080 ou a 8025 já estiver em uso na máquina, escolha outras antes de criar o cluster:

```bash
export TF_VAR_porta_app=38080 TF_VAR_porta_mailpit=38025
make cluster
```

O `make` já aponta o `kubectl` para o cluster. Para usar o `kubectl` direto no terminal:

```bash
export KUBECONFIG=$(terraform -chdir=infra/local output -raw kubeconfig)
```

### Escalabilidade automática

```bash
make carga          # sobe geradores de carga dentro do cluster
kubectl -n oficina get hpa oficina-app --watch
make carga-parar    # os pods voltam ao mínimo alguns minutos depois
```

O HPA mantém de 2 a 5 pods no ambiente local (até 6 na nuvem) e escala quando a média de CPU passa de 70%. A memória ficou de fora porque a JVM não devolve o que alocou, e com ela o HPA não reduziria os pods depois da carga.

### Como remover

```bash
make cluster-destroy
```

## Ambiente AWS (`infra/aws`)

Pré-requisitos: Terraform 1.5+, AWS CLI e credenciais válidas (`aws sts get-caller-identity`).

### Recursos criados

| Recurso | Descrição |
|---|---|
| `aws_vpc.main`, `aws_subnet.public` (2), `aws_internet_gateway.main`, `aws_route_table.public` | rede dedicada em duas zonas de disponibilidade |
| `aws_eks_cluster.main` | cluster Kubernetes gerenciado (EKS) |
| `aws_eks_node_group.workers` | nós de trabalho (`t3.medium`, de 1 a 3) |
| `aws_eks_addon.metrics_server` | metrics-server para o HPA |
| `aws_ecr_repository.app` | registro da imagem da aplicação |
| `aws_db_instance.postgres` | PostgreSQL 16 no RDS, sem IP público |
| `aws_security_group.postgres`, `aws_db_subnet_group.postgres` | acesso ao banco somente de dentro da VPC |
| `random_password.db` | senha do banco, gerada quando `db_password` não é informada |

### AWS Academy

A conta do laboratório não deixa criar usuários nem papéis no IAM, então o cluster e os nós usam a `LabRole` (variável `iam_role_name`).

As credenciais do laboratório mudam a cada sessão. Copie-as de **AWS Details > AWS CLI** para `~/.aws/credentials` antes de aplicar.

### Como aplicar

```bash
make aws-plan      # confere o que será criado
make aws-apply     # VPC, EKS, RDS e ECR
make aws-deploy DEMO_PASSWORD=...   # imagem no ECR, manifestos no EKS e endereço público
make aws-status    # nós, pods, services e HPA
```

A criação do cluster e do banco leva cerca de 15 minutos. O deploy completo (Terraform, imagem no ECR e manifestos de `k8s/overlays/aws`) também roda pela pipeline `Deploy na AWS`, disparada manualmente no GitHub Actions. Ela usa os segredos `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN`, `JWT_SECRET` e `DEMO_PASSWORD` do repositório e guarda o estado do Terraform em um bucket S3. Essa pipeline é opcional: como as credenciais do AWS Academy valem só durante a sessão do lab, os três segredos da AWS precisam ser regravados a cada sessão, o que o `bash scripts/secrets-aws.sh` faz a partir do `~/.aws/credentials`. O `make aws-apply` guarda o estado na própria máquina, então destrua pelo mesmo caminho que criou.

### Como remover

```bash
make aws-destroy
```

O alvo apaga antes o namespace da aplicação, para a AWS remover o balanceador criado pelo Service, e depois roda o `terraform destroy`. Se o namespace não sair, ele para sem destruir o resto.

### Limitações conhecidas

- O balanceador atende só em HTTP. A conta do Academy não tem domínio nem certificado para terminar TLS, então o endereço serve para demonstração e não deve receber senha real.
- A aplicação enxerga o IP do nó, não o do cliente, porque o balanceador repassa TCP e o kube-proxy troca a origem. Com isso o limite de requisições do login e das rotas públicas vale para todos os clientes juntos. Preservar o IP pede um NLB com `externalTrafficPolicy: Local`, que ainda não foi testado no lab.

## Segredos

A senha do banco é gerada pelo Terraform e lida com `terraform output -raw db_password`. O `JWT_SECRET` é gerado a cada deploy, local ou pelo `make aws-deploy`; na pipeline da AWS vem dos segredos do repositório. O `make aws-deploy` recusa a senha `dev123`, porque o endereço fica público. A única senha que aparece nos arquivos é a `dev123` dos usuários de demonstração. Os arquivos `segredos.env` de cada overlay estão no `.gitignore` e têm um `segredos.env.example` ao lado.
