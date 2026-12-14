import { Injectable, inject, signal } from '@angular/core';
import { COLOR_SIN_CUENTA } from '../data/apariencia';
import { ErrorForo, EstadoUsuario, PerfilPublico, ResumenRol, Rol, Usuario } from '../models/modelos';
import { ModeracionRepository } from '../repositories/moderacion.repository';
import { UsuariosRepository } from '../repositories/usuarios.repository';
import { AuthService } from './auth.service';

/** Un usuario en la administración, con cuánto ha publicado. */
export interface UsuarioConCifras extends Usuario {
  temas: number;
  comentarios: number;
}

export interface DatosRegistro {
  nombre: string;
  email: string;
  password: string;
  /** Solo lo puede indicar un administrador; el registro público siempre crea un USUARIO. */
  rolId?: number;
}

export interface DatosPerfil {
  nombre: string;
  email: string;
  biografia: string;
  color: string;
}

/**
 * Control de usuarios (crear, modificar, eliminar) contra ms-usuarios (/api/usuarios y /api/roles).
 * Las reglas (quién puede hacer qué, que quede un administrador activo…) las aplica el microservicio;
 * aquí se revisan solo las que evitan una petición inútil.
 */
@Injectable({ providedIn: 'root' })
export class UsuarioService {
  private readonly api = inject(UsuariosRepository);
  private readonly moderacion = inject(ModeracionRepository);
  private readonly auth = inject(AuthService);

  /** Roles de la aplicación (GET /api/roles). Se cargan una vez y se vuelven a pedir al cambiar algo. */
  readonly roles = signal<Rol[]>([]);

  /** Perfiles públicos ya consultados, por id: evitan pedir dos veces el mismo autor. */
  private readonly perfilesCache = new Map<number, PerfilPublico | null>();

  async cargarRoles(): Promise<Rol[]> {
    const roles = await this.api.roles();
    this.roles.set(roles);
    return roles;
  }

  // ---------------------------------------------------------------- Lecturas

  /**
   * Todos los usuarios (ADMINISTRADOR o MODERADOR) con cuántos temas y comentarios tiene cada uno.
   * Las cifras salen de ms-moderacion, que ve también lo baneado.
   */
  async listar(): Promise<UsuarioConCifras[]> {
    const [usuarios, temas, comentarios] = await Promise.all([
      this.api.listar(),
      this.moderacion.publicaciones('TEMA'),
      this.moderacion.publicaciones('COMENTARIO'),
    ]);
    const contar = (lista: { autorId: number }[], id: number) => lista.filter((p) => p.autorId === id).length;
    return usuarios.map((u) => ({ ...u, temas: contar(temas, u.id), comentarios: contar(comentarios, u.id) }));
  }

  resumenPorRol(): Promise<ResumenRol[]> {
    return this.api.resumenPorRol();
  }

  /** Perfiles públicos de varias cuentas (nombre, rol, biografía y color) en una sola petición. */
  async perfiles(ids: number[]): Promise<Map<number, PerfilPublico>> {
    const faltan = [...new Set(ids)].filter((id) => !this.perfilesCache.has(id));
    if (faltan.length > 0) {
      const encontrados = await this.api.perfiles(faltan);
      for (const id of faltan) this.perfilesCache.set(id, encontrados.find((p) => p.id === id) ?? null);
    }
    const resultado = new Map<number, PerfilPublico>();
    for (const id of ids) {
      const perfil = this.perfilesCache.get(id);
      if (perfil) resultado.set(id, perfil);
    }
    return resultado;
  }

  /** Color del avatar de cada autor; si ms-usuarios no responde, todos quedan en gris. */
  async colores(ids: number[]): Promise<Map<number, string>> {
    try {
      const perfiles = await this.perfiles(ids);
      return new Map(ids.map((id) => [id, perfiles.get(id)?.color ?? COLOR_SIN_CUENTA]));
    } catch {
      return new Map();
    }
  }

  // ---------------------------------------------------------------- Crear

  /** Registro público, o alta hecha por un administrador (que sí puede elegir el rol). */
  async registrar(datos: DatosRegistro): Promise<Usuario> {
    if (datos.rolId !== undefined && !this.auth.esAdministrador()) {
      throw new ErrorForo('Solo un administrador puede crear cuentas con otro rol.');
    }
    const usuario = await this.api.crear({
      nombre: datos.nombre.trim(),
      email: datos.email.trim().toLowerCase(),
      password: datos.password,
      rolId: datos.rolId,
    });
    this.olvidarPerfil(usuario.id);
    return usuario;
  }

  // ---------------------------------------------------------------- Modificar

  /** El usuario de la sesión modifica sus propios datos. */
  async actualizarPerfil(datos: DatosPerfil): Promise<Usuario> {
    const yo = this.auth.exigirSesion();
    const actualizado = await this.api.actualizar(yo.id, {
      nombre: datos.nombre.trim(),
      email: datos.email.trim().toLowerCase(),
      biografia: datos.biografia.trim(),
      color: datos.color,
    });
    this.auth.actualizarUsuario(actualizado);
    this.olvidarPerfil(yo.id);
    return actualizado;
  }

  /** ms-usuarios comprueba la contraseña actual antes de guardar la nueva. */
  async cambiarClave(actual: string, nueva: string): Promise<void> {
    const yo = this.auth.exigirSesion();
    if (actual === nueva) throw new ErrorForo('La contraseña nueva debe ser distinta de la actual.');
    await this.api.actualizar(yo.id, { password: nueva, passwordActual: actual });
  }

  /** Solo ADMINISTRADOR. */
  async cambiarRol(idUsuario: number, rolId: number): Promise<Usuario> {
    const actualizado = await this.api.actualizar(idUsuario, { rolId });
    this.trasCambiarOtro(actualizado);
    return actualizado;
  }

  /** Solo ADMINISTRADOR. Una cuenta bloqueada no puede iniciar sesión. */
  async cambiarEstado(idUsuario: number, estado: EstadoUsuario): Promise<Usuario> {
    if (estado === 'BLOQUEADO' && idUsuario === this.auth.usuario()?.id) {
      throw new ErrorForo('No puedes bloquear tu propia cuenta.');
    }
    const actualizado = await this.api.actualizar(idUsuario, { estado });
    this.trasCambiarOtro(actualizado);
    return actualizado;
  }

  // ---------------------------------------------------------------- Eliminar

  /**
   * El usuario elimina su propia cuenta. Antes se confirma la contraseña con un inicio de
   * sesión en ms-usuarios (así nadie la borra con un computador que quedó abierto).
   */
  async eliminarMiCuenta(password: string): Promise<void> {
    const yo = this.auth.exigirSesion();
    try {
      await this.api.login(yo.email, password);
    } catch (e) {
      if (e instanceof ErrorForo && e.codigo === 401) throw new ErrorForo('La contraseña no es correcta.', 401);
      throw e;
    }
    await this.api.eliminar(yo.id);
    this.olvidarPerfil(yo.id);
    this.auth.cerrarSesion();
  }

  /** Solo ADMINISTRADOR. Las publicaciones del usuario quedan en el foro con su nombre. */
  async eliminar(idUsuario: number): Promise<void> {
    if (idUsuario === this.auth.usuario()?.id) {
      throw new ErrorForo('Para eliminar tu propia cuenta usa la pantalla "Mi perfil".');
    }
    await this.api.eliminar(idUsuario);
    this.olvidarPerfil(idUsuario);
  }

  private trasCambiarOtro(usuario: Usuario): void {
    this.olvidarPerfil(usuario.id);
    this.auth.actualizarUsuario(usuario);
  }

  private olvidarPerfil(id: number): void {
    this.perfilesCache.delete(id);
  }
}
