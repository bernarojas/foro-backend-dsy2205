package cl.duoc.foro.foro.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import cl.duoc.foro.foro.Datos;
import cl.duoc.foro.foro.model.Categoria;
import cl.duoc.foro.foro.model.Comentario;
import cl.duoc.foro.foro.model.EstadoPublicacion;
import cl.duoc.foro.foro.model.Tema;

/** Métodos de fábrica de las respuestas: extracto, última actividad, valores por defecto y conteos. */
class RespuestasTest {

    @Test
    void elResumenDeUnTemaCortoMuestraTodoElContenido() {
        Tema t = Datos.tema(1L, EstadoPublicacion.PUBLICADO);
        t.setContenido("x".repeat(120));

        TemaResumenResponse r = TemaResumenResponse.de(t, 0, null);

        assertThat(r.extracto()).isEqualTo("x".repeat(120));
        assertThat(r.categoriaId()).isEqualTo(10L);
        assertThat(r.categoria()).isEqualTo("Programación");
        assertThat(r.autorId()).isEqualTo(3L);
        assertThat(r.autorNombre()).isEqualTo("Diego");
    }

    @Test
    void elResumenDeUnTemaLargoRecortaA120CaracteresConPuntosSuspensivos() {
        Tema t = Datos.tema(1L, EstadoPublicacion.PUBLICADO);
        t.setContenido("a".repeat(119) + " " + "b".repeat(50));

        TemaResumenResponse r = TemaResumenResponse.de(t, 0, null);

        // el corte deja un espacio al final que se elimina antes de agregar "…"
        assertThat(r.extracto()).isEqualTo("a".repeat(119) + "…");
    }

    @Test
    void laUltimaActividadEsElUltimoComentarioSiEsPosteriorAlTema() {
        Tema t = Datos.tema(1L, EstadoPublicacion.PUBLICADO);
        LocalDateTime despues = Datos.FECHA_TEMA.plusDays(3);
        LocalDateTime antes = Datos.FECHA_TEMA.minusDays(3);

        assertThat(TemaResumenResponse.de(t, 2, despues).ultimaActividad()).isEqualTo(despues);
        assertThat(TemaResumenResponse.de(t, 2, antes).ultimaActividad()).isEqualTo(Datos.FECHA_TEMA);
        assertThat(TemaResumenResponse.de(t, 0, null).ultimaActividad()).isEqualTo(Datos.FECHA_TEMA);
    }

    @Test
    void deFilaLeeLaFilaDelRepositorio() {
        Tema t = Datos.tema(4L, EstadoPublicacion.BANEADO);
        LocalDateTime ultimo = Datos.FECHA_TEMA.plusHours(5);

        TemaResumenResponse r = TemaResumenResponse.deFila(new Object[] {t, 6, ultimo});

        assertThat(r.id()).isEqualTo(4L);
        assertThat(r.estado()).isEqualTo(EstadoPublicacion.BANEADO);
        assertThat(r.cantidadComentarios()).isEqualTo(6L);
        assertThat(r.ultimaActividad()).isEqualTo(ultimo);
    }

    @Test
    void elDetalleCuentaSoloLosComentariosPublicados() {
        Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
        t.setFechaActualizacion(Datos.FECHA_COMENTARIO);
        List<ComentarioResponse> comentarios = List.of(
                ComentarioResponse.de(Datos.comentario(1L, t, EstadoPublicacion.PUBLICADO)),
                ComentarioResponse.de(Datos.comentario(2L, t, EstadoPublicacion.BANEADO)),
                ComentarioResponse.de(Datos.comentario(3L, t, EstadoPublicacion.PUBLICADO)));

        TemaDetalleResponse r = TemaDetalleResponse.de(t, comentarios);

        assertThat(r.cantidadComentarios()).isEqualTo(2);
        assertThat(r.comentarios()).hasSize(3);
        assertThat(r.fechaActualizacion()).isEqualTo(Datos.FECHA_COMENTARIO);
        assertThat(r.categoriaId()).isEqualTo(10L);
    }

    @Test
    void laCategoriaSinIconoNiColorUsaLosPorDefecto() {
        Categoria c = new Categoria();
        c.setId(1L);
        c.setNombre("General");

        CategoriaResponse r = CategoriaResponse.de(c);

        assertThat(r.icono()).isEqualTo(Categoria.ICONO_POR_DEFECTO);
        assertThat(r.color()).isEqualTo(Categoria.COLOR_POR_DEFECTO);
        assertThat(r.cantidadTemas()).isNull();
        assertThat(r.cantidadComentarios()).isNull();
        assertThat(r.ultimaPublicacion()).isNull();
        assertThat(CategoriaResponse.icono("bi-x")).isEqualTo("bi-x");
        assertThat(CategoriaResponse.color("#000000")).isEqualTo("#000000");
    }

    @Test
    void miComentarioIncluyeElTituloDelTema() {
        Comentario c = Datos.comentario(8L, EstadoPublicacion.BANEADO);

        MiComentarioResponse r = MiComentarioResponse.de(c);

        assertThat(r.id()).isEqualTo(8L);
        assertThat(r.temaId()).isEqualTo(5L);
        assertThat(r.temaTitulo()).isEqualTo("Tema 5");
        assertThat(r.contenido()).isEqualTo("Comentario 8");
        assertThat(r.estado()).isEqualTo(EstadoPublicacion.BANEADO);
        assertThat(r.fechaCreacion()).isEqualTo(Datos.FECHA_COMENTARIO);
    }
}
