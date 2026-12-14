package br.com.fiap.oficina_mecanica.ordemservico.infrastructure.ordemservico;

import br.com.fiap.oficina_mecanica.compartilhado.domain.Pagina;
import br.com.fiap.oficina_mecanica.compartilhado.domain.Paginacao;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.Orcamento;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.OrcamentoRepository;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServicoRepository;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.StatusOrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.TempoExecucaoMedio;
import br.com.fiap.oficina_mecanica.ordemservico.infrastructure.ordemservico.entity.OrdemServicoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class OrdemServicoRepositoryAdapter implements OrdemServicoRepository {

    private static final List<StatusOrdemServico> STATUS_ATIVOS = List.of(
            StatusOrdemServico.EM_EXECUCAO, StatusOrdemServico.APROVADA, StatusOrdemServico.AGUARDANDO_APROVACAO,
            StatusOrdemServico.EM_DIAGNOSTICO, StatusOrdemServico.RECEBIDA, StatusOrdemServico.FINALIZADA);

    private final OrdemServicoJpaRepository jpaRepository;
    private final HistoricoStatusJpaRepository historicoRepository;
    private final OrdemServicoMapper mapper;
    private final OrcamentoRepository orcamentoRepository;

    public OrdemServicoRepositoryAdapter(OrdemServicoJpaRepository jpaRepository,
                                         HistoricoStatusJpaRepository historicoRepository,
                                         OrdemServicoMapper mapper,
                                         OrcamentoRepository orcamentoRepository) {
        this.jpaRepository = jpaRepository;
        this.historicoRepository = historicoRepository;
        this.mapper = mapper;
        this.orcamentoRepository = orcamentoRepository;
    }

    @Override
    public OrdemServico salvar(OrdemServico ordemServico) {
        OrdemServicoEntity savedEntity = jpaRepository.save(mapper.toEntity(ordemServico));
        registrarNovasTransicoes(ordemServico);
        return mapper.toDomain(savedEntity, ordemServico.getOrcamentos());
    }

    @Override
    public Optional<OrdemServico> buscarPorId(UUID id) {
        return jpaRepository.findById(id)
                .map(entity -> mapper.toDomainComItens(entity, orcamentosDa(entity.getId())));
    }

    @Override
    public Pagina<OrdemServico> listar(StatusOrdemServico status, Paginacao paginacao) {
        Page<OrdemServicoEntity> pagina;
        if (status == null) {
            // Sem filtro: fila priorizada, sem status finais; a ordenação está na própria query.
            pagina = jpaRepository.findPriorizadas(STATUS_ATIVOS, PageRequest.of(paginacao.pagina(), paginacao.tamanho()));
        } else {
            // Desempate por id mantém a ordem estável entre páginas.
            Sort ordenacao = Sort.by(Sort.Direction.ASC, "dataAbertura").and(Sort.by("id"));
            pagina = jpaRepository.findByStatus(status, PageRequest.of(paginacao.pagina(), paginacao.tamanho(), ordenacao));
        }

        // Listagem é um resumo: orçamentos não são carregados para evitar N+1 consultas.
        List<OrdemServico> ordens = pagina.getContent().stream()
                .map(entity -> mapper.toDomain(entity, List.of()))
                .toList();
        return Pagina.de(ordens, paginacao, pagina.getTotalElements());
    }

    // O id da transição é definido no domínio, então salvar a mesma OS duas vezes não duplica o registro.
    private void registrarNovasTransicoes(OrdemServico ordemServico) {
        historicoRepository.saveAll(ordemServico.getNovasTransicoes().stream()
                .map(transicao -> mapper.toEntity(ordemServico.getId(), transicao))
                .toList());
    }

    @Override
    public boolean existePorVeiculoId(UUID veiculoId) {
        return jpaRepository.existsByVeiculoId(veiculoId);
    }

    @Override
    public TempoExecucaoMedio calcularTempoExecucaoMedio() {
        HistoricoStatusJpaRepository.TempoExecucaoAgregado agregado = historicoRepository.calcularTempoExecucaoMedio();
        Duration media = agregado.getMediaSegundos() == null
                ? null
                : Duration.ofMillis(Math.round(agregado.getMediaSegundos() * 1000));
        return new TempoExecucaoMedio(media, agregado.getTotal());
    }

    private List<Orcamento> orcamentosDa(UUID ordemServicoId) {
        return orcamentoRepository.buscarPorOrdemServicoId(ordemServicoId);
    }
}
