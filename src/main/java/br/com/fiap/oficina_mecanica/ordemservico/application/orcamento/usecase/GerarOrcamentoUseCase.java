package br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.usecase;

import br.com.fiap.oficina_mecanica.compartilhado.application.PublicadorEventos;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.ConflitoException;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RecursoNaoEncontradoException;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.GerarOrcamentoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.ItemServicoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.OrcamentoMapper;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.OrcamentoOutput;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrcamentoGerado;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.ItemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.Orcamento;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.OrcamentoRepository;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.OrigemItem;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.ItemPecaSolicitada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServicoRepository;
import br.com.fiap.oficina_mecanica.servico.domain.Servico;
import br.com.fiap.oficina_mecanica.servico.domain.ServicoRepository;
import com.github.f4b6a3.uuid.UuidCreator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class GerarOrcamentoUseCase {

    private final OrcamentoRepository repository;
    private final PublicadorEventos publicador;
    private final OrdemServicoRepository ordemServicoRepository;
    private final ReservaDePecas reservaDePecas;
    private final ServicoRepository servicoRepository;

    public GerarOrcamentoUseCase(OrcamentoRepository repository, PublicadorEventos publicador,
                                 OrdemServicoRepository ordemServicoRepository,
                                 ReservaDePecas reservaDePecas,
                                 ServicoRepository servicoRepository) {
        this.repository = repository;
        this.publicador = publicador;
        this.ordemServicoRepository = ordemServicoRepository;
        this.reservaDePecas = reservaDePecas;
        this.servicoRepository = servicoRepository;
    }

    @Transactional
    public OrcamentoOutput execute(GerarOrcamentoInput input) {
        Orcamento.validarDataValidadeFutura(input.dataValidade());

        OrdemServico os = ordemServicoRepository.buscarPorId(input.ordemServicoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Ordem de Serviço não encontrada."));

        UUID orcamentoId = UuidCreator.getTimeOrderedEpoch();
        Orcamento orcamento = new Orcamento(orcamentoId, input.ordemServicoId(), input.dataValidade());

        boolean semItensNovos = vazia(input.servicos()) && vazia(input.pecas());
        List<UUID> servicoIds = semItensNovos
                ? os.getServicosSolicitados()
                : nuloComoVazio(input.servicos()).stream().map(ItemServicoInput::catalogoServicoId).toList();
        List<ItemPecaSolicitada> pecas = semItensNovos
                ? os.getPecasSolicitadas()
                : nuloComoVazio(input.pecas()).stream()
                        .map(p -> new ItemPecaSolicitada(p.produtoEstoqueId(), p.quantidade())).toList();

        if (semItensNovos) {
            validarDisponibilidadeDoPedidoOriginal(os);
        }

        servicoIds.forEach(id -> {
            Servico servico = servicoRepository.buscarPorId(id)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Serviço não encontrado no catálogo: " + id));
            OrigemItem origem = os.getServicosSolicitados().contains(id) ? OrigemItem.SOLICITADO : OrigemItem.DIAGNOSTICO;
            orcamento.adicionarServico(
                    new ItemServico(servico.getId(), servico.getNome(), servico.getValorMaoDeObra(), origem));
        });
        pecas.forEach(p -> {
            boolean solicitada = os.getPecasSolicitadas().stream()
                    .anyMatch(s -> s.produtoEstoqueId().equals(p.produtoEstoqueId()));
            orcamento.adicionarPeca(reservaDePecas.reservar(p.produtoEstoqueId(), p.quantidade())
                    .comOrigem(solicitada ? OrigemItem.SOLICITADO : OrigemItem.DIAGNOSTICO));
        });

        os.anexarOrcamento(orcamento);

        Orcamento orcamentoSalvo = repository.salvar(orcamento);
        ordemServicoRepository.salvar(os);

        publicador.publicar(new OrcamentoGerado(orcamentoSalvo.getId(), orcamentoSalvo.getOrdemServicoId()));

        return OrcamentoMapper.toOutput(orcamentoSalvo);
    }

    private void validarDisponibilidadeDoPedidoOriginal(OrdemServico os) {
        List<String> indisponiveis = new java.util.ArrayList<>();
        os.getServicosSolicitados().stream()
                .filter(id -> !servicoRepository.existePorId(id))
                .forEach(id -> indisponiveis.add("serviço " + id));
        os.getPecasSolicitadas().stream()
                .filter(p -> !reservaDePecas.existe(p.produtoEstoqueId()))
                .forEach(p -> indisponiveis.add("peça " + p.produtoEstoqueId()));
        if (!indisponiveis.isEmpty()) {
            throw new ConflitoException("Itens do pedido original não estão mais disponíveis: "
                    + String.join(", ", indisponiveis)
                    + ". Informe os itens desejados em 'servicos' e 'pecas' para gerar o orçamento.");
        }
    }

    private static boolean vazia(List<?> lista) {
        return lista == null || lista.isEmpty();
    }

    private static <T> List<T> nuloComoVazio(List<T> lista) {
        return lista == null ? List.of() : lista;
    }
}