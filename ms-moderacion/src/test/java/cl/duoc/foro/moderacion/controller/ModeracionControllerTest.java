package cl.duoc.foro.moderacion.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import cl.duoc.foro.moderacion.Datos;
import cl.duoc.foro.moderacion.dto.BanearRequest;
import cl.duoc.foro.moderacion.dto.ModeracionResponse;
import cl.duoc.foro.moderacion.dto.PublicacionResponse;
import cl.duoc.foro.moderacion.dto.RestaurarRequest;
import cl.duoc.foro.moderacion.dto.ResumenResponse;
import cl.duoc.foro.moderacion.exception.ApiException;
import cl.duoc.foro.moderacion.model.AccionModeracion;
import cl.duoc.foro.moderacion.model.EstadoPublicacion;
import cl.duoc.foro.moderacion.model.TipoPublicacion;
import cl.duoc.foro.moderacion.security.JwtService;
import cl.duoc.foro.moderacion.service.ModeracionService;

/**
 * Endpoints REST de ms-moderacion con MockMvc: rutas, JSON, códigos HTTP, token y
 * validaciones. El servicio se simula; el token se valida con el JwtService real.
 */
@WebMvcTest(controllers = {ModeracionController.class, EstadoController.class})
@Import(JwtService.class)
class ModeracionControllerTest {

    private static final String AUTH = "Authorization";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private ModeracionService service;

    private final PublicacionResponse tema = PublicacionResponse.de(Datos.tema(7L, EstadoPublicacion.BANEADO));
    private final PublicacionResponse comentario =
            PublicacionResponse.de(Datos.comentario(3L, EstadoPublicacion.PUBLICADO));

    @Test
    void estadoEsPublico() throws Exception {
        mvc.perform(get("/api/estado"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servicio").value("ms-moderacion"))
                .andExpect(jsonPath("$.hora").exists());
    }

    @Test
    void listaTemasConFiltros() throws Exception {
        when(service.listar(TipoPublicacion.TEMA, EstadoPublicacion.BANEADO, "java", Datos.MODERADOR))
                .thenReturn(List.of(tema));

        mvc.perform(get("/api/moderacion/temas").param("estado", "BANEADO").param("texto", "java")
                        .header(AUTH, Datos.bearer(Datos.MODERADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("TEMA"))
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].categoria").value("Programación"))
                .andExpect(jsonPath("$[0].temaId").doesNotExist());
    }

    @Test
    void listaComentarios() throws Exception {
        when(service.listar(TipoPublicacion.COMENTARIO, null, null, Datos.ADMIN)).thenReturn(List.of(comentario));

        mvc.perform(get("/api/moderacion/comentarios").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("COMENTARIO"))
                .andExpect(jsonPath("$[0].temaTitulo").value("Tema 5"));
    }

    @Test
    void baneaTemaYComentarioConMotivo() throws Exception {
        when(service.banear(TipoPublicacion.TEMA, 7L, new BanearRequest("spam"), Datos.MODERADOR)).thenReturn(tema);
        when(service.banear(TipoPublicacion.COMENTARIO, 3L, new BanearRequest("spam"), Datos.MODERADOR))
                .thenReturn(comentario);

        mvc.perform(put("/api/moderacion/temas/7/banear").header(AUTH, Datos.bearer(Datos.MODERADOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"spam\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("BANEADO"));
        mvc.perform(put("/api/moderacion/comentarios/3/banear").header(AUTH, Datos.bearer(Datos.MODERADOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"spam\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3));
    }

    @Test
    void restauraConYSinCuerpo() throws Exception {
        when(service.restaurar(eq(TipoPublicacion.TEMA), eq(7L), isNull(), eq(Datos.ADMIN))).thenReturn(tema);
        when(service.restaurar(TipoPublicacion.COMENTARIO, 3L, new RestaurarRequest("ok"), Datos.ADMIN))
                .thenReturn(comentario);

        mvc.perform(put("/api/moderacion/temas/7/restaurar").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isOk());
        mvc.perform(put("/api/moderacion/comentarios/3/restaurar").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"ok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PUBLICADO"));
    }

    @Test
    void historialYResumen() throws Exception {
        when(service.historial(TipoPublicacion.TEMA, AccionModeracion.BANEAR, 2L, 7L, Datos.ADMIN))
                .thenReturn(List.of(new ModeracionResponse(1L, TipoPublicacion.TEMA, 7L, AccionModeracion.BANEAR,
                        "spam", 2L, "Mario Mod", LocalDateTime.of(2026, 11, 20, 9, 0))));
        when(service.resumen(Datos.ADMIN)).thenReturn(new ResumenResponse(
                new ResumenResponse.ConteoEstados(6, 1, 7), new ResumenResponse.ConteoEstados(8, 0, 8), 1,
                List.of(new ResumenResponse.AccionesModerador(2L, "Mario Mod", 1, 0, 1))));

        mvc.perform(get("/api/moderacion/historial").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .param("tipo", "TEMA").param("accion", "BANEAR")
                        .param("moderadorId", "2").param("publicacionId", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motivo").value("spam"))
                .andExpect(jsonPath("$[0].moderadorNombre").value("Mario Mod"));
        mvc.perform(get("/api/moderacion/resumen").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temas.baneados").value(1))
                .andExpect(jsonPath("$.moderadores[0].total").value(1));
    }

    // ---- Errores en JSON --------------------------------------------------

    @Test
    void sinTokenResponde401() throws Exception {
        mvc.perform(get("/api/moderacion/temas"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensaje", containsString("Debes iniciar sesión")))
                .andExpect(jsonPath("$.ruta").value("/api/moderacion/temas"));
        verifyNoInteractions(service);
    }

    @Test
    void tokenInvalidoOCabeceraMalFormadaResponde401() throws Exception {
        mvc.perform(get("/api/moderacion/temas").header(AUTH, "Bearer token-falso"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("El token de sesión no es válido"));
        mvc.perform(get("/api/moderacion/temas").header(AUTH, "Token abc"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elRolSinPermisoResponde403() throws Exception {
        when(service.resumen(Datos.USUARIO)).thenThrow(ApiException.prohibido("Solo un ADMINISTRADOR o un MODERADOR"));

        mvc.perform(get("/api/moderacion/resumen").header(AUTH, Datos.bearer(Datos.USUARIO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void banearSinMotivoResponde400ConElCampo() throws Exception {
        mvc.perform(put("/api/moderacion/temas/7/banear").header(AUTH, Datos.bearer(Datos.MODERADOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.motivo").value("El motivo es obligatorio"));
        mvc.perform(put("/api/moderacion/temas/7/banear").header(AUTH, Datos.bearer(Datos.MODERADOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"" + "x".repeat(301) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.motivo").value("El motivo no puede superar 300 caracteres"));
    }

    @Test
    void jsonMalFormadoResponde400() throws Exception {
        mvc.perform(put("/api/moderacion/temas/7/banear").header(AUTH, Datos.bearer(Datos.MODERADOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{motivo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("no es un JSON válido")));
    }

    @Test
    void parametroConValorNoValidoResponde400() throws Exception {
        mvc.perform(get("/api/moderacion/temas").param("estado", "BORRADO")
                        .header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El parámetro \"estado\" tiene un valor no válido"));
    }

    @Test
    void publicacionInexistenteResponde404() throws Exception {
        when(service.banear(any(), eq(99L), any(), any())).thenThrow(ApiException.noEncontrado("No existe el tema"));

        mvc.perform(put("/api/moderacion/temas/99/banear").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"spam\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("No existe el tema"));
    }

    @Test
    void rutaInexistenteResponde404() throws Exception {
        mvc.perform(get("/api/no-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("La ruta no existe"));
    }

    @Test
    void metodoNoPermitidoResponde405() throws Exception {
        mvc.perform(post("/api/moderacion/resumen").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.mensaje").value("El método POST no está permitido en esta ruta"));
    }

    @Test
    void restriccionDeLaBaseResponde409() throws Exception {
        when(service.restaurar(any(), any(), any(), any()))
                .thenThrow(new DataIntegrityViolationException("FK", new RuntimeException("ORA-02292")));

        mvc.perform(put("/api/moderacion/temas/7/restaurar").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("La operación viola una restricción de la base de datos"));
    }

    @Test
    void errorInesperadoResponde500SinDetalles() throws Exception {
        when(service.resumen(any())).thenThrow(new IllegalStateException("detalle interno"));

        mvc.perform(get("/api/moderacion/resumen").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.mensaje").value("Ocurrió un error inesperado"));
        verify(service).resumen(Datos.ADMIN);
    }
}
