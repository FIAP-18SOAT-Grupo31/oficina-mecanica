package br.com.fiap.oficina_mecanica.ordemservico;

import br.com.fiap.oficina_mecanica.estoque.domain.ProdutoEstoqueRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrcamentoEstoqueIntegrationTest {

    private static final String THREAD_RESERVA = "reserva-concorrente-";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoSpyBean
    private ProdutoEstoqueRepository estoqueRepository;

    private UUID clienteId;
    private UUID veiculoId;
    private String documento;
    private UUID servicoId;
    private UUID filtroId;
    private UUID pastilhaId;

    private RequestPostProcessor jwtAtendente() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ATENDENTE"));
    }

    @BeforeEach
    void prepararDados() {
        clienteId = UUID.randomUUID();
        veiculoId = UUID.randomUUID();
        documento = cpfAleatorio();
        jdbc.update("INSERT INTO clientes (id, nome, documento, email, telefone, rua, numero, bairro, cidade, cep, estado) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                clienteId, "Cliente estoque", documento, "cliente@email.com", "11987654321", "Rua A", "1", "Centro", "São Paulo", "01001000", "SP");
        jdbc.update("INSERT INTO veiculos (id, cliente_id, placa, marca, modelo, ano) VALUES (?, ?, ?, ?, ?, ?)",
                veiculoId, clienteId, placaAleatoria(), "Fiat", "Argo", 2022);
        servicoId = UUID.randomUUID();
        jdbc.update("INSERT INTO servicos (id, nome, valor_mao_de_obra) VALUES (?, ?, ?)",
                servicoId, "Revisão " + servicoId, 200);
        filtroId = cadastrarPeca("Filtro", 10, "40.00");
        pastilhaId = cadastrarPeca("Pastilha", 5, "100.00");
    }

    private static String cpfAleatorio() {
        int[] digitos = new int[11];
        for (int i = 0; i < 9; i++) {
            digitos[i] = ThreadLocalRandom.current().nextInt(10);
        }
        digitos[9] = digitoVerificadorCpf(digitos, 9);
        digitos[10] = digitoVerificadorCpf(digitos, 10);
        StringBuilder cpf = new StringBuilder();
        for (int digito : digitos) {
            cpf.append(digito);
        }
        return cpf.toString();
    }

    private static int digitoVerificadorCpf(int[] digitos, int quantidade) {
        int soma = 0;
        for (int i = 0; i < quantidade; i++) {
            soma += digitos[i] * (quantidade + 1 - i);
        }
        int resto = 11 - (soma % 11);
        return resto > 9 ? 0 : resto;
    }

    private static String placaAleatoria() {
        ThreadLocalRandom aleatorio = ThreadLocalRandom.current();
        return "" + (char) ('A' + aleatorio.nextInt(26)) + (char) ('A' + aleatorio.nextInt(26))
                + (char) ('A' + aleatorio.nextInt(26)) + aleatorio.nextInt(10) + (char) ('A' + aleatorio.nextInt(26))
                + aleatorio.nextInt(10) + aleatorio.nextInt(10);
    }

    private UUID cadastrarPeca(String nome, int disponivel, String valorUnitario) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO produtos_estoque (id, nome_peca, quantidade_disponivel, quantidade_reservada, valor_unitario) "
                + "VALUES (?, ?, ?, 0, ?)", id, nome + " " + id, disponivel, new BigDecimal(valorUnitario));
        return id;
    }

    private void assertSaldo(UUID pecaId, int disponivelEsperado, int reservadaEsperada) {
        Map<String, Object> saldo = jdbc.queryForMap(
                "SELECT quantidade_disponivel, quantidade_reservada FROM produtos_estoque WHERE id = ?", pecaId);
        assertThat(((Number) saldo.get("quantidade_disponivel")).intValue()).as("disponível").isEqualTo(disponivelEsperado);
        assertThat(((Number) saldo.get("quantidade_reservada")).intValue()).as("reservada").isEqualTo(reservadaEsperada);
    }

    private String abrirOrdemEmDiagnostico() throws Exception {
        String resposta = mvc.perform(post("/api/ordens-servico").with(jwtAtendente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteId\":\"" + clienteId + "\",\"veiculoId\":\"" + veiculoId
                                + "\",\"relatoProblema\":\"Freio fazendo barulho ao parar\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String ordemServicoId = JsonPath.read(resposta, "$.ordemServicoId");
        mvc.perform(patch("/api/ordens-servico/" + ordemServicoId + "/iniciar-diagnostico").with(jwtAtendente()))
                .andExpect(status().isNoContent());
        return ordemServicoId;
    }

    private String corpoOrcamento(String ordemServicoId, String pecas) {
        return "{\"ordemServicoId\":\"" + ordemServicoId + "\",\"dataValidade\":\"2099-12-31T23:59:59\","
                + "\"servicos\":[{\"catalogoServicoId\":\"" + servicoId + "\"}],\"pecas\":[" + pecas + "]}";
    }

    private String peca(UUID pecaId, int quantidade) {
        return "{\"produtoEstoqueId\":\"" + pecaId + "\",\"quantidade\":" + quantidade + "}";
    }

    private String gerarOrcamentoComFiltroEPastilha() throws Exception {
        String ordemServicoId = abrirOrdemEmDiagnostico();
        String resposta = mvc.perform(post("/api/orcamentos").with(jwtAtendente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoOrcamento(ordemServicoId, peca(filtroId, 3) + "," + peca(pastilhaId, 2))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.id");
    }

    @Test
    void gerarOrcamentoReservaAsPecasNoEstoque() throws Exception {
        gerarOrcamentoComFiltroEPastilha();

        assertSaldo(filtroId, 7, 3);
        assertSaldo(pastilhaId, 3, 2);
    }

    @Test
    void aprovarSemCorpoDaBaixaDefinitivaEmTodasAsPecas() throws Exception {
        String orcamentoId = gerarOrcamentoComFiltroEPastilha();

        mvc.perform(patch("/api/orcamentos/" + orcamentoId + "/aprovar").with(jwtAtendente()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADO"));

        assertSaldo(filtroId, 7, 0);
        assertSaldo(pastilhaId, 3, 0);
    }

    @Test
    void aprovarComListasDeRecusaVaziasDaBaixaDefinitivaEmTodasAsPecas() throws Exception {
        String orcamentoId = gerarOrcamentoComFiltroEPastilha();

        mvc.perform(patch("/api/orcamentos/" + orcamentoId + "/aprovar").with(jwtAtendente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"servicosRecusados\":[],\"pecasRecusadas\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADO"))
                .andExpect(jsonPath("$.valorTotal").value(520.00));

        assertSaldo(filtroId, 7, 0);
        assertSaldo(pastilhaId, 3, 0);
    }

    @Test
    void clienteAprovaParcialmenteRecusandoUmaPecaQueVoltaAoDisponivel() throws Exception {
        String orcamentoId = gerarOrcamentoComFiltroEPastilha();
        String ordemServicoId = jdbc.queryForObject("SELECT ordem_servico_id FROM orcamentos WHERE id = ?",
                String.class, UUID.fromString(orcamentoId));
        String codigoAcesso = jdbc.queryForObject("SELECT codigo_acesso FROM ordens_servico WHERE id = ?",
                String.class, UUID.fromString(ordemServicoId));

        mvc.perform(post("/api/publico/orcamentos/" + orcamentoId + "/aprovar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpf\":\"" + documento + "\",\"codigoAcesso\":\"" + codigoAcesso
                                + "\",\"pecasRecusadas\":[\"" + pastilhaId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADO_PARCIALMENTE"))
                .andExpect(jsonPath("$.pecas.length()").value(1))
                .andExpect(jsonPath("$.valorTotal").value(320.00));

        assertSaldo(filtroId, 7, 0);
        assertSaldo(pastilhaId, 5, 0);
    }

    @Test
    void rejeitarDevolveTodaAReservaAoDisponivel() throws Exception {
        String orcamentoId = gerarOrcamentoComFiltroEPastilha();

        mvc.perform(patch("/api/orcamentos/" + orcamentoId + "/rejeitar").with(jwtAtendente()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJEITADO"));

        assertSaldo(filtroId, 10, 0);
        assertSaldo(pastilhaId, 5, 0);
    }

    @Test
    void recusarPecaQueNaoPertenceAoOrcamentoVolta422SemMexerNoEstoque() throws Exception {
        String orcamentoId = gerarOrcamentoComFiltroEPastilha();

        mvc.perform(patch("/api/orcamentos/" + orcamentoId + "/aprovar").with(jwtAtendente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pecasRecusadas\":[\"" + UUID.randomUUID() + "\"]}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.erro").value("Violação de Regra de Negócio"));

        String statusOrcamento = jdbc.queryForObject("SELECT status FROM orcamentos WHERE id = ?",
                String.class, UUID.fromString(orcamentoId));
        assertThat(statusOrcamento).isEqualTo("PENDENTE");
        assertSaldo(filtroId, 7, 3);
        assertSaldo(pastilhaId, 3, 2);
    }

    private String codigoAcessoDoOrcamento(String orcamentoId) {
        return jdbc.queryForObject("SELECT os.codigo_acesso FROM ordens_servico os "
                + "JOIN orcamentos o ON o.ordem_servico_id = os.id WHERE o.id = ?", String.class, UUID.fromString(orcamentoId));
    }

    private int transicoesDaOrdem(String orcamentoId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM historico_status_ordem_servico h "
                + "JOIN orcamentos o ON o.ordem_servico_id = h.ordem_servico_id WHERE o.id = ?", Integer.class, UUID.fromString(orcamentoId));
    }

    private ResultActions aprovarPeloCliente(String orcamentoId, String recusas) throws Exception {
        return mvc.perform(post("/api/publico/orcamentos/" + orcamentoId + "/aprovar")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cpf\":\"" + documento + "\",\"codigoAcesso\":\"" + codigoAcessoDoOrcamento(orcamentoId) + "\""
                        + recusas + "}"));
    }

    private ResultActions rejeitarPeloCliente(String orcamentoId) throws Exception {
        return mvc.perform(post("/api/publico/orcamentos/" + orcamentoId + "/rejeitar")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cpf\":\"" + documento + "\",\"codigoAcesso\":\"" + codigoAcessoDoOrcamento(orcamentoId) + "\"}"));
    }

    @Test
    void clienteReenviandoAMesmaAprovacaoParcialRecebe200ComOEstadoAtualSemMexerNoEstoque() throws Exception {
        String orcamentoId = gerarOrcamentoComFiltroEPastilha();
        String recusaPastilha = ",\"pecasRecusadas\":[\"" + pastilhaId + "\"]";
        aprovarPeloCliente(orcamentoId, recusaPastilha).andExpect(status().isOk());
        int transicoes = transicoesDaOrdem(orcamentoId);

        aprovarPeloCliente(orcamentoId, recusaPastilha)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APROVADO_PARCIALMENTE"))
                .andExpect(jsonPath("$.pecas.length()").value(1))
                .andExpect(jsonPath("$.valorTotal").value(320.00));

        assertThat(transicoesDaOrdem(orcamentoId)).isEqualTo(transicoes);
        assertSaldo(filtroId, 7, 0);
        assertSaldo(pastilhaId, 5, 0);
    }

    @Test
    void aprovarComSelecaoDiferenteDaJaRegistradaVolta409() throws Exception {
        String orcamentoId = gerarOrcamentoComFiltroEPastilha();
        aprovarPeloCliente(orcamentoId, ",\"pecasRecusadas\":[\"" + pastilhaId + "\"]").andExpect(status().isOk());

        aprovarPeloCliente(orcamentoId, ",\"pecasRecusadas\":[\"" + filtroId + "\"]")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value("Conflito de Dados"));
        mvc.perform(patch("/api/orcamentos/" + orcamentoId + "/aprovar").with(jwtAtendente()))
                .andExpect(status().isConflict());

        assertSaldo(filtroId, 7, 0);
        assertSaldo(pastilhaId, 5, 0);
    }

    @Test
    void reenviarARejeicaoVolta200EAprovarDepoisVolta409() throws Exception {
        String orcamentoId = gerarOrcamentoComFiltroEPastilha();
        mvc.perform(patch("/api/orcamentos/" + orcamentoId + "/rejeitar").with(jwtAtendente()))
                .andExpect(status().isOk());
        int transicoes = transicoesDaOrdem(orcamentoId);

        rejeitarPeloCliente(orcamentoId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJEITADO"));
        mvc.perform(patch("/api/orcamentos/" + orcamentoId + "/aprovar").with(jwtAtendente()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value(
                        "O orçamento já foi rejeitado e a aprovação enviada é diferente da decisão registrada."));

        assertThat(transicoesDaOrdem(orcamentoId)).isEqualTo(transicoes);
        assertSaldo(filtroId, 10, 0);
        assertSaldo(pastilhaId, 5, 0);
    }

    @Test
    void rejeitarOQueFoiAprovadoVolta409SemDevolverAsPecas() throws Exception {
        String orcamentoId = gerarOrcamentoComFiltroEPastilha();
        aprovarPeloCliente(orcamentoId, "").andExpect(status().isOk());

        rejeitarPeloCliente(orcamentoId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("O orçamento já foi aprovado e não pode ser rejeitado."));

        String statusOrcamento = jdbc.queryForObject("SELECT status FROM orcamentos WHERE id = ?",
                String.class, UUID.fromString(orcamentoId));
        assertThat(statusOrcamento).isEqualTo("APROVADO");
        assertSaldo(filtroId, 7, 0);
        assertSaldo(pastilhaId, 3, 0);
    }

    @Test
    void reenviarAAprovacaoDeOrcamentoExpiradoContinuaVoltando422() throws Exception {
        String orcamentoId = gerarOrcamentoComFiltroEPastilha();
        jdbc.update("UPDATE orcamentos SET data_validade = ? WHERE id = ?",
                Timestamp.valueOf("2020-01-01 00:00:00"), UUID.fromString(orcamentoId));
        mvc.perform(patch("/api/orcamentos/" + orcamentoId + "/aprovar").with(jwtAtendente()))
                .andExpect(status().is(422));
        int transicoes = transicoesDaOrdem(orcamentoId);

        mvc.perform(patch("/api/orcamentos/" + orcamentoId + "/aprovar").with(jwtAtendente()))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.mensagem").value("O orçamento está expirado e não pode ser aprovado."));

        assertThat(transicoesDaOrdem(orcamentoId)).isEqualTo(transicoes);
        assertSaldo(filtroId, 10, 0);
        assertSaldo(pastilhaId, 5, 0);
    }

    @Test
    void reservasSimultaneasDaMesmaPecaDeixamUmaPassarEAOutraVolta409() throws Exception {
        String primeiraOrdem = abrirOrdemEmDiagnostico();
        String segundaOrdem = abrirOrdemEmDiagnostico();
        CountDownLatch leiturasFeitas = new CountDownLatch(2);
        CountDownLatch primeiraConcluida = new CountDownLatch(1);

        doAnswer(invocacao -> {
            Object lido = invocacao.callRealMethod();
            String thread = Thread.currentThread().getName();
            if (thread.startsWith(THREAD_RESERVA)) {
                leiturasFeitas.countDown();
                assertThat(leiturasFeitas.await(10, TimeUnit.SECONDS)).isTrue();
                if (thread.equals(THREAD_RESERVA + 2)) {
                    assertThat(primeiraConcluida.await(10, TimeUnit.SECONDS)).isTrue();
                }
            }
            return lido;
        }).when(estoqueRepository).buscarPorId(filtroId);

        FutureTask<MvcResult> primeira = new FutureTask<>(() -> {
            try {
                return reservarFiltro(primeiraOrdem);
            } finally {
                primeiraConcluida.countDown();
            }
        });
        FutureTask<MvcResult> segunda = new FutureTask<>(() -> reservarFiltro(segundaOrdem));
        new Thread(primeira, THREAD_RESERVA + 1).start();
        new Thread(segunda, THREAD_RESERVA + 2).start();

        MvcResult resultadoPrimeira = primeira.get(30, TimeUnit.SECONDS);
        MvcResult resultadoSegunda = segunda.get(30, TimeUnit.SECONDS);

        assertThat(resultadoPrimeira.getResponse().getStatus()).isEqualTo(201);
        assertThat(resultadoSegunda.getResponse().getStatus()).isEqualTo(409);
        assertThat(resultadoSegunda.getResponse().getContentAsString()).contains("Conflito de Dados");
        assertSaldo(filtroId, 6, 4);
        Integer orcamentosDaSegunda = jdbc.queryForObject("SELECT COUNT(*) FROM orcamentos WHERE ordem_servico_id = ?",
                Integer.class, UUID.fromString(segundaOrdem));
        assertThat(orcamentosDaSegunda).isZero();
    }

    private MvcResult reservarFiltro(String ordemServicoId) throws Exception {
        return mvc.perform(post("/api/orcamentos").with(jwtAtendente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoOrcamento(ordemServicoId, peca(filtroId, 4))))
                .andReturn();
    }
}
