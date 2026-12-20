package cl.duoc.foro.foro.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import cl.duoc.foro.foro.Datos;
import cl.duoc.foro.foro.dto.CategoriaRequest;
import cl.duoc.foro.foro.dto.CategoriaResponse;
import cl.duoc.foro.foro.exception.ApiException;
import cl.duoc.foro.foro.model.Categoria;
import cl.duoc.foro.foro.repository.CategoriaRepository;
import cl.duoc.foro.foro.repository.TemaRepository;

/** Reglas de las categorías, con los repositorios simulados (Mockito). */
class CategoriaServiceTest {

    private static final LocalDateTime ANTES = LocalDateTime.of(2026, 10, 1, 9, 0);
    private static final LocalDateTime DESPUES = LocalDateTime.of(2026, 11, 15, 18, 0);

    private CategoriaRepository categorias;
    private TemaRepository temas;
    private CategoriaService service;

    @BeforeEach
    void preparar() {
        categorias = mock(CategoriaRepository.class);
        temas = mock(TemaRepository.class);
        service = new CategoriaService(categorias, temas);
    }

    private static Object[] fila(long id, String nombre, String icono, String color, long nTemas, long nComentarios,
                                 LocalDateTime ultimoTema, LocalDateTime ultimoComentario) {
        return new Object[] {id, nombre, "Descripción " + nombre, icono, color, nTemas, nComentarios,
            ultimoTema, ultimoComentario};
    }

    // ---- Listar y obtener ------------------------------------------------

    @Test
    void listarArmaLaEstadisticaDeCadaCategoria() {
        when(categorias.estadisticas()).thenReturn(List.<Object[]>of(
                fila(1L, "Juegos", "bi-controller", "#ff0000", 3L, 7L, ANTES, DESPUES)));

        List<CategoriaResponse> r = service.listar();

        assertThat(r).hasSize(1);
        CategoriaResponse c = r.get(0);
        assertThat(c.id()).isEqualTo(1L);
        assertThat(c.nombre()).isEqualTo("Juegos");
        assertThat(c.descripcion()).isEqualTo("Descripción Juegos");
        assertThat(c.icono()).isEqualTo("bi-controller");
        assertThat(c.color()).isEqualTo("#ff0000");
        assertThat(c.cantidadTemas()).isEqualTo(3L);
        assertThat(c.cantidadComentarios()).isEqualTo(7L);
        assertThat(c.ultimaPublicacion()).isEqualTo(DESPUES);
    }

    @Test
    void laUltimaPublicacionEsLaMasRecienteEntreTemaYComentario() {
        when(categorias.estadisticas()).thenReturn(List.of(
                fila(1L, "A", null, null, 1L, 1L, DESPUES, ANTES),   // el tema es más nuevo
                fila(2L, "B", null, null, 1L, 1L, ANTES, DESPUES),   // el comentario es más nuevo
                fila(3L, "C", null, null, 1L, 0L, ANTES, null),      // sin comentarios
                fila(4L, "D", null, null, 0L, 0L, null, null),       // sin temas
                fila(5L, "E", null, null, 0L, 0L, null, DESPUES)));  // solo la fecha del comentario

        List<CategoriaResponse> r = service.listar();

        assertThat(r).extracting(CategoriaResponse::ultimaPublicacion)
                .containsExactly(DESPUES, DESPUES, ANTES, null, DESPUES);
    }

    @Test
    void sinIconoNiColorGuardadosUsaLosPorDefecto() {
        when(categorias.estadisticas()).thenReturn(List.<Object[]>of(
                fila(1L, "General", null, null, 0L, 0L, null, null)));

        CategoriaResponse c = service.listar().get(0);

        assertThat(c.icono()).isEqualTo(Categoria.ICONO_POR_DEFECTO);
        assertThat(c.color()).isEqualTo(Categoria.COLOR_POR_DEFECTO);
        assertThat(c.cantidadTemas()).isZero();
    }

    @Test
    void obtenerBuscaLaCategoriaEnLaEstadistica() {
        when(categorias.estadisticas()).thenReturn(List.of(
                fila(1L, "Juegos", null, null, 2L, 1L, ANTES, null),
                fila(2L, "Música", null, null, 5L, 9L, ANTES, DESPUES)));

        CategoriaResponse c = service.obtener(2L);

        assertThat(c.nombre()).isEqualTo("Música");
        assertThat(c.cantidadTemas()).isEqualTo(5L);
    }

    @Test
    void obtenerUnaCategoriaInexistenteResponde404() {
        when(categorias.estadisticas()).thenReturn(List.<Object[]>of(
                fila(1L, "Juegos", null, null, 0L, 0L, null, null)));

        assertThatThrownBy(() -> service.obtener(99L))
                .isInstanceOf(ApiException.class)
                .hasMessage("No existe la categoría con id 99")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---- Permisos --------------------------------------------------------

    @Test
    void soloElAdministradorAdministraLasCategorias() {
        CategoriaRequest req = new CategoriaRequest("Nueva", null, null, null);

        for (var sesion : List.of(Datos.MODERADOR, Datos.USUARIO)) {
            assertThatThrownBy(() -> service.crear(req, sesion))
                    .isInstanceOf(ApiException.class)
                    .hasMessage("Solo un ADMINISTRADOR puede administrar las categorías")
                    .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThatThrownBy(() -> service.actualizar(1L, req, sesion)).hasMessageContaining("ADMINISTRADOR");
            assertThatThrownBy(() -> service.eliminar(1L, sesion)).hasMessageContaining("ADMINISTRADOR");
        }
        verifyNoInteractions(categorias, temas);
    }

    // ---- Crear -----------------------------------------------------------

    @Test
    void crearGuardaLaCategoriaConElNombreLimpioYElColorEnMinusculas() {
        when(categorias.save(any(Categoria.class))).thenAnswer(inv -> {
            Categoria c = inv.getArgument(0);
            c.setId(8L);
            return c;
        });

        CategoriaResponse r = service.crear(
                new CategoriaRequest("  Cine  ", "Películas y series", "bi-film", "#AABBCC"), Datos.ADMIN);

        ArgumentCaptor<Categoria> guardada = ArgumentCaptor.forClass(Categoria.class);
        verify(categorias).save(guardada.capture());
        Categoria c = guardada.getValue();
        assertThat(c.getNombre()).isEqualTo("Cine");
        assertThat(c.getDescripcion()).isEqualTo("Películas y series");
        assertThat(c.getIcono()).isEqualTo("bi-film");
        assertThat(c.getColor()).isEqualTo("#aabbcc");
        assertThat(r.id()).isEqualTo(8L);
        assertThat(r.nombre()).isEqualTo("Cine");
        assertThat(r.cantidadTemas()).isNull();
        verify(categorias).existsByNombreIgnoreCase("Cine");
    }

    @Test
    void crearSinIconoNiColorLosGuardaNulosYRespondeLosPorDefecto() {
        when(categorias.save(any(Categoria.class))).thenAnswer(inv -> inv.getArgument(0));

        CategoriaResponse r = service.crear(new CategoriaRequest("Cine", null, null, null), Datos.ADMIN);

        ArgumentCaptor<Categoria> guardada = ArgumentCaptor.forClass(Categoria.class);
        verify(categorias).save(guardada.capture());
        assertThat(guardada.getValue().getIcono()).isNull();
        assertThat(guardada.getValue().getColor()).isNull();
        assertThat(r.icono()).isEqualTo(Categoria.ICONO_POR_DEFECTO);
        assertThat(r.color()).isEqualTo(Categoria.COLOR_POR_DEFECTO);
    }

    @Test
    void noSeCreaUnaCategoriaConUnNombreRepetido() {
        when(categorias.existsByNombreIgnoreCase("Juegos")).thenReturn(true);
        CategoriaRequest req = new CategoriaRequest(" Juegos ", null, null, null);

        assertThatThrownBy(() -> service.crear(req, Datos.ADMIN))
                .isInstanceOf(ApiException.class)
                .hasMessage("Ya existe la categoría Juegos")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        verify(categorias, never()).save(any());
    }

    // ---- Actualizar ------------------------------------------------------

    @Test
    void actualizarCambiaNombreDescripcionIconoYColor() {
        Categoria existente = Datos.categoria(10L, "Programación");
        when(categorias.findById(10L)).thenReturn(Optional.of(existente));

        CategoriaResponse r = service.actualizar(10L,
                new CategoriaRequest("  Desarrollo ", "Código", "bi-terminal", "#FFAA00"), Datos.ADMIN);

        assertThat(existente.getNombre()).isEqualTo("Desarrollo");
        assertThat(existente.getDescripcion()).isEqualTo("Código");
        assertThat(existente.getIcono()).isEqualTo("bi-terminal");
        assertThat(existente.getColor()).isEqualTo("#ffaa00");
        assertThat(r.id()).isEqualTo(10L);
        assertThat(r.nombre()).isEqualTo("Desarrollo");
        verify(categorias).existsByNombreIgnoreCaseAndIdNot("Desarrollo", 10L);
    }

    @Test
    void actualizarSinIconoNiColorConservaLosQueTenia() {
        Categoria existente = Datos.categoria(10L, "Programación");
        when(categorias.findById(10L)).thenReturn(Optional.of(existente));

        CategoriaResponse r = service.actualizar(10L, new CategoriaRequest("Programación", null, null, null),
                Datos.ADMIN);

        assertThat(existente.getIcono()).isEqualTo("bi-code-slash");
        assertThat(existente.getColor()).isEqualTo("#123abc");
        assertThat(existente.getDescripcion()).isNull();
        assertThat(r.icono()).isEqualTo("bi-code-slash");
    }

    @Test
    void actualizarConElNombreDeOtraCategoriaResponde409() {
        Categoria existente = Datos.categoria(10L, "Programación");
        when(categorias.findById(10L)).thenReturn(Optional.of(existente));
        when(categorias.existsByNombreIgnoreCaseAndIdNot("Juegos", 10L)).thenReturn(true);
        CategoriaRequest req = new CategoriaRequest("Juegos", null, null, null);

        assertThatThrownBy(() -> service.actualizar(10L, req, Datos.ADMIN))
                .hasMessage("Ya existe otra categoría llamada Juegos")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(existente.getNombre()).isEqualTo("Programación");
    }

    @Test
    void actualizarUnaCategoriaInexistenteResponde404() {
        when(categorias.findById(99L)).thenReturn(Optional.empty());
        CategoriaRequest req = new CategoriaRequest("X", null, null, null);

        assertThatThrownBy(() -> service.actualizar(99L, req, Datos.ADMIN))
                .hasMessage("No existe la categoría con id 99")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---- Eliminar --------------------------------------------------------

    @Test
    void eliminarUnaCategoriaSinTemas() {
        Categoria existente = Datos.categoria(10L, "Programación");
        when(categorias.findById(10L)).thenReturn(Optional.of(existente));
        when(temas.existsByCategoriaId(10L)).thenReturn(false);

        service.eliminar(10L, Datos.ADMIN);

        verify(categorias).delete(existente);
    }

    @Test
    void unaCategoriaConTemasNoSeElimina() {
        when(categorias.findById(10L)).thenReturn(Optional.of(Datos.categoria(10L, "Programación")));
        when(temas.existsByCategoriaId(10L)).thenReturn(true);

        assertThatThrownBy(() -> service.eliminar(10L, Datos.ADMIN))
                .hasMessage("No se puede eliminar: la categoría Programación tiene temas")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        verify(categorias, never()).delete(any());
    }

    @Test
    void eliminarUnaCategoriaInexistenteResponde404() {
        when(categorias.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.eliminar(99L, Datos.ADMIN)).hasMessageContaining("id 99");
        verify(temas, never()).existsByCategoriaId(any());
        verify(categorias, never()).delete(any());
    }

    @Test
    void buscarDevuelveLaEntidad() {
        Categoria existente = Datos.categoria(10L, "Programación");
        when(categorias.findById(10L)).thenReturn(Optional.of(existente));

        assertThat(service.buscar(10L)).isSameAs(existente);
    }
}
