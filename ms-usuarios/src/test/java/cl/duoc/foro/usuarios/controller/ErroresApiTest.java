package cl.duoc.foro.usuarios.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Date;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;

import cl.duoc.foro.usuarios.Datos;

/** Todas las respuestas de error salen como JSON con la misma forma (GlobalExceptionHandler). */
class ErroresApiTest extends ApiWebTest {

    @Test
    void tokenInvalidoVencidoOCabeceraMalFormadaResponde401() throws Exception {
        String vencido = Datos.token(Datos.ADMIN, Datos.SECRETO, new Date(System.currentTimeMillis() - 60_000));

        mvc.perform(get("/api/usuarios").header(AUTH, "Bearer token-falso"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("El token de sesión no es válido"));
        mvc.perform(get("/api/usuarios").header(AUTH, "Bearer " + vencido))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje", containsString("expiró")));
        mvc.perform(get("/api/usuarios").header(AUTH, "Token abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje", containsString("Bearer <token>")));
        verifyNoInteractions(usuarios);
    }

    @Test
    void laRespuestaDeErrorTraeFechaStatusErrorMensajeYRuta() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.fecha").exists())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.ruta").value("/api/auth/me"))
                .andExpect(jsonPath("$.campos").doesNotExist());
    }

    @Test
    void jsonMalFormadoResponde400() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{email"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("no es un JSON válido")));
        verifyNoInteractions(auth);
    }

    @Test
    void parametroConValorNoValidoResponde400() throws Exception {
        mvc.perform(get("/api/roles/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El parámetro \"id\" tiene un valor no válido"));
        mvc.perform(get("/api/usuarios").param("estado", "BORRADO").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El parámetro \"estado\" tiene un valor no válido"));
    }

    @Test
    void rutaInexistenteResponde404() throws Exception {
        mvc.perform(get("/api/no-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("La ruta no existe"));
    }

    @Test
    void metodoNoPermitidoResponde405() throws Exception {
        mvc.perform(post("/api/roles/4").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.mensaje").value("El método POST no está permitido en esta ruta"));
    }

    @Test
    void restriccionDeLaBaseResponde409() throws Exception {
        // Por ejemplo, dos registros con el mismo correo al mismo tiempo: lo frena el UNIQUE de la tabla
        when(usuarios.crear(any(), any()))
                .thenThrow(new DataIntegrityViolationException("UK", new RuntimeException("ORA-00001")));

        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Diego\",\"email\":\"diego@foro.cl\",\"password\":\"clave-segura-1\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("La operación viola una restricción de la base de datos"));
    }

    @Test
    void errorInesperadoResponde500SinDetalles() throws Exception {
        when(usuarios.resumenPorRol(any())).thenThrow(new IllegalStateException("detalle interno"));

        mvc.perform(get("/api/usuarios/resumen-roles").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.mensaje").value("Ocurrió un error inesperado"))
                .andExpect(jsonPath("$.mensaje", org.hamcrest.Matchers.not(containsString("detalle interno"))));
        verify(usuarios).resumenPorRol(Datos.ADMIN);
    }
}
