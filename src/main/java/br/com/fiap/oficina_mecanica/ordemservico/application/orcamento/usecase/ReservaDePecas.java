package br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.usecase;

import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.ItemPeca;

import java.util.List;
import java.util.UUID;

public interface ReservaDePecas {

    boolean existe(UUID produtoEstoqueId);

    ItemPeca reservar(UUID produtoEstoqueId, int quantidade);

    void confirmarBaixa(List<ItemPeca> pecas);

    void devolver(List<ItemPeca> pecas);
}
