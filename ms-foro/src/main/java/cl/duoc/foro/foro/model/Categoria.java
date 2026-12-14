package cl.duoc.foro.foro.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "FORO_CATEGORIA")
public class Categoria {

    /** Ícono y color para una categoría que no los tiene guardados. */
    public static final String ICONO_POR_DEFECTO = "bi-chat-dots";
    public static final String COLOR_POR_DEFECTO = "#1d4ed8";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID")
    private Long id;

    @Column(name = "NOMBRE", nullable = false, length = 60)
    private String nombre;

    @Column(name = "DESCRIPCION", length = 250)
    private String descripcion;

    /** Clase de Bootstrap Icons que muestra el FrontEnd, por ejemplo "bi-controller". */
    @Column(name = "ICONO", length = 40)
    private String icono;

    /** Color de la categoría en formato #RRGGBB. */
    @Column(name = "COLOR", length = 7)
    private String color;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public String getIcono() { return icono; }
    public void setIcono(String icono) { this.icono = icono; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
}
