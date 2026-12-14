package br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto;

import br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.dto.OrcamentoOutput;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.OrdemServico;
import br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico.StatusOrdemServico;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record OrdemServicoDetalheOutput(
        UUID id,
        StatusOrdemServico status,
        String relatoProblema,
        LocalDateTime dataAbertura,
        LocalDateTime dataConclusao,
        ClienteDetalheOutput cliente,
        VeiculoDetalheOutput veiculo,
        List<OrcamentoOutput> orcamentos,
        @Schema(description = "Serviços pedidos na abertura da OS (histórico). O escopo vigente está em orcamentos.")
        List<UUID> servicosSolicitadosNaAbertura,
        @Schema(description = "Peças pedidas na abertura da OS (histórico). O escopo vigente está em orcamentos.")
        List<PecaSolicitadaInput> pecasSolicitadasNaAbertura
) {

    public static OrdemServicoDetalheOutput de(OrdemServico ordemServico, ClienteDetalheOutput cliente,
                                               VeiculoDetalheOutput veiculo, List<OrcamentoOutput> orcamentos) {
        return new OrdemServicoDetalheOutput(
                ordemServico.getId(),
                ordemServico.getStatus(),
                ordemServico.getRelatoProblema(),
                ordemServico.getDataAbertura(),
                ordemServico.getDataConclusao(),
                cliente,
                veiculo,
                orcamentos,
                ordemServico.getServicosSolicitados(),
                ordemServico.getPecasSolicitadas().stream()
                        .map(peca -> new PecaSolicitadaInput(peca.produtoEstoqueId(), peca.quantidade()))
                        .toList());
    }
}
