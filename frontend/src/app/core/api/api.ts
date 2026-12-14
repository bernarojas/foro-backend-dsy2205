import { HttpErrorResponse } from '@angular/common/http';
import { ErrorForo } from '../models/modelos';

/** Los tres microservicios. */
export type Servicio = 'usuarios' | 'foro' | 'moderacion';

export interface Microservicio {
  servicio: Servicio;
  nombre: string;
  puerto: number;
  descripcion: string;
  /** Ruta por la que el FrontEnd llega al microservicio (proxy de `ng serve` o nginx en Docker). */
  ruta: string;
}

/**
 * El FrontEnd nunca llama directo a localhost:8081: pide a /servicios/usuarios y el
 * proxy (proxy.conf.json en desarrollo, nginx.conf en Docker) lo reenvía a /api del
 * microservicio. Así no hay problemas de CORS y la dirección cambia en un solo lugar.
 */
export const MICROSERVICIOS: Record<Servicio, Microservicio> = {
  usuarios: {
    servicio: 'usuarios',
    nombre: 'ms-usuarios',
    puerto: 8081,
    descripcion: 'Usuarios, roles, inicio de sesión y recuperación de contraseña',
    ruta: '/servicios/usuarios',
  },
  foro: {
    servicio: 'foro',
    nombre: 'ms-foro',
    puerto: 8082,
    descripcion: 'Categorías, búsqueda, temas y comentarios',
    ruta: '/servicios/foro',
  },
  moderacion: {
    servicio: 'moderacion',
    nombre: 'ms-moderacion',
    puerto: 8083,
    descripcion: 'Baneos, restauraciones e historial',
    ruta: '/servicios/moderacion',
  },
};

/** A qué microservicio va una dirección, o null si no es del BackEnd. */
export function servicioDe(url: string): Servicio | null {
  for (const ms of Object.values(MICROSERVICIOS)) {
    if (url.startsWith(ms.ruta)) return ms.servicio;
  }
  return null;
}

/** Cuerpo de error que devuelven los tres microservicios (GlobalExceptionHandler). */
interface CuerpoError {
  mensaje?: string;
  campos?: Record<string, string>;
}

/**
 * Convierte el error de una petición HTTP en un ErrorForo con un mensaje para la pantalla:
 * el que envió el microservicio, el del primer campo inválido, o uno que explique que no respondió.
 */
export function aErrorForo(error: unknown): ErrorForo {
  if (error instanceof ErrorForo) return error;
  if (!(error instanceof HttpErrorResponse)) {
    return new ErrorForo('Ocurrió un error inesperado. Inténtalo de nuevo.');
  }
  const servicio = servicioDe(error.url ?? '');
  const nombre = servicio ? MICROSERVICIOS[servicio].nombre : 'el BackEnd';
  // 0: el navegador no recibió respuesta · 502/503/504: el proxy no alcanzó al microservicio
  if (error.status === 0 || error.status === 502 || error.status === 503 || error.status === 504) {
    return new ErrorForo(`No se pudo conectar con ${nombre}. Revisa que el microservicio esté en ejecución.`, error.status);
  }
  const cuerpo = (typeof error.error === 'object' && error.error !== null ? error.error : {}) as CuerpoError;
  const campo = cuerpo.campos ? Object.values(cuerpo.campos)[0] : undefined;
  const mensaje = campo ?? cuerpo.mensaje;
  if (mensaje) return new ErrorForo(terminarConPunto(mensaje), error.status);
  return new ErrorForo(`${nombre} respondió con un error (HTTP ${error.status}).`, error.status);
}

function terminarConPunto(texto: string): string {
  return /[.!?]$/.test(texto) ? texto : `${texto}.`;
}
