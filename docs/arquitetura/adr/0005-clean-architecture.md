# ADR 0005: Clean Architecture por módulo

- **Data:** registro escrito em 23/12/2026
- **Status:** Aceita
- **Responsável:** Ruan Pablo

## Contexto

A fase 2 pede a refatoração do código com Clean Architecture ou Arquitetura Hexagonal, com separação adequada de camadas e dependências. O [ADR 0001](0001-monolito-modular-em-camadas.md) definiu o monólito modular em camadas, já com o `domain` independente de framework, mas sem portas em todas as fronteiras e sem testes que conferissem as dependências. Este ADR complementa o 0001: o monólito modular continua, e as regras de dependência passam a ser as da Clean Architecture.

## Decisão

Cada módulo segue a Clean Architecture, com as dependências apontando para dentro:

| Camada da Clean Architecture | Pacote | Conteúdo |
|---|---|---|
| Entidades | `domain` | entidades, objetos de valor, regras e interfaces de repositório, sem Spring nem JPA |
| Casos de uso | `application` | classes `*UseCase`, DTOs, portas de saída e controle de transação |
| Adaptadores de interface, frameworks e drivers | `infrastructure` | controllers REST, entidades JPA, adaptadores, e-mail e configuração |

- A `application` não depende da `infrastructure`.
- Os casos de uso de OS e orçamento movimentam peças pela porta `ReservaDePecas`, implementada pelo `ReservaDePecasAdapter` no módulo `estoque`.
- Os controllers chamam os casos de uso direto, sem interfaces de entrada.
- O `RegrasDeArquiteturaTest` (ArchUnit) roda nos testes e quebra o build se as regras forem violadas.

## Alternativas consideradas

- Arquitetura Hexagonal com porta de entrada e de saída para tudo: mais isolamento, mas muitas interfaces com uma única implementação para o tamanho do projeto.
- Manter as camadas do ADR 0001 sem verificação automática: não garante que a separação continue valendo.
- Separar as camadas em módulos Maven: o compilador garantiria as dependências, mas aumentaria a complexidade do build.

## Consequências

Positivas:

- As regras de negócio são testadas sem Spring e sem banco.
- A direção das dependências é conferida a cada execução dos testes.

Negativas:

- A `application` usa `@Service`, `@Transactional`, `PasswordEncoder`, Bean Validation e `@Schema` do Swagger. É um acoplamento a framework que aceitamos para não duplicar DTOs e configuração.
- O `ordemservico` ainda lê o catálogo direto pelo `ServicoRepository` do módulo `servico`.
- O `@Builder` em `OrdemServico` e `ProdutoEstoque` permite criar objetos sem passar pelas validações.
