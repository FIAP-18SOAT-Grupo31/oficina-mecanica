package br.com.fiap.oficina_mecanica.ordemservico.domain.ordemservico;

public enum StatusOrdemServico {
    RECEBIDA("Recebemos o seu veículo e a ordem de serviço foi aberta."),
    EM_DIAGNOSTICO("Nossa equipe está avaliando o seu veículo."),
    AGUARDANDO_APROVACAO("O orçamento está pronto e aguarda a sua aprovação."),
    APROVADA("Orçamento aprovado. O serviço será iniciado em breve."),
    RECUSADA("O orçamento foi recusado e a ordem de serviço foi encerrada."),
    EM_EXECUCAO("O serviço está sendo executado no seu veículo."),
    FINALIZADA("Serviço concluído. Seu veículo está pronto para retirada."),
    ENTREGUE("Veículo entregue. Obrigado pela preferência!"),
    CANCELADA("A ordem de serviço foi cancelada.");

    private final String descricao;

    StatusOrdemServico(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
