package br.com.fiap.oficina_mecanica.autenticacao.infrastructure.seguranca;

import br.com.fiap.oficina_mecanica.autenticacao.domain.Usuario;
import br.com.fiap.oficina_mecanica.autenticacao.domain.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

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

    @Test
    void criaOsUsuariosQueAindaNaoExistem() {
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(repository.existePorLogin("admin")).thenReturn(true);
        when(repository.existePorLogin("atendente")).thenReturn(false);

        new UsuariosDemonstracao(repository, passwordEncoder, "senha").run(null);

        verify(repository, times(1)).salvar(any(Usuario.class));
    }

    @Test
    void naoCriaUsuariosSemSenhaDefinida() {
        new UsuariosDemonstracao(repository, passwordEncoder, " ").run(null);

        verify(repository, never()).salvar(any(Usuario.class));
    }

    @Test
    void sobeMesmoQuandoOutraInstanciaCriaOUsuarioAntes() {
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(repository.existePorLogin(anyString())).thenReturn(false);
        when(repository.salvar(any(Usuario.class)))
                .thenThrow(new DataIntegrityViolationException("usuarios_login_key"));

        assertThatCode(() -> new UsuariosDemonstracao(repository, passwordEncoder, "senha").run(null))
                .doesNotThrowAnyException();

        verify(repository, times(2)).salvar(any(Usuario.class));
    }
}
