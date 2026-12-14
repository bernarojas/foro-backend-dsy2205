package cl.duoc.foro.foro.dto;

import java.time.LocalDateTime;

import cl.duoc.foro.foro.model.Comentario;
import cl.duoc.foro.foro.model.EstadoPublicacion;

/** Un comentario del usuario de la sesión, con el título del tema donde lo escribió. */
public record MiComentarioResponse(
        Long id,
        Long temaId,
        String temaTitulo,
        String contenido,
        EstadoPublicacion estado,
        LocalDateTime fechaCreacion) {

    public static MiComentarioResponse de(Comentario c) {
        return new MiComentarioResponse(c.getId(), c.getTema().getId(), c.getTema().getTitulo(),
                c.getContenido(), c.getEstado(), c.getFechaCreacion());
    }
}
