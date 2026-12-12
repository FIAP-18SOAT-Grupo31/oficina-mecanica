package br.com.fiap.oficina_mecanica.ordemservico.infrastructure.orcamento.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "orcamento_itens_servico")
public class ItemServicoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "catalogo_servico_id", nullable = false)
    private UUID catalogoServicoId;

    @Column(nullable = false)
    private String descricao;

    @Column(name = "valor_mao_de_obra", nullable = false)
    private BigDecimal valorMaoDeObra;

    @Column(nullable = false)
    private boolean recusado;

    protected ItemServicoEntity() {}

    public ItemServicoEntity(UUID catalogoServicoId, String descricao, BigDecimal valorMaoDeObra, boolean recusado) {
        this.catalogoServicoId = catalogoServicoId;
        this.descricao = descricao;
        this.valorMaoDeObra = valorMaoDeObra;
        this.recusado = recusado;
    }

    public UUID getId() { return id; }
    public UUID getCatalogoServicoId() { return catalogoServicoId; }
    public String getDescricao() { return descricao; }
    public BigDecimal getValorMaoDeObra() { return valorMaoDeObra; }
    public boolean isRecusado() { return recusado; }
}
