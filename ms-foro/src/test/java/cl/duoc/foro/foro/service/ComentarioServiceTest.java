package cl.duoc.foro.foro.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import cl.duoc.foro.foro.Datos;
import cl.duoc.foro.foro.dto.ComentarioRequest;
import cl.duoc.foro.foro.dto.ComentarioResponse;
import cl.duoc.foro.foro.dto.MiComentarioResponse;
import cl.duoc.foro.foro.exception.ApiException;
import cl.duoc.foro.foro.model.Comentario;
import cl.duoc.foro.foro.model.EstadoPublicacion;
import cl.duoc.foro.foro.model.Tema;
import cl.duoc.foro.foro.repository.ComentarioRepository;
import cl.duoc.foro.foro.security.UsuarioSesion;

/** Reglas de los comentarios, con el repositorio y el servicio de temas simulados (Mockito). */
class ComentarioServiceTest {

    private ComentarioRepository comentarios;
    private TemaService temas;
    private ComentarioService service;

    @BeforeEach
    void preparar() {
        comentarios = mock(ComentarioRepository.class);
        temas = mock(TemaService.class);
        service = new ComentarioService(comentarios, temas);
    }

    // ---- Listar ----------------------------------------------------------

    @Test
    void listarDelTemaVerificaQueElTemaSeaVisibleYDevuelveLosComentariosVisibles() {
        Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
        List<ComentarioResponse> visibles = List.of(
                ComentarioResponse.de(Datos.comentario(1L, t, EstadoPublicacion.PUBLICADO)));
        when(temas.buscarVisible(5L, Datos.AJENO)).thenReturn(t);
        when(temas.comentariosVisibles(5L, Datos.AJENO)).thenReturn(visibles);

        assertThat(service.listarDelTema(5L, Datos.AJENO)).isEqualTo(visibles);
        verify(temas).buscarVisible(5L, Datos.AJENO);
    }

    @Test
    void listarDeUnTemaBaneadoONoVisibleResponde404() {
        when(temas.buscarVisible(7L, null)).thenThrow(ApiException.noEncontrado("No existe el tema con id 7"));

        assertThatThrownBy(() -> service.listarDelTema(7L, null)).hasMessage("No existe el tema con id 7");
        verify(temas, never()).comentariosVisibles(any(), any());
    }

    @Test
    void misComentariosTraenElTituloDelTemaEIncluyenLosBaneados() {
        Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
        when(comentarios.findByAutorIdOrderByFechaCreacionDesc(4L)).thenReturn(List.of(
                Datos.comentario(2L, t, EstadoPublicacion.BANEADO),
                Datos.comentario(1L, t, EstadoPublicacion.PUBLICADO)));

        List<MiComentarioResponse> r = service.delAutor(4L);

        assertThat(r).extracting(MiComentarioResponse::id).containsExactly(2L, 1L);
        assertThat(r).extracting(MiComentarioResponse::estado)
                .containsExactly(EstadoPublicacion.BANEADO, EstadoPublicacion.PUBLICADO);
        assertThat(r.get(0).temaId()).isEqualTo(5L);
        assertThat(r.get(0).temaTitulo()).isEqualTo("Tema 5");
    }

    // ---- Obtener ---------------------------------------------------------

    @Test
    void cualquieraVeUnComentarioPublicado() {
        when(comentarios.findById(1L)).thenReturn(Optional.of(Datos.comentario(1L, EstadoPublicacion.PUBLICADO)));

        ComentarioResponse r = service.obtener(1L, null);

        assertThat(r.id()).isEqualTo(1L);
        assertThat(r.temaId()).isEqualTo(5L);
        assertThat(r.autorNombre()).isEqualTo("Valentina");
        assertThat(r.contenido()).isEqualTo("Comentario 1");
    }

    @Test
    void unComentarioBaneadoNoExisteParaElPublicoNiParaOtrosUsuarios() {
        when(comentarios.findById(2L)).thenReturn(Optional.of(Datos.comentario(2L, EstadoPublicacion.BANEADO)));

        // el autor del tema tampoco lo ve: solo cuenta el autor del comentario
        for (UsuarioSesion sesion : Arrays.asList(null, Datos.AJENO, Datos.USUARIO)) {
            assertThatThrownBy(() -> service.obtener(2L, sesion))
                    .isInstanceOf(ApiException.class)
                    .hasMessage("No existe el comentario con id 2")
                    .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    @Test
    void unComentarioBaneadoLoVenSuAutorYElStaff() {
        when(comentarios.findById(2L)).thenReturn(Optional.of(Datos.comentario(2L, EstadoPublicacion.BANEADO)));

        for (UsuarioSesion sesion : List.of(Datos.OTRA, Datos.MODERADOR, Datos.ADMIN)) {
            assertThat(service.obtener(2L, sesion).estado()).isEqualTo(EstadoPublicacion.BANEADO);
        }
    }

    @Test
    void unComentarioInexistenteResponde404() {
        when(comentarios.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtener(99L, Datos.ADMIN))
                .hasMessage("No existe el comentario con id 99")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---- Comentar --------------------------------------------------------

    @Test
    void comentarGuardaElComentarioConElAutorDelToken() {
        Tema t = Datos.tema(5L, EstadoPublicacion.PUBLICADO);
        when(temas.buscar(5L)).thenReturn(t);
        when(comentarios.save(any(Comentario.class))).thenAnswer(inv -> {
            Comentario c = inv.getArgument(0);
            c.setId(40L);
            return c;
        });

        ComentarioResponse r = service.crear(5L, new ComentarioRequest("  ¡Muy buen aporte!  "), Datos.AJENO);

        ArgumentCaptor<Comentario> guardado = ArgumentCaptor.forClass(Comentario.class);
        verify(comentarios).save(guardado.capture());
        Comentario c = guardado.getValue();
        assertThat(c.getTema()).isSameAs(t);
        assertThat(c.getContenido()).isEqualTo("¡Muy buen aporte!");
        assertThat(c.getAutorId()).isEqualTo(9L);
        assertThat(c.getAutorNombre()).isEqualTo("Pedro");
        assertThat(c.getEstado()).isEqualTo(EstadoPublicacion.PUBLICADO);
        assertThat(r.id()).isEqualTo(40L);
        assertThat(r.temaId()).isEqualTo(5L);
    }

    @Test
    void noSeComentaUnTemaBaneado() {
        when(temas.buscar(7L)).thenReturn(Datos.tema(7L, EstadoPublicacion.BANEADO));
        ComentarioRequest req = new ComentarioRequest("Hola");

        // ni siquiera el autor del tema o el staff
        for (UsuarioSesion sesion : List.of(Datos.USUARIO, Datos.ADMIN)) {
            assertThatThrownBy(() -> service.crear(7L, req, sesion))
                    .isInstanceOf(ApiException.class)
                    .hasMessage("No se puede comentar un tema que no está publicado")
                    .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        }
        verify(comentarios, never()).save(any());
    }

    @Test
    void comentarUnTemaInexistenteResponde404() {
        when(temas.buscar(99L)).thenThrow(ApiException.noEncontrado("No existe el tema con id 99"));
        ComentarioRequest req = new ComentarioRequest("Hola");

        assertThatThrownBy(() -> service.crear(99L, req, Datos.USUARIO)).hasMessage("No existe el tema con id 99");
        verify(comentarios, never()).save(any());
    }

    // ---- Modificar -------------------------------------------------------

    @Test
    void elAutorModificaSuComentario() {
        Comentario c = Datos.comentario(1L, EstadoPublicacion.PUBLICADO);
        when(comentarios.findById(1L)).thenReturn(Optional.of(c));

        ComentarioResponse r = service.actualizar(1L, new ComentarioRequest("  Corregido  "), Datos.OTRA);

        assertThat(c.getContenido()).isEqualTo("Corregido");
        assertThat(r.contenido()).isEqualTo("Corregido");
    }

    @Test
    void soloElAutorModificaElComentarioNiSiquieraElStaff() {
        Comentario c = Datos.comentario(1L, EstadoPublicacion.PUBLICADO);
        when(comentarios.findById(1L)).thenReturn(Optional.of(c));
        ComentarioRequest req = new ComentarioRequest("Cambio");

        for (UsuarioSesion sesion : List.of(Datos.AJENO, Datos.MODERADOR, Datos.ADMIN)) {
            assertThatThrownBy(() -> service.actualizar(1L, req, sesion))
                    .isInstanceOf(ApiException.class)
                    .hasMessage("Solo el autor puede modificar el comentario")
                    .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        }
        assertThat(c.getContenido()).isEqualTo("Comentario 1");
    }

    @Test
    void unComentarioBaneadoNoSePuedeModificar() {
        Comentario c = Datos.comentario(2L, EstadoPublicacion.BANEADO);
        when(comentarios.findById(2L)).thenReturn(Optional.of(c));
        ComentarioRequest req = new ComentarioRequest("Cambio");

        assertThatThrownBy(() -> service.actualizar(2L, req, Datos.OTRA))
                .hasMessage("El comentario fue baneado por la moderación y no se puede modificar")
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(c.getContenido()).isEqualTo("Comentario 2");
    }

    // ---- Eliminar --------------------------------------------------------

    @Test
    void elAutorElModeradorYElAdministradorEliminanElComentario() {
        Comentario c = Datos.comentario(1L, EstadoPublicacion.PUBLICADO);
        when(comentarios.findById(1L)).thenReturn(Optional.of(c));

        for (UsuarioSesion sesion : List.of(Datos.OTRA, Datos.MODERADOR, Datos.ADMIN)) {
            service.eliminar(1L, sesion);
        }

        verify(comentarios, org.mockito.Mockito.times(3)).delete(c);
    }

    @Test
    void otroUsuarioNoEliminaElComentarioAunqueSeaElAutorDelTema() {
        when(comentarios.findById(1L)).thenReturn(Optional.of(Datos.comentario(1L, EstadoPublicacion.PUBLICADO)));

        for (UsuarioSesion sesion : List.of(Datos.AJENO, Datos.USUARIO)) {
            assertThatThrownBy(() -> service.eliminar(1L, sesion))
                    .hasMessage("Solo el autor, un MODERADOR o un ADMINISTRADOR puede eliminar el comentario")
                    .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        }
        verify(comentarios, never()).delete(any());
    }

    @Test
    void eliminarUnComentarioInexistenteResponde404() {
        when(comentarios.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.eliminar(99L, Datos.ADMIN)).hasMessage("No existe el comentario con id 99");
        verify(comentarios, never()).delete(any());
    }
}
