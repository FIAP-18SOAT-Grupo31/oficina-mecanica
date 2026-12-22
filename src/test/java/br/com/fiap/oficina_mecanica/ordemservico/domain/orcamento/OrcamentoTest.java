package br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento;

import br.com.fiap.oficina_mecanica.compartilhado.domain.Horario;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.ConflitoException;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RegraNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrcamentoTest {

    private Orcamento novoOrcamento(LocalDateTime validade) {
        return new Orcamento(UUID.randomUUID(), UUID.randomUUID(), validade);
    }

    private ItemServico servico(String valor) {
        return new ItemServico(UUID.randomUUID(), "Servico teste", new BigDecimal(valor));
    }

    private ItemPeca peca(int qtd, String valorUnitario) {
        return new ItemPeca(UUID.randomUUID(), "Peca teste", qtd, new BigDecimal(valorUnitario));
    }

    @Test
    void nascePendenteSemItensEComValorZero() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));

        assertThat(orcamento.getStatus()).isEqualTo(StatusOrcamento.PENDENTE);
        assertThat(orcamento.getServicos()).isEmpty();
        assertThat(orcamento.getPecas()).isEmpty();
        assertThat(orcamento.calcularValorTotal()).isEqualByComparingTo("0");
    }

    @Test
    void naoPodeNascerComIdNulo() {
        assertThatThrownBy(() -> new Orcamento(null, UUID.randomUUID(), Horario.agora()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pendenteDentroDaValidadeAguardaDecisao() {
        assertThat(novoOrcamento(Horario.agora().plusDays(1)).aguardandoDecisao()).isTrue();
    }

    @Test
    void pendenteComValidadeVencidaNaoAguardaDecisao() {
        assertThat(novoOrcamento(Horario.agora().minusMinutes(1)).aguardandoDecisao()).isFalse();
    }

    @Test
    void orcamentoJaDecididoNaoAguardaDecisao() {
        Orcamento rejeitado = novoOrcamento(Horario.agora().plusDays(1));
        rejeitado.rejeitar();

        assertThat(rejeitado.aguardandoDecisao()).isFalse();
    }

    @Test
    void somaOValorTotalDosServicosEDasPecas() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.adicionarServico(servico("100.50"));
        orcamento.adicionarPeca(peca(2, "30.00"));

        BigDecimal total = orcamento.calcularValorTotal();

        assertThat(total).isEqualByComparingTo("160.50");
    }

    @Test
    void orcamentoPendentePodeSerAprovadoTotalmente() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));

        orcamento.aprovar(null, null);

        assertThat(orcamento.getStatus()).isEqualTo(StatusOrcamento.APROVADO);
    }

    @Test
    void listasDeRecusaVaziasAprovamTodosOsItensSemDevolverPecas() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.adicionarServico(servico("100.00"));
        orcamento.adicionarPeca(peca(2, "30.00"));

        List<ItemPeca> devolvidas = orcamento.aprovar(List.of(), List.of());

        assertThat(orcamento.getStatus()).isEqualTo(StatusOrcamento.APROVADO);
        assertThat(devolvidas).isEmpty();
        assertThat(orcamento.getServicos()).hasSize(1);
        assertThat(orcamento.getPecas()).hasSize(1);
    }

    @Test
    void recusaExplicitaDePecaAprovaParcialmenteEDevolveSoAPecaRecusada() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.adicionarServico(servico("100.00"));
        ItemPeca mantida = peca(1, "50.00");
        ItemPeca recusada = peca(2, "30.00");
        orcamento.adicionarPeca(mantida);
        orcamento.adicionarPeca(recusada);

        List<ItemPeca> devolvidas = orcamento.aprovar(null, List.of(recusada.produtoEstoqueId()));

        assertThat(orcamento.getStatus()).isEqualTo(StatusOrcamento.APROVADO_PARCIALMENTE);
        assertThat(devolvidas).containsExactly(recusada);
        assertThat(orcamento.getPecas()).containsExactly(mantida);
        assertThat(orcamento.calcularValorTotal()).isEqualByComparingTo("150.00");
    }

    @Test
    void recusarTodosOsItensRejeitaOOrcamento() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        ItemServico servico = servico("100.00");
        ItemPeca peca = peca(1, "50.00");
        orcamento.adicionarServico(servico);
        orcamento.adicionarPeca(peca);

        List<ItemPeca> devolvidas = orcamento.aprovar(List.of(servico.catalogoServicoId()), List.of(peca.produtoEstoqueId()));

        assertThat(orcamento.getStatus()).isEqualTo(StatusOrcamento.REJEITADO);
        assertThat(devolvidas).containsExactly(peca);
    }

    @Test
    void recusarPecaQueNaoPertenceAoOrcamentoFalhaSemAlterarNada() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.adicionarPeca(peca(1, "50.00"));
        UUID idDesconhecido = UUID.randomUUID();

        assertThatThrownBy(() -> orcamento.aprovar(null, List.of(idDesconhecido)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A peça " + idDesconhecido + " não pertence ao orçamento.");

        assertThat(orcamento.getStatus()).isEqualTo(StatusOrcamento.PENDENTE);
        assertThat(orcamento.getPecas()).hasSize(1);
    }

    @Test
    void recusarServicoQueNaoPertenceAoOrcamentoFalhaSemAlterarNada() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.adicionarServico(servico("100.00"));
        ItemPeca peca = peca(1, "50.00");
        orcamento.adicionarPeca(peca);
        UUID idDesconhecido = UUID.randomUUID();

        assertThatThrownBy(() -> orcamento.aprovar(List.of(idDesconhecido), List.of(peca.produtoEstoqueId())))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O serviço " + idDesconhecido + " não pertence ao orçamento.");

        assertThat(orcamento.getStatus()).isEqualTo(StatusOrcamento.PENDENTE);
        assertThat(orcamento.getServicos()).hasSize(1);
        assertThat(orcamento.getPecas()).hasSize(1);
    }

    @Test
    void listaDeRecusaComIdNuloFalha() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.adicionarPeca(peca(1, "50.00"));
        List<UUID> comNulo = Arrays.asList((UUID) null);

        assertThatThrownBy(() -> orcamento.aprovar(null, comNulo))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("IDs nulos");
    }

    @Test
    void orcamentoAprovadoNaoPodeSerAprovadoNovamente() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.aprovar(null, null);

        assertThatThrownBy(() -> orcamento.aprovar(null, null))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Apenas orçamentos pendentes");
    }

    @Test
    void orcamentoPendentePodeSerRejeitado() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));

        orcamento.rejeitar();

        assertThat(orcamento.getStatus()).isEqualTo(StatusOrcamento.REJEITADO);
    }

    @Test
    void orcamentoVencidoNaoPodeSerAprovado() {
        Orcamento orcamento = novoOrcamento(Horario.agora().minusDays(1));

        assertThatThrownBy(() -> orcamento.aprovar(null, null))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("expirado");

        assertThat(orcamento.getStatus()).isEqualTo(StatusOrcamento.EXPIRADO);
    }

    @Test
    void aprovacaoParcialGuardaOsItensRecusadosForaDoTotal() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        ItemServico servicoRecusado = servico("100.00");
        ItemPeca pecaMantida = peca(1, "50.00");
        orcamento.adicionarServico(servicoRecusado);
        orcamento.adicionarPeca(pecaMantida);

        orcamento.aprovar(List.of(servicoRecusado.catalogoServicoId()), null);

        assertThat(orcamento.getServicosRecusados()).containsExactly(servicoRecusado);
        assertThat(orcamento.getPecasRecusadas()).isEmpty();
        assertThat(orcamento.getServicos()).isEmpty();
        assertThat(orcamento.calcularValorTotal()).isEqualByComparingTo("50.00");
    }

    @Test
    void pendenteNaoTemDecisaoRegistrada() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));

        assertThat(orcamento.aprovacaoJaRegistrada(null, null)).isFalse();
        assertThat(orcamento.rejeicaoJaRegistrada()).isFalse();
    }

    @Test
    void mesmaAprovacaoTotalEhReconhecidaComListaAusenteOuVazia() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.adicionarPeca(peca(1, "50.00"));
        orcamento.aprovar(null, null);

        assertThat(orcamento.aprovacaoJaRegistrada(null, null)).isTrue();
        assertThat(orcamento.aprovacaoJaRegistrada(List.of(), List.of())).isTrue();
    }

    @Test
    void mesmaAprovacaoParcialEhReconhecidaIgnorandoOrdemEDuplicidade() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        ItemServico servico = servico("100.00");
        ItemPeca primeira = peca(1, "50.00");
        ItemPeca segunda = peca(2, "30.00");
        orcamento.adicionarServico(servico);
        orcamento.adicionarPeca(primeira);
        orcamento.adicionarPeca(segunda);
        orcamento.aprovar(null, List.of(primeira.produtoEstoqueId(), segunda.produtoEstoqueId()));

        boolean repetida = orcamento.aprovacaoJaRegistrada(List.of(),
                List.of(segunda.produtoEstoqueId(), primeira.produtoEstoqueId(), segunda.produtoEstoqueId()));

        assertThat(repetida).isTrue();
    }

    @Test
    void aprovacaoComSelecaoDiferenteDaRegistradaConflita() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        ItemServico servico = servico("100.00");
        ItemPeca peca = peca(1, "50.00");
        orcamento.adicionarServico(servico);
        orcamento.adicionarPeca(peca);
        orcamento.aprovar(null, List.of(peca.produtoEstoqueId()));

        assertThatThrownBy(() -> orcamento.aprovacaoJaRegistrada(null, null))
                .isInstanceOf(ConflitoException.class)
                .hasMessage("O orçamento já foi aprovado parcialmente e a aprovação enviada é diferente da decisão registrada.");
        assertThatThrownBy(() -> orcamento.aprovacaoJaRegistrada(List.of(servico.catalogoServicoId()), List.of(peca.produtoEstoqueId())))
                .isInstanceOf(ConflitoException.class);
        assertThat(orcamento.getStatus()).isEqualTo(StatusOrcamento.APROVADO_PARCIALMENTE);
    }

    @Test
    void rejeicaoEquivaleAAprovacaoQueRecusaTodosOsItens() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        ItemServico servico = servico("100.00");
        ItemPeca peca = peca(1, "50.00");
        orcamento.adicionarServico(servico);
        orcamento.adicionarPeca(peca);
        orcamento.rejeitar();

        assertThat(orcamento.rejeicaoJaRegistrada()).isTrue();
        assertThat(orcamento.aprovacaoJaRegistrada(List.of(servico.catalogoServicoId()), List.of(peca.produtoEstoqueId()))).isTrue();
        assertThatThrownBy(() -> orcamento.aprovacaoJaRegistrada(null, List.of(peca.produtoEstoqueId())))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("rejeitado");
    }

    @Test
    void aprovarOrcamentoSemItensQueFoiRejeitadoConflita() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.rejeitar();

        assertThatThrownBy(() -> orcamento.aprovacaoJaRegistrada(null, null)).isInstanceOf(ConflitoException.class);
    }

    @Test
    void rejeitarOrcamentoAprovadoConflita() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.aprovar(null, null);

        assertThatThrownBy(orcamento::rejeicaoJaRegistrada)
                .isInstanceOf(ConflitoException.class)
                .hasMessage("O orçamento já foi aprovado e não pode ser rejeitado.");
    }

    @Test
    void decisaoRepetidaComItemQueNuncaPertenceuAoOrcamentoEhRegraDeNegocio() {
        Orcamento orcamento = novoOrcamento(Horario.agora().plusDays(1));
        orcamento.adicionarPeca(peca(1, "50.00"));
        orcamento.aprovar(null, null);
        UUID idDesconhecido = UUID.randomUUID();

        assertThatThrownBy(() -> orcamento.aprovacaoJaRegistrada(null, List.of(idDesconhecido)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("A peça " + idDesconhecido + " não pertence ao orçamento.");
    }

    @Test
    void orcamentoExpiradoNaoAceitaNovaDecisao() {
        Orcamento orcamento = novoOrcamento(Horario.agora().minusDays(1));
        orcamento.verificarExpiracao();

        assertThatThrownBy(() -> orcamento.aprovacaoJaRegistrada(null, null))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O orçamento está expirado e não pode ser aprovado.");
        assertThatThrownBy(orcamento::rejeicaoJaRegistrada)
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O orçamento está expirado e não pode ser rejeitado.");
    }

    @Test
    void naoPodeAdicionarItensSeOrcamentoNaoEstiverPendente() {
        Orcamento aprovado = novoOrcamento(Horario.agora().plusDays(1));
        aprovado.aprovar(null, null);

        Orcamento rejeitado = novoOrcamento(Horario.agora().plusDays(1));
        rejeitado.rejeitar();

        assertThatThrownBy(() -> aprovado.adicionarServico(servico("10")))
                .isInstanceOf(RegraNegocioException.class);

        assertThatThrownBy(() -> rejeitado.adicionarPeca(peca(1, "10")))
                .isInstanceOf(RegraNegocioException.class);
    }
}