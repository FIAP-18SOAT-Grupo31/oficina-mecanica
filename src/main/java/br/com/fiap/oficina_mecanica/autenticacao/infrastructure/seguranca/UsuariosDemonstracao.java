package br.com.fiap.oficina_mecanica.autenticacao.infrastructure.seguranca;

import br.com.fiap.oficina_mecanica.autenticacao.domain.Papel;
import br.com.fiap.oficina_mecanica.autenticacao.domain.Usuario;
import br.com.fiap.oficina_mecanica.autenticacao.domain.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

@Component
public class UsuariosDemonstracao implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(UsuariosDemonstracao.class);
    private static final Map<String, Papel> USUARIOS = Map.of(
            "admin", Papel.ADMIN,
            "atendente", Papel.ATENDENTE);

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final String senha;

    public UsuariosDemonstracao(UsuarioRepository repository, PasswordEncoder passwordEncoder,
                                @Value("${app.seguranca.usuarios-demo.senha:}") String senha) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.senha = senha;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (senha.isBlank()) {
            LOG.warn("DEMO_PASSWORD não definida: os usuários de demonstração não foram criados.");
            return;
        }
        USUARIOS.forEach(this::criarOuAtualizarSenha);
    }

    private void criarOuAtualizarSenha(String login, Papel papel) {
        Optional<Usuario> existente = repository.buscarPorLogin(login);
        if (existente.isPresent()) {
            atualizarSenha(existente.get());
            return;
        }
        criar(login, papel);
    }

    // sem isso, trocar a DEMO_PASSWORD não muda a senha de quem já está no banco
    private void atualizarSenha(Usuario usuario) {
        if (passwordEncoder.matches(senha, usuario.getSenhaHash())) {
            return;
        }
        repository.salvar(new Usuario(usuario.getId(), usuario.getLogin(), passwordEncoder.encode(senha),
                usuario.getPapel()));
        LOG.info("Senha do usuário de demonstração {} atualizada.", usuario.getLogin());
    }

    private void criar(String login, Papel papel) {
        try {
            repository.salvar(new Usuario(login, passwordEncoder.encode(senha), papel));
            LOG.info("Usuário de demonstração criado: {} ({}).", login, papel);
        } catch (DataIntegrityViolationException e) {
            LOG.info("Usuário de demonstração {} já criado por outra instância.", login);
        }
    }
}
