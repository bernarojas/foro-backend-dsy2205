package cl.duoc.foro.foro.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import cl.duoc.foro.foro.dto.TemaActualizarRequest;
import cl.duoc.foro.foro.dto.TemaDetalleResponse;
import cl.duoc.foro.foro.dto.TemaRequest;
import cl.duoc.foro.foro.dto.TemaResumenResponse;
import cl.duoc.foro.foro.exception.ApiException;
import cl.duoc.foro.foro.model.EstadoPublicacion;
import cl.duoc.foro.foro.model.Tema;
import cl.duoc.foro.foro.security.JwtService;
import cl.duoc.foro.foro.service.ComentarioService;
import cl.duoc.foro.foro.service.TemaService;

/**
 * Endpoints de los temas y de los comentarios de cada tema con MockMvc. Los servicios se
 * simulan; el token se valida con el JwtService real.
 */
@WebMvcTest(controllers = TemaController.class)
@Import(JwtService.class)
class TemaControllerTest {

    private static final String AUTH = "Authorization";
    private static final String RUTA = "/api/temas";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private TemaService temas;

    @MockBean
    private ComentarioService comentarios;

    private final Tema tema = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
    private final TemaResumenResponse resumen = TemaResumenResponse.de(tema, 2, Datos.FECHA_COMENTARIO);
    private final ComentarioResponse comentario =
            ComentarioResponse.de(Datos.comentario(1L, tema, EstadoPublicacion.PUBLICADO));
    private final TemaDetalleResponse detalle = TemaDetalleResponse.de(tema, List.of(comentario));

    // ---- Búsqueda pública ------------------------------------------------

    @Test
    void buscarEsPublicoYPasaLosFiltros() throws Exception {
        when(temas.buscar("java", 10L, 3L)).thenReturn(List.of(resumen));

        mvc.perform(get(RUTA).param("texto", "java").param("categoriaId", "10").param("autorId", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].extracto").value("Contenido del tema 5"))
                .andExpect(jsonPath("$[0].categoria").value("Programación"))
                .andExpect(jsonPath("$[0].cantidadComentarios").value(2))
                .andExpect(jsonPath("$[0].ultimaActividad").value("2026-11-02T11:30:00"));
    }

    @Test
    void buscarSinFiltros() throws Exception {
        when(temas.buscar(null, null, null)).thenReturn(List.of());

        mvc.perform(get(RUTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        verify(temas).buscar(null, null, null);
    }

    @Test
    void masComentadosUsaElLimitePorDefecto5() throws Exception {
        when(temas.masComentados(anyInt())).thenReturn(List.of(resumen));

        mvc.perform(get(RUTA + "/mas-comentados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].titulo").value("Tema 5"));
        mvc.perform(get(RUTA + "/mas-comentados").param("limite", "10"))
                .andExpect(status().isOk());

        verify(temas).masComentados(5);
        verify(temas).masComentados(10);
    }

    @Test
    void masComentadosFueraDeRangoResponde400() throws Exception {
        when(temas.masComentados(50)).thenThrow(ApiException.solicitudInvalida("El límite debe estar entre 1 y 20"));

        mvc.perform(get(RUTA + "/mas-comentados").param("limite", "50"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El límite debe estar entre 1 y 20"));
    }

    @Test
    void parametroDeTipoInvalidoResponde400() throws Exception {
        mvc.perform(get(RUTA).param("categoriaId", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El parámetro \"categoriaId\" tiene un valor no válido"));
        mvc.perform(get(RUTA + "/mas-comentados").param("limite", "muchos"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El parámetro \"limite\" tiene un valor no válido"));
        verifyNoInteractions(temas);
    }

    // ---- Mis temas -------------------------------------------------------

    @Test
    void misTemasUsaElIdDelToken() throws Exception {
        when(temas.delAutor(3L)).thenReturn(List.of(resumen));

        mvc.perform(get(RUTA + "/mios").header(AUTH, Datos.bearer(Datos.USUARIO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].autorId").value(3));
    }

    @Test
    void misTemasSinSesionResponde401() throws Exception {
        mvc.perform(get(RUTA + "/mios"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.ruta").value("/api/temas/mios"));
        verifyNoInteractions(temas);
    }

    // ---- Ver un tema -----------------------------------------------------

    @Test
    void verUnTemaSinSesionPasaLaSesionNula() throws Exception {
        when(temas.obtener(5L, null)).thenReturn(detalle);

        mvc.perform(get(RUTA + "/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Tema 5"))
                .andExpect(jsonPath("$.estado").value("PUBLICADO"))
                .andExpect(jsonPath("$.cantidadComentarios").value(1))
                .andExpect(jsonPath("$.comentarios[0].autorNombre").value("Valentina"));
    }

    @Test
    void verUnTemaConSesionPasaElUsuario() throws Exception {
        when(temas.obtener(7L, Datos.MODERADOR))
                .thenReturn(TemaDetalleResponse.de(Datos.tema(7L, EstadoPublicacion.BANEADO), List.of()));

        mvc.perform(get(RUTA + "/7").header(AUTH, Datos.bearer(Datos.MODERADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("BANEADO"));
    }

    @Test
    void unTemaBaneadoParaElPublicoResponde404() throws Exception {
        when(temas.obtener(7L, null)).thenThrow(ApiException.noEncontrado("No existe el tema con id 7"));

        mvc.perform(get(RUTA + "/7"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("No existe el tema con id 7"));
    }

    // ---- Publicar, modificar y eliminar ----------------------------------

    @Test
    void publicarResponde201ConLaUbicacion() throws Exception {
        when(temas.crear(new TemaRequest(10L, "Mi primer tema", "Hola a todos"), Datos.USUARIO)).thenReturn(detalle);

        mvc.perform(post(RUTA).header(AUTH, Datos.bearer(Datos.USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoriaId\":10,\"titulo\":\"Mi primer tema\",\"contenido\":\"Hola a todos\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/temas/5"))
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void publicarSinSesionResponde401() throws Exception {
        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoriaId\":10,\"titulo\":\"Mi primer tema\",\"contenido\":\"Hola\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(temas);
    }

    @Test
    void publicarConDatosInvalidosResponde400ConCadaCampo() throws Exception {
        mvc.perform(post(RUTA).header(AUTH, Datos.bearer(Datos.USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"abc\",\"contenido\":\"" + "c".repeat(4001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.categoriaId").value("La categoría es obligatoria"))
                .andExpect(jsonPath("$.campos.titulo").value("El título debe tener entre 5 y 150 caracteres"))
                .andExpect(jsonPath("$.campos.contenido").value("El contenido no puede superar 4000 caracteres"));
        mvc.perform(post(RUTA).header(AUTH, Datos.bearer(Datos.USUARIO))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"categoriaId\":10,\"titulo\":\"Título ok\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.contenido").value("El contenido es obligatorio"));
        verifyNoInteractions(temas);
    }

    @Test
    void modificarEnviaSoloLoQueViene() throws Exception {
        when(temas.actualizar(5L, new TemaActualizarRequest(null, "Título nuevo", null), Datos.USUARIO))
                .thenReturn(detalle);

        mvc.perform(put(RUTA + "/5").header(AUTH, Datos.bearer(Datos.USUARIO))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"titulo\":\"Título nuevo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void modificarConTituloCortoResponde400() throws Exception {
        mvc.perform(put(RUTA + "/5").header(AUTH, Datos.bearer(Datos.USUARIO))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"titulo\":\"abc\",\"contenido\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.titulo").value("El título debe tener entre 5 y 150 caracteres"))
                .andExpect(jsonPath("$.campos.contenido").value("El contenido debe tener entre 1 y 4000 caracteres"));
        verifyNoInteractions(temas);
    }

    @Test
    void modificarUnTemaAjenoResponde403() throws Exception {
        when(temas.actualizar(5L, new TemaActualizarRequest(null, "Título nuevo", null), Datos.AJENO))
                .thenThrow(ApiException.prohibido("Solo el autor puede modificar el tema"));

        mvc.perform(put(RUTA + "/5").header(AUTH, Datos.bearer(Datos.AJENO))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"titulo\":\"Título nuevo\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Solo el autor puede modificar el tema"));
    }

    @Test
    void eliminarResponde204() throws Exception {
        mvc.perform(delete(RUTA + "/5").header(AUTH, Datos.bearer(Datos.MODERADOR)))
                .andExpect(status().isNoContent());
        verify(temas).eliminar(5L, Datos.MODERADOR);
    }

    @Test
    void eliminarUnTemaAjenoResponde403() throws Exception {
        doThrow(ApiException.prohibido("Solo el autor, un MODERADOR o un ADMINISTRADOR puede eliminar el tema"))
                .when(temas).eliminar(5L, Datos.AJENO);

        mvc.perform(delete(RUTA + "/5").header(AUTH, Datos.bearer(Datos.AJENO)))
                .andExpect(status().isForbidden());
    }

    // ---- Comentarios del tema --------------------------------------------

    @Test
    void listarLosComentariosDeUnTemaEsPublico() throws Exception {
        when(comentarios.listarDelTema(5L, null)).thenReturn(List.of(comentario));

        mvc.perform(get(RUTA + "/5/comentarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].temaId").value(5))
                .andExpect(jsonPath("$[0].contenido").value("Comentario 1"));
    }

    @Test
    void comentarResponde201ConLaUbicacion() throws Exception {
        when(comentarios.crear(5L, new ComentarioRequest("Buen tema"), Datos.OTRA)).thenReturn(comentario);

        mvc.perform(post(RUTA + "/5/comentarios").header(AUTH, Datos.bearer(Datos.OTRA))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contenido\":\"Buen tema\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/comentarios/1"))
                .andExpect(jsonPath("$.autorId").value(4));
    }

    @Test
    void comentarUnTemaBaneadoResponde409() throws Exception {
        when(comentarios.crear(7L, new ComentarioRequest("Hola"), Datos.OTRA))
                .thenThrow(ApiException.conflicto("No se puede comentar un tema que no está publicado"));

        mvc.perform(post(RUTA + "/7/comentarios").header(AUTH, Datos.bearer(Datos.OTRA))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contenido\":\"Hola\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("No se puede comentar un tema que no está publicado"));
    }

    @Test
    void comentarVacioOSinSesionSeRechaza() throws Exception {
        mvc.perform(post(RUTA + "/5/comentarios").header(AUTH, Datos.bearer(Datos.OTRA))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contenido\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.contenido").value("El comentario no puede estar vacío"));
        mvc.perform(post(RUTA + "/5/comentarios")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contenido\":\"Hola\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje", containsString("Debes iniciar sesión")));
        verifyNoInteractions(comentarios);
    }
}
