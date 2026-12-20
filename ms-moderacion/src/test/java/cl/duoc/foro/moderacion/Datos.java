package cl.duoc.foro.moderacion;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;

import org.springframework.test.util.ReflectionTestUtils;

import cl.duoc.foro.moderacion.model.Categoria;
import cl.duoc.foro.moderacion.model.Comentario;
import cl.duoc.foro.moderacion.model.EstadoPublicacion;
import cl.duoc.foro.moderacion.model.Tema;
import cl.duoc.foro.moderacion.security.UsuarioSesion;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Datos de prueba compartidos por las pruebas unitarias: sesiones de cada rol, tokens
 * firmados con la misma clave que usa el microservicio y entidades armadas a mano
 * (las entidades de solo lectura no tienen setters, por eso se usa ReflectionTestUtils).
 */
public final class Datos {

    /** La misma clave por defecto de application.properties. */
    public static final String SECRETO = "clave-de-desarrollo-foro-duoc-dsy2205-cambiar-en-produccion";

    public static final UsuarioSesion ADMIN = new UsuarioSesion(1L, "Ana Admin", "admin@foro.cl", "ADMINISTRADOR");
    public static final UsuarioSesion MODERADOR = new UsuarioSesion(2L, "Mario Mod", "moderador@foro.cl", "MODERADOR");
    public static final UsuarioSesion USUARIO = new UsuarioSesion(3L, "Diego", "diego@foro.cl", "USUARIO");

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
        ReflectionTestUtils.setField(c, "id", id);
        ReflectionTestUtils.setField(c, "nombre", nombre);
        return c;
    }

    public static Tema tema(Long id, EstadoPublicacion estado) {
        Tema t = new Tema();
        ReflectionTestUtils.setField(t, "id", id);
        ReflectionTestUtils.setField(t, "categoria", categoria(10L, "Programación"));
        ReflectionTestUtils.setField(t, "autorId", 3L);
        ReflectionTestUtils.setField(t, "autorNombre", "Diego");
        ReflectionTestUtils.setField(t, "titulo", "Tema " + id);
        ReflectionTestUtils.setField(t, "contenido", "Contenido del tema " + id);
        ReflectionTestUtils.setField(t, "fechaCreacion", LocalDateTime.of(2026, 11, 1, 10, 0));
        t.setEstado(estado);
        return t;
    }

    public static Comentario comentario(Long id, EstadoPublicacion estado) {
        Comentario c = new Comentario();
        ReflectionTestUtils.setField(c, "id", id);
        ReflectionTestUtils.setField(c, "tema", tema(5L, EstadoPublicacion.PUBLICADO));
        ReflectionTestUtils.setField(c, "autorId", 4L);
        ReflectionTestUtils.setField(c, "autorNombre", "Valentina");
        ReflectionTestUtils.setField(c, "contenido", "Comentario " + id);
        ReflectionTestUtils.setField(c, "fechaCreacion", LocalDateTime.of(2026, 11, 2, 11, 30));
        c.setEstado(estado);
        return c;
    }
}
