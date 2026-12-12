package br.com.fiap.oficina_mecanica.estoque.infrastructure;

import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RecursoNaoEncontradoException;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RegraNegocioException;
import br.com.fiap.oficina_mecanica.estoque.domain.ProdutoEstoque;
import br.com.fiap.oficina_mecanica.estoque.domain.ProdutoEstoqueRepository;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.ItemPeca;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservaDePecasAdapterTest {

    @Mock
    private ProdutoEstoqueRepository repository;

    private ReservaDePecasAdapter adapter;
    private ProdutoEstoque filtro;

    @BeforeEach
    void setup() {
        adapter = new ReservaDePecasAdapter(repository);
        filtro = new ProdutoEstoque(UUID.randomUUID(), "Filtro de óleo", 10, new BigDecimal("40.00"));
    }

    private ItemPeca item(int quantidade) {
        return new ItemPeca(filtro.getId(), filtro.getNomePeca(), quantidade, filtro.getValorUnitario());
    }

    @Test
    void reservarSeparaOSaldoEDevolveOItemComNomeEValorDoEstoque() {
        when(repository.buscarPorId(filtro.getId())).thenReturn(Optional.of(filtro));

        ItemPeca reservado = adapter.reservar(filtro.getId(), 3);

        assertThat(reservado).isEqualTo(new ItemPeca(filtro.getId(), "Filtro de óleo", 3, new BigDecimal("40.00")));
        assertThat(filtro.getQuantidadeDisponivel()).isEqualTo(7);
        assertThat(filtro.getQuantidadeReservada()).isEqualTo(3);
        verify(repository).salvar(filtro);
    }

    @Test
    void reservarSemSaldoFalhaSemGravar() {
        when(repository.buscarPorId(filtro.getId())).thenReturn(Optional.of(filtro));

        assertThatThrownBy(() -> adapter.reservar(filtro.getId(), 11))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Estoque insuficiente");
        verify(repository, never()).salvar(any());
    }

    @Test
    void confirmarBaixaConsomeAReservaDeCadaPeca() {
        filtro.reservar(4);
        when(repository.buscarPorId(filtro.getId())).thenReturn(Optional.of(filtro));

        adapter.confirmarBaixa(List.of(item(3), item(1)));

        assertThat(filtro.getQuantidadeDisponivel()).isEqualTo(6);
        assertThat(filtro.getQuantidadeReservada()).isZero();
    }

    @Test
    void devolverVoltaAReservaAoDisponivel() {
        filtro.reservar(2);
        when(repository.buscarPorId(filtro.getId())).thenReturn(Optional.of(filtro));

        adapter.devolver(List.of(item(2)));

        assertThat(filtro.getQuantidadeDisponivel()).isEqualTo(10);
        assertThat(filtro.getQuantidadeReservada()).isZero();
        verify(repository).salvar(filtro);
    }

    @Test
    void listaVaziaNaoMexeNoEstoque() {
        adapter.confirmarBaixa(List.of());
        adapter.devolver(List.of());

        verifyNoInteractions(repository);
    }

    @Test
    void pecaInexistenteViraRecursoNaoEncontrado() {
        UUID inexistente = UUID.randomUUID();
        when(repository.buscarPorId(inexistente)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adapter.devolver(List.of(new ItemPeca(inexistente, "Peça", 1, BigDecimal.TEN))))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Peça não encontrada no estoque: " + inexistente);
    }
}
