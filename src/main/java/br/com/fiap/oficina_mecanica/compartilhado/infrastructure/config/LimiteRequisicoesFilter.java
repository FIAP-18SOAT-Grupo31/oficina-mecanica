package br.com.fiap.oficina_mecanica.compartilhado.infrastructure.config;

import br.com.fiap.oficina_mecanica.compartilhado.infrastructure.web.EscritorErroResposta;
import br.com.fiap.oficina_mecanica.compartilhado.infrastructure.web.TipoErro;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class LimiteRequisicoesFilter extends OncePerRequestFilter {

    private static final long JANELA_MS = 60_000;
    private static final Pattern ENDERECO_IP = Pattern.compile("[0-9A-Fa-f:.]{2,45}");

    private final int limitePorMinuto;
    private final Clock relogio;
    private final EscritorErroResposta escritor;
    private final ContadorRequisicoes contador;
    private final Map<String, Long> bloqueadas = new ConcurrentHashMap<>();
    private final AtomicLong janelaAtual = new AtomicLong();

    @Autowired
    public LimiteRequisicoesFilter(@Value("${app.seguranca.limite-requisicoes.por-minuto:30}") int limitePorMinuto,
                                   EscritorErroResposta escritor, ContadorRequisicoes contador) {
        this(limitePorMinuto, Clock.systemUTC(), escritor, contador);
    }

    LimiteRequisicoesFilter(int limitePorMinuto, Clock relogio, EscritorErroResposta escritor,
                            ContadorRequisicoes contador) {
        this.limitePorMinuto = limitePorMinuto;
        this.relogio = relogio;
        this.escritor = escritor;
        this.contador = contador;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String caminho = caminho(request);
        return !(caminho.equals("/api/auth/login") || caminho.startsWith("/api/publico/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long agora = relogio.millis();
        long inicioJanela = agora - agora % JANELA_MS;
        String grupo = caminho(request).startsWith("/api/auth") ? "auth" : "publico";

        if (estourouLimite(endereco(request) + "|" + grupo, inicioJanela)) {
            long segundosRestantes = (JANELA_MS - (agora - inicioJanela)) / 1000 + 1;
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(segundosRestantes));
            escritor.escrever(response, TipoErro.MUITAS_REQUISICOES, "Muitas tentativas. Aguarde e tente novamente.");
            return;
        }
        chain.doFilter(request, response);
    }

    // quem já estourou na janela é barrado pela memória, sem nova ida ao banco
    private boolean estourouLimite(String chave, long inicioJanela) {
        if (janelaAtual.getAndSet(inicioJanela) != inicioJanela) {
            bloqueadas.values().removeIf(janela -> janela < inicioJanela);
        }
        Long janelaBloqueada = bloqueadas.get(chave);
        if (janelaBloqueada != null && janelaBloqueada == inicioJanela) {
            return true;
        }
        if (contador.registrar(chave, inicioJanela) <= limitePorMinuto) {
            return false;
        }
        bloqueadas.put(chave, inicioJanela);
        return true;
    }

    // caminho já decodificado: /api/auth/%6Cogin chega ao controller como /api/auth/login
    private static String caminho(HttpServletRequest request) {
        return UrlPathHelper.defaultInstance.getPathWithinApplication(request);
    }

    // com forward headers ligado o endereço pode vir de um cabeçalho escrito pelo cliente
    private static String endereco(HttpServletRequest request) {
        String endereco = request.getRemoteAddr();
        return endereco != null && ENDERECO_IP.matcher(endereco).matches() ? endereco : "desconhecido";
    }
}
