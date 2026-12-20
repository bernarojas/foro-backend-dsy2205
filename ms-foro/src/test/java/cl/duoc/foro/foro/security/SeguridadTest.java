package cl.duoc.foro.foro.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Date;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;

import cl.duoc.foro.foro.Datos;
import cl.duoc.foro.foro.exception.ApiException;

/** Token JWT, interceptor, resolución del usuario de la sesión y permisos por rol. */
class SeguridadTest {

    private final JwtService jwt = new JwtService(Datos.SECRETO);

    // ---- JwtService ------------------------------------------------------

    @Test
    void validaUnTokenCorrectoYDevuelveLaSesion() {
        UsuarioSesion s = jwt.validar(Datos.token(Datos.MODERADOR));

        assertThat(s).isEqualTo(Datos.MODERADOR);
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

        assertThatThrownBy(() -> jwt.validar(otro))
                .isInstanceOf(ApiException.class)
                .hasMessage("El token de sesión no es válido");
    }

    @Test
    void rechazaTextoQueNoEsToken() {
        assertThatThrownBy(() -> jwt.validar("esto-no-es-un-jwt")).hasMessageContaining("no es válido");
        assertThatThrownBy(() -> jwt.validar("")).hasMessageContaining("no es válido");
        assertThatThrownBy(() -> jwt.validar(null)).hasMessageContaining("no es válido");
    }

    @Test
    void exigeUnaClaveDeAlMenos32Caracteres() {
        assertThatThrownBy(() -> new JwtService("corta"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 caracteres");
    }

    // ---- AuthInterceptor -------------------------------------------------

    @Test
    void sinCabeceraDejaPasarSinSesion() {
        AuthInterceptor interceptor = new AuthInterceptor(jwt);
        MockHttpServletRequest req = new MockHttpServletRequest();

        assertThat(interceptor.preHandle(req, new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(req.getAttribute(AuthInterceptor.ATRIBUTO)).isNull();

        req.addHeader("Authorization", "   ");
        assertThat(interceptor.preHandle(req, new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(req.getAttribute(AuthInterceptor.ATRIBUTO)).isNull();
    }

    @Test
    void conTokenDejaLaSesionEnLaSolicitud() {
        AuthInterceptor interceptor = new AuthInterceptor(jwt);
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", Datos.bearer(Datos.ADMIN));

        assertThat(interceptor.preHandle(req, new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(req.getAttribute(AuthInterceptor.ATRIBUTO)).isEqualTo(Datos.ADMIN);
    }

    @Test
    void rechazaUnaCabeceraSinBearer() {
        AuthInterceptor interceptor = new AuthInterceptor(jwt);
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Basic abc");

        MockHttpServletResponse res = new MockHttpServletResponse();
        Object handler = new Object();
        assertThatThrownBy(() -> interceptor.preHandle(req, res, handler))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Bearer <token>");
    }

    // ---- SesionArgumentResolver -----------------------------------------

    @Test
    void resuelveSoloParametrosUsuarioSesion() throws Exception {
        SesionArgumentResolver resolver = new SesionArgumentResolver();

        assertThat(resolver.supportsParameter(parametro("conSesion"))).isTrue();
        assertThat(resolver.supportsParameter(parametro("conSesionOpcional"))).isTrue();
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
                .isInstanceOf(ApiException.class)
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
