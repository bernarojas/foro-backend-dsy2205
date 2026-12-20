package cl.duoc.foro.moderacion.service;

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
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import cl.duoc.foro.moderacion.Datos;
import cl.duoc.foro.moderacion.dto.BanearRequest;
import cl.duoc.foro.moderacion.dto.ModeracionResponse;
import cl.duoc.foro.moderacion.dto.PublicacionResponse;
import cl.duoc.foro.moderacion.dto.RestaurarRequest;
import cl.duoc.foro.moderacion.dto.ResumenResponse;
import cl.duoc.foro.moderacion.model.AccionModeracion;
import cl.duoc.foro.moderacion.model.EstadoPublicacion;
import cl.duoc.foro.moderacion.model.Moderacion;
import cl.duoc.foro.moderacion.model.TipoPublicacion;
import cl.duoc.foro.moderacion.repository.ModeracionRepository;
import cl.duoc.foro.moderacion.service.estrategia.EstrategiaModeracion;

/** Reglas de la moderación, con las estrategias y el historial simulados (Mockito). */
class ModeracionServiceTest {

    private EstrategiaModeracion temas;
    private EstrategiaModeracion comentarios;
    private ModeracionRepository historial;
    private ModeracionService service;

    private final PublicacionResponse temaBaneado = PublicacionResponse.de(Datos.tema(7L, EstadoPublicacion.BANEADO));

    @BeforeEach
    void preparar() {
        temas = mock(EstrategiaModeracion.class);
        comentarios = mock(EstrategiaModeracion.class);
        when(temas.tipo()).thenReturn(TipoPublicacion.TEMA);
        when(comentarios.tipo()).thenReturn(TipoPublicacion.COMENTARIO);
        historial = mock(ModeracionRepository.class);
        service = new ModeracionService(List.of(temas, comentarios), historial);
    }

    @Test
    void listarUsaLaEstrategiaDelTipoYArmaElPatronDelTexto() {
        when(temas.listar(EstadoPublicacion.BANEADO, "%java%")).thenReturn(List.of(temaBaneado));

        List<PublicacionResponse> r = service.listar(TipoPublicacion.TEMA, EstadoPublicacion.BANEADO, "  JAVA ",
                Datos.MODERADOR);

        assertThat(r).containsExactly(temaBaneado);
        verifyNoInteractions(historial);
    }

    @Test
    void listarSinTextoNoFiltraPorTexto() {
        service.listar(TipoPublicacion.COMENTARIO, null, null, Datos.ADMIN);
        service.listar(TipoPublicacion.COMENTARIO, null, "   ", Datos.ADMIN);

        verify(comentarios, org.mockito.Mockito.times(2)).listar(null, null);
    }

    @Test
    void unUsuarioComunNoPuedeModerar() {
        assertThatThrownBy(() -> service.listar(TipoPublicacion.TEMA, null, null, Datos.USUARIO))
                .hasMessageContaining("ADMINISTRADOR o un MODERADOR");
        BanearRequest motivo = new BanearRequest("spam");
        assertThatThrownBy(() -> service.banear(TipoPublicacion.TEMA, 1L, motivo, Datos.USUARIO))
                .hasMessageContaining("ADMINISTRADOR o un MODERADOR");
        assertThatThrownBy(() -> service.historial(null, null, null, null, Datos.USUARIO))
                .hasMessageContaining("ADMINISTRADOR o un MODERADOR");
        assertThatThrownBy(() -> service.resumen(Datos.USUARIO))
                .hasMessageContaining("ADMINISTRADOR o un MODERADOR");

        verify(temas, never()).cambiarEstado(any(), any());
        verifyNoInteractions(historial);
    }

    @Test
    void banearCambiaElEstadoYGuardaElHistorialConElModerador() {
        when(temas.cambiarEstado(7L, EstadoPublicacion.BANEADO)).thenReturn(temaBaneado);

        PublicacionResponse r = service.banear(TipoPublicacion.TEMA, 7L, new BanearRequest("  Contenido ofensivo "),
                Datos.MODERADOR);

        assertThat(r).isEqualTo(temaBaneado);
        ArgumentCaptor<Moderacion> guardada = ArgumentCaptor.forClass(Moderacion.class);
        verify(historial).save(guardada.capture());
        Moderacion m = guardada.getValue();
        assertThat(m.getTipo()).isEqualTo(TipoPublicacion.TEMA);
        assertThat(m.getPublicacionId()).isEqualTo(7L);
        assertThat(m.getAccion()).isEqualTo(AccionModeracion.BANEAR);
        assertThat(m.getMotivo()).isEqualTo("Contenido ofensivo");
        assertThat(m.getModeradorId()).isEqualTo(2L);
        assertThat(m.getModeradorNombre()).isEqualTo("Mario Mod");
    }

    @Test
    void restaurarSinCuerpoOConMotivoVacioGuardaElMotivoNulo() {
        service.restaurar(TipoPublicacion.COMENTARIO, 3L, null, Datos.ADMIN);
        service.restaurar(TipoPublicacion.COMENTARIO, 3L, new RestaurarRequest("  "), Datos.ADMIN);

        ArgumentCaptor<Moderacion> guardadas = ArgumentCaptor.forClass(Moderacion.class);
        verify(historial, org.mockito.Mockito.times(2)).save(guardadas.capture());
        assertThat(guardadas.getAllValues())
                .allSatisfy(m -> {
                    assertThat(m.getMotivo()).isNull();
                    assertThat(m.getAccion()).isEqualTo(AccionModeracion.RESTAURAR);
                });
        verify(comentarios, org.mockito.Mockito.times(2)).cambiarEstado(3L, EstadoPublicacion.PUBLICADO);
    }

    @Test
    void restaurarConMotivoLoGuarda() {
        service.restaurar(TipoPublicacion.TEMA, 4L, new RestaurarRequest("Revisado"), Datos.ADMIN);

        ArgumentCaptor<Moderacion> guardada = ArgumentCaptor.forClass(Moderacion.class);
        verify(historial).save(guardada.capture());
        assertThat(guardada.getValue().getMotivo()).isEqualTo("Revisado");
    }

    @Test
    void historialConvierteCadaFila() {
        Moderacion m = new Moderacion();
        m.setId(1L);
        m.setTipo(TipoPublicacion.COMENTARIO);
        m.setPublicacionId(9L);
        m.setAccion(AccionModeracion.BANEAR);
        m.setMotivo("spam");
        m.setModeradorId(2L);
        m.setModeradorNombre("Mario Mod");
        m.setFecha(LocalDateTime.of(2026, 11, 20, 9, 0));
        when(historial.buscar(TipoPublicacion.COMENTARIO, AccionModeracion.BANEAR, 2L, 9L)).thenReturn(List.of(m));

        List<ModeracionResponse> r = service.historial(TipoPublicacion.COMENTARIO, AccionModeracion.BANEAR, 2L, 9L,
                Datos.ADMIN);

        assertThat(r).containsExactly(new ModeracionResponse(1L, TipoPublicacion.COMENTARIO, 9L,
                AccionModeracion.BANEAR, "spam", 2L, "Mario Mod", LocalDateTime.of(2026, 11, 20, 9, 0)));
    }

    @Test
    void resumenSumaLosEstadosYLasAccionesDeCadaModerador() {
        when(temas.contarPorEstado()).thenReturn(Map.of(EstadoPublicacion.PUBLICADO, 6L, EstadoPublicacion.BANEADO, 1L));
        when(comentarios.contarPorEstado()).thenReturn(Map.of(EstadoPublicacion.PUBLICADO, 8L));
        when(historial.accionesPorModerador()).thenReturn(List.of(
                new Object[] {2L, "Mario Mod", 3L, 1L, 4L},
                new Object[] {1, "Ana Admin", 1, 0, 1}));

        ResumenResponse r = service.resumen(Datos.MODERADOR);

        assertThat(r.temas()).isEqualTo(new ResumenResponse.ConteoEstados(6, 1, 7));
        assertThat(r.comentarios()).isEqualTo(new ResumenResponse.ConteoEstados(8, 0, 8));
        assertThat(r.totalAcciones()).isEqualTo(5);
        assertThat(r.moderadores()).containsExactly(
                new ResumenResponse.AccionesModerador(2L, "Mario Mod", 3, 1, 4),
                new ResumenResponse.AccionesModerador(1L, "Ana Admin", 1, 0, 1));
    }
}
