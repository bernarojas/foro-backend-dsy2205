package cl.duoc.foro.moderacion.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import cl.duoc.foro.moderacion.Datos;
import cl.duoc.foro.moderacion.dto.ModeracionResponse;

/** Entidades y enumeraciones de la moderación. */
class ModeracionTest {

    @Test
    void alGuardarSinFechaUsaLaHoraActual() {
        Moderacion m = new Moderacion();
        LocalDateTime antes = LocalDateTime.now();

        m.alCrear();

        assertThat(m.getFecha()).isAfterOrEqualTo(antes);
    }

    @Test
    void alGuardarConFechaLaRespeta() {
        Moderacion m = new Moderacion();
        LocalDateTime fecha = LocalDateTime.of(2026, 1, 1, 12, 0);
        m.setFecha(fecha);

        m.alCrear();

        assertThat(m.getFecha()).isEqualTo(fecha);
    }

    @Test
    void cadaAccionDejaSuEstado() {
        assertThat(AccionModeracion.BANEAR.estadoResultante()).isEqualTo(EstadoPublicacion.BANEADO);
        assertThat(AccionModeracion.RESTAURAR.estadoResultante()).isEqualTo(EstadoPublicacion.PUBLICADO);
    }

    @Test
    void elHistorialSeConvierteEnRespuesta() {
        Moderacion m = new Moderacion();
        m.setId(5L);
        m.setTipo(TipoPublicacion.TEMA);
        m.setPublicacionId(7L);
        m.setAccion(AccionModeracion.RESTAURAR);
        m.setModeradorId(1L);
        m.setModeradorNombre("Ana Admin");

        ModeracionResponse r = ModeracionResponse.de(m);

        assertThat(r.id()).isEqualTo(5L);
        assertThat(r.tipo()).isEqualTo(TipoPublicacion.TEMA);
        assertThat(r.motivo()).isNull();
    }

    @Test
    void lasEntidadesDeSoloLecturaExponenSusDatos() {
        Tema t = Datos.tema(1L, EstadoPublicacion.PUBLICADO);
        Comentario c = Datos.comentario(2L, EstadoPublicacion.BANEADO);

        assertThat(t.getAutorId()).isEqualTo(3L);
        assertThat(t.getContenido()).isEqualTo("Contenido del tema 1");
        assertThat(t.getFechaCreacion()).isNotNull();
        assertThat(c.getTema().getId()).isEqualTo(5L);
        assertThat(c.getAutorId()).isEqualTo(4L);
        assertThat(c.getEstado()).isEqualTo(EstadoPublicacion.BANEADO);
    }
}
