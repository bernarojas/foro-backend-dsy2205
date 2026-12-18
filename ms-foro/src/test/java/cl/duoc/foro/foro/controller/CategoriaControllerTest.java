package cl.duoc.foro.foro.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

import cl.duoc.foro.foro.Datos;
import cl.duoc.foro.foro.dto.CategoriaRequest;
import cl.duoc.foro.foro.dto.CategoriaResponse;
import cl.duoc.foro.foro.exception.ApiException;
import cl.duoc.foro.foro.security.JwtService;
import cl.duoc.foro.foro.service.CategoriaService;

/**
 * Endpoints de las categorías con MockMvc: rutas, JSON, códigos HTTP, token y validaciones.
 * También cubre las respuestas de error comunes del GlobalExceptionHandler.
 */
@WebMvcTest(controllers = CategoriaController.class)
@Import(JwtService.class)
class CategoriaControllerTest {

    private static final String AUTH = "Authorization";
    private static final String RUTA = "/api/categorias";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private CategoriaService service;

    private final CategoriaResponse juegos = new CategoriaResponse(1L, "Juegos", "Videojuegos", "bi-controller",
            "#ff0000", 3L, 7L, LocalDateTime.of(2026, 11, 20, 9, 0));
    private final CategoriaResponse nueva = new CategoriaResponse(8L, "Cine", null, "bi-chat-dots", "#1d4ed8",
            null, null, null);

    @Test
    void listarEsPublicoYTraeLaEstadistica() throws Exception {
        when(service.listar()).thenReturn(List.of(juegos));

        mvc.perform(get(RUTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].nombre").value("Juegos"))
                .andExpect(jsonPath("$[0].cantidadTemas").value(3))
                .andExpect(jsonPath("$[0].cantidadComentarios").value(7))
                .andExpect(jsonPath("$[0].ultimaPublicacion").value("2026-11-20T09:00:00"));
    }

    @Test
    void obtenerEsPublico() throws Exception {
        when(service.obtener(1L)).thenReturn(juegos);

        mvc.perform(get(RUTA + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.color").value("#ff0000"));
    }

    @Test
    void crearResponde201ConLaUbicacionYOmiteLosNulos() throws Exception {
        when(service.crear(new CategoriaRequest("Cine", null, null, null), Datos.ADMIN)).thenReturn(nueva);

        mvc.perform(post(RUTA).header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Cine\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/categorias/8"))
                .andExpect(jsonPath("$.id").value(8))
                .andExpect(jsonPath("$.icono").value("bi-chat-dots"))
                .andExpect(jsonPath("$.descripcion").doesNotExist())
                .andExpect(jsonPath("$.cantidadTemas").doesNotExist());
    }

    @Test
    void actualizarEnviaElIdYElCuerpo() throws Exception {
        CategoriaRequest req = new CategoriaRequest("Juegos", "Videojuegos", "bi-controller", "#FF0000");
        when(service.actualizar(1L, req, Datos.ADMIN)).thenReturn(juegos);

        mvc.perform(put(RUTA + "/1").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Juegos\",\"descripcion\":\"Videojuegos\","
                                + "\"icono\":\"bi-controller\",\"color\":\"#FF0000\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Juegos"));
    }

    @Test
    void eliminarResponde204() throws Exception {
        mvc.perform(delete(RUTA + "/1").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isNoContent());
        verify(service).eliminar(1L, Datos.ADMIN);
    }

    // ---- Errores en JSON --------------------------------------------------

    @Test
    void sinTokenResponde401() throws Exception {
        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Cine\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.mensaje", containsString("Debes iniciar sesión")))
                .andExpect(jsonPath("$.ruta").value(RUTA))
                .andExpect(jsonPath("$.campos").doesNotExist());
        verifyNoInteractions(service);
    }

    @Test
    void tokenInvalidoOCabeceraMalFormadaResponde401() throws Exception {
        mvc.perform(delete(RUTA + "/1").header(AUTH, "Bearer token-falso"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("El token de sesión no es válido"));
        mvc.perform(delete(RUTA + "/1").header(AUTH, "Token abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje", containsString("Bearer <token>")));
        // incluso en un endpoint público, un token inválido se rechaza
        mvc.perform(get(RUTA).header(AUTH, "Bearer token-falso"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void unRolSinPermisoResponde403() throws Exception {
        doThrow(ApiException.prohibido("Solo un ADMINISTRADOR puede administrar las categorías"))
                .when(service).eliminar(1L, Datos.MODERADOR);

        mvc.perform(delete(RUTA + "/1").header(AUTH, Datos.bearer(Datos.MODERADOR)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.mensaje").value("Solo un ADMINISTRADOR puede administrar las categorías"));
    }

    @Test
    void categoriaConTemasResponde409() throws Exception {
        doThrow(ApiException.conflicto("No se puede eliminar: la categoría Juegos tiene temas"))
                .when(service).eliminar(1L, Datos.ADMIN);

        mvc.perform(delete(RUTA + "/1").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("No se puede eliminar: la categoría Juegos tiene temas"));
    }

    @Test
    void categoriaInexistenteResponde404() throws Exception {
        when(service.obtener(99L)).thenThrow(ApiException.noEncontrado("No existe la categoría con id 99"));

        mvc.perform(get(RUTA + "/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("No existe la categoría con id 99"));
    }

    @Test
    void datosInvalidosResponden400ConCadaCampo() throws Exception {
        mvc.perform(post(RUTA).header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + "n".repeat(61) + "\",\"descripcion\":\"" + "d".repeat(251)
                                + "\",\"icono\":\"controller\",\"color\":\"rojo\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Hay datos inválidos en la solicitud"))
                .andExpect(jsonPath("$.campos.nombre").value("El nombre no puede superar 60 caracteres"))
                .andExpect(jsonPath("$.campos.descripcion").value("La descripción no puede superar 250 caracteres"))
                .andExpect(jsonPath("$.campos.icono",
                        containsString("El ícono debe ser una clase de Bootstrap Icons")))
                .andExpect(jsonPath("$.campos.color").value("El color debe tener el formato #RRGGBB"));
        mvc.perform(put(RUTA + "/1").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nombre").value("El nombre de la categoría es obligatorio"));
        verifyNoInteractions(service);
    }

    @Test
    void jsonMalFormadoResponde400() throws Exception {
        mvc.perform(post(RUTA).header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{nombre"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("no es un JSON válido")));
    }

    @Test
    void idQueNoEsNumeroResponde400() throws Exception {
        mvc.perform(get(RUTA + "/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El parámetro \"id\" tiene un valor no válido"));
    }

    @Test
    void rutaInexistenteResponde404() throws Exception {
        mvc.perform(get("/api/no-existe"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("La ruta no existe"));
    }

    @Test
    void metodoNoPermitidoResponde405() throws Exception {
        mvc.perform(post(RUTA + "/1").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.mensaje").value("El método POST no está permitido en esta ruta"));
    }

    @Test
    void restriccionDeLaBaseResponde409() throws Exception {
        when(service.crear(any(), eq(Datos.ADMIN)))
                .thenThrow(new DataIntegrityViolationException("UK", new RuntimeException("ORA-00001")));

        mvc.perform(post(RUTA).header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Cine\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("La operación viola una restricción de la base de datos"));
    }

    @Test
    void errorInesperadoResponde500SinDetalles() throws Exception {
        when(service.listar()).thenThrow(new IllegalStateException("detalle interno"));

        mvc.perform(get(RUTA))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.mensaje").value("Ocurrió un error inesperado"))
                .andExpect(jsonPath("$.error").value("Internal Server Error"));
    }
}
