package br.com.fiap.oficina_mecanica.ordemservico.infrastructure.orcamento;

import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.ItemPeca;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.ItemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento.Orcamento;
import br.com.fiap.oficina_mecanica.ordemservico.infrastructure.orcamento.entity.ItemPecaEntity;
import br.com.fiap.oficina_mecanica.ordemservico.infrastructure.orcamento.entity.ItemServicoEntity;
import br.com.fiap.oficina_mecanica.ordemservico.infrastructure.orcamento.entity.OrcamentoEntity;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Component
public class OrcamentoMapper {

    public OrcamentoEntity toEntity(Orcamento dominio) {
        OrcamentoEntity entity = new OrcamentoEntity(
                dominio.getId(),
                dominio.getOrdemServicoId(),
                dominio.calcularValorTotal(),
                dominio.getStatus(),
                dominio.getDataCriacao(),
                dominio.getDataValidade(),
                dominio.getVersao()
        );

        List<ItemServicoEntity> servicosEntity = Stream.concat(
                        dominio.getServicos().stream().map(s -> toServicoEntity(s, false)),
                        dominio.getServicosRecusados().stream().map(s -> toServicoEntity(s, true)))
                .toList();
        entity.setServicos(new ArrayList<>(servicosEntity));

        List<ItemPecaEntity> pecasEntity = Stream.concat(
                        dominio.getPecas().stream().map(p -> toPecaEntity(p, false)),
                        dominio.getPecasRecusadas().stream().map(p -> toPecaEntity(p, true)))
                .toList();
        entity.setPecas(new ArrayList<>(pecasEntity));

        return entity;
    }

    public Orcamento toDomain(OrcamentoEntity entity) {
        return new Orcamento(
                entity.getId(),
                entity.getOrdemServicoId(),
                entity.getDataCriacao(),
                entity.getDataValidade(),
                entity.getStatus(),
                servicos(entity, false),
                pecas(entity, false),
                servicos(entity, true),
                pecas(entity, true),
                entity.getVersao()
        );
    }

    private List<ItemServico> servicos(OrcamentoEntity entity, boolean recusados) {
        return entity.getServicos().stream()
                .filter(s -> s.isRecusado() == recusados)
                .map(this::toServicoDomain)
                .toList();
    }

    private List<ItemPeca> pecas(OrcamentoEntity entity, boolean recusadas) {
        return entity.getPecas().stream()
                .filter(p -> p.isRecusado() == recusadas)
                .map(this::toPecaDomain)
                .toList();
    }

    private ItemServicoEntity toServicoEntity(ItemServico servico, boolean recusado) {
        return new ItemServicoEntity(servico.catalogoServicoId(), servico.descricao(), servico.valorMaoDeObra(), recusado, servico.origem());
    }

    private ItemPecaEntity toPecaEntity(ItemPeca peca, boolean recusada) {
        return new ItemPecaEntity(peca.produtoEstoqueId(), peca.nomePeca(), peca.quantidade(), peca.valorUnitario(), recusada, peca.origem());
    }

    private ItemServico toServicoDomain(ItemServicoEntity entity) {
        return new ItemServico(entity.getCatalogoServicoId(), entity.getDescricao(), entity.getValorMaoDeObra(), entity.getOrigem());
    }

    private ItemPeca toPecaDomain(ItemPecaEntity entity) {
        return new ItemPeca(entity.getProdutoEstoqueId(), entity.getNomePeca(), entity.getQuantidade(), entity.getValorUnitario(), entity.getOrigem());
    }
}
