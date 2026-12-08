package br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.usecase;

import br.com.fiap.oficina_mecanica.compartilhado.application.PublicadorEventos;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RecursoNaoEncontradoException;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.GerarOrcamentoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.OrcamentoMapper;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.OrcamentoOutput;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrcamentoGerado;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.ItemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.Orcamento;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.OrcamentoRepository;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServicoRepository;
import br.com.fiap.oficina_mecanica.servico.domain.Servico;
import br.com.fiap.oficina_mecanica.servico.domain.ServicoRepository;
import com.github.f4b6a3.uuid.UuidCreator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

        if (input.servicos() != null) {
            input.servicos().forEach(s -> {
                Servico servico = servicoRepository.buscarPorId(s.catalogoServicoId())
                        .orElseThrow(() -> new RecursoNaoEncontradoException("Serviço não encontrado no catálogo: " + s.catalogoServicoId()));

                orcamento.adicionarServico(new ItemServico(servico.getId(), servico.getNome(), servico.getValorMaoDeObra()));
            });
        }

        if (input.pecas() != null) {
            input.pecas().forEach(p ->
                    orcamento.adicionarPeca(reservaDePecas.reservar(p.produtoEstoqueId(), p.quantidade())));
        }

        os.anexarOrcamento(orcamento);

        Orcamento orcamentoSalvo = repository.salvar(orcamento);
        ordemServicoRepository.salvar(os);

        publicador.publicar(new OrcamentoGerado(orcamentoSalvo.getId(), orcamentoSalvo.getOrdemServicoId()));

        return OrcamentoMapper.toOutput(orcamentoSalvo);
    }
}