package cl.duoc.foro.foro.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import cl.duoc.foro.foro.Datos;
import cl.duoc.foro.foro.dto.ComentarioRequest;
import cl.duoc.foro.foro.dto.ComentarioResponse;
import cl.duoc.foro.foro.dto.MiComentarioResponse;
import cl.duoc.foro.foro.exception.ApiException;
import cl.duoc.foro.foro.model.EstadoPublicacion;
import cl.duoc.foro.foro.security.JwtService;
import cl.duoc.foro.foro.service.ComentarioService;

/** Endpoints de un comentario por su id con MockMvc. El servicio se simula. */
@WebMvcTest(controllers = ComentarioController.class)
@Import(JwtService.class)
class ComentarioControllerTest {

    private static final String AUTH = "Authorization";
    private static final String RUTA = "/api/comentarios";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private ComentarioService service;

    private final ComentarioResponse comentario =
            ComentarioResponse.de(Datos.comentario(1L, EstadoPublicacion.PUBLICADO));

    @Test
    void misComentariosUsaElIdDelTokenYTraeElTituloDelTema() throws Exception {
        when(service.delAutor(4L)).thenReturn(List.of(
                MiComentarioResponse.de(Datos.comentario(2L, EstadoPublicacion.BANEADO))));

        mvc.perform(get(RUTA + "/mios").header(AUTH, Datos.bearer(Datos.OTRA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].temaTitulo").value("Tema 5"))
                .andExpect(jsonPath("$[0].estado").value("BANEADO"));
    }

    @Test
    void misComentariosSinSesionResponde401() throws Exception {
        mvc.perform(get(RUTA + "/mios"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void verUnComentarioEsPublico() throws Exception {
        when(service.obtener(1L, null)).thenReturn(comentario);

        mvc.perform(get(RUTA + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido").value("Comentario 1"))
                .andExpect(jsonPath("$.fechaCreacion").value("2026-11-02T11:30:00"));
    }

    @Test
    void verUnComentarioConSesionPasaElUsuario() throws Exception {
        when(service.obtener(1L, Datos.ADMIN)).thenReturn(comentario);

        mvc.perform(get(RUTA + "/1").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isOk());
        verify(service).obtener(1L, Datos.ADMIN);
    }

    @Test
    void unComentarioBaneadoParaElPublicoResponde404() throws Exception {
        when(service.obtener(2L, null)).thenThrow(ApiException.noEncontrado("No existe el comentario con id 2"));

        mvc.perform(get(RUTA + "/2"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("No existe el comentario con id 2"));
    }

    @Test
    void elAutorModificaSuComentario() throws Exception {
        when(service.actualizar(1L, new ComentarioRequest("Corregido"), Datos.OTRA)).thenReturn(comentario);

        mvc.perform(put(RUTA + "/1").header(AUTH, Datos.bearer(Datos.OTRA))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contenido\":\"Corregido\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void modificarConContenidoInvalidoResponde400() throws Exception {
        mvc.perform(put(RUTA + "/1").header(AUTH, Datos.bearer(Datos.OTRA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"" + "x".repeat(2001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.contenido").value("El comentario no puede superar 2000 caracteres"));
        verifyNoInteractions(service);
    }

    @Test
    void modificarUnComentarioAjenoResponde403() throws Exception {
        when(service.actualizar(1L, new ComentarioRequest("Cambio"), Datos.MODERADOR))
                .thenThrow(ApiException.prohibido("Solo el autor puede modificar el comentario"));

        mvc.perform(put(RUTA + "/1").header(AUTH, Datos.bearer(Datos.MODERADOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contenido\":\"Cambio\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Solo el autor puede modificar el comentario"));
    }

    @Test
    void eliminarResponde204() throws Exception {
        mvc.perform(delete(RUTA + "/1").header(AUTH, Datos.bearer(Datos.MODERADOR)))
                .andExpect(status().isNoContent());
        verify(service).eliminar(1L, Datos.MODERADOR);
    }

    @Test
    void eliminarSinPermisoOSinSesionSeRechaza() throws Exception {
        doThrow(ApiException.prohibido("Solo el autor, un MODERADOR o un ADMINISTRADOR puede eliminar el comentario"))
                .when(service).eliminar(1L, Datos.AJENO);

        mvc.perform(delete(RUTA + "/1").header(AUTH, Datos.bearer(Datos.AJENO)))
                .andExpect(status().isForbidden());
        mvc.perform(delete(RUTA + "/1"))
                .andExpect(status().isUnauthorized());
    }
}
