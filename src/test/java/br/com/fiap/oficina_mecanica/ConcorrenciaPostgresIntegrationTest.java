package br.com.fiap.oficina_mecanica;

import br.com.fiap.oficina_mecanica.compartilhado.infrastructure.config.ContadorRequisicoes;
import br.com.fiap.oficina_mecanica.estoque.application.dto.AjustarQuantidadeInput;
import br.com.fiap.oficina_mecanica.estoque.application.dto.CriarProdutoEstoqueInput;
import br.com.fiap.oficina_mecanica.estoque.application.dto.EstoqueOutput;
import br.com.fiap.oficina_mecanica.estoque.application.usecase.BuscarProdutoEstoquePorIdUseCase;
import br.com.fiap.oficina_mecanica.estoque.application.usecase.CriarProdutoEstoqueUseCase;
import br.com.fiap.oficina_mecanica.estoque.application.usecase.RemoverEstoqueUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class ConcorrenciaPostgresIntegrationTest {

    private static final int CHAMADAS = 20;

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    private CriarProdutoEstoqueUseCase criarProduto;

    @Autowired
    private RemoverEstoqueUseCase removerEstoque;

    @Autowired
    private BuscarProdutoEstoquePorIdUseCase buscarProduto;

    @Autowired
    private ContadorRequisicoes contador;

    private int sucessosAoMesmoTempo(Callable<Boolean> chamada) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(CHAMADAS);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<Boolean>> resultados = new ArrayList<>();
            for (int i = 0; i < CHAMADAS; i++) {
                resultados.add(executor.submit(() -> {
                    largada.await();
                    return chamada.call();
                }));
            }
            largada.countDown();
            int sucessos = 0;
            for (Future<Boolean> resultado : resultados) {
                if (resultado.get(30, TimeUnit.SECONDS)) {
                    sucessos++;
                }
            }
            return sucessos;
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void baixasSimultaneasNuncaDeixamOEstoqueNegativo() throws Exception {
        int estoqueInicial = 5;
        UUID pecaId = criarProduto.execute(new CriarProdutoEstoqueInput(
                "FILTRO " + UUID.randomUUID(), new BigDecimal("10.00"), estoqueInicial)).id();

        int baixas = sucessosAoMesmoTempo(() -> {
            try {
                removerEstoque.execute(pecaId, new AjustarQuantidadeInput(1));
                return true;
            } catch (RuntimeException e) {
                return false;
            }
        });

        EstoqueOutput saldo = buscarProduto.execute(pecaId);
        assertThat(baixas).isBetween(1, estoqueInicial);
        assertThat(saldo.quantidadeDisponivel()).isEqualTo(estoqueInicial - baixas);
    }

    @Test
    void contadorDeRequisicoesNaoPerdeChamadasSimultaneas() throws Exception {
        String chave = "10.0.0.1|auth|" + UUID.randomUUID();
        long janela = 60_000;
        Set<Integer> totais = ConcurrentHashMap.newKeySet();

        sucessosAoMesmoTempo(() -> totais.add(contador.registrar(chave, janela)));

        assertThat(totais).hasSize(CHAMADAS).contains(1, CHAMADAS);
        assertThat(contador.registrar(chave, janela)).isEqualTo(CHAMADAS + 1);
    }

    @Test
    void contadorRecomecaNaJanelaSeguinteEIgnoraRelogioAtrasado() {
        String chave = "10.0.0.2|auth|" + UUID.randomUUID();
        long janela = 60_000;
        contador.registrar(chave, janela);
        contador.registrar(chave, janela);

        assertThat(contador.registrar(chave, janela * 2)).isEqualTo(1);
        assertThat(contador.registrar(chave, janela)).isEqualTo(2);
        assertThat(contador.registrar(chave, janela * 2)).isEqualTo(3);
    }
}
