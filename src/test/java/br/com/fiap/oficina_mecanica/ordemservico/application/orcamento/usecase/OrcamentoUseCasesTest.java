package br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.usecase;

import br.com.fiap.oficina_mecanica.compartilhado.application.PublicadorEventos;
import br.com.fiap.oficina_mecanica.compartilhado.domain.Horario;
import br.com.fiap.oficina_mecanica.compartilhado.domain.Pagina;
import br.com.fiap.oficina_mecanica.compartilhado.domain.Paginacao;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.ConflitoException;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RecursoNaoEncontradoException;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RegraNegocioException;
import br.com.fiap.oficina_mecanica.estoque.domain.ProdutoEstoque;
import br.com.fiap.oficina_mecanica.estoque.domain.ProdutoEstoqueRepository;
import br.com.fiap.oficina_mecanica.estoque.infrastructure.ReservaDePecasAdapter;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.AprovacaoClienteInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.AprovacaoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.GerarOrcamentoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.ItemPecaInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.ItemServicoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.OrcamentoOutput;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrcamentoGerado;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrdemServicoAprovada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrdemServicoCancelada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrdemServicoFinalizada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrdemServicoRecusada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.ItemPeca;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.Orcamento;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.StatusOrcamento;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.ItemPecaSolicitada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServicoRepository;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.StatusOrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.TempoExecucaoMedio;
import br.com.fiap.oficina_mecanica.servico.application.usecase.ServicoRepositoryEmMemoria;
import br.com.fiap.oficina_mecanica.servico.domain.Servico;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrcamentoUseCasesTest {

    private final OrcamentoRepositoryEmMemoria repository = new OrcamentoRepositoryEmMemoria();
    private final OrdemServicoRepositoryEmMemoria osRepository = new OrdemServicoRepositoryEmMemoria();
    private final ProdutoEstoqueRepositoryEmMemoria estoqueRepository = new ProdutoEstoqueRepositoryEmMemoria();
    private final ServicoRepositoryEmMemoria servicoRepository = new ServicoRepositoryEmMemoria();
    private final List<UUID> notificados = new ArrayList<>();
    private final List<String> avisosOrdem = new ArrayList<>();

    private final PublicadorEventos publicador = evento -> {
        switch (evento) {
            case OrcamentoGerado gerado -> notificados.add(gerado.orcamentoId());
            case OrdemServicoAprovada aprovada ->
                    avisosOrdem.add(aprovada.aprovacaoParcial() ? "APROVADA_PARCIALMENTE" : "APROVADA");
            case OrdemServicoRecusada recusada -> avisosOrdem.add("RECUSADA");
            case OrdemServicoCancelada cancelada -> avisosOrdem.add("CANCELADA");
            case OrdemServicoFinalizada finalizada -> avisosOrdem.add("FINALIZADA");
            default -> throw new IllegalStateException("Evento inesperado: " + evento);
        }
    };

    private final VerificadorAcessoCliente verificadorAcesso = (osId, cpf, codigo) -> {
        if (!"12345678900".equals(cpf) || !"SENHA123".equals(codigo)) {
            throw new RegraNegocioException("Credenciais inválidas");
        }
    };

    private GerarOrcamentoUseCase gerarOrcamento;
    private AprovarOrcamentoUseCase aprovarOrcamento;
    private RejeitarOrcamentoUseCase rejeitarOrcamento;
    private BuscarOrcamentoUseCase buscarOrcamento;
    private AprovarOrcamentoClienteUseCase aprovarOrcamentoCliente;
    private RejeitarOrcamentoClienteUseCase rejeitarOrcamentoCliente;
    private BuscarOrcamentoClienteUseCase buscarOrcamentoCliente;

    private UUID ordemServicoIdFixa;
    private UUID pecaComEstoqueId;
    private UUID pecaSemEstoqueId;
    private UUID servicoCatalogoId;

    @BeforeEach
    void setup() {
        ReservaDePecas reservaDePecas = new ReservaDePecasAdapter(estoqueRepository);
        gerarOrcamento = new GerarOrcamentoUseCase(repository, publicador, osRepository, reservaDePecas,
                servicoRepository);
        aprovarOrcamento = new AprovarOrcamentoUseCase(repository, osRepository, reservaDePecas, publicador);
        rejeitarOrcamento = new RejeitarOrcamentoUseCase(repository, osRepository, reservaDePecas, publicador);
        buscarOrcamento = new BuscarOrcamentoUseCase(repository);
        aprovarOrcamentoCliente = new AprovarOrcamentoClienteUseCase(repository, verificadorAcesso, aprovarOrcamento);
        rejeitarOrcamentoCliente = new RejeitarOrcamentoClienteUseCase(repository, verificadorAcesso, rejeitarOrcamento);
        buscarOrcamentoCliente = new BuscarOrcamentoClienteUseCase(repository, verificadorAcesso);

        ordemServicoIdFixa = UUID.randomUUID();
        OrdemServico os = new OrdemServico(ordemServicoIdFixa, UUID.randomUUID(), UUID.randomUUID(), "Relato valido longo suficiente");
        os.iniciarDiagnostico();
        osRepository.salvar(os);

        pecaComEstoqueId = UUID.randomUUID();
        ProdutoEstoque pecaComEstoque = new ProdutoEstoque(pecaComEstoqueId, "Filtro de Óleo", 10, new BigDecimal("40.00"));
        estoqueRepository.salvar(pecaComEstoque);

        pecaSemEstoqueId = UUID.randomUUID();
        ProdutoEstoque pecaSemEstoque = new ProdutoEstoque(pecaSemEstoqueId, "Correia Dentada", 0, new BigDecimal("120.00"));
        estoqueRepository.salvar(pecaSemEstoque);

        servicoCatalogoId = servicoRepository.salvar(
                new Servico("Troca de óleo", "Troca do óleo do motor", new BigDecimal("100.00"))).getId();
    }

    private GerarOrcamentoInput entrada(List<ItemServicoInput> servicos, List<ItemPecaInput> pecas) {
        return new GerarOrcamentoInput(ordemServicoIdFixa, Horario.agora().plusDays(7), servicos, pecas);
    }

    @Test
    void geraOrcamentoComServicosEPecasCalculandoOTotalEReservandoEstoque() {
        GerarOrcamentoInput input = entrada(
                List.of(new ItemServicoInput(servicoCatalogoId)),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Filtro de Óleo", 4, new BigDecimal("40.00"))));

        OrcamentoOutput output = gerarOrcamento.execute(input);

        assertThat(output.id()).isNotNull();
        assertThat(output.valorTotal()).isEqualByComparingTo("260.00");
        assertThat(output.status()).isEqualTo(StatusOrcamento.PENDENTE);
        assertThat(output.servicos()).hasSize(1);
        assertThat(output.pecas()).hasSize(1);

        ProdutoEstoque estoque = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoque.getQuantidadeDisponivel()).isEqualTo(6);
        assertThat(estoque.getQuantidadeReservada()).isEqualTo(4);
    }

    private UUID osComItensSolicitados() {
        UUID osId = UUID.randomUUID();
        OrdemServico os = new OrdemServico(osId, UUID.randomUUID(), UUID.randomUUID(), "Relato valido longo suficiente",
                List.of(servicoCatalogoId), List.of(new ItemPecaSolicitada(pecaComEstoqueId, 3)));
        os.iniciarDiagnostico();
        osRepository.salvar(os);
        return osId;
    }

    @Test
    void usaOsItensSolicitadosNaAberturaQuandoNaoVemItensNovos() {
        UUID osId = osComItensSolicitados();

        OrcamentoOutput output = gerarOrcamento.execute(
                new GerarOrcamentoInput(osId, Horario.agora().plusDays(7), null, List.of()));

        assertThat(output.servicos()).hasSize(1);
        assertThat(output.pecas()).singleElement().satisfies(peca -> assertThat(peca.quantidade()).isEqualTo(3));
        assertThat(output.valorTotal()).isEqualByComparingTo("220.00");
        assertThat(estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow().getQuantidadeReservada()).isEqualTo(3);
    }

    @Test
    void itemSolicitadoIndisponivelGeraConflitoListandoOsItens() {
        UUID servicoRemovido = UUID.randomUUID();
        UUID osId = UUID.randomUUID();
        OrdemServico os = new OrdemServico(osId, UUID.randomUUID(), UUID.randomUUID(), "Relato valido longo suficiente",
                List.of(servicoRemovido), List.of(new ItemPecaSolicitada(pecaComEstoqueId, 1)));
        os.iniciarDiagnostico();
        osRepository.salvar(os);

        assertThatThrownBy(() -> gerarOrcamento.execute(
                new GerarOrcamentoInput(osId, Horario.agora().plusDays(7), null, null)))
                .isInstanceOf(br.com.fiap.oficina_mecanica.compartilhado.domain.exception.ConflitoException.class)
                .hasMessageContaining("serviço " + servicoRemovido)
                .hasMessageContaining("'servicos' e 'pecas'");
        assertThat(estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow().getQuantidadeReservada()).isZero();
    }

    @Test
    void itensInformadosNoOrcamentoSubstituemOsSolicitadosNaAbertura() {
        UUID osId = osComItensSolicitados();

        OrcamentoOutput output = gerarOrcamento.execute(new GerarOrcamentoInput(osId, Horario.agora().plusDays(7),
                List.of(), List.of(new ItemPecaInput(pecaComEstoqueId, null, 1, null))));

        assertThat(output.servicos()).isEmpty();
        assertThat(output.pecas()).singleElement().satisfies(peca -> assertThat(peca.quantidade()).isEqualTo(1));
        assertThat(estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow().getQuantidadeReservada()).isEqualTo(1);
    }

    @Test
    void usaNomeEValorDoCatalogoNoItemDeServico() {
        OrcamentoOutput output = gerarOrcamento.execute(entrada(List.of(new ItemServicoInput(servicoCatalogoId)), List.of()));

        assertThat(output.servicos()).singleElement().satisfies(item -> {
            assertThat(item.catalogoServicoId()).isEqualTo(servicoCatalogoId);
            assertThat(item.descricao()).isEqualTo("Troca de óleo");
            assertThat(item.valorMaoDeObra()).isEqualByComparingTo("100.00");
        });
        assertThat(output.valorTotal()).isEqualByComparingTo("100.00");
    }

    @Test
    void falhaAoGerarOrcamentoComServicoForaDoCatalogo() {
        UUID inexistente = UUID.randomUUID();
        GerarOrcamentoInput input = entrada(List.of(new ItemServicoInput(inexistente)), List.of());

        assertThatThrownBy(() -> gerarOrcamento.execute(input))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("Serviço não encontrado no catálogo");
        assertThat(repository.buscarPorOrdemServicoId(ordemServicoIdFixa)).isEmpty();
    }

    @Test
    void falhaAoGerarOrcamentoSeEstoqueInexistente() {
        GerarOrcamentoInput input = entrada(
                List.of(),
                List.of(new ItemPecaInput(pecaSemEstoqueId, "Correia Dentada", 1, new BigDecimal("120.00"))));

        assertThatThrownBy(() -> gerarOrcamento.execute(input))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Estoque insuficiente");
    }

    @Test
    void falhaAoGerarOrcamentoSemDiagnosticoIniciado() {
        UUID osRecebidaId = UUID.randomUUID();
        osRepository.salvar(new OrdemServico(osRecebidaId, UUID.randomUUID(), UUID.randomUUID(), "Relato valido longo suficiente"));
        GerarOrcamentoInput input = new GerarOrcamentoInput(osRecebidaId, Horario.agora().plusDays(7), List.of(), List.of());

        assertThatThrownBy(() -> gerarOrcamento.execute(input))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("diagnóstico");
        assertThat(osRepository.buscarPorId(osRecebidaId).orElseThrow().getStatus())
                .isEqualTo(StatusOrdemServico.RECEBIDA);
    }

    @Test
    void falhaAoGerarOrcamentoComDataValidadePassada() {
        GerarOrcamentoInput inputInvalido = new GerarOrcamentoInput(
                ordemServicoIdFixa,
                Horario.agora().minusDays(1),
                List.of(),
                List.of()
        );

        assertThatThrownBy(() -> gerarOrcamento.execute(inputInvalido))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("validade");
    }

    @Test
    void notificaOClienteAoGerarOrcamento() {
        OrcamentoOutput output = gerarOrcamento.execute(entrada(List.of(), List.of()));
        assertThat(notificados).containsExactly(output.id());
    }

    @Test
    void geraOrcamentoSemItensQuandoAsListasNaoSaoInformadas() {
        OrcamentoOutput output = gerarOrcamento.execute(entrada(null, null));
        assertThat(output.valorTotal()).isEqualByComparingTo("0");
    }

    @Test
    void aprovaOrcamentoExistenteTotalmenteEAvançaOSDaBaixaNoEstoque() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(
                List.of(),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Filtro de Óleo", 2, new BigDecimal("40.00")))
        ));

        OrcamentoOutput aprovado = aprovarOrcamento.execute(gerado.id(), null);

        assertThat(aprovado.status()).isEqualTo(StatusOrcamento.APROVADO);
        assertThat(osRepository.buscarPorId(ordemServicoIdFixa).orElseThrow().getStatus()).isEqualTo(StatusOrdemServico.APROVADA);
        assertThat(avisosOrdem).containsExactly("APROVADA");

        ProdutoEstoque estoque = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoque.getQuantidadeDisponivel()).isEqualTo(8);
        assertThat(estoque.getQuantidadeReservada()).isEqualTo(0);
    }

    @Test
    void aprovaOrcamentoParcialmenteRecalculandoTotal() {
        UUID servicoId = servicoCatalogoId;

        GerarOrcamentoInput input = entrada(
                List.of(new ItemServicoInput(servicoId)),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Peca 1", 2, new BigDecimal("40.00")))
        );

        OrcamentoOutput gerado = gerarOrcamento.execute(input);

        AprovacaoInput aprovacaoParcial = new AprovacaoInput(List.of(), List.of(pecaComEstoqueId));
        OrcamentoOutput aprovado = aprovarOrcamento.execute(gerado.id(), aprovacaoParcial);

        assertThat(aprovado.status()).isEqualTo(StatusOrcamento.APROVADO_PARCIALMENTE);
        assertThat(aprovado.valorTotal()).isEqualByComparingTo("100.00");
        assertThat(avisosOrdem).containsExactly("APROVADA_PARCIALMENTE");

        ProdutoEstoque estoque = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoque.getQuantidadeDisponivel()).isEqualTo(10);
        assertThat(estoque.getQuantidadeReservada()).isEqualTo(0);
    }

    @Test
    void aprovarComTodosItensRecusadosRejeitaOrcamentoERecusaOSDevolvendoEstoque() {
        UUID servicoId = servicoCatalogoId;

        GerarOrcamentoInput input = entrada(
                List.of(new ItemServicoInput(servicoId)),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Peca 1", 2, new BigDecimal("40.00")))
        );

        OrcamentoOutput gerado = gerarOrcamento.execute(input);

        AprovacaoInput recusaTudo = new AprovacaoInput(List.of(servicoId), List.of(pecaComEstoqueId));
        OrcamentoOutput resultado = aprovarOrcamento.execute(gerado.id(), recusaTudo);

        assertThat(resultado.status()).isEqualTo(StatusOrcamento.REJEITADO);
        assertThat(osRepository.buscarPorId(ordemServicoIdFixa).orElseThrow().getStatus()).isEqualTo(StatusOrdemServico.RECUSADA);
        assertThat(avisosOrdem).containsExactly("RECUSADA");

        ProdutoEstoque estoque = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoque.getQuantidadeDisponivel()).isEqualTo(10);
        assertThat(estoque.getQuantidadeReservada()).isEqualTo(0);
    }

    @Test
    void aprovaTudoComListasDeRecusaVaziasEDaBaixaDefinitivaNasPecas() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(
                List.of(new ItemServicoInput(servicoCatalogoId)),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Filtro de Óleo", 2, new BigDecimal("40.00")))
        ));

        OrcamentoOutput aprovado = aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(List.of(), List.of()));

        assertThat(aprovado.status()).isEqualTo(StatusOrcamento.APROVADO);
        assertThat(aprovado.valorTotal()).isEqualByComparingTo("180.00");
        assertThat(avisosOrdem).containsExactly("APROVADA");

        ProdutoEstoque estoque = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoque.getQuantidadeDisponivel()).isEqualTo(8);
        assertThat(estoque.getQuantidadeReservada()).isZero();
    }

    @Test
    void aprovaTudoComListasDeRecusaAusentesEDaBaixaDefinitivaNasPecas() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(
                List.of(),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Filtro de Óleo", 3, new BigDecimal("40.00")))
        ));

        OrcamentoOutput aprovado = aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(null, null));

        assertThat(aprovado.status()).isEqualTo(StatusOrcamento.APROVADO);
        ProdutoEstoque estoque = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoque.getQuantidadeDisponivel()).isEqualTo(7);
        assertThat(estoque.getQuantidadeReservada()).isZero();
    }

    @Test
    void recusarPecaQueNaoPertenceAoOrcamentoFalhaSemMexerNoEstoque() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(
                List.of(),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Filtro de Óleo", 2, new BigDecimal("40.00")))
        ));
        UUID pecaDeOutroOrcamento = UUID.randomUUID();

        assertThatThrownBy(() -> aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(null, List.of(pecaDeOutroOrcamento))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("não pertence ao orçamento");

        assertThat(repository.buscarPorId(gerado.id()).orElseThrow().getStatus()).isEqualTo(StatusOrcamento.PENDENTE);
        assertThat(avisosOrdem).isEmpty();
        ProdutoEstoque estoque = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoque.getQuantidadeDisponivel()).isEqualTo(8);
        assertThat(estoque.getQuantidadeReservada()).isEqualTo(2);
    }

    @Test
    void recusarServicoQueNaoPertenceAoOrcamentoFalha() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(List.of(new ItemServicoInput(servicoCatalogoId)), List.of()));
        UUID servicoForaDoOrcamento = UUID.randomUUID();

        assertThatThrownBy(() -> aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(List.of(servicoForaDoOrcamento), null)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("não pertence ao orçamento");

        assertThat(repository.buscarPorId(gerado.id()).orElseThrow().getStatus()).isEqualTo(StatusOrcamento.PENDENTE);
        assertThat(avisosOrdem).isEmpty();
    }

    @Test
    void gerarOrcamentoComQuantidadeDePecaZeradaOuNegativaFalhaSemReservar() {
        GerarOrcamentoInput quantidadeZero = entrada(
                List.of(),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Filtro de Óleo", 0, new BigDecimal("40.00"))));
        GerarOrcamentoInput quantidadeNegativa = entrada(
                List.of(),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Filtro de Óleo", -1, new BigDecimal("40.00"))));

        assertThatThrownBy(() -> gerarOrcamento.execute(quantidadeZero))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("maior que zero");
        assertThatThrownBy(() -> gerarOrcamento.execute(quantidadeNegativa))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("maior que zero");

        ProdutoEstoque estoque = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoque.getQuantidadeDisponivel()).isEqualTo(10);
        assertThat(estoque.getQuantidadeReservada()).isZero();
    }

    @Test
    void aprovarOrcamentoComItemDePecaDeQuantidadeZeradaFalha() {
        UUID orcamentoId = UUID.randomUUID();
        Orcamento orcamentoInvalido = new Orcamento(
                orcamentoId,
                ordemServicoIdFixa,
                Horario.agora(),
                Horario.agora().plusDays(3),
                StatusOrcamento.PENDENTE,
                List.of(),
                List.of(new ItemPeca(pecaComEstoqueId, "Filtro de Óleo", 0, new BigDecimal("40.00")))
        );
        repository.salvar(orcamentoInvalido);

        assertThatThrownBy(() -> aprovarOrcamento.execute(orcamentoId, null))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("maior que zero");
    }

    @Test
    void aprovarOrcamentoExpiradoPersisteStatusExpiradoELiberaEstoque() {
        ProdutoEstoque produto = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        produto.reservar(3);
        estoqueRepository.salvar(produto);

        OrdemServico os = osRepository.buscarPorId(ordemServicoIdFixa).orElseThrow();

        UUID orcamentoExpiradoId = UUID.randomUUID();
        Orcamento orcamentoExpirado = new Orcamento(
                orcamentoExpiradoId,
                ordemServicoIdFixa,
                Horario.agora().minusDays(10),
                Horario.agora().minusDays(3),
                StatusOrcamento.PENDENTE,
                List.of(),
                List.of(new ItemPeca(pecaComEstoqueId, "Filtro de Óleo", 3, new BigDecimal("40.00")))
        );
        os.anexarOrcamento(orcamentoExpirado);
        osRepository.salvar(os);
        repository.salvar(orcamentoExpirado);

        assertThatThrownBy(() -> aprovarOrcamento.execute(orcamentoExpiradoId, null))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("expirado");

        assertThat(repository.buscarPorId(orcamentoExpiradoId).orElseThrow().getStatus())
                .isEqualTo(StatusOrcamento.EXPIRADO);
        assertThat(osRepository.buscarPorId(ordemServicoIdFixa).orElseThrow().getStatus())
                .isEqualTo(StatusOrdemServico.RECUSADA);
        assertThat(avisosOrdem).containsExactly("RECUSADA");

        ProdutoEstoque estoqueAtualizado = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoqueAtualizado.getQuantidadeDisponivel()).isEqualTo(10);
        assertThat(estoqueAtualizado.getQuantidadeReservada()).isEqualTo(0);
    }

    @Test
    void naoAprovaOrcamentoInexistente() {
        UUID inexistente = UUID.randomUUID();
        assertThatThrownBy(() -> aprovarOrcamento.execute(inexistente, null))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("não encontrado");
        assertThat(avisosOrdem).isEmpty();
    }

    @Test
    void rejeitarOrcamentoAvisaQueAOrdemFoiRecusada() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(List.of(), List.of()));

        rejeitarOrcamento.execute(gerado.id());

        assertThat(avisosOrdem).containsExactly("RECUSADA");
    }

    @Test
    void gerarOrcamentoNaoAvisaSobreAOrdem() {
        gerarOrcamento.execute(entrada(List.of(), List.of()));

        assertThat(avisosOrdem).isEmpty();
    }

    private OrcamentoOutput gerarComServicoEFiltro() {
        return gerarOrcamento.execute(entrada(
                List.of(new ItemServicoInput(servicoCatalogoId)),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Filtro de Óleo", 2, new BigDecimal("40.00")))));
    }

    private void assertSaldoFiltro(int disponivel, int reservada) {
        ProdutoEstoque estoque = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoque.getQuantidadeDisponivel()).isEqualTo(disponivel);
        assertThat(estoque.getQuantidadeReservada()).isEqualTo(reservada);
    }

    @Test
    void reenviarAMesmaAprovacaoTotalDevolveOEstadoAtualSemNovoAvisoNemNovaBaixa() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        OrcamentoOutput primeira = aprovarOrcamento.execute(gerado.id(), null);

        OrcamentoOutput repetida = aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(List.of(), List.of()));

        assertThat(repetida).isEqualTo(primeira);
        assertThat(avisosOrdem).containsExactly("APROVADA");
        assertSaldoFiltro(8, 0);
    }

    @Test
    void reenviarAMesmaAprovacaoParcialDevolveOEstadoAtualSemMovimentarEstoque() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        AprovacaoInput recusaFiltro = new AprovacaoInput(null, List.of(pecaComEstoqueId, pecaComEstoqueId));
        OrcamentoOutput primeira = aprovarOrcamento.execute(gerado.id(), recusaFiltro);

        OrcamentoOutput repetida = aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(List.of(), List.of(pecaComEstoqueId)));

        assertThat(repetida.status()).isEqualTo(StatusOrcamento.APROVADO_PARCIALMENTE);
        assertThat(repetida).isEqualTo(primeira);
        assertThat(avisosOrdem).containsExactly("APROVADA_PARCIALMENTE");
        assertSaldoFiltro(10, 0);
    }

    @Test
    void aprovarComSelecaoDiferenteDaAprovacaoParcialRegistradaConflita() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(null, List.of(pecaComEstoqueId)));

        assertThatThrownBy(() -> aprovarOrcamento.execute(gerado.id(), null))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("aprovado parcialmente");
        assertThatThrownBy(() -> aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(List.of(servicoCatalogoId), null)))
                .isInstanceOf(ConflitoException.class);

        assertThat(repository.buscarPorId(gerado.id()).orElseThrow().getStatus())
                .isEqualTo(StatusOrcamento.APROVADO_PARCIALMENTE);
        assertThat(avisosOrdem).containsExactly("APROVADA_PARCIALMENTE");
        assertSaldoFiltro(10, 0);
    }

    @Test
    void aprovarComRecusaParcialDepoisDaAprovacaoTotalConflita() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        aprovarOrcamento.execute(gerado.id(), null);

        assertThatThrownBy(() -> aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(null, List.of(pecaComEstoqueId))))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("aprovado");

        assertThat(avisosOrdem).containsExactly("APROVADA");
        assertSaldoFiltro(8, 0);
    }

    @Test
    void reenviarAprovacaoQueRecusouTudoDevolveOEstadoAtualEARejeicaoTambemEhAMesmaDecisao() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        AprovacaoInput recusaTudo = new AprovacaoInput(List.of(servicoCatalogoId), List.of(pecaComEstoqueId));
        aprovarOrcamento.execute(gerado.id(), recusaTudo);

        OrcamentoOutput repetida = aprovarOrcamento.execute(gerado.id(), recusaTudo);
        OrcamentoOutput rejeicao = rejeitarOrcamento.execute(gerado.id());

        assertThat(repetida.status()).isEqualTo(StatusOrcamento.REJEITADO);
        assertThat(rejeicao.status()).isEqualTo(StatusOrcamento.REJEITADO);
        assertThat(avisosOrdem).containsExactly("RECUSADA");
        assertSaldoFiltro(10, 0);
    }

    @Test
    void aprovarRecusandoTudoDepoisDeRejeitarEhAMesmaDecisao() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        rejeitarOrcamento.execute(gerado.id());

        OrcamentoOutput repetida = aprovarOrcamento.execute(gerado.id(),
                new AprovacaoInput(List.of(servicoCatalogoId), List.of(pecaComEstoqueId)));

        assertThat(repetida.status()).isEqualTo(StatusOrcamento.REJEITADO);
        assertThat(avisosOrdem).containsExactly("RECUSADA");
        assertSaldoFiltro(10, 0);
    }

    @Test
    void aprovarOQueFoiRejeitadoConflitaSemMexerNoEstoque() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        rejeitarOrcamento.execute(gerado.id());

        assertThatThrownBy(() -> aprovarOrcamento.execute(gerado.id(), null))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("rejeitado");
        assertThatThrownBy(() -> aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(null, List.of(pecaComEstoqueId))))
                .isInstanceOf(ConflitoException.class);

        assertThat(osRepository.buscarPorId(ordemServicoIdFixa).orElseThrow().getStatus())
                .isEqualTo(StatusOrdemServico.RECUSADA);
        assertThat(avisosOrdem).containsExactly("RECUSADA");
        assertSaldoFiltro(10, 0);
    }

    @Test
    void reenviarARejeicaoDevolveOEstadoAtualSemNovoAvisoNemNovaDevolucao() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        OrcamentoOutput primeira = rejeitarOrcamento.execute(gerado.id());

        OrcamentoOutput repetida = rejeitarOrcamento.execute(gerado.id());

        assertThat(repetida).isEqualTo(primeira);
        assertThat(avisosOrdem).containsExactly("RECUSADA");
        assertSaldoFiltro(10, 0);
    }

    @Test
    void rejeitarOQueFoiAprovadoConflitaSemMexerNoEstoque() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        aprovarOrcamento.execute(gerado.id(), null);

        assertThatThrownBy(() -> rejeitarOrcamento.execute(gerado.id()))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("não pode ser rejeitado");

        assertThat(osRepository.buscarPorId(ordemServicoIdFixa).orElseThrow().getStatus())
                .isEqualTo(StatusOrdemServico.APROVADA);
        assertThat(avisosOrdem).containsExactly("APROVADA");
        assertSaldoFiltro(8, 0);
    }

    @Test
    void reenvioComItemQueNaoPertenceAoOrcamentoContinuaSendo422() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(null, List.of(pecaComEstoqueId)));
        UUID pecaDeOutroOrcamento = UUID.randomUUID();

        assertThatThrownBy(() -> aprovarOrcamento.execute(gerado.id(), new AprovacaoInput(null, List.of(pecaDeOutroOrcamento))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("não pertence ao orçamento");
    }

    @Test
    void decidirDeNovoUmOrcamentoExpiradoContinuaSendo422SemNovoAvisoNemDevolucao() {
        ProdutoEstoque produto = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        produto.reservar(3);
        estoqueRepository.salvar(produto);
        OrdemServico os = osRepository.buscarPorId(ordemServicoIdFixa).orElseThrow();
        UUID orcamentoId = UUID.randomUUID();
        Orcamento vencido = new Orcamento(orcamentoId, ordemServicoIdFixa, Horario.agora().minusDays(10),
                Horario.agora().minusDays(3), StatusOrcamento.PENDENTE, List.of(),
                List.of(new ItemPeca(pecaComEstoqueId, "Filtro de Óleo", 3, new BigDecimal("40.00"))));
        os.anexarOrcamento(vencido);
        osRepository.salvar(os);
        repository.salvar(vencido);
        assertThatThrownBy(() -> aprovarOrcamento.execute(orcamentoId, null)).isInstanceOf(OrcamentoExpiradoException.class);

        assertThatThrownBy(() -> aprovarOrcamento.execute(orcamentoId, null))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O orçamento está expirado e não pode ser aprovado.");
        assertThatThrownBy(() -> rejeitarOrcamento.execute(orcamentoId))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("O orçamento está expirado e não pode ser rejeitado.");

        assertThat(repository.buscarPorId(orcamentoId).orElseThrow().getStatus()).isEqualTo(StatusOrcamento.EXPIRADO);
        assertThat(avisosOrdem).containsExactly("RECUSADA");
        assertSaldoFiltro(10, 0);
    }

    @Test
    void clienteReenviandoAMesmaAprovacaoRecebeOEstadoAtual() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        AprovacaoClienteInput input = new AprovacaoClienteInput("12345678900", "SENHA123", null, List.of(pecaComEstoqueId));
        OrcamentoOutput primeira = aprovarOrcamentoCliente.execute(gerado.id(), input);

        OrcamentoOutput repetida = aprovarOrcamentoCliente.execute(gerado.id(), input);

        assertThat(repetida).isEqualTo(primeira);
        assertThat(avisosOrdem).containsExactly("APROVADA_PARCIALMENTE");
        assertSaldoFiltro(10, 0);
    }

    @Test
    void clienteRejeitandoOQueAprovouConflita() {
        OrcamentoOutput gerado = gerarComServicoEFiltro();
        aprovarOrcamentoCliente.execute(gerado.id(), new AprovacaoClienteInput("12345678900", "SENHA123", null, null));

        assertThatThrownBy(() -> rejeitarOrcamentoCliente.execute(gerado.id(), "12345678900", "SENHA123"))
                .isInstanceOf(ConflitoException.class);
        assertThat(avisosOrdem).containsExactly("APROVADA");
    }

    @Test
    void rejeitarOrcamentoInexistenteNaoAvisa() {
        UUID inexistente = UUID.randomUUID();

        assertThatThrownBy(() -> rejeitarOrcamento.execute(inexistente))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        assertThat(avisosOrdem).isEmpty();
    }

    @Test
    void rejeitaOrcamentoExistenteEDevolveEstoque() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(
                List.of(),
                List.of(new ItemPecaInput(pecaComEstoqueId, "Filtro de Óleo", 3, new BigDecimal("40.00")))
        ));

        OrcamentoOutput rejeitado = rejeitarOrcamento.execute(gerado.id());

        assertThat(rejeitado.status()).isEqualTo(StatusOrcamento.REJEITADO);
        assertThat(osRepository.buscarPorId(ordemServicoIdFixa).orElseThrow().getStatus()).isEqualTo(StatusOrdemServico.RECUSADA);

        ProdutoEstoque estoque = estoqueRepository.buscarPorId(pecaComEstoqueId).orElseThrow();
        assertThat(estoque.getQuantidadeDisponivel()).isEqualTo(10);
        assertThat(estoque.getQuantidadeReservada()).isEqualTo(0);
    }

    @Test
    void naoRejeitaOrcamentoInexistente() {
        UUID inexistente = UUID.randomUUID();
        assertThatThrownBy(() -> rejeitarOrcamento.execute(inexistente))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("não encontrado");
    }

    @Test
    void buscaOrcamentoPeloId() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(List.of(), List.of()));
        OrcamentoOutput encontrado = buscarOrcamento.execute(gerado.id());
        assertThat(encontrado.id()).isEqualTo(gerado.id());
        assertThat(encontrado.status()).isEqualTo(StatusOrcamento.PENDENTE);
    }

    @Test
    void buscaDeOrcamentoInexistenteFalha() {
        UUID inexistente = UUID.randomUUID();
        assertThatThrownBy(() -> buscarOrcamento.execute(inexistente))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("não encontrado");
    }

    @Test
    void buscaOrcamentoPeloClienteComCredenciaisValidas() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(List.of(), List.of()));
        OrcamentoOutput encontrado = buscarOrcamentoCliente.execute(gerado.id(), "12345678900", "SENHA123");
        assertThat(encontrado.id()).isEqualTo(gerado.id());
    }

    @Test
    void naoBuscaOrcamentoPeloClienteComCredenciaisInvalidas() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(List.of(), List.of()));
        assertThatThrownBy(() -> buscarOrcamentoCliente.execute(gerado.id(), "000", "ERRADO"))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Credenciais inválidas");
    }

    @Test
    void aprovaOrcamentoPeloClienteComCredenciaisValidas() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(List.of(), List.of()));

        AprovacaoClienteInput input = new AprovacaoClienteInput("12345678900", "SENHA123", null, null);
        OrcamentoOutput aprovado = aprovarOrcamentoCliente.execute(gerado.id(), input);

        assertThat(aprovado.status()).isEqualTo(StatusOrcamento.APROVADO);
        assertThat(osRepository.buscarPorId(ordemServicoIdFixa).orElseThrow().getStatus()).isEqualTo(StatusOrdemServico.APROVADA);
    }

    @Test
    void naoAprovaOrcamentoPeloClienteComCredenciaisInvalidas() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(List.of(), List.of()));
        AprovacaoClienteInput input = new AprovacaoClienteInput("000", "ERRADO", null, null);

        assertThatThrownBy(() -> aprovarOrcamentoCliente.execute(gerado.id(), input))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Credenciais inválidas");
    }

    @Test
    void rejeitaOrcamentoPeloClienteComCredenciaisValidas() {
        OrcamentoOutput gerado = gerarOrcamento.execute(entrada(List.of(), List.of()));
        OrcamentoOutput rejeitado = rejeitarOrcamentoCliente.execute(gerado.id(), "12345678900", "SENHA123");
        assertThat(rejeitado.status()).isEqualTo(StatusOrcamento.REJEITADO);
        assertThat(osRepository.buscarPorId(ordemServicoIdFixa).orElseThrow().getStatus()).isEqualTo(StatusOrdemServico.RECUSADA);
    }

    private static class OrdemServicoRepositoryEmMemoria implements OrdemServicoRepository {
        private final Map<UUID, OrdemServico> ordens = new HashMap<>();

        @Override
        public OrdemServico salvar(OrdemServico ordemServico) {
            ordens.put(ordemServico.getId(), ordemServico);
            return ordemServico;
        }

        @Override
        public Optional<OrdemServico> buscarPorId(UUID id) {
            return Optional.ofNullable(ordens.get(id));
        }

        @Override
        public Pagina<OrdemServico> listar(StatusOrdemServico status, Paginacao paginacao) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean existePorVeiculoId(UUID veiculoId) {
            return ordens.values().stream().anyMatch(ordem -> ordem.getVeiculoId().equals(veiculoId));
        }

        @Override
        public TempoExecucaoMedio calcularTempoExecucaoMedio() {
            throw new UnsupportedOperationException();
        }
    }

    private static class ProdutoEstoqueRepositoryEmMemoria implements ProdutoEstoqueRepository {
        private final Map<UUID, ProdutoEstoque> estoque = new HashMap<>();

        @Override
        public ProdutoEstoque salvar(ProdutoEstoque produto) {
            estoque.put(produto.getId(), produto);
            return produto;
        }

        @Override
        public Optional<ProdutoEstoque> buscarPorId(UUID id) {
            return Optional.ofNullable(estoque.get(id));
        }


        @Override
        public Optional<ProdutoEstoque> buscarPorNomePeca(String nomePeca) {
            return estoque.values().stream()
                    .filter(p -> p.getNomePeca().equalsIgnoreCase(nomePeca))
                    .findFirst();
        }

        @Override
        public Pagina<ProdutoEstoque> listar(String nomePeca, int pagina, int tamanho) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void excluirPorId(UUID id) {
            estoque.remove(id);
        }

    }
}