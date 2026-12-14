import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { MICROSERVICIOS, aErrorForo } from '../api/api';
import {
  CodigoRecuperacion,
  EstadoUsuario,
  NombreRol,
  PerfilPublico,
  ResumenRol,
  Rol,
  Sesion,
  Usuario,
} from '../models/modelos';

// Formato JSON de ms-usuarios
interface RolApi { id: number; nombre: string; descripcion: string | null; cantidadUsuarios: number }
interface UsuarioApi {
  id: number; nombre: string; email: string; rolId: number; rol: string; estado: EstadoUsuario;
  fechaRegistro: string; biografia: string; color: string;
}
interface LoginApi { token: string; expira: string; usuario: UsuarioApi }
interface ResumenRolApi { rolId: number; rol: string; totalUsuarios: number; activos: number; bloqueados: number }

export interface NuevoUsuario {
  nombre: string;
  email: string;
  password: string;
  /** Solo lo puede indicar un ADMINISTRADOR. */
  rolId?: number;
}

/** Campos que se pueden cambiar de una cuenta: solo viaja lo que viene. */
export interface CambiosUsuario {
  nombre?: string;
  email?: string;
  biografia?: string;
  color?: string;
  password?: string;
  passwordActual?: string;
  rolId?: number;
  estado?: EstadoUsuario;
}

/**
 * PATRÓN REPOSITORY: acceso a ms-usuarios (puerto 8081).
 * Cada método es un endpoint; devuelve los modelos del FrontEnd y convierte
 * los errores HTTP en ErrorForo con el mensaje que envió el microservicio.
 */
@Injectable({ providedIn: 'root' })
export class UsuariosRepository {
  private readonly http = inject(HttpClient);
  private readonly base = MICROSERVICIOS.usuarios.ruta;

  // ---------------------------------------------------------------- /api/auth

  /** POST /api/auth/login */
  async login(email: string, password: string): Promise<Sesion> {
    const r = await this.pedir(this.http.post<LoginApi>(`${this.base}/auth/login`, { email, password }));
    return { token: r.token, expira: r.expira, usuario: aUsuario(r.usuario) };
  }

  /** GET /api/auth/me */
  async yo(): Promise<Usuario> {
    return aUsuario(await this.pedir(this.http.get<UsuarioApi>(`${this.base}/auth/me`)));
  }

  /** POST /api/auth/recuperar */
  pedirCodigo(email: string): Promise<CodigoRecuperacion> {
    return this.pedir(this.http.post<CodigoRecuperacion>(`${this.base}/auth/recuperar`, { email }));
  }

  /** POST /api/auth/verificar-codigo */
  async verificarCodigo(email: string, codigo: string): Promise<void> {
    await this.pedir(this.http.post<void>(`${this.base}/auth/verificar-codigo`, { email, codigo }));
  }

  /** POST /api/auth/restablecer */
  async restablecer(email: string, codigo: string, password: string): Promise<void> {
    await this.pedir(this.http.post<void>(`${this.base}/auth/restablecer`, { email, codigo, password }));
  }

  // ---------------------------------------------------------------- /api/roles

  /** GET /api/roles (público) */
  async roles(): Promise<Rol[]> {
    const lista = await this.pedir(this.http.get<RolApi[]>(`${this.base}/roles`));
    return lista.map((r) => ({
      id: r.id,
      nombre: r.nombre as NombreRol,
      descripcion: r.descripcion ?? '',
      cantidadUsuarios: r.cantidadUsuarios,
    }));
  }

  // ---------------------------------------------------------------- /api/usuarios

  /** GET /api/usuarios (ADMINISTRADOR o MODERADOR) */
  async listar(): Promise<Usuario[]> {
    return (await this.pedir(this.http.get<UsuarioApi[]>(`${this.base}/usuarios`))).map(aUsuario);
  }

  /** GET /api/usuarios/resumen-roles (ADMINISTRADOR o MODERADOR) */
  async resumenPorRol(): Promise<ResumenRol[]> {
    const lista = await this.pedir(this.http.get<ResumenRolApi[]>(`${this.base}/usuarios/resumen-roles`));
    return lista.map((r) => ({
      rolId: r.rolId,
      rol: r.rol as NombreRol,
      total: r.totalUsuarios,
      activos: r.activos,
      bloqueados: r.bloqueados,
    }));
  }

  /** GET /api/usuarios/perfiles?ids=1,2,3 (público) */
  async perfiles(ids: number[]): Promise<PerfilPublico[]> {
    if (ids.length === 0) return [];
    const params = new HttpParams().set('ids', ids.join(','));
    const lista = await this.pedir(this.http.get<PerfilPublico[]>(`${this.base}/usuarios/perfiles`, { params }));
    return lista.map((p) => ({ ...p, rol: p.rol as NombreRol, biografia: p.biografia ?? '' }));
  }

  /** POST /api/usuarios (registro público, o alta con rol hecha por un ADMINISTRADOR) */
  async crear(datos: NuevoUsuario): Promise<Usuario> {
    return aUsuario(await this.pedir(this.http.post<UsuarioApi>(`${this.base}/usuarios`, datos)));
  }

  /** PUT /api/usuarios/{id} */
  async actualizar(id: number, cambios: CambiosUsuario): Promise<Usuario> {
    return aUsuario(await this.pedir(this.http.put<UsuarioApi>(`${this.base}/usuarios/${id}`, cambios)));
  }

  /** DELETE /api/usuarios/{id} */
  async eliminar(id: number): Promise<void> {
    await this.pedir(this.http.delete<void>(`${this.base}/usuarios/${id}`));
  }

  private async pedir<T>(peticion: Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(peticion);
    } catch (e) {
      throw aErrorForo(e);
    }
  }
}

function aUsuario(u: UsuarioApi): Usuario {
  return {
    id: u.id,
    nombre: u.nombre,
    email: u.email,
    rolId: u.rolId,
    rol: u.rol as NombreRol,
    estado: u.estado,
    fechaRegistro: u.fechaRegistro,
    biografia: u.biografia ?? '',
    color: u.color,
  };
}
