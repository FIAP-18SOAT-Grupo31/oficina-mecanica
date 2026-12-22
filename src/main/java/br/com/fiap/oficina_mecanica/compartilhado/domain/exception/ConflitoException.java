package br.com.fiap.oficina_mecanica.compartilhado.domain.exception;

public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
