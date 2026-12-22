package br.com.fiap.oficina_mecanica.compartilhado.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.atomic.AtomicLong;

@Component
public class ContadorRequisicoesJdbc implements ContadorRequisicoes {

    private static final Logger LOG = LoggerFactory.getLogger(ContadorRequisicoesJdbc.class);

    // janela mais antiga que a gravada conta na gravada: o relógio das réplicas pode não bater
    private static final String INCREMENTAR = "update limite_requisicoes "
            + "set total = case when janela_inicio >= ? then total + 1 else 1 end, "
            + "janela_inicio = case when janela_inicio >= ? then janela_inicio else ? end where chave = ?";
    private static final String INSERIR = "insert into limite_requisicoes (chave, janela_inicio, total) "
            + "values (?, ?, 0) on conflict do nothing";
    private static final String CONSULTAR = "select total from limite_requisicoes where chave = ?";
    private static final String LIMPAR = "delete from limite_requisicoes where janela_inicio < ?";
    private static final long SOBRA_MS = 300_000;

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transacao;
    private final AtomicLong ultimaLimpeza = new AtomicLong();

    public ContadorRequisicoesJdbc(JdbcTemplate jdbc, PlatformTransactionManager gerenciador) {
        this.jdbc = jdbc;
        this.transacao = new TransactionTemplate(gerenciador);
    }

    @Override
    public int registrar(String chave, long inicioJanela) {
        // o update segura a linha até o commit, então o select lê o total desta chamada
        Integer total = transacao.execute(status -> {
            if (incrementar(chave, inicioJanela) == 0) {
                jdbc.update(INSERIR, chave, inicioJanela);
                incrementar(chave, inicioJanela);
            }
            return jdbc.queryForObject(CONSULTAR, Integer.class, chave);
        });
        limparJanelasAntigas(inicioJanela);
        return total == null ? 1 : total;
    }

    private int incrementar(String chave, long inicioJanela) {
        return jdbc.update(INCREMENTAR, inicioJanela, inicioJanela, inicioJanela, chave);
    }

    private void limparJanelasAntigas(long inicioJanela) {
        long anterior = ultimaLimpeza.get();
        if (inicioJanela <= anterior || !ultimaLimpeza.compareAndSet(anterior, inicioJanela)) {
            return;
        }
        try {
            jdbc.update(LIMPAR, inicioJanela - SOBRA_MS);
        } catch (DataAccessException e) {
            LOG.debug("Limpeza do contador de requisições adiada.", e);
        }
    }
}
