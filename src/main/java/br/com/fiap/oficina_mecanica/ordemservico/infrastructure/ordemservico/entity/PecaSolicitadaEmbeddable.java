package br.com.fiap.oficina_mecanica.ordemservico.infrastructure.ordemservico.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.UUID;

@Embeddable
public class PecaSolicitadaEmbeddable {

    @Column(name = "produto_estoque_id", nullable = false)
    private UUID produtoEstoqueId;

    @Column(nullable = false)
    private int quantidade;

    protected PecaSolicitadaEmbeddable() {}

    public PecaSolicitadaEmbeddable(UUID produtoEstoqueId, int quantidade) {
        this.produtoEstoqueId = produtoEstoqueId;
        this.quantidade = quantidade;
    }

    public UUID getProdutoEstoqueId() { return produtoEstoqueId; }
    public int getQuantidade() { return quantidade; }
}
