package cl.duoc.foro.usuarios.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos para recuperar la contraseña. Cada paso usa lo que necesita:
 * pedir el código (email), comprobarlo (email + codigo) y restablecer (email + codigo + password).
 */
public record RecuperacionRequest(
        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        String email,

        @Pattern(regexp = "^\\s*\\d{6}\\s*$", message = "El código tiene 6 dígitos")
        String codigo,

        @Size(min = 8, max = 60, message = "La clave debe tener entre 8 y 60 caracteres")
        String password) {
}
