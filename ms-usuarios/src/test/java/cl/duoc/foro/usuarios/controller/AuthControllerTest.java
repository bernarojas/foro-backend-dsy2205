package cl.duoc.foro.usuarios.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import cl.duoc.foro.usuarios.Datos;
import cl.duoc.foro.usuarios.dto.LoginRequest;
import cl.duoc.foro.usuarios.dto.LoginResponse;
import cl.duoc.foro.usuarios.dto.RecuperacionResponse;
import cl.duoc.foro.usuarios.dto.UsuarioResponse;
import cl.duoc.foro.usuarios.exception.ApiException;

/** Endpoints de /api/auth: login, sesión actual y los tres pasos para recuperar la clave. */
class AuthControllerTest extends ApiWebTest {

    private final UsuarioResponse diego = UsuarioResponse.de(Datos.usuario(Datos.USUARIO));

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder req, String cuerpo) {
        return req.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    // ---- Login -----------------------------------------------------------

    @Test
    void loginEntregaElTokenYLosDatosDelUsuario() throws Exception {
        when(auth.login(new LoginRequest("diego@foro.cl", "clave-secreta-1")))
                .thenReturn(new LoginResponse("tok.en.jwt", "Bearer", LocalDateTime.of(2026, 12, 18, 20, 0), diego));

        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"diego@foro.cl\",\"password\":\"clave-secreta-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("tok.en.jwt"))
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expira").exists())
                .andExpect(jsonPath("$.usuario.rol").value("USUARIO"))
                .andExpect(jsonPath("$.usuario.passwordHash").doesNotExist());
    }

    @Test
    void loginConDatosInvalidosResponde400PorCampo() throws Exception {
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"no-es-correo\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Hay datos inválidos en la solicitud"))
                .andExpect(jsonPath("$.campos.email").value("El correo no tiene un formato válido"))
                .andExpect(jsonPath("$.campos.password").value("La clave es obligatoria"));
        verifyNoInteractions(auth);
    }

    @Test
    void loginConClaveIncorrectaResponde401() throws Exception {
        when(auth.login(new LoginRequest("diego@foro.cl", "mala")))
                .thenThrow(ApiException.noAutenticado("Correo o clave incorrectos"));

        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"diego@foro.cl\",\"password\":\"mala\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Correo o clave incorrectos"))
                .andExpect(jsonPath("$.campos").doesNotExist());
    }

    // ---- Sesión actual ---------------------------------------------------

    @Test
    void meDevuelveLaCuentaDeLaSesion() throws Exception {
        when(usuarios.obtener(3L, Datos.USUARIO)).thenReturn(diego);

        mvc.perform(get("/api/auth/me").header(AUTH, Datos.bearer(Datos.USUARIO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.email").value("diego@foro.cl"));
    }

    @Test
    void meSinTokenResponde401() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje", containsString("Debes iniciar sesión")));
        verifyNoInteractions(usuarios);
    }

    // ---- Recuperar la contraseña -----------------------------------------

    @Test
    void recuperarEntregaElCorreoSimulado() throws Exception {
        when(recuperacion.solicitar("diego@foro.cl")).thenReturn(new RecuperacionResponse("diego@foro.cl", "123456",
                LocalDateTime.of(2026, 12, 18, 12, 15), "Correo simulado"));

        mvc.perform(json(post("/api/auth/recuperar"), "{\"email\":\"diego@foro.cl\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("123456"))
                .andExpect(jsonPath("$.mensaje").value("Correo simulado"));
    }

    @Test
    void recuperarSinCorreoResponde400() throws Exception {
        mvc.perform(json(post("/api/auth/recuperar"), "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.email").value("El correo es obligatorio"));
        verifyNoInteractions(recuperacion);
    }

    @Test
    void verificarCodigoCorrectoResponde204() throws Exception {
        mvc.perform(json(post("/api/auth/verificar-codigo"), "{\"email\":\"diego@foro.cl\",\"codigo\":\"123456\"}"))
                .andExpect(status().isNoContent());
        verify(recuperacion).verificar("diego@foro.cl", "123456");
    }

    @Test
    void verificarSinCodigoOConFormatoMaloResponde400() throws Exception {
        mvc.perform(json(post("/api/auth/verificar-codigo"), "{\"email\":\"diego@foro.cl\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El código es obligatorio"));
        mvc.perform(json(post("/api/auth/verificar-codigo"), "{\"email\":\"diego@foro.cl\",\"codigo\":\"12ab\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.codigo").value("El código tiene 6 dígitos"));
        verifyNoInteractions(recuperacion);
    }

    @Test
    void verificarUnCodigoIncorrectoDevuelveElMensajeDelServicio() throws Exception {
        doThrow(ApiException.solicitudInvalida("El código no es correcto. Revísalo o pide uno nuevo."))
                .when(recuperacion).verificar("diego@foro.cl", "000000");

        mvc.perform(json(post("/api/auth/verificar-codigo"), "{\"email\":\"diego@foro.cl\",\"codigo\":\"000000\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("no es correcto")));
    }

    @Test
    void restablecerConTodoCorrectoResponde204() throws Exception {
        mvc.perform(json(post("/api/auth/restablecer"),
                        "{\"email\":\"diego@foro.cl\",\"codigo\":\"123456\",\"password\":\"clave-nueva-22\"}"))
                .andExpect(status().isNoContent());
        verify(recuperacion).restablecer("diego@foro.cl", "123456", "clave-nueva-22");
    }

    @Test
    void restablecerExigeCodigoYClaveNueva() throws Exception {
        mvc.perform(json(post("/api/auth/restablecer"), "{\"email\":\"diego@foro.cl\",\"password\":\"clave-nueva-22\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El código es obligatorio"));
        mvc.perform(json(post("/api/auth/restablecer"), "{\"email\":\"diego@foro.cl\",\"codigo\":\"123456\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La clave nueva es obligatoria"));
        mvc.perform(json(post("/api/auth/restablecer"),
                        "{\"email\":\"diego@foro.cl\",\"codigo\":\"123456\",\"password\":\"        \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La clave nueva es obligatoria"));
        mvc.perform(json(post("/api/auth/restablecer"),
                        "{\"email\":\"diego@foro.cl\",\"codigo\":\"123456\",\"password\":\"corta\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.password").value("La clave debe tener entre 8 y 60 caracteres"));
        verifyNoInteractions(recuperacion);
    }
}
