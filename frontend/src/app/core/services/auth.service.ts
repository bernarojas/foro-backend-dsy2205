import { Injectable, computed, inject } from '@angular/core';
import { SesionStore } from '../api/sesion.store';
import { CodigoRecuperacion, ErrorForo, NombreRol, Usuario } from '../models/modelos';
import { UsuariosRepository } from '../repositories/usuarios.repository';

/**
 * Sesión del usuario: inicio y cierre de sesión, y recuperación de la contraseña.
 * Usa /api/auth de ms-usuarios; el token JWT queda en SesionStore y el interceptor
 * lo envía en cada petición a los microservicios.
 *
 * PATRÓN OBSERVER: `usuario` y `rol` son signals; la barra de navegación, las guardas
 * y las pantallas que los leen se actualizan solas cuando la sesión cambia.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly sesion = inject(SesionStore);
  private readonly api = inject(UsuariosRepository);

  /** El usuario con sesión iniciada, o null. */
  readonly usuario = this.sesion.usuario;
  readonly rol = computed<NombreRol | null>(() => this.usuario()?.rol ?? null);

  readonly haySesion = computed(() => this.usuario() !== null);
  readonly esAdministrador = computed(() => this.rol() === 'ADMINISTRADOR');
  /** Moderadores y administradores pueden banear, restaurar y eliminar publicaciones de otros. */
  readonly puedeModerar = computed(() => this.rol() === 'ADMINISTRADOR' || this.rol() === 'MODERADOR');

  /** POST /api/auth/login: guarda el token y los datos del usuario. */
  async iniciarSesion(email: string, password: string): Promise<Usuario> {
    const sesion = await this.api.login(email.trim().toLowerCase(), password);
    this.sesion.guardar(sesion);
    return sesion.usuario;
  }

  cerrarSesion(): void {
    this.sesion.limpiar();
  }

  /**
   * Al abrir la aplicación con una sesión guardada, pide GET /api/auth/me para traer los datos
   * al día (si un administrador le cambió el rol o lo bloqueó, se nota de inmediato).
   * Si el BackEnd no responde, se mantiene la sesión guardada.
   */
  async refrescar(): Promise<void> {
    if (!this.sesion.token()) return;
    try {
      this.sesion.actualizarUsuario(await this.api.yo());
    } catch (e) {
      if (e instanceof ErrorForo && (e.codigo === 401 || e.codigo === 403 || e.codigo === 404)) {
        this.sesion.limpiar();
      }
    }
  }

  /** Cambia los datos guardados del usuario de la sesión (después de modificar el perfil). */
  actualizarUsuario(usuario: Usuario): void {
    if (usuario.id === this.usuario()?.id) this.sesion.actualizarUsuario(usuario);
  }

  /** El usuario de la sesión, o un error si no hay sesión. */
  exigirSesion(): Usuario {
    const usuario = this.usuario();
    if (!usuario) throw new ErrorForo('Debes iniciar sesión para hacer esto.');
    return usuario;
  }

  // ---------------------------------------------------------------- Recuperar contraseña

  /**
   * Paso 1: ms-usuarios genera un código de 6 dígitos. No hay servidor de correo,
   * así que la respuesta trae el código y la pantalla lo muestra como "correo simulado".
   */
  solicitarCodigo(email: string): Promise<CodigoRecuperacion> {
    return this.api.pedirCodigo(email.trim().toLowerCase());
  }

  /** Paso 2: comprueba el código. */
  verificarCodigo(email: string, codigo: string): Promise<void> {
    return this.api.verificarCodigo(email.trim().toLowerCase(), codigo.trim());
  }

  /** Paso 3: guarda la contraseña nueva. */
  restablecerClave(email: string, codigo: string, nueva: string): Promise<void> {
    return this.api.restablecer(email.trim().toLowerCase(), codigo.trim(), nueva);
  }
}
