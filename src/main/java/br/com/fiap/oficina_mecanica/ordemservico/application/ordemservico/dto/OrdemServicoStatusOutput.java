package br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto;

import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.StatusOrdemServico;

import java.util.UUID;

public record OrdemServicoStatusOutput(UUID id, StatusOrdemServico status, String descricao) {

    public static OrdemServicoStatusOutput de(OrdemServico ordemServico) {
        return new OrdemServicoStatusOutput(
                ordemServico.getId(), ordemServico.getStatus(), ordemServico.getStatus().getDescricao());
    }
}
