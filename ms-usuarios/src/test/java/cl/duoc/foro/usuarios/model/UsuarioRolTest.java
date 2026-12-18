package cl.duoc.foro.usuarios.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import cl.duoc.foro.usuarios.Datos;
import cl.duoc.foro.usuarios.dto.PerfilPublicoResponse;
import cl.duoc.foro.usuarios.dto.RolResponse;
import cl.duoc.foro.usuarios.dto.UsuarioResponse;

/** Entidades Usuario y Rol, y su conversión a las respuestas JSON. */
class UsuarioRolTest {

    @Test
    void alGuardarSinFechaNiEstadoUsaLaHoraActualYActivo() {
        Usuario u = new Usuario();
        u.setEstado(null);
        LocalDateTime antes = LocalDateTime.now();

        u.alCrear();

        assertThat(u.getFechaRegistro()).isAfterOrEqualTo(antes);
        assertThat(u.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
    }

    @Test
    void alGuardarConFechaYEstadoLosRespeta() {
        Usuario u = new Usuario();
        LocalDateTime fecha = LocalDateTime.of(2026, 1, 1, 12, 0);
        u.setFechaRegistro(fecha);
        u.setEstado(EstadoUsuario.BLOQUEADO);

        u.alCrear();

        assertThat(u.getFechaRegistro()).isEqualTo(fecha);
        assertThat(u.getEstado()).isEqualTo(EstadoUsuario.BLOQUEADO);
    }

    @Test
    void unaCuentaNuevaPartePorDefectoActiva() {
        assertThat(new Usuario().getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
    }

    @Test
    void elColorPorDefectoDependeDelIdYSeRepite() {
        assertThat(Usuario.colorPorDefecto(null)).isEqualTo(Usuario.COLORES.get(0));
        assertThat(Usuario.colorPorDefecto(3L)).isEqualTo(Usuario.COLORES.get(3));
        assertThat(Usuario.colorPorDefecto(11L)).isEqualTo(Usuario.colorPorDefecto(3L));
        assertThat(Usuario.COLORES).allMatch(c -> c.matches("^#[0-9a-f]{6}$"));
    }

    @Test
    void esAdministradorSegunElRol() {
        Usuario u = new Usuario();
        assertThat(u.esAdministrador()).isFalse();
        u.setRol(Datos.rolModerador());
        assertThat(u.esAdministrador()).isFalse();
        u.setRol(Datos.rolAdministrador());
        assertThat(u.esAdministrador()).isTrue();
    }

    @Test
    void losTresRolesBaseSonDelSistema() {
        assertThat(Datos.rolAdministrador().esDelSistema()).isTrue();
        assertThat(Datos.rolModerador().esDelSistema()).isTrue();
        assertThat(Datos.rolUsuario().esDelSistema()).isTrue();
        assertThat(Datos.rol(4L, "EDITOR").esDelSistema()).isFalse();
        assertThat(new Rol().esDelSistema()).isFalse();
    }

    // ---- DTO de respuesta ------------------------------------------------

    @Test
    void laRespuestaDelUsuarioNoIncluyeLaClaveYCompletaBiografiaYColor() {
        Usuario u = Datos.usuario(Datos.USUARIO);

        UsuarioResponse r = UsuarioResponse.de(u);

        assertThat(r).isEqualTo(new UsuarioResponse(3L, "Diego", "diego@foro.cl", 3L, "USUARIO",
                EstadoUsuario.ACTIVO, LocalDateTime.of(2026, 10, 1, 9, 30), "", Usuario.colorPorDefecto(3L)));
        assertThat(r.toString()).doesNotContain(u.getPasswordHash());
    }

    @Test
    void laRespuestaUsaLaBiografiaYElColorElegidos() {
        Usuario u = Datos.usuario(Datos.USUARIO);
        u.setBiografia("Estudiante de Duoc");
        u.setColor("#7c3aed");

        UsuarioResponse r = UsuarioResponse.de(u);

        assertThat(r.biografia()).isEqualTo("Estudiante de Duoc");
        assertThat(r.color()).isEqualTo("#7c3aed");
    }

    @Test
    void elPerfilPublicoNoTieneCorreoNiEstado() {
        Usuario u = Datos.usuario(Datos.MODERADOR);

        PerfilPublicoResponse p = PerfilPublicoResponse.de(u);

        assertThat(p).isEqualTo(new PerfilPublicoResponse(2L, "Mario Mod", "MODERADOR", "",
                Usuario.colorPorDefecto(2L), LocalDateTime.of(2026, 10, 1, 9, 30)));
    }

    @Test
    void laRespuestaDelRolIndicaSiEsDelSistemaYCuantosLoUsan() {
        assertThat(RolResponse.de(Datos.rolModerador(), 4))
                .isEqualTo(new RolResponse(2L, "MODERADOR", "Rol MODERADOR", true, 4));
        assertThat(RolResponse.de(Datos.rol(5L, "INVITADO"), 0).delSistema()).isFalse();
    }
}
