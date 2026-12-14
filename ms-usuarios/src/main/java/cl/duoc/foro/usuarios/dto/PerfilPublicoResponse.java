package cl.duoc.foro.usuarios.dto;

import java.time.LocalDateTime;

import cl.duoc.foro.usuarios.model.Usuario;

/**
 * Lo que cualquiera puede ver de una cuenta (sin correo ni estado): lo usa el FrontEnd
 * para mostrar el avatar, el rol y la biografía del autor de un tema o comentario.
 */
public record PerfilPublicoResponse(
        Long id,
        String nombre,
        String rol,
        String biografia,
        String color,
        LocalDateTime fechaRegistro) {

    public static PerfilPublicoResponse de(Usuario u) {
        UsuarioResponse completo = UsuarioResponse.de(u);
        return new PerfilPublicoResponse(completo.id(), completo.nombre(), completo.rol(), completo.biografia(),
                completo.color(), completo.fechaRegistro());
    }
}
