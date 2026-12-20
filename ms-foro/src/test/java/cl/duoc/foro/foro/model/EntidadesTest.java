package cl.duoc.foro.foro.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import cl.duoc.foro.foro.Datos;

/** Valores por defecto de las entidades y los ganchos @PrePersist / @PreUpdate. */
class EntidadesTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 1, 1, 12, 0);

    @Test
    void unTemaNuevoNaceRecienPublicado() {
        Tema t = new Tema();
        t.setEstado(null);
        LocalDateTime antes = LocalDateTime.now();

        t.alCrear();

        assertThat(t.getFechaCreacion()).isAfterOrEqualTo(antes);
        assertThat(t.getEstado()).isEqualTo(EstadoPublicacion.PUBLICADO);
        assertThat(t.getFechaActualizacion()).isNull();
    }

    @Test
    void alCrearUnTemaRespetaLaFechaYElEstadoQueTraiga() {
        Tema t = new Tema();
        t.setFechaCreacion(FECHA);
        t.setEstado(EstadoPublicacion.BANEADO);

        t.alCrear();

        assertThat(t.getFechaCreacion()).isEqualTo(FECHA);
        assertThat(t.getEstado()).isEqualTo(EstadoPublicacion.BANEADO);
    }

    @Test
    void alModificarUnTemaGuardaLaFechaDeActualizacion() {
        Tema t = Datos.tema(1L, EstadoPublicacion.PUBLICADO);
        t.setFechaActualizacion(FECHA);
        LocalDateTime antes = LocalDateTime.now();

        t.alModificar();

        assertThat(t.getFechaActualizacion()).isAfterOrEqualTo(antes);
        assertThat(t.getFechaCreacion()).isEqualTo(Datos.FECHA_TEMA);
    }

    @Test
    void unComentarioNuevoNaceRecienPublicado() {
        Comentario c = new Comentario();
        assertThat(c.getEstado()).isEqualTo(EstadoPublicacion.PUBLICADO);
        c.setEstado(null);
        LocalDateTime antes = LocalDateTime.now();

        c.alCrear();

        assertThat(c.getFechaCreacion()).isAfterOrEqualTo(antes);
        assertThat(c.getEstado()).isEqualTo(EstadoPublicacion.PUBLICADO);
    }

    @Test
    void alCrearUnComentarioRespetaLaFechaYElEstadoQueTraiga() {
        Comentario c = new Comentario();
        c.setFechaCreacion(FECHA);
        c.setEstado(EstadoPublicacion.BANEADO);

        c.alCrear();

        assertThat(c.getFechaCreacion()).isEqualTo(FECHA);
        assertThat(c.getEstado()).isEqualTo(EstadoPublicacion.BANEADO);
    }

    @Test
    void laCategoriaExponeSusDatos() {
        Categoria c = Datos.categoria(3L, "Música");

        assertThat(c.getId()).isEqualTo(3L);
        assertThat(c.getNombre()).isEqualTo("Música");
        assertThat(c.getDescripcion()).isEqualTo("Descripción de Música");
        assertThat(c.getIcono()).isEqualTo("bi-code-slash");
        assertThat(c.getColor()).isEqualTo("#123abc");
    }
}
