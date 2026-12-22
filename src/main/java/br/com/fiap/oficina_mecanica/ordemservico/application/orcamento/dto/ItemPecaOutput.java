package br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto;

import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.OrigemItem;

import java.math.BigDecimal;
import java.util.UUID;

public record ItemPecaOutput(
        UUID produtoEstoqueId,
        String nomePeca,
        Integer quantidade,
        BigDecimal valorUnitario,
        OrigemItem origem
) {}
