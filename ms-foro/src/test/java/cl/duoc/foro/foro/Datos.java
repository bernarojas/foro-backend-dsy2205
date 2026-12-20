package cl.duoc.foro.foro;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;

import cl.duoc.foro.foro.model.Categoria;
import cl.duoc.foro.foro.model.Comentario;
import cl.duoc.foro.foro.model.EstadoPublicacion;
import cl.duoc.foro.foro.model.Tema;
import cl.duoc.foro.foro.security.UsuarioSesion;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Datos de prueba compartidos por las pruebas unitarias: sesiones de cada rol, tokens
 * firmados con la misma clave que usa el microservicio y entidades armadas a mano.
 */
public final class Datos {

    /** La misma clave por defecto de application.properties. */
    public static final String SECRETO = "clave-de-desarrollo-foro-duoc-dsy2205-cambiar-en-produccion";

    public static final UsuarioSesion ADMIN = new UsuarioSesion(1L, "Ana Admin", "admin@foro.cl", "ADMINISTRADOR");
    public static final UsuarioSesion MODERADOR = new UsuarioSesion(2L, "Mario Mod", "moderador@foro.cl", "MODERADOR");
    /** Autor de los temas de prueba. */
    public static final UsuarioSesion USUARIO = new UsuarioSesion(3L, "Diego", "diego@foro.cl", "USUARIO");
    /** Autora de los comentarios de prueba. */
    public static final UsuarioSesion OTRA = new UsuarioSesion(4L, "Valentina", "valentina@foro.cl", "USUARIO");
    /** Un usuario común que no es autor de nada. */
    public static final UsuarioSesion AJENO = new UsuarioSesion(9L, "Pedro", "pedro@foro.cl", "USUARIO");

    public static final LocalDateTime FECHA_TEMA = LocalDateTime.of(2026, 11, 1, 10, 0);
    public static final LocalDateTime FECHA_COMENTARIO = LocalDateTime.of(2026, 11, 2, 11, 30);

    private Datos() {
    }

    /** Token válido por una hora para la sesión indicada. */
    public static String token(UsuarioSesion s) {
        return token(s, SECRETO, new Date(System.currentTimeMillis() + 3_600_000));
    }

    public static String token(UsuarioSesion s, String secreto, Date expira) {
        return Jwts.builder()
                .subject(String.valueOf(s.id()))
                .claim("nombre", s.nombre())
                .claim("email", s.email())
                .claim("rol", s.rol())
                .issuedAt(new Date(expira.getTime() - 7_200_000))
                .expiration(expira)
                .signWith(Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    public static String bearer(UsuarioSesion s) {
        return "Bearer " + token(s);
    }

    public static Categoria categoria(Long id, String nombre) {
        Categoria c = new Categoria();
        c.setId(id);
        c.setNombre(nombre);
        c.setDescripcion("Descripción de " + nombre);
        c.setIcono("bi-code-slash");
        c.setColor("#123abc");
        return c;
    }

    /** Tema de la categoría 10 "Programación" escrito por {@link #USUARIO}. */
    public static Tema tema(Long id, EstadoPublicacion estado) {
        Tema t = new Tema();
        t.setId(id);
        t.setCategoria(categoria(10L, "Programación"));
        t.setAutorId(USUARIO.id());
        t.setAutorNombre(USUARIO.nombre());
        t.setTitulo("Tema " + id);
        t.setContenido("Contenido del tema " + id);
        t.setFechaCreacion(FECHA_TEMA);
        t.setEstado(estado);
        return t;
    }

    /** Comentario escrito por {@link #OTRA} en el tema indicado. */
    public static Comentario comentario(Long id, Tema tema, EstadoPublicacion estado) {
        Comentario c = new Comentario();
        c.setId(id);
        c.setTema(tema);
        c.setAutorId(OTRA.id());
        c.setAutorNombre(OTRA.nombre());
        c.setContenido("Comentario " + id);
        c.setFechaCreacion(FECHA_COMENTARIO);
        c.setEstado(estado);
        return c;
    }

    public static Comentario comentario(Long id, EstadoPublicacion estado) {
        return comentario(id, tema(5L, EstadoPublicacion.PUBLICADO), estado);
    }
}
