package cl.duoc.foro.foro.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import cl.duoc.foro.foro.model.Categoria;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    /**
     * Estadística por categoría (solo lo publicado). La última publicación es el tema
     * o el comentario más reciente de la categoría.
     * Cada fila: [id, nombre, descripcion, icono, color, cantidadTemas, cantidadComentarios,
     *             ultimoTema, ultimoComentario].
     */
    @Query("""
            SELECT c.id, c.nombre, c.descripcion, c.icono, c.color,
                   COUNT(DISTINCT t.id),
                   COUNT(co.id),
                   MAX(t.fechaCreacion),
                   MAX(co.fechaCreacion)
            FROM Categoria c
                 LEFT JOIN Tema t ON t.categoria = c
                        AND t.estado = cl.duoc.foro.foro.model.EstadoPublicacion.PUBLICADO
                 LEFT JOIN Comentario co ON co.tema = t
                        AND co.estado = cl.duoc.foro.foro.model.EstadoPublicacion.PUBLICADO
            GROUP BY c.id, c.nombre, c.descripcion, c.icono, c.color
            ORDER BY c.nombre
            """)
    List<Object[]> estadisticas();
}
