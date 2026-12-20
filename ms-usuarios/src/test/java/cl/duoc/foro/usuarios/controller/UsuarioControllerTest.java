package cl.duoc.foro.usuarios.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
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
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import cl.duoc.foro.usuarios.Datos;
import cl.duoc.foro.usuarios.dto.PerfilPublicoResponse;
import cl.duoc.foro.usuarios.dto.ResumenRolResponse;
import cl.duoc.foro.usuarios.dto.UsuarioActualizarRequest;
import cl.duoc.foro.usuarios.dto.UsuarioCrearRequest;
import cl.duoc.foro.usuarios.dto.UsuarioResponse;
import cl.duoc.foro.usuarios.exception.ApiException;
import cl.duoc.foro.usuarios.model.EstadoUsuario;
import cl.duoc.foro.usuarios.model.Usuario;

/** Endpoints de /api/usuarios: rutas, parámetros, códigos HTTP, token y validaciones. */
class UsuarioControllerTest extends ApiWebTest {

    private final UsuarioResponse ana = UsuarioResponse.de(Datos.usuario(Datos.ADMIN));
    private final UsuarioResponse diego = UsuarioResponse.de(Datos.usuario(Datos.USUARIO));

    @Test
    void listarPasaLosFiltrosYLaSesion() throws Exception {
        when(usuarios.listar("ana", "ADMINISTRADOR", EstadoUsuario.ACTIVO, Datos.MODERADOR)).thenReturn(List.of(ana));

        mvc.perform(get("/api/usuarios").param("texto", "ana").param("rol", "ADMINISTRADOR")
                        .param("estado", "ACTIVO").header(AUTH, Datos.bearer(Datos.MODERADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].rol").value("ADMINISTRADOR"))
                .andExpect(jsonPath("$[0].estado").value("ACTIVO"));
    }

    @Test
    void listarSinTokenResponde401YSinPermisoResponde403() throws Exception {
        when(usuarios.listar(null, null, null, Datos.USUARIO))
                .thenThrow(ApiException.prohibido("Solo un ADMINISTRADOR o MODERADOR puede ver la lista de usuarios"));

        mvc.perform(get("/api/usuarios"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.ruta").value("/api/usuarios"));
        mvc.perform(get("/api/usuarios").header(AUTH, Datos.bearer(Datos.USUARIO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void losPerfilesSonPublicos() throws Exception {
        when(usuarios.perfiles(List.of(1L, 3L))).thenReturn(List.of(
                PerfilPublicoResponse.de(Datos.usuario(Datos.ADMIN)), PerfilPublicoResponse.de(Datos.usuario(Datos.USUARIO))));

        mvc.perform(get("/api/usuarios/perfiles").param("ids", "1,3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].nombre").value("Diego"))
                .andExpect(jsonPath("$[1].color").value(Usuario.colorPorDefecto(3L)))
                .andExpect(jsonPath("$[1].email").doesNotExist());
        mvc.perform(get("/api/usuarios/perfiles"))
                .andExpect(status().isOk());
        verify(usuarios).perfiles(isNull());
    }

    @Test
    void resumenPorRol() throws Exception {
        when(usuarios.resumenPorRol(Datos.ADMIN))
                .thenReturn(List.of(new ResumenRolResponse(3L, "USUARIO", 10, 8, 2)));

        mvc.perform(get("/api/usuarios/resumen-roles").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rol").value("USUARIO"))
                .andExpect(jsonPath("$[0].bloqueados").value(2));
    }

    @Test
    void obtenerUnaCuenta() throws Exception {
        when(usuarios.obtener(3L, Datos.USUARIO)).thenReturn(diego);

        mvc.perform(get("/api/usuarios/3").header(AUTH, Datos.bearer(Datos.USUARIO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Diego"))
                .andExpect(jsonPath("$.biografia").value(""));
    }

    @Test
    void obtenerUnaCuentaInexistenteResponde404() throws Exception {
        when(usuarios.obtener(99L, Datos.ADMIN)).thenThrow(ApiException.noEncontrado("No existe el usuario con id 99"));

        mvc.perform(get("/api/usuarios/99").header(AUTH, Datos.bearer(Datos.ADMIN)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("No existe el usuario con id 99"));
    }

    // ---- Registro --------------------------------------------------------

    @Test
    void elRegistroEsPublicoYResponde201ConLaUbicacion() throws Exception {
        UsuarioCrearRequest req = new UsuarioCrearRequest("Diego", "diego@foro.cl", "clave-segura-1", null);
        when(usuarios.crear(req, null)).thenReturn(diego);

        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Diego\",\"email\":\"diego@foro.cl\",\"password\":\"clave-segura-1\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/usuarios/3"))
                .andExpect(jsonPath("$.id").value(3));
    }

    @Test
    void elAdministradorRegistraConRolYSuSesionLlegaAlServicio() throws Exception {
        UsuarioCrearRequest req = new UsuarioCrearRequest("Mario", "mario@foro.cl", "clave-segura-1", 2L);
        when(usuarios.crear(req, Datos.ADMIN)).thenReturn(UsuarioResponse.de(Datos.usuario(Datos.MODERADOR)));

        mvc.perform(post("/api/usuarios").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Mario\",\"email\":\"mario@foro.cl\",\"password\":\"clave-segura-1\","
                                + "\"rolId\":2}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/usuarios/2"))
                .andExpect(jsonPath("$.rol").value("MODERADOR"));
    }

    @Test
    void registroConDatosInvalidosResponde400PorCampo() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"\",\"email\":\"malo\",\"password\":\"corta\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nombre").value("El nombre es obligatorio"))
                .andExpect(jsonPath("$.campos.email").value("El correo no tiene un formato válido"))
                .andExpect(jsonPath("$.campos.password").value("La clave debe tener entre 8 y 60 caracteres"));
        verifyNoInteractions(usuarios);
    }

    @Test
    void registroConCorreoRepetidoResponde409() throws Exception {
        when(usuarios.crear(any(), isNull()))
                .thenThrow(ApiException.conflicto("Ya existe una cuenta con el correo diego@foro.cl"));

        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Diego\",\"email\":\"diego@foro.cl\",\"password\":\"clave-segura-1\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    // ---- Modificar y eliminar --------------------------------------------

    @Test
    void actualizarConLosCamposEnviados() throws Exception {
        UsuarioActualizarRequest req = new UsuarioActualizarRequest(null, null, null, null, "Hola", "#7c3aed", null,
                EstadoUsuario.BLOQUEADO);
        when(usuarios.actualizar(3L, req, Datos.ADMIN)).thenReturn(diego);

        mvc.perform(put("/api/usuarios/3").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"biografia\":\"Hola\",\"color\":\"#7c3aed\",\"estado\":\"BLOQUEADO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3));
    }

    @Test
    void actualizarConColorOClaveInvalidosResponde400() throws Exception {
        mvc.perform(put("/api/usuarios/3").header(AUTH, Datos.bearer(Datos.USUARIO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"color\":\"rojo\",\"password\":\"123\",\"biografia\":\"" + "x".repeat(201) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.color").value("El color debe tener el formato #RRGGBB"))
                .andExpect(jsonPath("$.campos.password").value("La clave debe tener entre 8 y 60 caracteres"))
                .andExpect(jsonPath("$.campos.biografia").value("La biografía no puede superar 200 caracteres"));
        verifyNoInteractions(usuarios);
    }

    @Test
    void actualizarConUnEstadoQueNoExisteResponde400() throws Exception {
        mvc.perform(put("/api/usuarios/3").header(AUTH, Datos.bearer(Datos.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"SUSPENDIDO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje")
                        .value("El cuerpo de la solicitud no es un JSON válido o tiene un valor no permitido"));
    }

    @Test
    void eliminarResponde204() throws Exception {
        mvc.perform(delete("/api/usuarios/3").header(AUTH, Datos.bearer(Datos.USUARIO)))
                .andExpect(status().isNoContent());
        verify(usuarios).eliminar(3L, Datos.USUARIO);
    }

    // ---- La sesión se relee desde la base --------------------------------

    @Test
    void unaCuentaBloqueadaConTokenVigenteResponde403() throws Exception {
        Usuario bloqueado = Datos.usuario(Datos.USUARIO);
        bloqueado.setEstado(EstadoUsuario.BLOQUEADO);
        when(repositorio.findById(3L)).thenReturn(Optional.of(bloqueado));

        mvc.perform(get("/api/usuarios/3").header(AUTH, Datos.bearer(Datos.USUARIO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Tu cuenta está bloqueada"));
        verifyNoInteractions(usuarios);
    }

    @Test
    void unaCuentaEliminadaConTokenVigenteResponde401() throws Exception {
        when(repositorio.findById(3L)).thenReturn(Optional.empty());

        mvc.perform(get("/api/usuarios/3").header(AUTH, Datos.bearer(Datos.USUARIO)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("El usuario del token ya no existe"));
    }
}
