package br.com.fiap.oficina_mecanica.ordemservico.application.orcamento.usecase;

import br.com.fiap.oficina_mecanica.compartilhado.domain.exception.RegraNegocioException;

public class OrcamentoExpiradoException extends RegraNegocioException {

    public OrcamentoExpiradoException() {
        super("O orçamento está expirado e não pode ser aprovado.");
    }
}
