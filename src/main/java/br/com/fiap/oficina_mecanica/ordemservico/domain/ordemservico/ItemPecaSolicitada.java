package br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico;

import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RegraNegocioException;

import java.util.UUID;

public record ItemPecaSolicitada(UUID produtoEstoqueId, int quantidade) {

    public ItemPecaSolicitada {
        if (produtoEstoqueId == null) {
            throw new RegraNegocioException("O produto do estoque é obrigatório.");
        }
        if (quantidade <= 0) {
            throw new RegraNegocioException("A quantidade da peça deve ser maior que zero.");
        }
    }
}
