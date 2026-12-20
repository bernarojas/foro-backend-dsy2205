package cl.duoc.foro.usuarios.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assumptions.assumeThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Constructor;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import cl.duoc.foro.usuarios.Datos;
import cl.duoc.foro.usuarios.dto.RecuperacionResponse;
import cl.duoc.foro.usuarios.exception.ApiException;
import cl.duoc.foro.usuarios.model.EstadoUsuario;
import cl.duoc.foro.usuarios.model.Usuario;
import cl.duoc.foro.usuarios.repository.UsuarioRepository;

/**
 * Recuperación de la contraseña en tres pasos: pedir el código, comprobarlo y restablecer.
 * BCrypt real (el código se guarda como hash) y el repositorio simulado.
 */
class RecuperacionServiceTest {

    private static final String CLAVE_ACTUAL = "clave-actual-1";
    private static final String VENCIDO = "El código venció o no se ha pedido. Pide uno nuevo.";
    private static final String INCORRECTO = "El código no es correcto. Revísalo o pide uno nuevo.";

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UsuarioRepository usuarios;
    private RecuperacionService service;
    private Usuario diego;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioRepository.class);
        service = new RecuperacionService(usuarios, encoder);
        diego = Datos.usuario(Datos.USUARIO);
        diego.setPasswordHash(encoder.encode(CLAVE_ACTUAL));
        when(usuarios.findByEmailIgnoreCase(anyString())).thenReturn(Optional.empty());
        when(usuarios.findByEmailIgnoreCase("diego@foro.cl")).thenReturn(Optional.of(diego));
    }

    // ---- Paso 1: pedir el código -----------------------------------------

    @Test
    void solicitarEntregaUnCodigoDeSeisDigitosQueVenceEn15Minutos() {
        LocalDateTime antes = LocalDateTime.now();

        RecuperacionResponse r = service.solicitar("  diego@foro.cl ");

        assertThat(r.email()).isEqualTo("diego@foro.cl");
        assertThat(r.codigo()).matches("\\d{6}");
        assertThat(r.expira()).isBetween(antes.plusMinutes(15), LocalDateTime.now().plusMinutes(15));
        assertThat(r.mensaje()).contains("Correo simulado").contains("diego@foro.cl");
    }

    @Test
    void solicitarConUnCorreoSinCuentaResponde404() {
        assertThatThrownBy(() -> service.solicitar("nadie@foro.cl"))
                .hasMessage("No hay ninguna cuenta registrada con ese correo")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unaCuentaBloqueadaNoPuedeRecuperarLaClave() {
        diego.setEstado(EstadoUsuario.BLOQUEADO);

        assertThatThrownBy(() -> service.solicitar("diego@foro.cl"))
                .hasMessageContaining("bloqueada")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    // ---- Paso 2: comprobar el código -------------------------------------

    @Test
    void verificarNoGastaElCodigoYNoDistingueMayusculasNiEspacios() {
        String codigo = service.solicitar("diego@foro.cl").codigo();

        assertThatCode(() -> service.verificar("  DIEGO@foro.cl ", " " + codigo + " ")).doesNotThrowAnyException();
        assertThatCode(() -> service.verificar("diego@foro.cl", codigo)).doesNotThrowAnyException();
    }

    @Test
    void verificarSinHaberPedidoCodigoResponde400() {
        assertThatThrownBy(() -> service.verificar("diego@foro.cl", "123456"))
                .hasMessage(VENCIDO)
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void unCodigoVencidoYaNoSirveYSeBorra() throws Exception {
        String codigo = service.solicitar("diego@foro.cl").codigo();
        vencerCodigo("diego@foro.cl");

        assertThatThrownBy(() -> service.verificar("diego@foro.cl", codigo)).hasMessage(VENCIDO);
        assertThat(pendientes()).doesNotContainKey("diego@foro.cl");
    }

    @Test
    void alQuintoIntentoFallidoElCodigoSeAnula() {
        String codigo = service.solicitar("diego@foro.cl").codigo();

        for (int i = 1; i <= 4; i++) {
            assertThatThrownBy(() -> service.verificar("diego@foro.cl", "000000")).hasMessage(INCORRECTO);
        }
        assertThatThrownBy(() -> service.verificar("diego@foro.cl", "000000"))
                .hasMessage("Demasiados intentos fallidos. Pide un código nuevo.");
        // Ni siquiera el código correcto sirve ya
        assertThatThrownBy(() -> service.verificar("diego@foro.cl", codigo)).hasMessage(VENCIDO);
    }

    @Test
    void losIntentosFallidosNoImpidenUsarElCodigoCorrectoAntesDelLimite() {
        String codigo = service.solicitar("diego@foro.cl").codigo();
        for (int i = 1; i <= 4; i++) {
            assertThatThrownBy(() -> service.verificar("diego@foro.cl", "000000")).hasMessage(INCORRECTO);
        }

        assertThatCode(() -> service.verificar("diego@foro.cl", codigo)).doesNotThrowAnyException();
    }

    @Test
    void pedirOtroCodigoReemplazaAlAnterior() {
        String primero = service.solicitar("diego@foro.cl").codigo();
        String segundo = service.solicitar("diego@foro.cl").codigo();
        assumeThat(segundo).isNotEqualTo(primero);

        assertThatThrownBy(() -> service.verificar("diego@foro.cl", primero)).hasMessage(INCORRECTO);
        assertThatCode(() -> service.verificar("diego@foro.cl", segundo)).doesNotThrowAnyException();
    }

    // ---- Paso 3: restablecer ---------------------------------------------

    @Test
    void restablecerGuardaElHashDeLaClaveNuevaYGastaElCodigo() {
        String codigo = service.solicitar("diego@foro.cl").codigo();

        service.restablecer("diego@foro.cl", codigo, "clave-nueva-22");

        assertThat(encoder.matches("clave-nueva-22", diego.getPasswordHash())).isTrue();
        assertThat(encoder.matches(CLAVE_ACTUAL, diego.getPasswordHash())).isFalse();
        assertThatThrownBy(() -> service.verificar("diego@foro.cl", codigo)).hasMessage(VENCIDO);
    }

    @Test
    void laClaveNuevaDebeSerDistintaDeLaAnteriorYElCodigoSigueVigente() {
        String codigo = service.solicitar("diego@foro.cl").codigo();
        String hashAnterior = diego.getPasswordHash();

        assertThatThrownBy(() -> service.restablecer("diego@foro.cl", codigo, CLAVE_ACTUAL))
                .hasMessage("La contraseña nueva debe ser distinta de la anterior")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(diego.getPasswordHash()).isEqualTo(hashAnterior);
        assertThatCode(() -> service.verificar("diego@foro.cl", codigo)).doesNotThrowAnyException();
    }

    @Test
    void restablecerConUnCodigoIncorrectoNoCambiaLaClave() {
        service.solicitar("diego@foro.cl");
        String hashAnterior = diego.getPasswordHash();

        assertThatThrownBy(() -> service.restablecer("diego@foro.cl", "000000", "clave-nueva-22"))
                .hasMessage(INCORRECTO);
        assertThat(diego.getPasswordHash()).isEqualTo(hashAnterior);
    }

    @Test
    void siBloqueanLaCuentaDespuesDePedirElCodigoNoSePuedeRestablecer() {
        String codigo = service.solicitar("diego@foro.cl").codigo();
        diego.setEstado(EstadoUsuario.BLOQUEADO);

        assertThatThrownBy(() -> service.restablecer("diego@foro.cl", codigo, "clave-nueva-22"))
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(usuarios, never()).save(diego);
    }

    // ---- Apoyo -----------------------------------------------------------

    @SuppressWarnings("unchecked")
    private Map<String, Object> pendientes() {
        return (Map<String, Object>) ReflectionTestUtils.getField(service, "pendientes");
    }

    /** Reemplaza el código guardado por uno igual pero que venció hace un minuto. */
    private void vencerCodigo(String email) throws Exception {
        Object pendiente = pendientes().get(email);
        Constructor<?> constructor = pendiente.getClass()
                .getDeclaredConstructor(String.class, LocalDateTime.class, int.class);
        constructor.setAccessible(true);
        Object vencido = constructor.newInstance(ReflectionTestUtils.getField(pendiente, "hash"),
                LocalDateTime.now().minusMinutes(1), 0);
        pendientes().put(email, vencido);
    }
}
