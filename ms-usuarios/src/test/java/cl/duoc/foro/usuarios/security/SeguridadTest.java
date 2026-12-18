package cl.duoc.foro.usuarios.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;

import cl.duoc.foro.usuarios.Datos;
import cl.duoc.foro.usuarios.exception.ApiException;
import cl.duoc.foro.usuarios.model.EstadoUsuario;
import cl.duoc.foro.usuarios.model.Usuario;
import cl.duoc.foro.usuarios.repository.UsuarioRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/** Emisión y validación del token, interceptor, resolución de la sesión y permisos por rol. */
class SeguridadTest {

    private final JwtService jwt = new JwtService(Datos.SECRETO, 8);
    private UsuarioRepository usuarios;
    private AuthInterceptor interceptor;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioRepository.class);
        interceptor = new AuthInterceptor(jwt, usuarios);
    }

    // ---- JwtService ------------------------------------------------------

    @Test
    void emiteUnTokenQueLuegoSeValidaConLosDatosDelUsuario() {
        Usuario u = Datos.usuario(Datos.MODERADOR);
        LocalDateTime antes = LocalDateTime.now();

        JwtService.TokenEmitido emitido = jwt.emitir(u);

        assertThat(emitido.token()).isNotBlank();
        assertThat(emitido.expira()).isBetween(antes.plusHours(8).minusMinutes(1), antes.plusHours(8).plusMinutes(1));
        assertThat(jwt.validar(emitido.token())).isEqualTo(Datos.MODERADOR);
    }

    @Test
    void validaUnTokenCorrectoYDevuelveLaSesion() {
        assertThat(jwt.validar(Datos.token(Datos.USUARIO))).isEqualTo(Datos.USUARIO);
    }

    @Test
    void rechazaUnTokenVencido() {
        String vencido = Datos.token(Datos.ADMIN, Datos.SECRETO, new Date(System.currentTimeMillis() - 60_000));

        assertThatThrownBy(() -> jwt.validar(vencido))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("expiró")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void rechazaUnTokenFirmadoConOtraClave() {
        String otro = Datos.token(Datos.ADMIN, "otra-clave-distinta-de-al-menos-32-caracteres!!",
                new Date(System.currentTimeMillis() + 60_000));

        assertThatThrownBy(() -> jwt.validar(otro)).hasMessage("El token de sesión no es válido");
    }

    @Test
    void rechazaTextoQueNoEsTokenYUnSujetoQueNoEsNumero() {
        String sujetoRaro = Jwts.builder().subject("ana").claim("rol", "ADMINISTRADOR")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(Datos.SECRETO.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThatThrownBy(() -> jwt.validar("esto-no-es-un-jwt")).hasMessageContaining("no es válido");
        assertThatThrownBy(() -> jwt.validar("")).hasMessageContaining("no es válido");
        assertThatThrownBy(() -> jwt.validar(sujetoRaro)).hasMessageContaining("no es válido");
    }

    @Test
    void exigeUnaClaveDeAlMenos32Caracteres() {
        assertThatThrownBy(() -> new JwtService("corta", 8))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 caracteres");
    }

    // ---- AuthInterceptor -------------------------------------------------

    @Test
    void sinCabeceraDejaPasarSinSesion() {
        MockHttpServletRequest req = new MockHttpServletRequest();

        assertThat(interceptor.preHandle(req, new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(req.getAttribute(AuthInterceptor.ATRIBUTO)).isNull();

        req.addHeader("Authorization", "   ");
        assertThat(interceptor.preHandle(req, new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(req.getAttribute(AuthInterceptor.ATRIBUTO)).isNull();
        verifyNoInteractions(usuarios);
    }

    @Test
    void conTokenDejaLaSesionConLosDatosActualesDeLaBase() {
        // El token dice USUARIO, pero en la base ya lo ascendieron a MODERADOR y cambió su nombre
        Usuario actual = Datos.usuario(3L, "Diego Pérez", "diego@foro.cl", Datos.rolModerador(), EstadoUsuario.ACTIVO);
        when(usuarios.findById(3L)).thenReturn(Optional.of(actual));
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", Datos.bearer(Datos.USUARIO));

        assertThat(interceptor.preHandle(req, new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(req.getAttribute(AuthInterceptor.ATRIBUTO))
                .isEqualTo(new UsuarioSesion(3L, "Diego Pérez", "diego@foro.cl", "MODERADOR"));
    }

    @Test
    void rechazaUnaCabeceraSinBearer() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Basic abc");
        MockHttpServletResponse res = new MockHttpServletResponse();
        Object handler = new Object();

        assertThatThrownBy(() -> interceptor.preHandle(req, res, handler))
                .hasMessageContaining("Bearer <token>")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void siElUsuarioDelTokenYaNoExisteResponde401() {
        when(usuarios.findById(3L)).thenReturn(Optional.empty());
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", Datos.bearer(Datos.USUARIO));
        MockHttpServletResponse res = new MockHttpServletResponse();
        Object handler = new Object();

        assertThatThrownBy(() -> interceptor.preHandle(req, res, handler))
                .hasMessage("El usuario del token ya no existe")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void unaCuentaBloqueadaDespuesDeIniciarSesionResponde403() {
        Usuario bloqueado = Datos.usuario(Datos.USUARIO);
        bloqueado.setEstado(EstadoUsuario.BLOQUEADO);
        when(usuarios.findById(3L)).thenReturn(Optional.of(bloqueado));
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", Datos.bearer(Datos.USUARIO));
        MockHttpServletResponse res = new MockHttpServletResponse();
        Object handler = new Object();

        assertThatThrownBy(() -> interceptor.preHandle(req, res, handler))
                .hasMessage("Tu cuenta está bloqueada")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(req.getAttribute(AuthInterceptor.ATRIBUTO)).isNull();
    }

    // ---- SesionArgumentResolver -----------------------------------------

    @Test
    void resuelveSoloParametrosUsuarioSesion() throws Exception {
        SesionArgumentResolver resolver = new SesionArgumentResolver();

        assertThat(resolver.supportsParameter(parametro("conSesion"))).isTrue();
        assertThat(resolver.supportsParameter(parametro("conTexto"))).isFalse();
    }

    @Test
    void entregaLaSesionGuardadaPorElInterceptor() throws Exception {
        SesionArgumentResolver resolver = new SesionArgumentResolver();
        NativeWebRequest web = mock(NativeWebRequest.class);
        when(web.getAttribute(AuthInterceptor.ATRIBUTO, RequestAttributes.SCOPE_REQUEST)).thenReturn(Datos.USUARIO);

        assertThat(resolver.resolveArgument(parametro("conSesion"), null, web, null)).isEqualTo(Datos.USUARIO);
        assertThat(resolver.resolveArgument(parametro("conSesionOpcional"), null, web, null)).isEqualTo(Datos.USUARIO);
    }

    @Test
    void sinSesionResponde401SalvoQueSeaOpcional() throws Exception {
        SesionArgumentResolver resolver = new SesionArgumentResolver();
        NativeWebRequest web = mock(NativeWebRequest.class);
        MethodParameter obligatoria = parametro("conSesion");

        assertThatThrownBy(() -> resolver.resolveArgument(obligatoria, null, web, null))
                .hasMessageContaining("Debes iniciar sesión")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(resolver.resolveArgument(parametro("conSesionOpcional"), null, web, null)).isNull();
    }

    // ---- UsuarioSesion ---------------------------------------------------

    @Test
    void permisosSegunElRol() {
        assertThat(Datos.ADMIN.esAdministrador()).isTrue();
        assertThat(Datos.ADMIN.esStaff()).isTrue();
        assertThat(Datos.MODERADOR.esAdministrador()).isFalse();
        assertThat(Datos.MODERADOR.esStaff()).isTrue();
        assertThat(Datos.USUARIO.esAdministrador()).isFalse();
        assertThat(Datos.USUARIO.esStaff()).isFalse();
        assertThat(new UsuarioSesion(4L, "x", "x@x.cl", "EDITOR").esStaff()).isFalse();

        assertThat(Datos.USUARIO.esElMismo(3L)).isTrue();
        assertThat(Datos.USUARIO.esElMismo(9L)).isFalse();
        assertThat(Datos.USUARIO.esElMismo(null)).isFalse();
        assertThat(new UsuarioSesion(null, "x", "x@x.cl", "USUARIO").esElMismo(3L)).isFalse();
    }

    // Métodos de ejemplo para obtener MethodParameter reales
    @SuppressWarnings("unused")
    private void conSesion(UsuarioSesion s) {
    }

    @SuppressWarnings("unused")
    private void conSesionOpcional(@SesionOpcional UsuarioSesion s) {
    }

    @SuppressWarnings("unused")
    private void conTexto(String s) {
    }

    private static MethodParameter parametro(String metodo) throws NoSuchMethodException {
        Class<?> tipo = "conTexto".equals(metodo) ? String.class : UsuarioSesion.class;
        return new MethodParameter(SeguridadTest.class.getDeclaredMethod(metodo, tipo), 0);
    }
}
