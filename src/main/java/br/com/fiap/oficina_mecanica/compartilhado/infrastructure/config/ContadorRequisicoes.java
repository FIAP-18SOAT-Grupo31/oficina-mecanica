package br.com.fiap.oficina_mecanica.compartilhado.infrastructure.config;

public interface ContadorRequisicoes {

    int registrar(String chave, long inicioJanela);
}
