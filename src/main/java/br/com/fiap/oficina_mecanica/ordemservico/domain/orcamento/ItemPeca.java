package br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento;

import java.math.BigDecimal;
import java.util.UUID;

public record ItemPeca(UUID produtoEstoqueId, String nomePeca, Integer quantidade, BigDecimal valorUnitario,
                       OrigemItem origem) {

    public ItemPeca(UUID produtoEstoqueId, String nomePeca, Integer quantidade, BigDecimal valorUnitario) {
        this(produtoEstoqueId, nomePeca, quantidade, valorUnitario, OrigemItem.DIAGNOSTICO);
    }

    public ItemPeca comOrigem(OrigemItem novaOrigem) {
        return new ItemPeca(produtoEstoqueId, nomePeca, quantidade, valorUnitario, novaOrigem);
    }

    public BigDecimal calcularTotal() {
        return valorUnitario.multiply(BigDecimal.valueOf(quantidade));
    }
}
