package br.com.fiap.oficina_mecanica.ordemservico.application.ordemservico.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public record PecaSolicitadaInput(
        @NotNull(message = "O ID do produto no estoque é obrigatório.")
        UUID produtoEstoqueId,
        @NotNull(message = "A quantidade da peça é obrigatória.")
        @Positive(message = "A quantidade deve ser maior que zero.")
        Integer quantidade
) {
}
