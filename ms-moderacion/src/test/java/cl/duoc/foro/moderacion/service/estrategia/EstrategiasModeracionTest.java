package cl.duoc.foro.moderacion.service.estrategia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import cl.duoc.foro.moderacion.Datos;
import cl.duoc.foro.moderacion.dto.PublicacionResponse;
import cl.duoc.foro.moderacion.exception.ApiException;
import cl.duoc.foro.moderacion.model.Comentario;
import cl.duoc.foro.moderacion.model.EstadoPublicacion;
import cl.duoc.foro.moderacion.model.Tema;
import cl.duoc.foro.moderacion.model.TipoPublicacion;
import cl.duoc.foro.moderacion.repository.ComentarioRepository;
import cl.duoc.foro.moderacion.repository.TemaRepository;

/** Patrón Strategy: cada estrategia modera un tipo de publicación sobre su propia tabla. */
class EstrategiasModeracionTest {

    private final TemaRepository temas = mock(TemaRepository.class);
    private final ComentarioRepository comentarios = mock(ComentarioRepository.class);
    private final EstrategiaModeracionTema estrategiaTema = new EstrategiaModeracionTema(temas);
    private final EstrategiaModeracionComentario estrategiaComentario = new EstrategiaModeracionComentario(comentarios);

    // ---- Temas -------------------------------------------------------------

    @Test
    void laEstrategiaDeTemasModeraTemas() {
        assertThat(estrategiaTema.tipo()).isEqualTo(TipoPublicacion.TEMA);
    }

    @Test
    void listaLosTemasConvertidosEnPublicaciones() {
        when(temas.buscar(EstadoPublicacion.PUBLICADO, "%java%"))
                .thenReturn(List.of(Datos.tema(1L, EstadoPublicacion.PUBLICADO)));

        List<PublicacionResponse> r = estrategiaTema.listar(EstadoPublicacion.PUBLICADO, "%java%");

        assertThat(r).singleElement().satisfies(p -> {
            assertThat(p.tipo()).isEqualTo(TipoPublicacion.TEMA);
            assertThat(p.titulo()).isEqualTo("Tema 1");
            assertThat(p.categoriaId()).isEqualTo(10L);
            assertThat(p.categoria()).isEqualTo("Programación");
            assertThat(p.temaId()).isNull();
        });
    }

    @Test
    void baneaUnTemaPublicado() {
        Tema t = Datos.tema(1L, EstadoPublicacion.PUBLICADO);
        when(temas.findById(1L)).thenReturn(Optional.of(t));

        PublicacionResponse r = estrategiaTema.cambiarEstado(1L, EstadoPublicacion.BANEADO);

        assertThat(t.getEstado()).isEqualTo(EstadoPublicacion.BANEADO);
        assertThat(r.estado()).isEqualTo(EstadoPublicacion.BANEADO);
    }

    @Test
    void noBaneaDosVecesNiModeraUnTemaInexistente() {
        when(temas.findById(1L)).thenReturn(Optional.of(Datos.tema(1L, EstadoPublicacion.BANEADO)));
        when(temas.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> estrategiaTema.cambiarEstado(1L, EstadoPublicacion.BANEADO))
                .hasMessage("El tema con id 1 ya está baneado")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThatThrownBy(() -> estrategiaTema.cambiarEstado(99L, EstadoPublicacion.BANEADO))
                .hasMessage("No existe el tema con id 99")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void cuentaLosTemasPorEstado() {
        when(temas.contarPorEstado()).thenReturn(List.of(
                new Object[] {EstadoPublicacion.PUBLICADO, 6L},
                new Object[] {EstadoPublicacion.BANEADO, 1}));

        assertThat(estrategiaTema.contarPorEstado())
                .isEqualTo(Map.of(EstadoPublicacion.PUBLICADO, 6L, EstadoPublicacion.BANEADO, 1L));
    }

    // ---- Comentarios -------------------------------------------------------

    @Test
    void laEstrategiaDeComentariosModeraComentarios() {
        assertThat(estrategiaComentario.tipo()).isEqualTo(TipoPublicacion.COMENTARIO);
    }

    @Test
    void listaLosComentariosConElTemaAlQuePertenecen() {
        when(comentarios.buscar(null, null)).thenReturn(List.of(Datos.comentario(3L, EstadoPublicacion.BANEADO)));

        List<PublicacionResponse> r = estrategiaComentario.listar(null, null);

        assertThat(r).singleElement().satisfies(p -> {
            assertThat(p.tipo()).isEqualTo(TipoPublicacion.COMENTARIO);
            assertThat(p.contenido()).isEqualTo("Comentario 3");
            assertThat(p.temaId()).isEqualTo(5L);
            assertThat(p.temaTitulo()).isEqualTo("Tema 5");
            assertThat(p.titulo()).isNull();
            assertThat(p.autorNombre()).isEqualTo("Valentina");
        });
    }

    @Test
    void restauraUnComentarioBaneado() {
        Comentario c = Datos.comentario(3L, EstadoPublicacion.BANEADO);
        when(comentarios.findById(3L)).thenReturn(Optional.of(c));

        PublicacionResponse r = estrategiaComentario.cambiarEstado(3L, EstadoPublicacion.PUBLICADO);

        assertThat(c.getEstado()).isEqualTo(EstadoPublicacion.PUBLICADO);
        assertThat(r.estado()).isEqualTo(EstadoPublicacion.PUBLICADO);
    }

    @Test
    void noRestauraUnComentarioYaPublicadoNiUnoInexistente() {
        when(comentarios.findById(3L)).thenReturn(Optional.of(Datos.comentario(3L, EstadoPublicacion.PUBLICADO)));
        when(comentarios.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> estrategiaComentario.cambiarEstado(3L, EstadoPublicacion.PUBLICADO))
                .hasMessage("El comentario con id 3 ya está publicado");
        assertThatThrownBy(() -> estrategiaComentario.cambiarEstado(99L, EstadoPublicacion.PUBLICADO))
                .hasMessage("No existe el comentario con id 99");
    }

    @Test
    void cuentaLosComentariosPorEstado() {
        when(comentarios.contarPorEstado()).thenReturn(List.<Object[]>of(new Object[] {EstadoPublicacion.BANEADO, 2L}));

        assertThat(estrategiaComentario.contarPorEstado()).isEqualTo(Map.of(EstadoPublicacion.BANEADO, 2L));
    }
}
