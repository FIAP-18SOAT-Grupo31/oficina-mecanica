package br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento;

import java.math.BigDecimal;
import java.util.UUID;

public record ItemServico(UUID catalogoServicoId, String descricao, BigDecimal valorMaoDeObra, OrigemItem origem) {

    public ItemServico(UUID catalogoServicoId, String descricao, BigDecimal valorMaoDeObra) {
        this(catalogoServicoId, descricao, valorMaoDeObra, OrigemItem.DIAGNOSTICO);
    }

    public BigDecimal calcularTotal() {
        return valorMaoDeObra;
    }
}
