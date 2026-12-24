# Requisitos

Requisitos da fase 2 com ID e prioridade MoSCoW (Must, Should, Could, Won't). A numeração continua a dos [requisitos da fase 1](requisitos.md), que seguem valendo.

Todas as rotas de `/api`, menos `/api/auth/**` e `/api/publico/**`, exigem JWT com papel `ADMIN` ou `ATENDENTE`.

## Requisitos funcionais

| ID | Requisito | MoSCoW | Situação |
|---|---|---|---|
| RF17 | O sistema deve abrir a OS recebendo cliente, veículo, serviços e peças e retornar a identificação única da OS. | Must | atendido (cliente e veículo já cadastrados, informados por id ou por CPF/CNPJ e placa; serviços e peças opcionais) |
| RF18 | O sistema deve informar a situação atual da OS (Recebida, Em diagnóstico, Aguardando aprovação, Em execução, Finalizada, Entregue, entre outras). | Must | atendido |
| RF19 | O sistema deve receber notificações externas de aprovação ou recusa do orçamento. | Must | atendido (rotas públicas, com CPF/CNPJ e código de acesso; reenvio da mesma decisão não repete os efeitos) |
| RF20 | O sistema deve listar as OS ordenadas por status (Em execução, Aguardando aprovação, Em diagnóstico, Recebida), com as mais antigas primeiro. | Must | atendido (as Aprovadas aparecem entre Em execução e Aguardando aprovação) |
| RF21 | O sistema deve excluir logicamente da listagem as OS finalizadas e entregues. | Must | atendido (recusadas e canceladas também ficam ocultas; o filtro por status permite consultá-las) |
| RF22 | O sistema deve comunicar a atualização de status da OS por uma ferramenta como e-mail. | Must | atendido (notificação por e-mail) |

## Requisitos não funcionais

| ID | Requisito | MoSCoW | Métrica / como verificar | Onde está configurado |
|---|---|---|---|---|
| RNF11 | O código deve seguir Clean Code (nomes claros, simplicidade, coesão). | Must | revisão de código em PR; formatação conferida pelo Spotless | `pom.xml`, workflows em `.github/workflows` |
| RNF12 | A aplicação deve seguir Clean Architecture. | Must | `RegrasDeArquiteturaTest` passa | [ADR 0005](adr/0005-clean-architecture.md) |
| RNF13 | Os fluxos críticos devem ter testes automatizados. | Must | `./mvnw verify` passa, com no mínimo 80% de linhas cobertas | `src/test`, JaCoCo no `pom.xml` |
| RNF14 | A aplicação deve ser containerizada, com ambiente local em Docker Compose. | Must | `docker compose --profile app up --build -d` sobe a aplicação e as dependências | `Dockerfile`, `docker-compose.yml` |
| RNF15 | A aplicação deve ter manifestos Kubernetes, com Deployment, Service, ConfigMap e Secret. | Must | `kubectl apply -k k8s/overlays/local` conclui o rollout | `k8s/` |
| RNF16 | A aplicação deve escalar automaticamente conforme CPU ou memória. | Must | com `make carga`, o número de pods sobe (2 a 5 no kind, 2 a 6 na AWS) com média de CPU acima de 70% | `k8s/base/hpa.yaml`, `k8s/overlays/local` |
| RNF17 | O cluster Kubernetes e o banco de dados devem ser provisionados com Terraform, com os recursos documentados. | Must | `make cluster` (local) ou `make aws-apply` (AWS) | `infra/`, `infra/README.md` |
| RNF18 | A pipeline de CI/CD deve compilar, testar, gerar a imagem e fazer o deploy da aplicação, do banco e dos manifestos no cluster. | Must | execução do workflow CI concluída, com rollout e smoke test | `.github/workflows/ci.yml`, `deploy-aws.yml` |
| RNF19 | Reservas simultâneas da mesma peça não podem exceder o saldo (ponto de evolução da fase 1). | Must | em reservas concorrentes, a transação em conflito é desfeita (409) e o saldo permanece consistente | `@Version`, migration `V13` |
| RNF20 | O limite de requisições deve valer para todas as réplicas juntas (ponto de evolução da fase 1). | Must | o total por IP e grupo de rotas não passa do limite por minuto, qualquer que seja o pod; acima disso, 429 | tabela `limite_requisicoes`, migration `V17` |

## Rastreabilidade dos fluxos principais

| Fluxo | Requisitos | Endpoint | Teste |
|---|---|---|---|
| Abrir OS | RF17 | `POST /api/ordens-servico` | `OrdemServicoIntegrationTest`, `CriarOrdemServicoUseCaseTest` |
| Consultar status | RF18 | `POST /api/publico/ordens-servico/{id}/status` | `OrdemServicoIntegrationTest` |
| Aprovar ou recusar orçamento | RF19 | `POST /api/publico/orcamentos/{id}/aprovar` e `/rejeitar` | `OrcamentoUseCasesTest`, `OrcamentoEstoqueIntegrationTest` |
| Listar OS | RF20, RF21 | `GET /api/ordens-servico` | `OrdemServicoIntegrationTest`, `ListarOrdensServicoUseCaseTest` |
| Notificar status | RF22 | disparado pelas mudanças de status | `NotificadorOrdemServicoAdapterTest`, `NotificadorEmailAdapterTest` |
| Concorrência e limite | RNF19, RNF20 | `POST /api/orcamentos`, `/api/publico/**` | `ConcorrenciaPostgresIntegrationTest` |

## Critérios de aceitação

### Abrir OS

**Dado** um cliente e um veículo dele já cadastrados, **quando** o atendente envia `POST /api/ordens-servico` com os identificadores, o relato do problema e, opcionalmente, serviços e peças, **então** a resposta é 201 com o id da OS, que fica `RECEBIDA`.

### Consultar status

**Dado** uma OS aberta, **quando** o cliente envia `POST /api/publico/ordens-servico/{id}/status` com o CPF/CNPJ e o código de acesso, **então** a resposta é 200 com o id, o status e a descrição.

### Receber a decisão do orçamento

**Dado** um orçamento `PENDENTE` dentro da validade, **quando** chega a aprovação ou a recusa com CPF/CNPJ e código de acesso, **então** o orçamento e a OS mudam de status e o estoque é atualizado. Repetir a mesma decisão responde 200 sem efeitos; uma decisão diferente responde 409.

### Listar OS

**Dado** OS em vários status, **quando** o atendente envia `GET /api/ordens-servico` sem filtro, **então** a lista vem na ordem de prioridade, com as mais antigas primeiro, sem as finalizadas, entregues, recusadas e canceladas.

### Escalar no pico

**Dado** a aplicação no cluster com 2 pods, **quando** a média de CPU passa de 70%, **então** o HPA cria novos pods e, cessada a carga, volta ao mínimo.

## Pendências

Nenhum requisito Must pendente