package cl.duoc.foro.usuarios.dto;

import java.time.LocalDateTime;

/** Respuesta al pedir un código de recuperación: hace de "correo simulado". */
public record RecuperacionResponse(
        String email,
        String codigo,
        LocalDateTime expira,
        String mensaje) {
}
