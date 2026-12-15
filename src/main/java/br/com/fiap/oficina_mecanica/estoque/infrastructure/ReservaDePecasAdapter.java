package br.com.fiap.oficina_mecanica.estoque.infrastructure;

import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RecursoNaoEncontradoException;
import br.com.fiap.oficina_mecanica.estoque.domain.ProdutoEstoque;
import br.com.fiap.oficina_mecanica.estoque.domain.ProdutoEstoqueRepository;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.usecase.ReservaDePecas;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.ItemPeca;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.function.ObjIntConsumer;

@Component
public class ReservaDePecasAdapter implements ReservaDePecas {

    private final ProdutoEstoqueRepository repository;

    public ReservaDePecasAdapter(ProdutoEstoqueRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean existe(UUID produtoEstoqueId) {
        return repository.buscarPorId(produtoEstoqueId).isPresent();
    }

    @Override
    public ItemPeca reservar(UUID produtoEstoqueId, int quantidade) {
        ProdutoEstoque produto = buscar(produtoEstoqueId);
        produto.reservar(quantidade);
        repository.salvar(produto);
        return new ItemPeca(produto.getId(), produto.getNomePeca(), quantidade, produto.getValorUnitario());
    }

    @Override
    public void confirmarBaixa(List<ItemPeca> pecas) {
        pecas.forEach(peca -> movimentar(peca, ProdutoEstoque::confirmarBaixa));
    }

    @Override
    public void devolver(List<ItemPeca> pecas) {
        pecas.forEach(peca -> movimentar(peca, ProdutoEstoque::cancelarReserva));
    }

    private void movimentar(ItemPeca peca, ObjIntConsumer<ProdutoEstoque> movimentacao) {
        ProdutoEstoque produto = buscar(peca.produtoEstoqueId());
        movimentacao.accept(produto, peca.quantidade());
        repository.salvar(produto);
    }

    private ProdutoEstoque buscar(UUID produtoEstoqueId) {
        return repository.buscarPorId(produtoEstoqueId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Peça não encontrada no estoque: " + produtoEstoqueId));
    }
}
