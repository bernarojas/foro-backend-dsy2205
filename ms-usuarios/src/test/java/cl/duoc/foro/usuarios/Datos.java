package cl.duoc.foro.usuarios;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;

import cl.duoc.foro.usuarios.model.EstadoUsuario;
import cl.duoc.foro.usuarios.model.Rol;
import cl.duoc.foro.usuarios.model.Usuario;
import cl.duoc.foro.usuarios.security.UsuarioSesion;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Datos de prueba compartidos por las pruebas unitarias: sesiones de cada rol, tokens
 * firmados con la misma clave que usa el microservicio, roles y usuarios armados a mano.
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

    public static Rol rol(Long id, String nombre) {
        Rol r = new Rol();
        r.setId(id);
        r.setNombre(nombre);
        r.setDescripcion("Rol " + nombre);
        return r;
    }

    public static Rol rolAdministrador() {
        return rol(1L, Rol.ADMINISTRADOR);
    }

    public static Rol rolModerador() {
        return rol(2L, Rol.MODERADOR);
    }

    public static Rol rolUsuario() {
        return rol(3L, Rol.USUARIO);
    }

    /** Rol por nombre con los mismos ids que crea el script de la base. */
    public static Rol rolDe(String nombre) {
        return switch (nombre) {
            case Rol.ADMINISTRADOR -> rolAdministrador();
            case Rol.MODERADOR -> rolModerador();
            case Rol.USUARIO -> rolUsuario();
            default -> rol(9L, nombre);
        };
    }

    /** El usuario guardado en la base que corresponde a la sesión. */
    public static Usuario usuario(UsuarioSesion s) {
        return usuario(s.id(), s.nombre(), s.email(), rolDe(s.rol()), EstadoUsuario.ACTIVO);
    }

    public static Usuario usuario(Long id, String nombre, String email, Rol rol, EstadoUsuario estado) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setNombre(nombre);
        u.setEmail(email);
        u.setPasswordHash("$2a$04$hash-de-prueba");
        u.setRol(rol);
        u.setEstado(estado);
        u.setFechaRegistro(LocalDateTime.of(2026, 10, 1, 9, 30));
        return u;
    }
}
