package cl.duoc.foro.usuarios.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import cl.duoc.foro.usuarios.Datos;
import cl.duoc.foro.usuarios.dto.RolRequest;
import cl.duoc.foro.usuarios.dto.RolResponse;
import cl.duoc.foro.usuarios.exception.ApiException;
import cl.duoc.foro.usuarios.model.Rol;
import cl.duoc.foro.usuarios.repository.RolRepository;
import cl.duoc.foro.usuarios.repository.UsuarioRepository;

/** CRUD de roles: solo el ADMINISTRADOR modifica, los roles del sistema se protegen. */
class RolServiceTest {

    private RolRepository roles;
    private UsuarioRepository usuarios;
    private RolService service;
    private final Rol editor = Datos.rol(4L, "EDITOR");

    @BeforeEach
    void preparar() {
        roles = mock(RolRepository.class);
        usuarios = mock(UsuarioRepository.class);
        service = new RolService(roles, usuarios);
        when(roles.findById(any())).thenReturn(Optional.empty());
        when(roles.findById(2L)).thenReturn(Optional.of(Datos.rolModerador()));
        when(roles.findById(4L)).thenReturn(Optional.of(editor));
    }

    @Test
    void listarIncluyeCuantosUsuariosTieneCadaRol() {
        when(roles.findAll()).thenReturn(List.of(Datos.rolAdministrador(), editor));
        when(usuarios.countByRolId(1L)).thenReturn(2L);
        when(usuarios.countByRolId(4L)).thenReturn(0L);

        List<RolResponse> r = service.listar();

        assertThat(r).containsExactly(
                new RolResponse(1L, "ADMINISTRADOR", "Rol ADMINISTRADOR", true, 2),
                new RolResponse(4L, "EDITOR", "Rol EDITOR", false, 0));
    }

    @Test
    void obtenerUnRolYUnoInexistente() {
        when(usuarios.countByRolId(2L)).thenReturn(5L);

        assertThat(service.obtener(2L)).isEqualTo(new RolResponse(2L, "MODERADOR", "Rol MODERADOR", true, 5));
        assertThatThrownBy(() -> service.obtener(99L))
                .hasMessage("No existe el rol con id 99")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void soloElAdministradorPuedeCrearModificarOEliminar() {
        RolRequest req = new RolRequest("EDITOR", null);

        assertThatThrownBy(() -> service.crear(req, Datos.MODERADOR))
                .hasMessage("Solo un ADMINISTRADOR puede administrar los roles")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThatThrownBy(() -> service.actualizar(4L, req, Datos.USUARIO)).hasMessageContaining("Solo un ADMINISTRADOR");
        assertThatThrownBy(() -> service.eliminar(4L, Datos.MODERADOR)).hasMessageContaining("Solo un ADMINISTRADOR");
        verifyNoInteractions(usuarios);
        verify(roles, never()).save(any());
        verify(roles, never()).delete(any());
    }

    // ---- Crear -----------------------------------------------------------

    @Test
    void crearNormalizaElNombreEnMayusculasYGuionBajo() {
        when(roles.save(any(Rol.class))).thenAnswer(inv -> {
            Rol r = inv.getArgument(0);
            r.setId(7L);
            return r;
        });

        RolResponse r = service.crear(new RolRequest("  editor   jefe ", "Revisa los temas"), Datos.ADMIN);

        ArgumentCaptor<Rol> guardado = ArgumentCaptor.forClass(Rol.class);
        verify(roles).save(guardado.capture());
        assertThat(guardado.getValue().getNombre()).isEqualTo("EDITOR_JEFE");
        assertThat(guardado.getValue().getDescripcion()).isEqualTo("Revisa los temas");
        assertThat(r).isEqualTo(new RolResponse(7L, "EDITOR_JEFE", "Revisa los temas", false, 0));
    }

    @Test
    void noSePuedeCrearUnRolConUnNombreQueYaExiste() {
        when(roles.existsByNombre("MODERADOR")).thenReturn(true);
        RolRequest req = new RolRequest("moderador", null);

        assertThatThrownBy(() -> service.crear(req, Datos.ADMIN))
                .hasMessage("Ya existe un rol llamado MODERADOR")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        verify(roles, never()).save(any());
    }

    // ---- Actualizar ------------------------------------------------------

    @Test
    void actualizarRenombraUnRolPropio() {
        when(usuarios.countByRolId(4L)).thenReturn(3L);

        RolResponse r = service.actualizar(4L, new RolRequest("redactor", "Escribe"), Datos.ADMIN);

        assertThat(editor.getNombre()).isEqualTo("REDACTOR");
        assertThat(editor.getDescripcion()).isEqualTo("Escribe");
        assertThat(r.cantidadUsuarios()).isEqualTo(3);
    }

    @Test
    void unRolDelSistemaNoSePuedeRenombrar() {
        RolRequest req = new RolRequest("SUPERVISOR", "Otro");

        assertThatThrownBy(() -> service.actualizar(2L, req, Datos.ADMIN))
                .hasMessageContaining("El rol MODERADOR es del sistema")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void aUnRolDelSistemaSeLePuedeCambiarLaDescripcion() {
        RolResponse r = service.actualizar(2L, new RolRequest(" moderador ", "Revisa el foro"), Datos.ADMIN);

        assertThat(r.nombre()).isEqualTo("MODERADOR");
        assertThat(r.descripcion()).isEqualTo("Revisa el foro");
        assertThat(r.delSistema()).isTrue();
    }

    @Test
    void noSePuedeRenombrarAUnNombreDeOtroRol() {
        when(roles.existsByNombreAndIdNot("USUARIO", 4L)).thenReturn(true);
        RolRequest req = new RolRequest("usuario", null);

        assertThatThrownBy(() -> service.actualizar(4L, req, Datos.ADMIN))
                .hasMessage("Ya existe un rol llamado USUARIO");
        assertThat(editor.getNombre()).isEqualTo("EDITOR");
    }

    @Test
    void actualizarUnRolInexistenteResponde404() {
        RolRequest req = new RolRequest("X", null);

        assertThatThrownBy(() -> service.actualizar(99L, req, Datos.ADMIN))
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---- Eliminar --------------------------------------------------------

    @Test
    void eliminaUnRolPropioSinUsuarios() {
        when(usuarios.countByRolId(4L)).thenReturn(0L);

        service.eliminar(4L, Datos.ADMIN);

        verify(roles).delete(editor);
    }

    @Test
    void unRolDelSistemaNoSePuedeEliminar() {
        assertThatThrownBy(() -> service.eliminar(2L, Datos.ADMIN))
                .hasMessage("El rol MODERADOR es del sistema y no se puede eliminar")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        verify(roles, never()).delete(any());
    }

    @Test
    void unRolEnUsoNoSePuedeEliminar() {
        when(usuarios.countByRolId(4L)).thenReturn(2L);

        assertThatThrownBy(() -> service.eliminar(4L, Datos.ADMIN))
                .hasMessage("No se puede eliminar: 2 usuario(s) tienen este rol")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        verify(roles, never()).delete(any());
    }

    @Test
    void eliminarUnRolInexistenteResponde404() {
        assertThatThrownBy(() -> service.eliminar(99L, Datos.ADMIN)).hasMessage("No existe el rol con id 99");
    }
}
