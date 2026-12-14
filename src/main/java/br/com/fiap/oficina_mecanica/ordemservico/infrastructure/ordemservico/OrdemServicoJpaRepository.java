package br.com.fiap.oficina_mecanica.ordemservico.infrastructure.ordemservico;

import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.StatusOrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.infrastructure.ordemservico.entity.OrdemServicoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.UUID;

@Repository
public interface OrdemServicoJpaRepository extends JpaRepository<OrdemServicoEntity, UUID> {
    Page<OrdemServicoEntity> findByStatus(StatusOrdemServico status, Pageable pageable);

    @Query(value = "select o from OrdemServicoEntity o where o.status in :statuses order by "
            + "case o.status when 'EM_EXECUCAO' then 0 when 'APROVADA' then 1 when 'AGUARDANDO_APROVACAO' then 2 "
            + "when 'EM_DIAGNOSTICO' then 3 when 'RECEBIDA' then 4 else 5 end, o.dataAbertura asc, o.id asc",
            countQuery = "select count(o) from OrdemServicoEntity o where o.status in :statuses")
    Page<OrdemServicoEntity> findPriorizadas(@Param("statuses") Collection<StatusOrdemServico> statuses, Pageable pageable);

    boolean existsByVeiculoId(UUID veiculoId);
}
