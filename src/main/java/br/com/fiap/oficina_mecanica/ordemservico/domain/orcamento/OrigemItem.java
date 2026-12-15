package br.com.fiap.oficina_mecanica.ordemservico.domain.orcamento;

public enum OrigemItem {
    // Já estava no pedido feito na abertura da OS.
    SOLICITADO,
    // Incluído pelo atendente ao gerar o orçamento, depois do diagnóstico.
    DIAGNOSTICO
}
