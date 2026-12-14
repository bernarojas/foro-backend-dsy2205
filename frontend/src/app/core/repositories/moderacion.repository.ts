import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { MICROSERVICIOS, aErrorForo } from '../api/api';
import {
  EstadoPublicacion,
  Publicacion,
  RegistroModeracion,
  ResumenModeracion,
  TipoPublicacion,
} from '../models/modelos';

// Formato JSON de ms-moderacion
interface PublicacionApi {
  tipo: TipoPublicacion; id: number; titulo?: string; contenido: string; temaId?: number; temaTitulo?: string;
  autorId: number; autorNombre: string; estado: EstadoPublicacion; fechaCreacion: string;
}
interface ResumenApi {
  temas: { publicados: number; baneados: number; total: number };
  comentarios: { publicados: number; baneados: number; total: number };
  totalAcciones: number;
  moderadores: { moderadorId: number; moderadorNombre: string; baneos: number; restauraciones: number; total: number }[];
}

export interface FiltroHistorial {
  tipo?: TipoPublicacion;
  publicacionId?: number;
}

/**
 * PATRÓN REPOSITORY: acceso a ms-moderacion (puerto 8083). Todo exige sesión de
 * MODERADOR o ADMINISTRADOR (el token lo agrega el interceptor).
 */
@Injectable({ providedIn: 'root' })
export class ModeracionRepository {
  private readonly http = inject(HttpClient);
  private readonly base = MICROSERVICIOS.moderacion.ruta;

  /** GET /api/moderacion/temas o /comentarios: incluye los baneados */
  async publicaciones(tipo: TipoPublicacion): Promise<Publicacion[]> {
    const ruta = tipo === 'TEMA' ? 'temas' : 'comentarios';
    const lista = await this.pedir(this.http.get<PublicacionApi[]>(`${this.base}/moderacion/${ruta}`));
    return lista.map((p) => ({
      tipo: p.tipo,
      id: p.id,
      temaId: p.tipo === 'TEMA' ? p.id : (p.temaId ?? 0),
      titulo: (p.tipo === 'TEMA' ? p.titulo : p.temaTitulo) ?? '',
      contenido: p.contenido,
      autorId: p.autorId,
      autorNombre: p.autorNombre,
      estado: p.estado,
      fecha: p.fechaCreacion,
    }));
  }

  /** PUT /api/moderacion/{temas|comentarios}/{id}/banear */
  async banear(tipo: TipoPublicacion, id: number, motivo: string): Promise<void> {
    await this.pedir(this.http.put(`${this.base}/moderacion/${ruta(tipo)}/${id}/banear`, { motivo }));
  }

  /** PUT /api/moderacion/{temas|comentarios}/{id}/restaurar */
  async restaurar(tipo: TipoPublicacion, id: number, motivo?: string): Promise<void> {
    await this.pedir(this.http.put(`${this.base}/moderacion/${ruta(tipo)}/${id}/restaurar`, { motivo: motivo || null }));
  }

  /** GET /api/moderacion/historial?tipo=&publicacionId= (lo más reciente primero) */
  historial(filtro: FiltroHistorial = {}): Promise<RegistroModeracion[]> {
    let params = new HttpParams();
    if (filtro.tipo) params = params.set('tipo', filtro.tipo);
    if (filtro.publicacionId) params = params.set('publicacionId', filtro.publicacionId);
    return this.pedir(this.http.get<RegistroModeracion[]>(`${this.base}/moderacion/historial`, { params }));
  }

  /** GET /api/moderacion/resumen */
  async resumen(): Promise<ResumenModeracion> {
    const r = await this.pedir(this.http.get<ResumenApi>(`${this.base}/moderacion/resumen`));
    return {
      temasPublicados: r.temas.publicados,
      temasBaneados: r.temas.baneados,
      comentariosPublicados: r.comentarios.publicados,
      comentariosBaneados: r.comentarios.baneados,
      acciones: r.totalAcciones,
      porModerador: r.moderadores
        .map((m) => ({ nombre: m.moderadorNombre, baneos: m.baneos, restauraciones: m.restauraciones, acciones: m.total }))
        .sort((a, b) => b.acciones - a.acciones),
    };
  }

  private async pedir<T>(peticion: Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(peticion);
    } catch (e) {
      throw aErrorForo(e);
    }
  }
}

function ruta(tipo: TipoPublicacion): string {
  return tipo === 'TEMA' ? 'temas' : 'comentarios';
}
