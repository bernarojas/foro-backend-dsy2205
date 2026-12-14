package cl.duoc.foro.usuarios.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.duoc.foro.usuarios.dto.LoginRequest;
import cl.duoc.foro.usuarios.dto.LoginResponse;
import cl.duoc.foro.usuarios.dto.RecuperacionRequest;
import cl.duoc.foro.usuarios.dto.RecuperacionResponse;
import cl.duoc.foro.usuarios.dto.UsuarioResponse;
import cl.duoc.foro.usuarios.exception.ApiException;
import cl.duoc.foro.usuarios.security.UsuarioSesion;
import cl.duoc.foro.usuarios.service.AuthService;
import cl.duoc.foro.usuarios.service.RecuperacionService;
import cl.duoc.foro.usuarios.service.UsuarioService;
import jakarta.validation.Valid;

/** Inicio de sesión y recuperación de la contraseña. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final UsuarioService usuarios;
    private final RecuperacionService recuperacion;

    public AuthController(AuthService auth, UsuarioService usuarios, RecuperacionService recuperacion) {
        this.auth = auth;
        this.usuarios = usuarios;
        this.recuperacion = recuperacion;
    }

    /** POST /api/auth/login  -> token + datos del usuario */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    /** GET /api/auth/me  -> el usuario de la sesión actual */
    @GetMapping("/me")
    public UsuarioResponse yo(UsuarioSesion sesion) {
        return usuarios.obtener(sesion.id(), sesion);
    }

    /** POST /api/auth/recuperar  {email}  -> código de 6 dígitos ("correo simulado") */
    @PostMapping("/recuperar")
    public RecuperacionResponse recuperar(@Valid @RequestBody RecuperacionRequest req) {
        return recuperacion.solicitar(req.email());
    }

    /** POST /api/auth/verificar-codigo  {email, codigo}  -> 204 si el código es correcto */
    @PostMapping("/verificar-codigo")
    public ResponseEntity<Void> verificarCodigo(@Valid @RequestBody RecuperacionRequest req) {
        recuperacion.verificar(req.email(), exigir(req.codigo(), "El código es obligatorio"));
        return ResponseEntity.noContent().build();
    }

    /** POST /api/auth/restablecer  {email, codigo, password}  -> 204 con la clave nueva guardada */
    @PostMapping("/restablecer")
    public ResponseEntity<Void> restablecer(@Valid @RequestBody RecuperacionRequest req) {
        recuperacion.restablecer(req.email(), exigir(req.codigo(), "El código es obligatorio"),
                exigir(req.password(), "La clave nueva es obligatoria"));
        return ResponseEntity.noContent().build();
    }

    private static String exigir(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw ApiException.solicitudInvalida(mensaje);
        }
        return valor;
    }
}
