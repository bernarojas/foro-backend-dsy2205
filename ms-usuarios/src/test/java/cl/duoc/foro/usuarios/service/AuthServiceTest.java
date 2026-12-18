package cl.duoc.foro.usuarios.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import cl.duoc.foro.usuarios.Datos;
import cl.duoc.foro.usuarios.dto.LoginRequest;
import cl.duoc.foro.usuarios.dto.LoginResponse;
import cl.duoc.foro.usuarios.exception.ApiException;
import cl.duoc.foro.usuarios.model.EstadoUsuario;
import cl.duoc.foro.usuarios.model.Usuario;
import cl.duoc.foro.usuarios.repository.UsuarioRepository;
import cl.duoc.foro.usuarios.security.JwtService;

/** Inicio de sesión: BCrypt y JwtService reales, el repositorio simulado. */
class AuthServiceTest {

    /** Costo bajo para que las pruebas sean rápidas; el algoritmo es el mismo. */
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final JwtService jwt = new JwtService(Datos.SECRETO, 8);
    private UsuarioRepository usuarios;
    private AuthService service;
    private Usuario diego;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioRepository.class);
        service = new AuthService(usuarios, encoder, jwt);
        diego = Datos.usuario(Datos.USUARIO);
        diego.setPasswordHash(encoder.encode("clave-secreta-1"));
        when(usuarios.findByEmailIgnoreCase("Diego@Foro.cl")).thenReturn(Optional.of(diego));
    }

    @Test
    void conCorreoYClaveCorrectosEntregaUnTokenValido() {
        LocalDateTime antes = LocalDateTime.now();

        LoginResponse r = service.login(new LoginRequest("  Diego@Foro.cl  ", "clave-secreta-1"));

        assertThat(r.tipo()).isEqualTo("Bearer");
        assertThat(r.expira()).isAfter(antes.plusHours(7));
        assertThat(r.usuario().id()).isEqualTo(3L);
        assertThat(r.usuario().rol()).isEqualTo("USUARIO");
        assertThat(jwt.validar(r.token())).isEqualTo(Datos.USUARIO);
    }

    @Test
    void conClaveIncorrectaResponde401() {
        LoginRequest req = new LoginRequest("Diego@Foro.cl", "otra-clave");

        assertThatThrownBy(() -> service.login(req))
                .isInstanceOf(ApiException.class)
                .hasMessage("Correo o clave incorrectos")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void conCorreoInexistenteRespondeElMismoMensaje() {
        when(usuarios.findByEmailIgnoreCase("nadie@foro.cl")).thenReturn(Optional.empty());
        LoginRequest req = new LoginRequest("nadie@foro.cl", "clave-secreta-1");

        assertThatThrownBy(() -> service.login(req))
                .hasMessage("Correo o clave incorrectos")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void unaCuentaBloqueadaNoPuedeIniciarSesion() {
        diego.setEstado(EstadoUsuario.BLOQUEADO);
        LoginRequest req = new LoginRequest("Diego@Foro.cl", "clave-secreta-1");

        assertThatThrownBy(() -> service.login(req))
                .hasMessageContaining("Tu cuenta está bloqueada")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void unaCuentaBloqueadaConClaveMalaNoRevelaQueEstaBloqueada() {
        diego.setEstado(EstadoUsuario.BLOQUEADO);
        LoginRequest req = new LoginRequest("Diego@Foro.cl", "otra-clave");

        assertThatThrownBy(() -> service.login(req)).hasMessage("Correo o clave incorrectos");
    }
}
