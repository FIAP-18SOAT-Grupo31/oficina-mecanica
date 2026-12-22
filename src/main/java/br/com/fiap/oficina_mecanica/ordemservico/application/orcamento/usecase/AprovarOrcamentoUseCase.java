package br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.usecase;

import br.com.fiap.oficina_mecanica.compartilhado.application.PublicadorEventos;
import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RecursoNaoEncontradoException;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.AprovacaoInput;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.OrcamentoMapper;
import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.OrcamentoOutput;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrdemServicoAprovada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.evento.OrdemServicoRecusada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.ItemPeca;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.Orcamento;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.OrcamentoRepository;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.StatusOrcamento;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServicoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AprovarOrcamentoUseCase {

    private final OrcamentoRepository repository;
    private final OrdemServicoRepository ordemServicoRepository;
    private final ReservaDePecas reservaDePecas;
    private final PublicadorEventos publicador;

    public AprovarOrcamentoUseCase(OrcamentoRepository repository, OrdemServicoRepository ordemServicoRepository,
                                   ReservaDePecas reservaDePecas,
                                   PublicadorEventos publicador) {
        this.repository = repository;
        this.ordemServicoRepository = ordemServicoRepository;
        this.reservaDePecas = reservaDePecas;
        this.publicador = publicador;
    }

    @Transactional(noRollbackFor = OrcamentoExpiradoException.class)
    public OrcamentoOutput execute(UUID orcamentoId, AprovacaoInput input) {
        Orcamento orcamento = repository.buscarPorId(orcamentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Orçamento não encontrado."));

        List<UUID> servicosRecusados = input != null ? input.servicosRecusados() : null;
        List<UUID> pecasRecusadas = input != null ? input.pecasRecusadas() : null;

        if (orcamento.aprovacaoJaRegistrada(servicosRecusados, pecasRecusadas)) {
            return OrcamentoMapper.toOutput(orcamento);
        }

        OrdemServico os = ordemServicoRepository.buscarPorId(orcamento.getOrdemServicoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Ordem de Serviço não encontrada."));

        if (orcamento.verificarExpiracao()) {
            repository.salvar(orcamento);
            reservaDePecas.devolver(orcamento.getPecas());
            recusar(os);
            throw new OrcamentoExpiradoException();
        }

        List<ItemPeca> pecasDevolvidas = orcamento.aprovar(servicosRecusados, pecasRecusadas);
        Orcamento orcamentoSalvo = repository.salvar(orcamento);

        reservaDePecas.devolver(pecasDevolvidas);
        reservaDePecas.confirmarBaixa(orcamento.getPecas());

        if (orcamento.getStatus() == StatusOrcamento.REJEITADO) {
            recusar(os);
        } else {
            os.aprovarOrcamento();
            ordemServicoRepository.salvar(os);
            publicador.publicar(new OrdemServicoAprovada(os.getId(), os.getCodigoAcesso(),
                    orcamento.getStatus() == StatusOrcamento.APROVADO_PARCIALMENTE));
        }

        return OrcamentoMapper.toOutput(orcamentoSalvo);
    }

    private void recusar(OrdemServico os) {
        os.recusarOrcamento();
        ordemServicoRepository.salvar(os);
        publicador.publicar(new OrdemServicoRecusada(os.getId()));
    }
}
