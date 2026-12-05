# ADR 0004: Reserva e baixa de estoque na mesma transação do orçamento

- **Data:** decisão de 13/10/2026; registro escrito em 28/10/2026
- **Status:** Aceita
- **Responsável:** Ruan Pablo

## Contexto

O orçamento usa peças do estoque. Se a peça só fosse conferida na aprovação, o cliente poderia aprovar um orçamento com peça que já foi usada em outra OS. Também não pode acontecer de o orçamento ficar aprovado e o estoque não baixar, ou o contrário.

## Decisão

Dividimos o saldo de cada peça em duas partes no `ProdutoEstoque`: `quantidadeDisponivel` e `quantidadeReservada`. Cada passo do orçamento mexe no estoque dentro do próprio caso de uso, numa única transação (`@Transactional`).

O `GerarOrcamentoUseCase` chama `reservar` para cada peça, movendo a quantidade do disponível para o reservado. Se faltar saldo, ele lança `RegraNegocioException` e nada é gravado.

O `AprovarOrcamentoUseCase` chama `confirmarBaixa` para as peças aprovadas (que saem do reservado) e `cancelarReserva` para as recusadas na aprovação parcial (que voltam ao disponível), junto com a mudança de status do orçamento e da OS. A aprovação usa recusa explícita: o corpo traz `servicosRecusados` e `pecasRecusadas`, e lista ausente ou vazia aprova tudo e dá baixa definitiva. Assim, um `[]` ou um ID errado nunca devolve peça ao disponível por engano: ID que não pertence ao orçamento é recusado com 422 antes de qualquer movimentação. Toda movimentação do `ProdutoEstoque` exige quantidade maior que zero. A versão do cliente, `AprovarOrcamentoClienteUseCase`, confere o acesso e delega para ele. Do mesmo jeito, o `RejeitarOrcamentoUseCase` (também chamado pelo `RejeitarOrcamentoClienteUseCase`) e o `CancelarOrdemServicoUseCase` devolvem a reserva de todas as peças com `cancelarReserva`.

Quando o cliente tenta aprovar um orçamento vencido, a aprovação lança `OrcamentoExpiradoException`, a única exceção marcada com `noRollbackFor`: o orçamento fica `EXPIRADO`, a reserva volta e a OS fica Recusada, mesmo com a resposta de erro. Qualquer outro erro de regra desfaz a transação inteira.

Os casos de uso do `ordemservico` usam direto o `ProdutoEstoqueRepository` do módulo `estoque`. Os eventos de domínio servem só para notificar o cliente e rodam depois do commit.

Contra lost update, `produtos_estoque` e `orcamentos` têm a coluna `versao` (migration `V13`), mapeada com `@Version` em `ProdutoEstoqueEntity` e `OrcamentoEntity`. O domínio carrega a versão lida para que o adapter a devolva ao JPA. Se duas transações lerem a mesma versão, a segunda a gravar falha com `OptimisticLockingFailureException`, a transação inteira é desfeita e a API responde 409 (`CONFLITO_DE_DADOS`); o cliente da API pode repetir a operação.

## Alternativas consideradas

- Baixar o estoque só na aprovação, sem reserva: mais simples, mas permite prometer a mesma peça em dois orçamentos.
- Estoque reagindo a eventos (`OrdemServicoAprovada`) depois do commit: desacopla os módulos, mas a OS pode ficar aprovada sem a baixa se o listener falhar, e precisaria de compensação.
- Porta própria no `ordemservico` para o estoque, como fizemos com cliente e veículo: menos acoplamento, mais código. Ficou para depois.

## Consequências

Positivas:

- Orçamento, OS e estoque mudam juntos ou não mudam.
- O atendente vê no estoque quanto está livre e quanto está preso em orçamentos pendentes.

Negativas:

- O `ordemservico` depende direto do repositório de `estoque`.
- Com o lock otimista, reservas simultâneas da mesma peça não somam mais do que existe, mas a operação perdedora recebe 409 e precisa ser repetida.
