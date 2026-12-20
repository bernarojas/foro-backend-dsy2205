package cl.duoc.foro.usuarios.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import cl.duoc.foro.usuarios.Datos;
import cl.duoc.foro.usuarios.repository.UsuarioRepository;
import cl.duoc.foro.usuarios.security.JwtService;
import cl.duoc.foro.usuarios.service.AuthService;
import cl.duoc.foro.usuarios.service.RecuperacionService;
import cl.duoc.foro.usuarios.service.RolService;
import cl.duoc.foro.usuarios.service.UsuarioService;

/**
 * Base de las pruebas de los endpoints con MockMvc: levanta solo la capa web (los tres
 * controladores, el interceptor, el manejador de errores) con los servicios simulados.
 * El token se valida con el JwtService real y el interceptor relee al usuario desde el
 * repositorio simulado, que devuelve las tres cuentas de {@link Datos}.
 * Todas las subclases comparten el mismo contexto de Spring.
 */
@WebMvcTest(controllers = {AuthController.class, UsuarioController.class, RolController.class})
@Import(JwtService.class)
abstract class ApiWebTest {

    protected static final String AUTH = "Authorization";

    @Autowired
    protected MockMvc mvc;

    @MockBean
    protected AuthService auth;

    @MockBean
    protected UsuarioService usuarios;

    @MockBean
    protected RecuperacionService recuperacion;

    @MockBean
    protected RolService roles;

    /** Lo usa el AuthInterceptor para releer al usuario del token. */
    @MockBean
    protected UsuarioRepository repositorio;

    @BeforeEach
    void cuentasEnLaBase() {
        when(repositorio.findById(any())).thenReturn(Optional.empty());
        when(repositorio.findById(1L)).thenReturn(Optional.of(Datos.usuario(Datos.ADMIN)));
        when(repositorio.findById(2L)).thenReturn(Optional.of(Datos.usuario(Datos.MODERADOR)));
        when(repositorio.findById(3L)).thenReturn(Optional.of(Datos.usuario(Datos.USUARIO)));
    }
}
