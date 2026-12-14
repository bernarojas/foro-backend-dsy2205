import { Injectable, computed, signal } from '@angular/core';
import { Sesion, Usuario } from '../models/modelos';

const CLAVE = 'tertulia.v2.sesion';

/**
 * Guarda la sesión: el token JWT que entregó ms-usuarios y los datos del usuario.
 * Se copia a localStorage para que la sesión sobreviva a una recarga de la página.
 *
 * Está separado de AuthService para que el interceptor HTTP pueda leer el token
 * sin depender del servicio que hace las peticiones (evita una dependencia circular).
 */
@Injectable({ providedIn: 'root' })
export class SesionStore {
  private readonly actual = signal<Sesion | null>(leer());

  readonly token = computed(() => this.actual()?.token ?? null);
  readonly expira = computed(() => this.actual()?.expira ?? null);
  readonly usuario = computed(() => this.actual()?.usuario ?? null);

  guardar(sesion: Sesion): void {
    this.actual.set(sesion);
    this.persistir();
  }

  /** Cambia los datos del usuario (por ejemplo, después de modificar el perfil) sin tocar el token. */
  actualizarUsuario(usuario: Usuario): void {
    const sesion = this.actual();
    if (!sesion) return;
    this.actual.set({ ...sesion, usuario });
    this.persistir();
  }

  limpiar(): void {
    this.actual.set(null);
    this.persistir();
  }

  private persistir(): void {
    try {
      const sesion = this.actual();
      if (sesion) localStorage.setItem(CLAVE, JSON.stringify(sesion));
      else localStorage.removeItem(CLAVE);
    } catch {
      // Sin almacenamiento (modo privado): la sesión dura hasta recargar.
    }
  }
}

function leer(): Sesion | null {
  try {
    const texto = localStorage.getItem(CLAVE);
    const sesion = texto ? (JSON.parse(texto) as Sesion) : null;
    if (!sesion?.token || !sesion.usuario) return null;
    // Un token vencido no sirve: se descarta antes de usarlo.
    return new Date(sesion.expira).getTime() > Date.now() ? sesion : null;
  } catch {
    return null;
  }
}
