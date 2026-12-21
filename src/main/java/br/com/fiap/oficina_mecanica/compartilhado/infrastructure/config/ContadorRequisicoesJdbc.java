package br.com.fiap.oficina_mecanica.compartilhado.infrastructure.config;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ContadorRequisicoesJdbc implements ContadorRequisicoes {

    private static final String INCREMENTAR = "update limite_requisicoes "
            + "set total = case when janela_inicio = ? then total + 1 else 1 end, janela_inicio = ? where chave = ?";
    private static final String INSERIR = "insert into limite_requisicoes (chave, janela_inicio, total) values (?, ?, 1)";
    private static final String CONSULTAR = "select total from limite_requisicoes where chave = ?";
    private static final String LIMPAR = "delete from limite_requisicoes where janela_inicio < ?";

    private final JdbcTemplate jdbc;

    public ContadorRequisicoesJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int registrar(String chave, long inicioJanela) {
        if (jdbc.update(INCREMENTAR, inicioJanela, inicioJanela, chave) == 0) {
            inserir(chave, inicioJanela);
        }
        Integer total = jdbc.queryForObject(CONSULTAR, Integer.class, chave);
        return total == null ? 1 : total;
    }

    private void inserir(String chave, long inicioJanela) {
        jdbc.update(LIMPAR, inicioJanela);
        try {
            jdbc.update(INSERIR, chave, inicioJanela);
        } catch (DuplicateKeyException e) {
            jdbc.update(INCREMENTAR, inicioJanela, inicioJanela, chave);
        }
    }
}
