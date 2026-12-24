# Oficina Mecânica

Back-end do Tech Challenge da pós SOAT (FIAP), grupo 88 (grupo 31 na fase 1). Começou na fase 1 e, na fase 2, foi refatorado e ganhou Kubernetes, Terraform e deploy na pipeline.

## Objetivo

A oficina controla atendimentos, diagnósticos, orçamentos e estoque. Na fase 1, o MVP organizou esse processo num sistema único: da chegada do veículo à entrega, com o cliente acompanhando e aprovando o orçamento pela API.

Com o aumento da demanda, a expansão para novas unidades e a necessidade de alta disponibilidade, a fase 2 evolui a aplicação para:

- reduzir riscos operacionais com infraestrutura escalável;
- automatizar o provisionamento e o deploy do ambiente;
- melhorar a qualidade e a organização do código (Clean Code e Clean Architecture), com testes automatizados dos fluxos críticos;
- suportar grandes volumes de ordens de serviço em horários de pico, com escalabilidade dinâmica.

## Descrição da solução

- **Ordem de serviço (OS):** aberta para um cliente e um veículo cadastrados, identificados pelo id ou pelo CPF/CNPJ do cliente e pela placa do veículo. O status muda conforme as ações no sistema: Recebida, Em diagnóstico, Aguardando aprovação, Aprovada, Em execução, Finalizada e Entregue. Também pode terminar como Recusada ou Cancelada. Na abertura, o atendente pode informar já os serviços do catálogo e as peças do estoque que o cliente pediu (opcional, comum em manutenção preventiva). Eles só são validados e guardados na OS, sem reservar estoque. O atendente marca o início do diagnóstico, e o orçamento só pode ser gerado depois disso; se o orçamento for gerado sem itens, ele usa os que foram pedidos na abertura e só então reserva as peças. Cada mudança de status fica no histórico da OS.
- **Orçamento:** montado com serviços do catálogo e peças do estoque. O total é calculado automaticamente e as peças ficam reservadas até a decisão. O cliente aprova tudo, aprova só parte dos itens ou rejeita. A aprovação dá baixa no estoque, e a rejeição devolve as peças reservadas.
- **Acompanhamento pelo cliente:** ao abrir a OS, o cliente recebe por e-mail um código de acesso. Com o CPF/CNPJ e esse código, ele consulta a OS e decide o orçamento nas rotas públicas `/api/publico/**`, sem login. O e-mail sai por SMTP. No ambiente local o Mailpit recebe as mensagens, que podem ser vistas em `http://localhost:8025`.
- **Gestão administrativa:** CRUD de clientes, veículos e serviços do catálogo; CRUD de peças/insumos com entrada e saída de estoque; listagem priorizada (em execução primeiro, mais antigas primeiro, sem OS finalizadas, entregues, recusadas ou canceladas por padrão) e detalhe de OS; tempo médio de execução das OS (`GET /api/ordens-servico/metricas/tempo-execucao`), calculado a partir do histórico de status.
- **Segurança:** as APIs administrativas exigem JWT. Os papéis são `ADMIN` e `ATENDENTE`. CPF/CNPJ é validado pelos dígitos verificadores e a placa no padrão antigo ou Mercosul.

## Arquitetura

Monólito modular organizado por contexto de domínio (DDD), com cada módulo estruturado em Clean Architecture ([ADR 0005](docs/arquitetura/adr/0005-clean-architecture.md)). As dependências apontam sempre para dentro:

- `domain`: entidades, objetos de valor, regras e interfaces de repositório. Não depende de Spring nem de JPA.
- `application`: casos de uso, DTOs e as portas que os casos de uso precisam (como `ReservaDePecas`). Controla as transações e não depende da `infrastructure`.
- `infrastructure`: adaptadores de entrada (controllers REST) e de saída (persistência JPA, e-mail) e configuração.

| Módulo | Responsabilidade |
|---|---|
| `ordemservico` | Núcleo do domínio: ordem de serviço, orçamento, histórico de status, rotas públicas do cliente e notificações |
| `cliente` | Cadastro de clientes |
| `veiculo` | Cadastro de veículos |
| `estoque` | Peças e insumos: saldo disponível e reservado |
| `servico` | Catálogo de serviços: nome, descrição e valor da mão de obra |
| `autenticacao` | Login, emissão do JWT e usuários |
| `compartilhado` | Paginação, exceções, publicação de eventos, envio de e-mail, limite de requisições e padrão de erros |

Os módulos conversam por portas: o `ordemservico` consulta `cliente` e `veiculo` por `VerificadorCliente`, `VerificadorVeiculo` e consultores, e movimenta peças pela porta `ReservaDePecas`, implementada pelo `ReservaDePecasAdapter` no módulo `estoque`. A reserva fica na mesma transação do orçamento ([ADR 0004](docs/arquitetura/adr/0004-baixa-de-estoque-na-transacao-do-orcamento.md)).

Os avisos ao cliente saem de eventos de domínio, como `OrdemServicoCriada` e `OrcamentoGerado`, tratados depois do commit. Há aviso a cada mudança relevante de status: recebida, diagnóstico iniciado, orçamento gerado, aprovado ou recusado, execução iniciada, finalizada (pronto para retirada), entregue e cancelada.

O `RegrasDeArquiteturaTest` (ArchUnit) confere a direção das camadas, o `domain` sem Spring/JPA, a ausência de dependência de `ordemservico` para `estoque` e a posição de casos de uso, controllers e entidades JPA.

Concessões que assumimos: a `application` usa anotações do Spring (`@Service`, `@Transactional`), o `PasswordEncoder`, Bean Validation e `@Schema` do Swagger; o `ordemservico` lê o catálogo direto pelo `ServicoRepository`.

- Diagramas C4: [`docs/arquitetura/c4.md`](docs/arquitetura/c4.md)
- ADRs: [`docs/arquitetura/adr`](docs/arquitetura/adr)
- Requisitos: [fase 1](docs/arquitetura/requisitos.md) e [fase 2](docs/arquitetura/requisitos_fase_2.md)
- DDD: [`docs/ddd`](docs/ddd)

## Pontos de evolução da fase 1 corrigidos

| Ponto apontado | Como foi resolvido | Teste |
|---|---|---|
| Sem lock no estoque, reservas simultâneas da mesma peça geravam condição de corrida | Lock otimista (`@Version`, migration `V13`) no estoque e no orçamento. A transação que perde é desfeita e a API responde 409, para o cliente repetir a operação. | `ConcorrenciaPostgresIntegrationTest` |
| Limite de requisições em memória, por instância, não funcionava com o HPA | Contador no PostgreSQL (tabela `limite_requisicoes`, migration `V17`), compartilhado por todas as réplicas. A memória só guarda as chaves já bloqueadas. | `ConcorrenciaPostgresIntegrationTest`, `LimiteRequisicoesFilterTest` |

### Infraestrutura

Os manifestos são os mesmos no ambiente local e na AWS. Só mudam o cluster e o banco.

```mermaid
flowchart TB
   usuario["Atendente e cliente"]

   subgraph cluster["Cluster Kubernetes (kind local ou EKS)"]
      subgraph ns["namespace oficina"]
         svc["Service oficina-app<br/>NodePort no kind, LoadBalancer no EKS"]
         pods["Deployment oficina-app<br/>2 a 6 pods (5 no kind)"]
         hpa["HPA<br/>CPU 70%"]
         cfg["ConfigMap e Secret"]
      end
      metrics["metrics-server"]
   end

   banco[("PostgreSQL 16<br/>StatefulSet no kind, RDS na AWS")]
   registro["Registro de imagens<br/>carga direta no kind, ECR na AWS"]
   smtp["Servidor de e-mail<br/>Mailpit no ambiente local"]

   usuario -- "HTTP" --> svc
   svc --> pods
   cfg -. "variáveis de ambiente" .-> pods
   metrics -- "uso de CPU e memória" --> hpa
   hpa -- "ajusta as réplicas" --> pods
   pods -- "JDBC" --> banco
   pods -. "SMTP" .-> smtp
   registro -. "imagem" .-> pods
```

| Recurso | Ambiente local (`infra/local`) | AWS (`infra/aws`) |
|---|---|---|
| Cluster | kind, 1 control plane e 1 worker | EKS com nós `t3.medium` (2, de 1 a 3) |
| Banco de dados | PostgreSQL em StatefulSet com volume | RDS PostgreSQL, acessível só de dentro da VPC |
| Imagem | carregada no kind | ECR |
| Entrada | NodePort em `localhost` | balanceador da AWS |
| Métricas para o HPA | metrics-server (Helm) | metrics-server (addon do EKS) |

Os recursos de cada ambiente e os comandos estão em [`infra/README.md`](infra/README.md).

### Fluxo de deploy

```mermaid
flowchart LR
    pr["Pull request ou push<br/>na dev e na main"] --> testes["Build, testes<br/>e cobertura"]
    pr --> seguranca["Trivy, segredos<br/>e Dockerfile"]
    testes --> imagem["Build da<br/>imagem Docker"]
    imagem --> terraform["Terraform:<br/>cluster kind e banco"]
    terraform --> manifestos["kubectl apply -k<br/>k8s/overlays/local"]
    manifestos --> smoke["Rollout e<br/>smoke test"]
    imagem -. "somente em push" .-> ghcr["Publica a imagem<br/>no GHCR"]
```

A pipeline [`ci.yml`](.github/workflows/ci.yml) sobe um cluster kind no runner a cada execução e faz o deploy nele, sem precisar de conta na AWS. O Spotless e o CodeQL rodam em paralelo e não aparecem no desenho.

O deploy na AWS é manual ([`deploy-aws.yml`](.github/workflows/deploy-aws.yml)) e usa o overlay `aws`. As credenciais do AWS Academy mudam a cada sessão.

## Tecnologias

- Java 21 e Spring Boot 4.1 (Web MVC, Data JPA, Validation, Security com OAuth2 Resource Server/JWT, Actuator)
- PostgreSQL 16 com migrations Flyway
- springdoc-openapi (Swagger UI)
- JUnit 5, Mockito, AssertJ, H2 (testes), Testcontainers, ArchUnit e JaCoCo
- Docker e Docker Compose
- Kubernetes (kind e EKS) com kustomize
- Terraform
- GitHub Actions: build, testes e cobertura, Spotless, Trivy, CodeQL e deploy no cluster

## Pré-requisitos

| Para | Ferramentas |
|---|---|
| Execução local | Docker e Docker Compose; porta 5432 livre (ou troque a porta no `docker-compose.yml`) |
| Rodar fora do container ou rodar os testes | JDK 21 (o projeto usa o `./mvnw`) |
| Kubernetes local | Docker, Terraform 1.5+, kubectl, kind, `make` e `openssl` |
| AWS | Terraform 1.5+, AWS CLI, kubectl, Docker, `make` e credenciais válidas |

## Como executar

1. Crie o `.env` a partir do exemplo e troque os valores:

   ```bash
   cp .env.example .env
   ```

   | Variável | Uso |
   |---|---|
   | `POSTGRES_USER`, `POSTGRES_PASSWORD` | Usuário e senha do banco |
   | `JWT_SECRET` | Chave de assinatura do JWT, com 32 caracteres ou mais |
   | `DEMO_PASSWORD` | Senha dos usuários de demonstração (ver [Usuários e autenticação](#usuários-e-autenticação)) |
   | `APP_PROFILES` | Perfil do Spring. `dev` carrega os dados de demonstração |
   | `PGADMIN_EMAIL`, `PGADMIN_PASSWORD` | Acesso ao pgAdmin |
   | `DB_URL` (opcional, fora do `.env.example`) | URL JDBC usada ao rodar fora do container. Padrão no perfil `dev`: `jdbc:postgresql://localhost:5432/oficina_mecanica`. No perfil `prd`, também `DB_USER` e `DB_PASSWORD` |

2. Suba o banco e a aplicação:

   ```bash
   docker compose --profile app up --build -d
   ```

   A API fica em `http://localhost:8080`, o pgAdmin em `http://localhost:5050` e o Mailpit (caixa de e-mail de teste) em `http://localhost:8025`. Sem `--profile app`, sobem só o banco, o pgAdmin e o Mailpit.

3. Para rodar a aplicação fora do container (com o banco do compose):

   ```bash
   ./mvnw spring-boot:run
   ```

   No perfil `dev`, o Spring Boot sobe o `docker-compose.yml` sozinho.

Também há atalhos no `Makefile`: `make up`, `make down`, `make logs` e `make run`. Com a aplicação no ar, `make smoke` roda `scripts/smoke-test.sh`, que confere:

- o OpenAPI e o Swagger UI respondem;
- o health check é público e o resto do Actuator pede token (401);
- o login recusa senha errada (401) e corpo incompleto (400);
- `admin` e `atendente` conseguem logar;
- o Actuator devolve 403 para `ATENDENTE`, 200 para `ADMIN` e 401 para token inválido.

## Kubernetes e Terraform

A aplicação também roda em Kubernetes. O Terraform provisiona o cluster e o banco de dados, e os manifestos são aplicados depois com kustomize.

### Provisionamento e deploy local (kind)

Se o ambiente do Docker Compose estiver no ar, pare-o antes (`make down`): os dois usam as portas 8080 e 8025.

```bash
make cluster        # terraform init + apply em infra/local: cluster kind, metrics-server e PostgreSQL
make k8s-deploy     # constrói a imagem, carrega no cluster e aplica k8s/overlays/local
make k8s-status     # nós, pods, services e HPA
```

A aplicação responde em `http://localhost:8080` (Swagger em `/swagger-ui.html`) e os e-mails aparecem em `http://localhost:8025`.

Para ver o HPA escalar:

```bash
make carga          # gera carga dentro do cluster
make k8s-status     # acompanhe as réplicas
make carga-parar
```

O HPA mantém de 2 a 5 pods no ambiente local (até 6 na nuvem) e escala quando a média de CPU passa de 70%.

Para remover tudo: `make cluster-destroy`.

### Provisionamento e deploy na AWS

Copie as credenciais para `~/.aws/credentials` e execute:

```bash
make aws-plan                       # confere o que será criado
make aws-apply                      # VPC, EKS, RDS e ECR (cerca de 15 minutos)
make aws-deploy DEMO_PASSWORD=...   # imagem no ECR e manifestos no EKS
make aws-status
make aws-destroy                    # remove a aplicação e a infraestrutura
```

No overlay da AWS o envio de e-mail vem desligado, então o cliente não recebe o código de acesso sem configurar um servidor SMTP.

- Manifestos (Deployment, Service, ConfigMap, Secret, HPA e PDB): [`k8s/`](k8s)
- Recursos criados pelo Terraform, AWS Academy e segredos: [`infra/README.md`](infra/README.md)
- Pipeline de CI/CD: [`ci.yml`](.github/workflows/ci.yml) (testes, imagem, cluster, banco e manifestos) e [`deploy-aws.yml`](.github/workflows/deploy-aws.yml) (deploy manual na AWS)

## Como executar os testes

```bash
./mvnw verify
```

Roda os testes unitários, de integração e ArchUnit, e o JaCoCo. O build falha com cobertura de linhas abaixo de 80%. O relatório fica em `target/site/jacoco/index.html`.

Os testes de integração usam H2 em modo PostgreSQL. O `PostgresRealIntegrationTest` e o `ConcorrenciaPostgresIntegrationTest` usam Testcontainers e são pulados quando não há Docker. O CI roda o mesmo comando em todo PR.

## Documentação da API (Swagger)

Com a aplicação no ar:

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI (JSON): `http://localhost:8080/v3/api-docs`

APIs principais da fase 2:

| API | Rota |
|---|---|
| Abertura de OS | `POST /api/ordens-servico` |
| Consulta de status | `POST /api/publico/ordens-servico/{id}/status` |
| Aprovação ou recusa do orçamento | `POST /api/publico/orcamentos/{id}/aprovar` e `/rejeitar` |
| Listagem priorizada | `GET /api/ordens-servico` |

A atualização de status é comunicada ao cliente por notificação por e-mail.

Para chamar as rotas protegidas no Swagger, faça o login (abaixo), clique em **Authorize** e cole o `accessToken`.

Exemplo: abrir uma OS pelo CPF da cliente e pela placa do veículo, sem precisar dos ids:

```bash
curl -X POST http://localhost:8080/api/ordens-servico \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"documentoCliente":"529.982.247-25","placaVeiculo":"ABC1D23","relatoProblema":"Barulho ao frear na descida"}'
```

O cliente vai em `clienteId` **ou** `documentoCliente` (CPF/CNPJ, com ou sem pontuação), e o veículo em `veiculoId` **ou** `placaVeiculo`, um campo de cada par:

- se vierem os dois campos do par, ou nenhum, a resposta é 400;
- se o documento ou a placa não estiverem cadastrados, 404;
- se o veículo não for do cliente, 422.

## Banco de dados

PostgreSQL 16. Aprovar um orçamento mexe no orçamento, na OS e no estoque de uma vez, então precisamos de transação. FK e `UNIQUE` (documento, placa, nome da peça) ajudam a manter os cadastros consistentes. Detalhes no [ADR 0002](docs/arquitetura/adr/0002-banco-postgresql.md).

O esquema é versionado por migrations Flyway em `src/main/resources/db/migration`.

## Usuários e autenticação

As rotas administrativas exigem `Authorization: Bearer <token>`. A aplicação cria dois usuários de demonstração com a senha de `DEMO_PASSWORD`:

No perfil `dev` o padrão é `dev123`. Se a senha estiver vazia (por exemplo no `prd` sem a variável), os usuários não são criados.

| Login | Papel |
|---|---|
| `admin` | `ADMIN` |
| `atendente` | `ATENDENTE` |

Para obter o token:

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"login":"admin","senha":"dev123"}'
```

A resposta traz `accessToken`, `tokenType` e `expiresIn`. O token vale 1 hora.

No perfil `dev`, a aplicação também carrega dados de demonstração:

- a cliente Maria da Silva (CPF `52998224725`) e o veículo `ABC1D23`;
- o serviço "Troca de óleo" no catálogo e a peça "ÓLEO 5W30 (LITRO)" no estoque;
- uma OS aguardando aprovação, com código de acesso `DEMO12` e um orçamento pendente com 4 unidades da peça reservadas;
- duas OS finalizadas (códigos `DEMO34` e `DEMO56`), com histórico de status, para o tempo médio de execução já ter valor.

Para testar a área do cliente sem login:

```bash
curl -X POST http://localhost:8080/api/publico/ordens-servico/0192f0a0-0000-7000-8000-0000000000a1/consultar \
  -H 'Content-Type: application/json' \
  -d '{"cpf":"52998224725","codigoAcesso":"DEMO12"}'
```

Para só saber em que pé está a OS (também com CPF e código de acesso; resposta enxuta com `id`, `status` e `descricao`):

```bash
curl -X POST http://localhost:8080/api/publico/ordens-servico/0192f0a0-0000-7000-8000-0000000000a1/status \
  -H 'Content-Type: application/json' \
  -d '{"cpf":"52998224725","codigoAcesso":"DEMO12"}'
```

Rotas abertas sem token (`SegurancaConfig`):

- `/api/auth/**` (login) e `/api/publico/**` (área do cliente);
- `/`, `/index.html` e `/logo.svg` (página inicial);
- `/error`;
- Swagger: `/swagger-ui.html`, `/swagger-ui/**` e `/v3/api-docs/**`;
- `/actuator/health/**` e `/actuator/prometheus` (este só se estiver em `ACTUATOR_EXPOSICAO`).

O resto do Actuator exige `ADMIN`. Login e rotas públicas têm limite de 30 requisições por minuto por IP (`LIMITE_REQUISICOES_POR_MINUTO`). O contador fica no banco, então vale para todas as réplicas juntas. Atrás de balanceador ou proxy, use `FORWARD_HEADERS_STRATEGY=native` para o IP ser o do cliente.

## Estrutura de diretórios

```
.
├── .github/workflows/     # ci.yml, deploy-aws.yml e padrao.yml
├── docs
│   ├── arquitetura/       # diagramas C4, ADRs e requisitos (fases 1 e 2)
│   ├── ddd/               # Event Storming, diagramas, linguagem ubíqua e histórias do egon.io
│   └── seguranca/         # relatório de vulnerabilidades
├── infra
│   ├── local/             # Terraform: cluster kind, metrics-server e PostgreSQL
│   └── aws/               # Terraform: VPC, EKS, RDS e ECR
├── k8s
│   ├── base/              # manifestos comuns
│   └── overlays/          # local e aws
├── scripts/               # deploy e destroy na AWS, segredos, smoke test e teste de carga
├── src
│   ├── main/java/br/com/fiap/oficina_mecanica
│   │   ├── ordemservico/  # OS e orçamento (domain, application, infrastructure)
│   │   ├── cliente/
│   │   ├── veiculo/
│   │   ├── estoque/
│   │   ├── servico/       # catálogo de serviços
│   │   ├── autenticacao/
│   │   └── compartilhado/
│   ├── main/resources
│   │   ├── db/migration/  # migrations Flyway
│   │   └── db/seed/dev/   # dados de demonstração (perfil dev)
│   └── test/              # testes unitários, de integração e de arquitetura
├── .env.example
├── Dockerfile
├── docker-compose.yml
├── LICENSE
├── Makefile
├── mvnw
└── pom.xml
```

## Documentação DDD

- Board do Event Storming no Miro: https://miro.com/app/board/uXjVHnerRBQ=/?share_link_id=849086151688
- Exportação do Event Storming: [`docs/ddd/event-storming.pdf`](docs/ddd/event-storming.pdf)
- Domain Storytelling, agregados, contextos e máquinas de estado: [`docs/ddd/diagramas.pdf`](docs/ddd/diagramas.pdf)
- Histórias do egon.io (SVG e o `.egn`, que abre em https://egon.io/app): [`docs/ddd/domain-storytelling`](docs/ddd/domain-storytelling)
- Linguagem ubíqua e relação com o código: [`docs/ddd/linguagem-ubiqua.md`](docs/ddd/linguagem-ubiqua.md)

## Segurança

Relatório de vulnerabilidades: [`docs/seguranca/relatorio-vulnerabilidades.md`](docs/seguranca/relatorio-vulnerabilidades.md).

## Licença

MIT. Veja o arquivo [`LICENSE`](LICENSE).
