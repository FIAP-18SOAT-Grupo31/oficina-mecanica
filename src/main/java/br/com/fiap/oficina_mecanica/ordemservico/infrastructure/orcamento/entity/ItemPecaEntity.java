package br.com.fiap.oficina_mecanica.ordemservico.infrastructure.orcamento.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.OrigemItem;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "orcamento_itens_peca")
public class ItemPecaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "produto_estoque_id", nullable = false)
    private UUID produtoEstoqueId;

    @Column(name = "nome_peca", nullable = false)
    private String nomePeca;

    @Column(nullable = false)
    private Integer quantidade;

    @Column(name = "valor_unitario", nullable = false)
    private BigDecimal valorUnitario;

    @Column(nullable = false)
    private boolean recusado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrigemItem origem = OrigemItem.DIAGNOSTICO;

    protected ItemPecaEntity() {}

    public ItemPecaEntity(UUID produtoEstoqueId, String nomePeca, Integer quantidade, BigDecimal valorUnitario, boolean recusado, OrigemItem origem) {
        this.produtoEstoqueId = produtoEstoqueId;
        this.nomePeca = nomePeca;
        this.quantidade = quantidade;
        this.valorUnitario = valorUnitario;
        this.recusado = recusado;
        this.origem = origem;
    }

    public UUID getId() { return id; }
    public UUID getProdutoEstoqueId() { return produtoEstoqueId; }
    public String getNomePeca() { return nomePeca; }
    public Integer getQuantidade() { return quantidade; }
    public BigDecimal getValorUnitario() { return valorUnitario; }
    public boolean isRecusado() { return recusado; }
    public OrigemItem getOrigem() { return origem; }
}
