#set( $symbol_dollar = '$' )
package ${package};

import java.nio.charset.StandardCharsets;
import java.util.Date;

import ${package}.security.UsuarioSesion;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Datos de prueba compartidos por las pruebas unitarias: sesiones de cada rol y tokens
 * firmados con la misma clave que usa el microservicio. Aquí se agregan también las
 * entidades de prueba del negocio (con ReflectionTestUtils si no tienen setters).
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
}
