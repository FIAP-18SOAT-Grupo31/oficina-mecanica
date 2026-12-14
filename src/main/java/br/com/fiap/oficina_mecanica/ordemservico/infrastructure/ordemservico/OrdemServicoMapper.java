package br.com.fiap.oficina_mecanica.ordemservico.infrastructure.ordemservico;

import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.Orcamento;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.ItemPecaSolicitada;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.TransicaoStatus;
import br.com.fiap.oficina_mecanica.ordemservico.infrastructure.ordemservico.entity.HistoricoStatusOrdemServicoEntity;
import br.com.fiap.oficina_mecanica.ordemservico.infrastructure.ordemservico.entity.OrdemServicoEntity;
import br.com.fiap.oficina_mecanica.ordemservico.infrastructure.ordemservico.entity.PecaSolicitadaEmbeddable;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class OrdemServicoMapper {

    public OrdemServicoEntity toEntity(OrdemServico dominio) {
        return new OrdemServicoEntity(
                dominio.getId(),
                dominio.getClienteId(),
                dominio.getVeiculoId(),
                dominio.getRelatoProblema(),
                dominio.getStatus(),
                dominio.getDataAbertura(),
                dominio.getDataConclusao(),
                dominio.getCodigoAcesso(),
                dominio.getServicosSolicitados(),
                dominio.getPecasSolicitadas().stream()
                        .map(peca -> new PecaSolicitadaEmbeddable(peca.produtoEstoqueId(), peca.quantidade()))
                        .toList()
        );
    }

    // Carrega também os itens solicitados; a listagem usa toDomain para não disparar uma consulta por OS.
    public OrdemServico toDomainComItens(OrdemServicoEntity entity, List<Orcamento> orcamentos) {
        OrdemServico ordemServico = toDomain(entity, orcamentos);
        return OrdemServico.builder()
                .id(ordemServico.getId())
                .clienteId(ordemServico.getClienteId())
                .veiculoId(ordemServico.getVeiculoId())
                .relatoProblema(ordemServico.getRelatoProblema())
                .status(ordemServico.getStatus())
                .dataAbertura(ordemServico.getDataAbertura())
                .dataConclusao(ordemServico.getDataConclusao())
                .codigoAcesso(ordemServico.getCodigoAcesso())
                .orcamentos(ordemServico.getOrcamentos())
                .servicosSolicitados(new ArrayList<>(entity.getServicosSolicitados()))
                .pecasSolicitadas(entity.getPecasSolicitadas().stream()
                        .map(peca -> new ItemPecaSolicitada(peca.getProdutoEstoqueId(), peca.getQuantidade()))
                        .collect(java.util.stream.Collectors.toCollection(ArrayList::new)))
                .build();
    }

    public OrdemServico toDomain(OrdemServicoEntity entity, List<Orcamento> orcamentos) {
        return OrdemServico.builder()
                .id(entity.getId())
                .clienteId(entity.getClienteId())
                .veiculoId(entity.getVeiculoId())
                .relatoProblema(entity.getRelatoProblema())
                .status(entity.getStatus())
                .dataAbertura(entity.getDataAbertura())
                .dataConclusao(entity.getDataConclusao())
                .codigoAcesso(entity.getCodigoAcesso())
                .orcamentos(new ArrayList<>(orcamentos))
                .build();
    }

    public HistoricoStatusOrdemServicoEntity toEntity(UUID ordemServicoId, TransicaoStatus transicao) {
        return new HistoricoStatusOrdemServicoEntity(transicao.id(), ordemServicoId, transicao.statusAnterior(),
                transicao.statusNovo(), transicao.dataTransicao());
    }
}
