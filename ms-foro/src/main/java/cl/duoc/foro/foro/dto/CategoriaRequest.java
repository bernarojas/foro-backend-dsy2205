package cl.duoc.foro.foro.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CategoriaRequest(
        @NotBlank(message = "El nombre de la categoría es obligatorio")
        @Size(max = 60, message = "El nombre no puede superar 60 caracteres")
        String nombre,

        @Size(max = 250, message = "La descripción no puede superar 250 caracteres")
        String descripcion,

        /** Opcional: clase de Bootstrap Icons. */
        @Pattern(regexp = "^bi-[a-z0-9-]{1,37}$", message = "El ícono debe ser una clase de Bootstrap Icons, por ejemplo bi-controller")
        String icono,

        /** Opcional: color en formato #RRGGBB. */
        @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "El color debe tener el formato #RRGGBB")
        String color) {
}
