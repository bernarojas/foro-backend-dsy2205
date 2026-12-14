package cl.duoc.foro.foro.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

import cl.duoc.foro.foro.model.Categoria;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CategoriaResponse(
        Long id,
        String nombre,
        String descripcion,
        String icono,
        String color,
        Long cantidadTemas,
        Long cantidadComentarios,
        LocalDateTime ultimaPublicacion) {

    public static CategoriaResponse de(Categoria c) {
        return new CategoriaResponse(c.getId(), c.getNombre(), c.getDescripcion(), icono(c.getIcono()),
                color(c.getColor()), null, null, null);
    }

    public static String icono(String icono) {
        return icono == null ? Categoria.ICONO_POR_DEFECTO : icono;
    }

    public static String color(String color) {
        return color == null ? Categoria.COLOR_POR_DEFECTO : color;
    }
}
