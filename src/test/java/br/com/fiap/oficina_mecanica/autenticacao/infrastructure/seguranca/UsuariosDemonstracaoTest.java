package br.com.fiap.oficina_mecanica.autenticacao.infrastructure.seguranca;

import br.com.fiap.oficina_mecanica.autenticacao.domain.Papel;
import br.com.fiap.oficina_mecanica.autenticacao.domain.Usuario;
import br.com.fiap.oficina_mecanica.autenticacao.domain.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UsuariosDemonstracaoTest {

    private final UsuarioRepository repository = mock(UsuarioRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

    private void jaExiste(String login, Papel papel) {
        when(repository.buscarPorLogin(login)).thenReturn(Optional.of(new Usuario(login, "hash-antigo", papel)));
    }

    @Test
    void criaOsUsuariosQueAindaNaoExistem() {
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(passwordEncoder.matches("senha", "hash-antigo")).thenReturn(true);
        jaExiste("admin", Papel.ADMIN);
        when(repository.buscarPorLogin("atendente")).thenReturn(Optional.empty());

        new UsuariosDemonstracao(repository, passwordEncoder, "senha").run(null);

        ArgumentCaptor<Usuario> salvo = ArgumentCaptor.forClass(Usuario.class);
        verify(repository).salvar(salvo.capture());
        assertThat(salvo.getValue().getLogin()).isEqualTo("atendente");
    }

    @Test
    void atualizaASenhaDeQuemJaExisteQuandoElaMuda() {
        when(passwordEncoder.encode("senha-nova")).thenReturn("hash-novo");
        when(passwordEncoder.matches("senha-nova", "hash-antigo")).thenReturn(false);
        jaExiste("admin", Papel.ADMIN);
        jaExiste("atendente", Papel.ATENDENTE);

        new UsuariosDemonstracao(repository, passwordEncoder, "senha-nova").run(null);

        ArgumentCaptor<Usuario> salvos = ArgumentCaptor.forClass(Usuario.class);
        verify(repository, times(2)).salvar(salvos.capture());
        assertThat(salvos.getAllValues()).allSatisfy(usuario -> assertThat(usuario.getSenhaHash()).isEqualTo("hash-novo"));
        assertThat(salvos.getAllValues()).extracting(Usuario::getPapel)
                .containsExactlyInAnyOrder(Papel.ADMIN, Papel.ATENDENTE);
    }

    @Test
    void naoCriaUsuariosSemSenhaDefinida() {
        new UsuariosDemonstracao(repository, passwordEncoder, " ").run(null);

        verify(repository, never()).salvar(any(Usuario.class));
    }

    @Test
    void sobeMesmoQuandoOutraInstanciaCriaOUsuarioAntes() {
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(repository.buscarPorLogin(anyString())).thenReturn(Optional.empty());
        when(repository.salvar(any(Usuario.class)))
                .thenThrow(new DataIntegrityViolationException("usuarios_login_key"));

        assertThatCode(() -> new UsuariosDemonstracao(repository, passwordEncoder, "senha").run(null))
                .doesNotThrowAnyException();

        verify(repository, times(2)).salvar(any(Usuario.class));
    }
}
