package cl.duoc.foro.foro.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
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
import org.mockito.InOrder;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import cl.duoc.foro.foro.Datos;
import cl.duoc.foro.foro.dto.ComentarioResponse;
import cl.duoc.foro.foro.dto.TemaActualizarRequest;
import cl.duoc.foro.foro.dto.TemaDetalleResponse;
import cl.duoc.foro.foro.dto.TemaRequest;
import cl.duoc.foro.foro.dto.TemaResumenResponse;
import cl.duoc.foro.foro.exception.ApiException;
import cl.duoc.foro.foro.model.Categoria;
import cl.duoc.foro.foro.model.Comentario;
import cl.duoc.foro.foro.model.EstadoPublicacion;
import cl.duoc.foro.foro.model.Tema;
import cl.duoc.foro.foro.repository.ComentarioRepository;
import cl.duoc.foro.foro.repository.TemaRepository;
import cl.duoc.foro.foro.security.UsuarioSesion;

/** Reglas de los temas, con los repositorios y el servicio de categorías simulados (Mockito). */
class TemaServiceTest {

    private TemaRepository temas;
    private ComentarioRepository comentarios;
    private CategoriaService categorias;
    private TemaService service;

    @BeforeEach
    void preparar() {
        temas = mock(TemaRepository.class);
        comentarios = mock(ComentarioRepository.class);
        categorias = mock(CategoriaService.class);
        service = new TemaService(temas, comentarios, categorias);
    }

    private static Object[] fila(Tema t, long cantidad, LocalDateTime ultimo) {
        return new Object[] {t, cantidad, ultimo};
    }

    // ---- Búsqueda --------------------------------------------------------

    @Test
    void buscarArmaElPatronDelTextoEnMinusculasYConvierteLasFilas() {
        Tema t = Datos.tema(1L, EstadoPublicacion.PUBLICADO);
        when(temas.buscar("%spring boot%", null, null))
                .thenReturn(List.<Object[]>of(fila(t, 4L, Datos.FECHA_COMENTARIO)));

        List<TemaResumenResponse> r = service.buscar("  Spring BOOT ", null, null);

        assertThat(r).hasSize(1);
        assertThat(r.get(0).id()).isEqualTo(1L);
        assertThat(r.get(0).cantidadComentarios()).isEqualTo(4L);
        assertThat(r.get(0).ultimaActividad()).isEqualTo(Datos.FECHA_COMENTARIO);
        verifyNoInteractions(categorias);
    }

    @Test
    void buscarSinTextoNoFiltraPorTexto() {
        service.buscar(null, null, 3L);
        service.buscar("   ", null, 3L);

        verify(temas, org.mockito.Mockito.times(2)).buscar(null, null, 3L);
    }

    @Test
    void buscarPorCategoriaVerificaQueExista() {
        when(categorias.buscar(10L)).thenReturn(Datos.categoria(10L, "Programación"));

        service.buscar(null, 10L, null);

        verify(categorias).buscar(10L);
        verify(temas).buscar(null, 10L, null);
    }

    @Test
    void buscarPorUnaCategoriaInexistenteResponde404() {
        when(categorias.buscar(99L)).thenThrow(ApiException.noEncontrado("No existe la categoría con id 99"));

        assertThatThrownBy(() -> service.buscar("java", 99L, null)).hasMessageContaining("categoría con id 99");
        verifyNoInteractions(temas);
    }

    @Test
    void buscarCombinaTextoCategoriaYAutor() {
        service.buscar("Java", 10L, 3L);

        verify(temas).buscar("%java%", 10L, 3L);
    }

    @Test
    void misTemasIncluyenLosBaneados() {
        Tema publicado = Datos.tema(1L, EstadoPublicacion.PUBLICADO);
        Tema baneado = Datos.tema(2L, EstadoPublicacion.BANEADO);
        when(temas.delAutor(3L)).thenReturn(List.of(fila(publicado, 0L, null), fila(baneado, 2L, null)));

        List<TemaResumenResponse> r = service.delAutor(3L);

        assertThat(r).extracting(TemaResumenResponse::estado)
                .containsExactly(EstadoPublicacion.PUBLICADO, EstadoPublicacion.BANEADO);
    }

    // ---- Más comentados --------------------------------------------------

    @Test
    void masComentadosPideLaPrimeraPaginaConElLimite() {
        Tema t = Datos.tema(1L, EstadoPublicacion.PUBLICADO);
        when(temas.masComentados(any(Pageable.class))).thenReturn(List.<Object[]>of(fila(t, 12, null)));

        List<TemaResumenResponse> r = service.masComentados(5);

        ArgumentCaptor<Pageable> pagina = ArgumentCaptor.forClass(Pageable.class);
        verify(temas).masComentados(pagina.capture());
        assertThat(pagina.getValue().getPageNumber()).isZero();
        assertThat(pagina.getValue().getPageSize()).isEqualTo(5);
        assertThat(r.get(0).cantidadComentarios()).isEqualTo(12L);
    }

    @Test
    void masComentadosAceptaLosLimitesDelRango() {
        service.masComentados(1);
        service.masComentados(20);

        verify(temas, org.mockito.Mockito.times(2)).masComentados(any(Pageable.class));
    }

    @Test
    void masComentadosFueraDeRangoResponde400() {
        for (int limite : new int[] {0, -1, 21}) {
            assertThatThrownBy(() -> service.masComentados(limite))
                    .isInstanceOf(ApiException.class)
                    .hasMessage("El límite debe estar entre 1 y 20")
                    .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
        verifyNoInteractions(temas);
    }

    // ---- Ver un tema -----------------------------------------------------

    @Test
    void cualquieraVeUnTemaPublicadoConSusComentariosPublicados() {
        Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
        when(temas.findById(5L)).thenReturn(Optional.of(t));
        when(comentarios.findByTemaIdOrderByFechaCreacionAsc(5L)).thenReturn(List.of(
                Datos.comentario(1L, t, EstadoPublicacion.PUBLICADO),
                Datos.comentario(2L, t, EstadoPublicacion.BANEADO),
                Datos.comentario(3L, t, EstadoPublicacion.PUBLICADO)));

        TemaDetalleResponse r = service.obtener(5L, null);

        assertThat(r.id()).isEqualTo(5L);
        assertThat(r.categoria()).isEqualTo("Programación");
        assertThat(r.comentarios()).extracting(ComentarioResponse::id).containsExactly(1L, 3L);
        assertThat(r.cantidadComentarios()).isEqualTo(2);
    }

    @Test
    void elStaffVeLosComentariosBaneadosPeroNoLosCuenta() {
        Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
        when(temas.findById(5L)).thenReturn(Optional.of(t));
        when(comentarios.findByTemaIdOrderByFechaCreacionAsc(5L)).thenReturn(List.of(
                Datos.comentario(1L, t, EstadoPublicacion.PUBLICADO),
                Datos.comentario(2L, t, EstadoPublicacion.BANEADO)));

        for (UsuarioSesion staff : List.of(Datos.MODERADOR, Datos.ADMIN)) {
            TemaDetalleResponse r = service.obtener(5L, staff);

            assertThat(r.comentarios()).extracting(ComentarioResponse::id).containsExactly(1L, 2L);
            assertThat(r.cantidadComentarios()).isEqualTo(1);
        }
    }

    @Test
    void elAutorDeUnComentarioBaneadoLoVeYLosDemasNo() {
        Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
        when(temas.findById(5L)).thenReturn(Optional.of(t));
        when(comentarios.findByTemaIdOrderByFechaCreacionAsc(5L)).thenReturn(List.of(
                Datos.comentario(2L, t, EstadoPublicacion.BANEADO)));

        assertThat(service.obtener(5L, Datos.OTRA).comentarios()).hasSize(1);
        // ni el autor del tema ni otro usuario ven el comentario baneado de otra persona
        assertThat(service.obtener(5L, Datos.USUARIO).comentarios()).isEmpty();
        assertThat(service.obtener(5L, Datos.AJENO).comentarios()).isEmpty();
    }

    @Test
    void unTemaBaneadoNoExisteParaElPublicoNiParaOtrosUsuarios() {
        when(temas.findById(7L)).thenReturn(Optional.of(Datos.tema(7L, EstadoPublicacion.BANEADO)));

        for (UsuarioSesion sesion : java.util.Arrays.asList(null, Datos.AJENO)) {
            assertThatThrownBy(() -> service.obtener(7L, sesion))
                    .isInstanceOf(ApiException.class)
                    .hasMessage("No existe el tema con id 7")
                    .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        }
        verifyNoInteractions(comentarios);
    }

    @Test
    void unTemaBaneadoLoVenSuAutorYElStaff() {
        when(temas.findById(7L)).thenReturn(Optional.of(Datos.tema(7L, EstadoPublicacion.BANEADO)));

        for (UsuarioSesion sesion : List.of(Datos.USUARIO, Datos.MODERADOR, Datos.ADMIN)) {
            TemaDetalleResponse r = service.obtener(7L, sesion);
            assertThat(r.estado()).isEqualTo(EstadoPublicacion.BANEADO);
        }
    }

    @Test
    void unTemaInexistenteResponde404() {
        when(temas.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtener(99L, Datos.ADMIN))
                .hasMessage("No existe el tema con id 99")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---- Publicar --------------------------------------------------------

    @Test
    void crearTomaElAutorDelTokenYQuedaPublicado() {
        Categoria cat = Datos.categoria(10L, "Programación");
        when(categorias.buscar(10L)).thenReturn(cat);
        when(temas.save(any(Tema.class))).thenAnswer(inv -> {
            Tema t = inv.getArgument(0);
            t.setId(30L);
            t.setFechaCreacion(Datos.FECHA_TEMA);
            return t;
        });

        TemaDetalleResponse r = service.crear(
                new TemaRequest(10L, "  ¿Cómo uso JPA?  ", "  Tengo una duda con JPA  "), Datos.OTRA);

        ArgumentCaptor<Tema> guardado = ArgumentCaptor.forClass(Tema.class);
        verify(temas).save(guardado.capture());
        Tema t = guardado.getValue();
        assertThat(t.getCategoria()).isSameAs(cat);
        assertThat(t.getTitulo()).isEqualTo("¿Cómo uso JPA?");
        assertThat(t.getContenido()).isEqualTo("Tengo una duda con JPA");
        assertThat(t.getAutorId()).isEqualTo(4L);
        assertThat(t.getAutorNombre()).isEqualTo("Valentina");
        assertThat(t.getEstado()).isEqualTo(EstadoPublicacion.PUBLICADO);
        assertThat(r.id()).isEqualTo(30L);
        assertThat(r.categoriaId()).isEqualTo(10L);
        assertThat(r.comentarios()).isEmpty();
        assertThat(r.cantidadComentarios()).isZero();
    }

    @Test
    void crearEnUnaCategoriaInexistenteNoGuarda() {
        when(categorias.buscar(99L)).thenThrow(ApiException.noEncontrado("No existe la categoría con id 99"));
        TemaRequest req = new TemaRequest(99L, "Título válido", "Contenido");

        assertThatThrownBy(() -> service.crear(req, Datos.USUARIO)).hasMessageContaining("categoría con id 99");
        verify(temas, never()).save(any());
    }

    // ---- Modificar -------------------------------------------------------

    @Test
    void elAutorModificaTituloContenidoYCategoria() {
        Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
        Categoria nueva = Datos.categoria(20L, "Juegos");
        when(temas.findById(5L)).thenReturn(Optional.of(t));
        when(categorias.buscar(20L)).thenReturn(nueva);

        TemaDetalleResponse r = service.actualizar(5L,
                new TemaActualizarRequest(20L, "  Título nuevo  ", "  Contenido nuevo "), Datos.USUARIO);

        assertThat(t.getCategoria()).isSameAs(nueva);
        assertThat(t.getTitulo()).isEqualTo("Título nuevo");
        assertThat(t.getContenido()).isEqualTo("Contenido nuevo");
        assertThat(r.titulo()).isEqualTo("Título nuevo");
        assertThat(r.categoria()).isEqualTo("Juegos");
        verify(temas).flush();
    }

    @Test
    void modificarSoloCambiaLoQueViene() {
        Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
        Categoria original = t.getCategoria();
        when(temas.findById(5L)).thenReturn(Optional.of(t));

        service.actualizar(5L, new TemaActualizarRequest(null, null, "Solo el contenido"), Datos.USUARIO);

        assertThat(t.getCategoria()).isSameAs(original);
        assertThat(t.getTitulo()).isEqualTo("Tema 5");
        assertThat(t.getContenido()).isEqualTo("Solo el contenido");
        verifyNoInteractions(categorias);

        service.actualizar(5L, new TemaActualizarRequest(null, "Solo el título", null), Datos.USUARIO);

        assertThat(t.getTitulo()).isEqualTo("Solo el título");
        assertThat(t.getContenido()).isEqualTo("Solo el contenido");
    }

    @Test
    void soloElAutorModificaElTemaNiSiquieraElStaff() {
        when(temas.findById(5L)).thenReturn(Optional.of(Datos.tema(5L, EstadoPublicacion.PUBLICADO)));
        TemaActualizarRequest req = new TemaActualizarRequest(null, "Otro título", null);

        for (UsuarioSesion sesion : List.of(Datos.AJENO, Datos.MODERADOR, Datos.ADMIN)) {
            assertThatThrownBy(() -> service.actualizar(5L, req, sesion))
                    .isInstanceOf(ApiException.class)
                    .hasMessage("Solo el autor puede modificar el tema")
                    .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        }
        verify(temas, never()).flush();
    }

    @Test
    void unTemaBaneadoNoSePuedeModificar() {
        Tema t = Datos.tema(7L, EstadoPublicacion.BANEADO);
        when(temas.findById(7L)).thenReturn(Optional.of(t));
        TemaActualizarRequest req = new TemaActualizarRequest(null, "Otro título", null);

        assertThatThrownBy(() -> service.actualizar(7L, req, Datos.USUARIO))
                .hasMessage("El tema fue baneado por la moderación y no se puede modificar")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(t.getTitulo()).isEqualTo("Tema 7");
    }

    @Test
    void elTituloOElContenidoNoPuedenQuedarVacios() {
        when(temas.findById(5L)).thenReturn(Optional.of(Datos.tema(5L, EstadoPublicacion.PUBLICADO)));
        TemaActualizarRequest tituloVacio = new TemaActualizarRequest(null, "     ", null);
        TemaActualizarRequest contenidoVacio = new TemaActualizarRequest(null, null, "   ");

        assertThatThrownBy(() -> service.actualizar(5L, tituloVacio, Datos.USUARIO))
                .hasMessage("El título no puede quedar vacío")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThatThrownBy(() -> service.actualizar(5L, contenidoVacio, Datos.USUARIO))
                .hasMessage("El contenido no puede quedar vacío");
        verify(temas, never()).flush();
    }

    // ---- Eliminar --------------------------------------------------------

    @Test
    void elAutorElModeradorYElAdministradorEliminanElTemaYSusComentarios() {
        for (UsuarioSesion sesion : List.of(Datos.USUARIO, Datos.MODERADOR, Datos.ADMIN)) {
            TemaRepository repo = mock(TemaRepository.class);
            ComentarioRepository repoComentarios = mock(ComentarioRepository.class);
            Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
            when(repo.findById(5L)).thenReturn(Optional.of(t));

            new TemaService(repo, repoComentarios, categorias).eliminar(5L, sesion);

            InOrder orden = inOrder(repoComentarios, repo);
            orden.verify(repoComentarios).eliminarDelTema(5L);
            orden.verify(repo).delete(t);
        }
    }

    @Test
    void otroUsuarioNoEliminaElTema() {
        when(temas.findById(5L)).thenReturn(Optional.of(Datos.tema(5L, EstadoPublicacion.PUBLICADO)));

        assertThatThrownBy(() -> service.eliminar(5L, Datos.AJENO))
                .hasMessage("Solo el autor, un MODERADOR o un ADMINISTRADOR puede eliminar el tema")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(comentarios, never()).eliminarDelTema(anyLong());
        verify(temas, never()).delete(any());
    }

    @Test
    void eliminarUnTemaInexistenteResponde404() {
        when(temas.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.eliminar(99L, Datos.ADMIN)).hasMessage("No existe el tema con id 99");
        verifyNoInteractions(comentarios);
    }

    // ---- Métodos de apoyo para ComentarioService -------------------------

    @Test
    void comentariosVisiblesSinSesionSoloLosPublicados() {
        Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
        Comentario publicado = Datos.comentario(1L, t, EstadoPublicacion.PUBLICADO);
        Comentario baneado = Datos.comentario(2L, t, EstadoPublicacion.BANEADO);
        when(comentarios.findByTemaIdOrderByFechaCreacionAsc(5L)).thenReturn(List.of(publicado, baneado));

        assertThat(service.comentariosVisibles(5L, null)).extracting(ComentarioResponse::id).containsExactly(1L);
        assertThat(service.comentariosVisibles(5L, Datos.OTRA)).extracting(ComentarioResponse::id)
                .containsExactly(1L, 2L);
    }
}
