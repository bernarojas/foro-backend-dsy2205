package cl.duoc.foro.usuarios.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.duoc.foro.usuarios.dto.RecuperacionResponse;
import cl.duoc.foro.usuarios.exception.ApiException;
import cl.duoc.foro.usuarios.model.EstadoUsuario;
import cl.duoc.foro.usuarios.model.Usuario;
import cl.duoc.foro.usuarios.repository.UsuarioRepository;

/**
 * Recuperar la contraseña en tres pasos: pedir un código, comprobarlo y guardar la clave nueva.
 *
 * No hay servidor de correo: el código se devuelve en la respuesta y el FrontEnd lo muestra
 * como un "correo simulado". Los códigos viven en memoria (vencen a los 15 minutos) y
 * solo se guarda el hash, igual que con las claves.
 */
@Service
public class RecuperacionService {

    private static final int MINUTOS_VIGENCIA = 15;
    private static final int MAX_INTENTOS = 5;

    private record CodigoPendiente(String hash, LocalDateTime expira, int intentos) {
    }

    private final Map<String, CodigoPendiente> pendientes = new ConcurrentHashMap<>();
    private final SecureRandom azar = new SecureRandom();
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;

    public RecuperacionService(UsuarioRepository usuarios, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.encoder = encoder;
    }

    /** Paso 1: genera un código de 6 dígitos para el correo. */
    @Transactional(readOnly = true)
    public RecuperacionResponse solicitar(String email) {
        Usuario u = buscarActivo(email);
        String codigo = String.valueOf(100000 + azar.nextInt(900000));
        LocalDateTime expira = LocalDateTime.now().plusMinutes(MINUTOS_VIGENCIA);
        pendientes.put(clave(u.getEmail()), new CodigoPendiente(encoder.encode(codigo), expira, 0));
        return new RecuperacionResponse(u.getEmail(), codigo, expira,
                "Correo simulado: en un sistema real este código llegaría a " + u.getEmail());
    }

    /** Paso 2: comprueba el código sin gastarlo. */
    public void verificar(String email, String codigo) {
        comprobar(email, codigo);
    }

    /** Paso 3: con el código correcto, guarda la contraseña nueva y el código deja de servir. */
    @Transactional
    public void restablecer(String email, String codigo, String nueva) {
        comprobar(email, codigo);
        Usuario u = buscarActivo(email);
        if (encoder.matches(nueva, u.getPasswordHash())) {
            throw ApiException.solicitudInvalida("La contraseña nueva debe ser distinta de la anterior");
        }
        u.setPasswordHash(encoder.encode(nueva));
        pendientes.remove(clave(email));
    }

    private void comprobar(String email, String codigo) {
        String clave = clave(email);
        CodigoPendiente pendiente = pendientes.get(clave);
        if (pendiente == null || pendiente.expira().isBefore(LocalDateTime.now())) {
            pendientes.remove(clave);
            throw ApiException.solicitudInvalida("El código venció o no se ha pedido. Pide uno nuevo.");
        }
        if (!encoder.matches(codigo.trim(), pendiente.hash())) {
            int intentos = pendiente.intentos() + 1;
            if (intentos >= MAX_INTENTOS) {
                pendientes.remove(clave);
                throw ApiException.solicitudInvalida("Demasiados intentos fallidos. Pide un código nuevo.");
            }
            pendientes.put(clave, new CodigoPendiente(pendiente.hash(), pendiente.expira(), intentos));
            throw ApiException.solicitudInvalida("El código no es correcto. Revísalo o pide uno nuevo.");
        }
    }

    private Usuario buscarActivo(String email) {
        Usuario u = usuarios.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> ApiException.noEncontrado("No hay ninguna cuenta registrada con ese correo"));
        if (u.getEstado() == EstadoUsuario.BLOQUEADO) {
            throw ApiException.prohibido("Esa cuenta está bloqueada: no se puede recuperar la contraseña");
        }
        return u;
    }

    private static String clave(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
