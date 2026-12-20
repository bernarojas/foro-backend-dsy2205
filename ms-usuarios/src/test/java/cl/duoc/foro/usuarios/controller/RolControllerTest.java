package cl.duoc.foro.usuarios.controller;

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
import org.springframework.http.MediaType;

import cl.duoc.foro.usuarios.Datos;
import cl.duoc.foro.usuarios.dto.RolRequest;
import cl.duoc.foro.usuarios.dto.RolResponse;
import cl.duoc.foro.usuarios.exception.ApiException;

/** Endpoints de /api/roles: leer es público, el resto exige sesión. */
class RolControllerTest extends ApiWebTest {

    private final RolResponse moderador = new RolResponse(2L, "MODERADOR", "Revisa el foro", true, 1);
    private final RolResponse editor = new RolResponse(4L, "EDITOR", "Escribe", false, 0);

    @Test
    void listarYObtenerSonPublicos() throws Exception {
        when(roles.listar()).thenReturn(List.of(moderador, editor));
        when(roles.obtener(4L)).thenReturn(editor);

        mvc.perform(get("/api/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].delSistema").value(true))
                .andExpect(jsonPath("$[0].cantidadUsuarios").value(1))
                .andExpect(jsonPath("$[1].nombre").value("EDITOR"));
        mvc.perform(get("/api/roles/4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.delSistema").value(false));
    }

    @Test
    void crearResponde201ConLaUbicacion() throws Exception {
        when(roles.crear(new RolRequest("editor", "Escribe"), Datos.ADMIN)).thenReturn(editor);

        mvc.perform(post("/api/roles").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"editor\",\"descripcion\":\"Escribe\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/roles/4"))
                .andExpect(jsonPath("$.id").value(4));
    }

    @Test
    void crearSinTokenResponde401() throws Exception {
        mvc.perform(post("/api/roles").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"editor\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(roles);
    }

    @Test
    void crearConNombreInvalidoResponde400() throws Exception {
        mvc.perform(post("/api/roles").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"rol-1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nombre")
                        .value("El nombre del rol solo admite letras, espacios y guion bajo"));
        mvc.perform(post("/api/roles").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"EDITOR\",\"descripcion\":\"" + "x".repeat(201) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.descripcion").value("La descripción no puede superar 200 caracteres"));
        verifyNoInteractions(roles);
    }

    @Test
    void actualizarYEliminar() throws Exception {
        when(roles.actualizar(4L, new RolRequest("REDACTOR", null), Datos.ADMIN))
                .thenReturn(new RolResponse(4L, "REDACTOR", null, false, 0));

        mvc.perform(put("/api/roles/4").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"REDACTOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("REDACTOR"));
        mvc.perform(delete("/api/roles/4").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isNoContent());
        verify(roles).eliminar(4L, Datos.ADMIN);
    }

    @Test
    void unModeradorNoAdministraRoles() throws Exception {
        when(roles.crear(new RolRequest("EDITOR", null), Datos.MODERADOR))
                .thenThrow(ApiException.prohibido("Solo un ADMINISTRADOR puede administrar los roles"));

        mvc.perform(post("/api/roles").header(AUTH, Datos.bearer(Datos.MODERADOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"EDITOR\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Solo un ADMINISTRADOR puede administrar los roles"));
    }

    @Test
    void eliminarUnRolEnUsoResponde409() throws Exception {
        doThrow(ApiException.conflicto("No se puede eliminar: 2 usuario(s) tienen este rol"))
                .when(roles).eliminar(4L, Datos.ADMIN);

        mvc.perform(delete("/api/roles/4").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("No se puede eliminar: 2 usuario(s) tienen este rol"));
    }
}
