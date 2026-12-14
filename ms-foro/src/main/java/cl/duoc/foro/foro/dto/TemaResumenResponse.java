package cl.duoc.foro.foro.dto;

import java.time.LocalDateTime;

import cl.duoc.foro.foro.model.EstadoPublicacion;
import cl.duoc.foro.foro.model.Tema;

/**
 * Un tema en un listado: el contenido va recortado.
 * ultimaActividad es la fecha del último comentario publicado (o la del tema si nadie ha comentado).
 */
public record TemaResumenResponse(
        Long id,
        String titulo,
        String extracto,
        Long categoriaId,
        String categoria,
        Long autorId,
        String autorNombre,
        EstadoPublicacion estado,
        long cantidadComentarios,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaActualizacion,
        LocalDateTime ultimaActividad) {

    private static final int LARGO_EXTRACTO = 120;

    public static TemaResumenResponse de(Tema t, long cantidadComentarios, LocalDateTime ultimoComentario) {
        String contenido = t.getContenido();
        String extracto = contenido.length() <= LARGO_EXTRACTO
                ? contenido
                : contenido.substring(0, LARGO_EXTRACTO).trim() + "…";
        LocalDateTime ultimaActividad = ultimoComentario != null && ultimoComentario.isAfter(t.getFechaCreacion())
                ? ultimoComentario
                : t.getFechaCreacion();
        return new TemaResumenResponse(t.getId(), t.getTitulo(), extracto,
                t.getCategoria().getId(), t.getCategoria().getNombre(),
                t.getAutorId(), t.getAutorNombre(), t.getEstado(), cantidadComentarios,
                t.getFechaCreacion(), t.getFechaActualizacion(), ultimaActividad);
    }

    /** Arma la respuesta desde una fila [Tema, cantidadComentarios, ultimoComentario] de TemaRepository. */
    public static TemaResumenResponse deFila(Object[] fila) {
        return de((Tema) fila[0], ((Number) fila[1]).longValue(), (LocalDateTime) fila[2]);
    }
}
