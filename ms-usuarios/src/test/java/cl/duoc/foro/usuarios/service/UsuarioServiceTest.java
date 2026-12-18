package cl.duoc.foro.usuarios.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import cl.duoc.foro.usuarios.Datos;
import cl.duoc.foro.usuarios.dto.PerfilPublicoResponse;
import cl.duoc.foro.usuarios.dto.ResumenRolResponse;
import cl.duoc.foro.usuarios.dto.UsuarioActualizarRequest;
import cl.duoc.foro.usuarios.dto.UsuarioCrearRequest;
import cl.duoc.foro.usuarios.dto.UsuarioResponse;
import cl.duoc.foro.usuarios.exception.ApiException;
import cl.duoc.foro.usuarios.model.EstadoUsuario;
import cl.duoc.foro.usuarios.model.Rol;
import cl.duoc.foro.usuarios.model.Usuario;
import cl.duoc.foro.usuarios.repository.RolRepository;
import cl.duoc.foro.usuarios.repository.UsuarioRepository;

/**
 * Reglas de los usuarios: registro, permisos por rol, cambio de contraseña, bloqueo
 * y que siempre quede al menos un ADMINISTRADOR activo. Repositorios simulados, BCrypt real.
 */
class UsuarioServiceTest {

    private static final String CLAVE_DIEGO = "clave-de-diego-1";
    private static final String CLAVE_ANA = "clave-de-ana-1";

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UsuarioRepository usuarios;
    private RolRepository roles;
    private UsuarioService service;

    private Usuario ana;     // ADMINISTRADOR, id 1
    private Usuario mario;   // MODERADOR, id 2
    private Usuario diego;   // USUARIO, id 3

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioRepository.class);
        roles = mock(RolRepository.class);
        service = new UsuarioService(usuarios, roles, encoder);

        ana = Datos.usuario(Datos.ADMIN);
        ana.setPasswordHash(encoder.encode(CLAVE_ANA));
        mario = Datos.usuario(Datos.MODERADOR);
        diego = Datos.usuario(Datos.USUARIO);
        diego.setPasswordHash(encoder.encode(CLAVE_DIEGO));

        when(usuarios.findById(any())).thenReturn(Optional.empty());
        when(usuarios.findById(1L)).thenReturn(Optional.of(ana));
        when(usuarios.findById(2L)).thenReturn(Optional.of(mario));
        when(usuarios.findById(3L)).thenReturn(Optional.of(diego));
        when(roles.findById(any())).thenReturn(Optional.empty());
        when(roles.findById(1L)).thenReturn(Optional.of(Datos.rolAdministrador()));
        when(roles.findById(2L)).thenReturn(Optional.of(Datos.rolModerador()));
        when(roles.findById(3L)).thenReturn(Optional.of(Datos.rolUsuario()));
        when(roles.findByNombre(Rol.USUARIO)).thenReturn(Optional.of(Datos.rolUsuario()));
    }

    /** Simula cuántos administradores activos hay en la base. */
    private void administradoresActivos(int cantidad) {
        List<Usuario> admins = new ArrayList<>();
        for (long i = 0; i < cantidad; i++) {
            admins.add(Datos.usuario(100 + i, "Admin " + i, "a" + i + "@foro.cl", Datos.rolAdministrador(),
                    EstadoUsuario.ACTIVO));
        }
        when(usuarios.buscar(null, Rol.ADMINISTRADOR, EstadoUsuario.ACTIVO)).thenReturn(admins);
    }

    private static UsuarioActualizarRequest soloRolYEstado(Long rolId, EstadoUsuario estado) {
        return new UsuarioActualizarRequest(null, null, null, null, null, null, rolId, estado);
    }

    private static HttpStatus status(Throwable e) {
        return ((ApiException) e).getStatus();
    }

    // ---- Listar y obtener ------------------------------------------------

    @Nested
    class ListarYObtener {

        @Test
        void unUsuarioComunNoPuedeVerLaLista() {
            assertThatThrownBy(() -> service.listar(null, null, null, Datos.USUARIO))
                    .hasMessage("Solo un ADMINISTRADOR o MODERADOR puede ver la lista de usuarios")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.FORBIDDEN);
            verifyNoInteractions(usuarios);
        }

        @Test
        void elStaffFiltraPorTextoRolYEstadoNormalizados() {
            when(usuarios.buscar("%ana%", "ADMINISTRADOR", EstadoUsuario.ACTIVO)).thenReturn(List.of(ana));

            List<UsuarioResponse> r = service.listar("  ANA ", " administrador ", EstadoUsuario.ACTIVO,
                    Datos.MODERADOR);

            assertThat(r).extracting(UsuarioResponse::email).containsExactly("admin@foro.cl");
        }

        @Test
        void sinFiltrosBuscaTodo() {
            when(usuarios.buscar(null, null, null)).thenReturn(List.of(ana, mario, diego));

            assertThat(service.listar(null, null, null, Datos.ADMIN)).hasSize(3);
            assertThat(service.listar("  ", " ", null, Datos.ADMIN)).hasSize(3);
        }

        @Test
        void cadaUnoVeSuPropiaCuentaYElStaffVeCualquiera() {
            assertThat(service.obtener(3L, Datos.USUARIO).nombre()).isEqualTo("Diego");
            assertThat(service.obtener(3L, Datos.MODERADOR).id()).isEqualTo(3L);
            assertThat(service.obtener(2L, Datos.ADMIN).rol()).isEqualTo("MODERADOR");
        }

        @Test
        void unUsuarioComunNoVeCuentasAjenas() {
            assertThatThrownBy(() -> service.obtener(1L, Datos.USUARIO))
                    .hasMessage("Solo puedes ver tu propia cuenta")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        void obtenerUnaCuentaInexistenteResponde404() {
            assertThatThrownBy(() -> service.obtener(99L, Datos.ADMIN))
                    .hasMessage("No existe el usuario con id 99")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    // ---- Registro --------------------------------------------------------

    @Nested
    class Registro {

        @BeforeEach
        void guardarDevuelveConId() {
            when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> {
                Usuario u = inv.getArgument(0);
                u.setId(50L);
                return u;
            });
        }

        @Test
        void elRegistroPublicoCreaUnUsuarioActivoConClaveCifrada() {
            when(usuarios.count()).thenReturn(10L);

            UsuarioResponse r = service.crear(
                    new UsuarioCrearRequest("  Valentina  ", "  Vale@Foro.CL ", "clave-segura-1", null), null);

            ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
            verify(usuarios).save(guardado.capture());
            Usuario u = guardado.getValue();
            assertThat(u.getNombre()).isEqualTo("Valentina");
            assertThat(u.getEmail()).isEqualTo("vale@foro.cl");
            assertThat(u.getRol().getNombre()).isEqualTo(Rol.USUARIO);
            assertThat(u.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
            assertThat(u.getPasswordHash()).isNotEqualTo("clave-segura-1");
            assertThat(encoder.matches("clave-segura-1", u.getPasswordHash())).isTrue();
            // El color se reparte según cuántas cuentas hay: 10 % 8 = 2
            assertThat(u.getColor()).isEqualTo(Usuario.COLORES.get(2));
            assertThat(r.id()).isEqualTo(50L);
            assertThat(r.rol()).isEqualTo("USUARIO");
        }

        @Test
        void noSePuedeRegistrarUnCorreoQueYaExiste() {
            when(usuarios.existsByEmailIgnoreCase("diego@foro.cl")).thenReturn(true);
            UsuarioCrearRequest req = new UsuarioCrearRequest("Otro", " DIEGO@foro.cl", "clave-segura-1", null);

            assertThatThrownBy(() -> service.crear(req, null))
                    .hasMessage("Ya existe una cuenta con el correo diego@foro.cl")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.CONFLICT);
            verify(usuarios, never()).save(any());
        }

        @Test
        void soloUnAdministradorPuedeElegirElRolAlCrear() {
            UsuarioCrearRequest req = new UsuarioCrearRequest("Nuevo", "nuevo@foro.cl", "clave-segura-1", 2L);

            assertThatThrownBy(() -> service.crear(req, null))
                    .hasMessage("Solo un ADMINISTRADOR puede asignar un rol al crear la cuenta")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.FORBIDDEN);
            assertThatThrownBy(() -> service.crear(req, Datos.MODERADOR))
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.FORBIDDEN);
            verify(usuarios, never()).save(any());
        }

        @Test
        void elAdministradorCreaUnaCuentaConElRolIndicado() {
            UsuarioResponse r = service.crear(
                    new UsuarioCrearRequest("Nuevo", "nuevo@foro.cl", "clave-segura-1", 2L), Datos.ADMIN);

            assertThat(r.rolId()).isEqualTo(2L);
            assertThat(r.rol()).isEqualTo("MODERADOR");
        }

        @Test
        void conUnRolInexistenteResponde400() {
            UsuarioCrearRequest req = new UsuarioCrearRequest("Nuevo", "nuevo@foro.cl", "clave-segura-1", 9L);

            assertThatThrownBy(() -> service.crear(req, Datos.ADMIN))
                    .hasMessage("No existe el rol con id 9")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        void siFaltaElRolUsuarioEnLaBaseEsUnErrorDeConfiguracion() {
            when(roles.findByNombre(Rol.USUARIO)).thenReturn(Optional.empty());
            UsuarioCrearRequest req = new UsuarioCrearRequest("Nuevo", "nuevo@foro.cl", "clave-segura-1", null);

            assertThatThrownBy(() -> service.crear(req, null))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Falta el rol USUARIO en la base de datos");
        }
    }

    // ---- Modificar -------------------------------------------------------

    @Nested
    class Modificar {

        @Test
        void soloSePuedeModificarLaPropiaCuentaSalvoElAdministrador() {
            UsuarioActualizarRequest req = new UsuarioActualizarRequest("X", null, null, null, null, null, null, null);

            assertThatThrownBy(() -> service.actualizar(3L, req, Datos.MODERADOR))
                    .hasMessage("Solo puedes modificar tu propia cuenta")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(diego.getNombre()).isEqualTo("Diego");
            assertThat(service.actualizar(3L, req, Datos.ADMIN).nombre()).isEqualTo("X");
        }

        @Test
        void modificarUnaCuentaInexistenteResponde404() {
            UsuarioActualizarRequest req = new UsuarioActualizarRequest("X", null, null, null, null, null, null, null);

            assertThatThrownBy(() -> service.actualizar(99L, req, Datos.ADMIN))
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        void elUsuarioCambiaSusDatosDePerfil() {
            UsuarioActualizarRequest req = new UsuarioActualizarRequest("  Diego Pérez ", " Diego.P@Foro.cl ", null,
                    null, "  Me gusta Java  ", "#1D4ED8", null, null);

            UsuarioResponse r = service.actualizar(3L, req, Datos.USUARIO);

            assertThat(r.nombre()).isEqualTo("Diego Pérez");
            assertThat(r.email()).isEqualTo("diego.p@foro.cl");
            assertThat(r.biografia()).isEqualTo("Me gusta Java");
            assertThat(r.color()).isEqualTo("#1d4ed8");
            assertThat(r.rol()).isEqualTo("USUARIO");
            assertThat(encoder.matches(CLAVE_DIEGO, diego.getPasswordHash())).isTrue();
        }

        @Test
        void unaBiografiaEnBlancoSeBorra() {
            diego.setBiografia("Antes");
            UsuarioActualizarRequest req = new UsuarioActualizarRequest(null, null, null, null, "   ", null, null, null);

            UsuarioResponse r = service.actualizar(3L, req, Datos.USUARIO);

            assertThat(diego.getBiografia()).isNull();
            assertThat(r.biografia()).isEmpty();
        }

        @Test
        void elNombreNoPuedeQuedarVacio() {
            UsuarioActualizarRequest req = new UsuarioActualizarRequest("   ", null, null, null, null, null, null, null);

            assertThatThrownBy(() -> service.actualizar(3L, req, Datos.USUARIO))
                    .hasMessage("El nombre no puede quedar vacío")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        void noSePuedeUsarElCorreoDeOtraCuenta() {
            when(usuarios.existsByEmailIgnoreCaseAndIdNot("admin@foro.cl", 3L)).thenReturn(true);
            UsuarioActualizarRequest req = new UsuarioActualizarRequest(null, "ADMIN@foro.cl", null, null, null, null,
                    null, null);

            assertThatThrownBy(() -> service.actualizar(3L, req, Datos.USUARIO))
                    .hasMessage("Ya existe otra cuenta con el correo admin@foro.cl")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.CONFLICT);
            assertThat(diego.getEmail()).isEqualTo("diego@foro.cl");
        }
    }

    // ---- Cambio de contraseña --------------------------------------------

    @Nested
    class CambioDeContrasena {

        private UsuarioActualizarRequest clave(String nueva, String actual) {
            return new UsuarioActualizarRequest(null, null, nueva, actual, null, null, null, null);
        }

        @Test
        void conLaClaveActualCorrectaSeGuardaLaNueva() {
            service.actualizar(3L, clave("clave-nueva-2", CLAVE_DIEGO), Datos.USUARIO);

            assertThat(encoder.matches("clave-nueva-2", diego.getPasswordHash())).isTrue();
        }

        @Test
        void sinLaClaveActualOConUnaIncorrectaNoSeCambia() {
            String hashAnterior = diego.getPasswordHash();
            UsuarioActualizarRequest sinActual = clave("clave-nueva-2", null);
            UsuarioActualizarRequest actualMala = clave("clave-nueva-2", "no-es-mi-clave");

            assertThatThrownBy(() -> service.actualizar(3L, sinActual, Datos.USUARIO))
                    .hasMessage("La contraseña actual no es correcta")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThatThrownBy(() -> service.actualizar(3L, actualMala, Datos.USUARIO))
                    .hasMessage("La contraseña actual no es correcta");
            assertThat(diego.getPasswordHash()).isEqualTo(hashAnterior);
        }

        @Test
        void laClaveNuevaDebeSerDistintaDeLaActual() {
            UsuarioActualizarRequest req = clave(CLAVE_DIEGO, CLAVE_DIEGO);

            assertThatThrownBy(() -> service.actualizar(3L, req, Datos.USUARIO))
                    .hasMessage("La contraseña nueva debe ser distinta de la actual");
        }

        @Test
        void elAdministradorCambiaLaClaveDeOtraCuentaSinConocerLaActual() {
            service.actualizar(3L, clave("clave-nueva-2", null), Datos.ADMIN);

            assertThat(encoder.matches("clave-nueva-2", diego.getPasswordHash())).isTrue();
        }

        @Test
        void elAdministradorTambienConfirmaSuPropiaClave() {
            UsuarioActualizarRequest req = clave("clave-nueva-2", null);

            assertThatThrownBy(() -> service.actualizar(1L, req, Datos.ADMIN))
                    .hasMessage("La contraseña actual no es correcta");
            service.actualizar(1L, clave("clave-nueva-2", CLAVE_ANA), Datos.ADMIN);
            assertThat(encoder.matches("clave-nueva-2", ana.getPasswordHash())).isTrue();
        }
    }

    // ---- Rol y estado (solo ADMINISTRADOR) -------------------------------

    @Nested
    class RolYEstado {

        @Test
        void soloElAdministradorCambiaElRolOElEstado() {
            UsuarioActualizarRequest ascenso = soloRolYEstado(1L, null);
            UsuarioActualizarRequest bloqueo = soloRolYEstado(null, EstadoUsuario.BLOQUEADO);

            assertThatThrownBy(() -> service.actualizar(3L, ascenso, Datos.USUARIO))
                    .hasMessage("Solo un ADMINISTRADOR puede cambiar el rol o el estado de una cuenta")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.FORBIDDEN);
            assertThatThrownBy(() -> service.actualizar(3L, bloqueo, Datos.USUARIO))
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(diego.getRol().getNombre()).isEqualTo(Rol.USUARIO);
            assertThat(diego.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
        }

        @Test
        void elAdministradorAsciendeYBloqueaAOtrasCuentas() {
            UsuarioResponse ascendido = service.actualizar(3L, soloRolYEstado(2L, null), Datos.ADMIN);
            UsuarioResponse bloqueado = service.actualizar(2L, soloRolYEstado(null, EstadoUsuario.BLOQUEADO),
                    Datos.ADMIN);

            assertThat(ascendido.rol()).isEqualTo("MODERADOR");
            assertThat(ascendido.estado()).isEqualTo(EstadoUsuario.ACTIVO);
            assertThat(bloqueado.rol()).isEqualTo("MODERADOR");
            assertThat(bloqueado.estado()).isEqualTo(EstadoUsuario.BLOQUEADO);
            // Ninguno de los dos era administrador: no hace falta contar administradores
            verify(usuarios, never()).buscar(any(), anyString(), any());
        }

        @Test
        void conUnRolInexistenteResponde400() {
            UsuarioActualizarRequest req = soloRolYEstado(9L, null);

            assertThatThrownBy(() -> service.actualizar(3L, req, Datos.ADMIN))
                    .hasMessage("No existe el rol con id 9")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        void noSePuedeBloquearAlUltimoAdministradorActivo() {
            administradoresActivos(1);
            UsuarioActualizarRequest req = soloRolYEstado(null, EstadoUsuario.BLOQUEADO);

            assertThatThrownBy(() -> service.actualizar(1L, req, Datos.ADMIN))
                    .hasMessage("Tiene que quedar al menos un ADMINISTRADOR activo")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.CONFLICT);
            assertThat(ana.getEstado()).isEqualTo(EstadoUsuario.ACTIVO);
        }

        @Test
        void noSePuedeQuitarElRolAlUltimoAdministradorActivo() {
            administradoresActivos(1);
            UsuarioActualizarRequest req = soloRolYEstado(3L, null);

            assertThatThrownBy(() -> service.actualizar(1L, req, Datos.ADMIN))
                    .hasMessage("Tiene que quedar al menos un ADMINISTRADOR activo");
            assertThat(ana.getRol().getNombre()).isEqualTo(Rol.ADMINISTRADOR);
        }

        @Test
        void conOtroAdministradorActivoSiSePuedeDegradar() {
            administradoresActivos(2);

            UsuarioResponse r = service.actualizar(1L, soloRolYEstado(2L, EstadoUsuario.BLOQUEADO), Datos.ADMIN);

            assertThat(r.rol()).isEqualTo("MODERADOR");
            assertThat(r.estado()).isEqualTo(EstadoUsuario.BLOQUEADO);
        }

        @Test
        void mantenerAlAdministradorActivoNoExigeOtroAdministrador() {
            UsuarioResponse r = service.actualizar(1L, soloRolYEstado(1L, EstadoUsuario.ACTIVO), Datos.ADMIN);

            assertThat(r.rol()).isEqualTo("ADMINISTRADOR");
            verify(usuarios, never()).buscar(any(), anyString(), any());
        }

        @Test
        void reactivarAUnAdministradorBloqueadoNoExigeOtroAdministrador() {
            Usuario bloqueado = Datos.usuario(5L, "Admin bloqueado", "ab@foro.cl", Datos.rolAdministrador(),
                    EstadoUsuario.BLOQUEADO);
            when(usuarios.findById(5L)).thenReturn(Optional.of(bloqueado));

            UsuarioResponse r = service.actualizar(5L, soloRolYEstado(3L, null), Datos.ADMIN);

            assertThat(r.rol()).isEqualTo("USUARIO");
            assertThat(r.estado()).isEqualTo(EstadoUsuario.BLOQUEADO);
            verify(usuarios, never()).buscar(any(), anyString(), any());
        }
    }

    // ---- Eliminar --------------------------------------------------------

    @Nested
    class Eliminar {

        @Test
        void cadaUnoEliminaSuPropiaCuenta() {
            service.eliminar(3L, Datos.USUARIO);

            verify(usuarios).delete(diego);
        }

        @Test
        void soloElAdministradorEliminaCuentasAjenas() {
            assertThatThrownBy(() -> service.eliminar(3L, Datos.MODERADOR))
                    .hasMessage("Solo puedes eliminar tu propia cuenta")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.FORBIDDEN);
            verify(usuarios, never()).delete(any());

            service.eliminar(3L, Datos.ADMIN);
            verify(usuarios).delete(diego);
        }

        @Test
        void noSePuedeEliminarAlUltimoAdministradorActivo() {
            administradoresActivos(1);

            assertThatThrownBy(() -> service.eliminar(1L, Datos.ADMIN))
                    .hasMessage("Tiene que quedar al menos un ADMINISTRADOR activo")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.CONFLICT);
            verify(usuarios, never()).delete(any());
        }

        @Test
        void conOtroAdministradorActivoSiSePuedeEliminar() {
            administradoresActivos(2);

            service.eliminar(1L, Datos.ADMIN);

            verify(usuarios).delete(ana);
        }

        @Test
        void unAdministradorBloqueadoSePuedeEliminarSinContar() {
            ana.setEstado(EstadoUsuario.BLOQUEADO);

            service.eliminar(1L, Datos.ADMIN);

            verify(usuarios).delete(ana);
            verify(usuarios, never()).buscar(any(), anyString(), any());
        }

        @Test
        void eliminarUnaCuentaInexistenteResponde404() {
            assertThatThrownBy(() -> service.eliminar(99L, Datos.ADMIN))
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    // ---- Perfiles públicos y resumen -------------------------------------

    @Nested
    class PerfilesYResumen {

        @Test
        void sinIdsNoConsultaLaBase() {
            assertThat(service.perfiles(null)).isEmpty();
            assertThat(service.perfiles(List.of())).isEmpty();
            verifyNoInteractions(usuarios);
        }

        @Test
        void comoMaximo100PerfilesALaVez() {
            List<Long> ids = LongStream.rangeClosed(1, 101).boxed().toList();

            assertThatThrownBy(() -> service.perfiles(ids))
                    .hasMessage("Se pueden pedir como máximo 100 perfiles a la vez")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.BAD_REQUEST);
            verifyNoInteractions(usuarios);
        }

        @Test
        void entregaLosPerfilesPublicosDeLasCuentasQueExisten() {
            diego.setBiografia("Hola");
            diego.setColor("#be123c");
            when(usuarios.findAllById(List.of(3L, 99L))).thenReturn(List.of(diego));

            List<PerfilPublicoResponse> r = service.perfiles(List.of(3L, 99L));

            assertThat(r).containsExactly(new PerfilPublicoResponse(3L, "Diego", "USUARIO", "Hola", "#be123c",
                    diego.getFechaRegistro()));
        }

        @Test
        void elResumenPorRolSoloLoVeElStaff() {
            assertThatThrownBy(() -> service.resumenPorRol(Datos.USUARIO))
                    .hasMessage("Solo un ADMINISTRADOR o MODERADOR puede ver el resumen")
                    .extracting(UsuarioServiceTest::status).isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        void elResumenCalculaActivosYBloqueadosPorRol() {
            when(usuarios.resumenPorRol()).thenReturn(List.<Object[]>of(
                    new Object[] {1L, "ADMINISTRADOR", 3L, 2L},
                    new Object[] {4, "EDITOR", 0, null}));

            List<ResumenRolResponse> r = service.resumenPorRol(Datos.MODERADOR);

            assertThat(r).containsExactly(
                    new ResumenRolResponse(1L, "ADMINISTRADOR", 3, 2, 1),
                    new ResumenRolResponse(4L, "EDITOR", 0, 0, 0));
        }
    }
}
