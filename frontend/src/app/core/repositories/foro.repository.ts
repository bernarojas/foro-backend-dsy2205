import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { MICROSERVICIOS, aErrorForo } from '../api/api';
import { Categoria, Comentario, EstadoPublicacion, MiComentario, Tema, TemaDetalle } from '../models/modelos';

// Formato JSON de ms-foro
interface CategoriaApi {
  id: number; nombre: string; descripcion: string | null; icono: string; color: string;
  cantidadTemas?: number; cantidadComentarios?: number; ultimaPublicacion?: string | null;
}
interface TemaResumenApi {
  id: number; titulo: string; extracto: string; categoriaId: number; categoria: string;
  autorId: number; autorNombre: string; estado: EstadoPublicacion; cantidadComentarios: number;
  fechaCreacion: string; fechaActualizacion: string | null; ultimaActividad: string;
}
interface TemaDetalleApi {
  id: number; titulo: string; contenido: string; categoriaId: number; categoria: string;
  autorId: number; autorNombre: string; estado: EstadoPublicacion;
  fechaCreacion: string; fechaActualizacion: string | null;
  cantidadComentarios: number; comentarios: Comentario[];
}

export interface FiltroBusqueda {
  texto?: string;
  categoriaId?: number | null;
  autorId?: number | null;
}

export interface DatosTema {
  categoriaId: number;
  titulo: string;
  contenido: string;
}

export interface DatosCategoria {
  nombre: string;
  descripcion: string;
  icono: string;
  color: string;
}

/**
 * PATRÓN REPOSITORY: acceso a ms-foro (puerto 8082): categorías, temas y comentarios.
 */
@Injectable({ providedIn: 'root' })
export class ForoRepository {
  private readonly http = inject(HttpClient);
  private readonly base = MICROSERVICIOS.foro.ruta;

  // ---------------------------------------------------------------- /api/categorias

  /** GET /api/categorias (público) con la cantidad de temas y comentarios de cada una */
  async categorias(): Promise<Categoria[]> {
    return (await this.pedir(this.http.get<CategoriaApi[]>(`${this.base}/categorias`))).map(aCategoria);
  }

  /** POST /api/categorias (ADMINISTRADOR) */
  async crearCategoria(datos: DatosCategoria): Promise<Categoria> {
    return aCategoria(await this.pedir(this.http.post<CategoriaApi>(`${this.base}/categorias`, datos)));
  }

  /** PUT /api/categorias/{id} (ADMINISTRADOR) */
  async modificarCategoria(id: number, datos: DatosCategoria): Promise<Categoria> {
    return aCategoria(await this.pedir(this.http.put<CategoriaApi>(`${this.base}/categorias/${id}`, datos)));
  }

  /** DELETE /api/categorias/{id} (ADMINISTRADOR, solo sin temas) */
  async eliminarCategoria(id: number): Promise<void> {
    await this.pedir(this.http.delete<void>(`${this.base}/categorias/${id}`));
  }

  // ---------------------------------------------------------------- /api/temas

  /** GET /api/temas?texto=&categoriaId=&autorId= (público, solo publicados) */
  async buscar(filtro: FiltroBusqueda = {}): Promise<Tema[]> {
    let params = new HttpParams();
    if (filtro.texto?.trim()) params = params.set('texto', filtro.texto.trim());
    if (filtro.categoriaId) params = params.set('categoriaId', filtro.categoriaId);
    if (filtro.autorId) params = params.set('autorId', filtro.autorId);
    return (await this.pedir(this.http.get<TemaResumenApi[]>(`${this.base}/temas`, { params }))).map(aTema);
  }

  /** GET /api/temas/mas-comentados?limite= (público) */
  async masComentados(limite: number): Promise<Tema[]> {
    const params = new HttpParams().set('limite', limite);
    return (await this.pedir(this.http.get<TemaResumenApi[]>(`${this.base}/temas/mas-comentados`, { params }))).map(aTema);
  }

  /** GET /api/temas/mios (con sesión, incluidos los baneados) */
  async misTemas(): Promise<Tema[]> {
    return (await this.pedir(this.http.get<TemaResumenApi[]>(`${this.base}/temas/mios`))).map(aTema);
  }

  /** GET /api/temas/{id}: el tema con sus comentarios. 404 si no existe o si está baneado y no se puede ver. */
  async tema(id: number): Promise<TemaDetalle> {
    return aDetalle(await this.pedir(this.http.get<TemaDetalleApi>(`${this.base}/temas/${id}`)));
  }

  /** POST /api/temas (con sesión) */
  async publicarTema(datos: DatosTema): Promise<TemaDetalle> {
    return aDetalle(await this.pedir(this.http.post<TemaDetalleApi>(`${this.base}/temas`, datos)));
  }

  /** PUT /api/temas/{id} (el autor) */
  async modificarTema(id: number, datos: DatosTema): Promise<TemaDetalle> {
    return aDetalle(await this.pedir(this.http.put<TemaDetalleApi>(`${this.base}/temas/${id}`, datos)));
  }

  /** DELETE /api/temas/{id} (el autor, MODERADOR o ADMINISTRADOR) */
  async eliminarTema(id: number): Promise<void> {
    await this.pedir(this.http.delete<void>(`${this.base}/temas/${id}`));
  }

  // ---------------------------------------------------------------- Comentarios

  /** POST /api/temas/{id}/comentarios (con sesión) */
  comentar(temaId: number, contenido: string): Promise<Comentario> {
    return this.pedir(this.http.post<Comentario>(`${this.base}/temas/${temaId}/comentarios`, { contenido }));
  }

  /** PUT /api/comentarios/{id} (el autor) */
  modificarComentario(id: number, contenido: string): Promise<Comentario> {
    return this.pedir(this.http.put<Comentario>(`${this.base}/comentarios/${id}`, { contenido }));
  }

  /** DELETE /api/comentarios/{id} (el autor, MODERADOR o ADMINISTRADOR) */
  async eliminarComentario(id: number): Promise<void> {
    await this.pedir(this.http.delete<void>(`${this.base}/comentarios/${id}`));
  }

  /** GET /api/comentarios/mios (con sesión, incluidos los baneados) */
  misComentarios(): Promise<MiComentario[]> {
    return this.pedir(this.http.get<MiComentario[]>(`${this.base}/comentarios/mios`));
  }

  private async pedir<T>(peticion: Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(peticion);
    } catch (e) {
      throw aErrorForo(e);
    }
  }
}

function aCategoria(c: CategoriaApi): Categoria {
  return {
    id: c.id,
    nombre: c.nombre,
    descripcion: c.descripcion ?? '',
    icono: c.icono,
    color: c.color,
    temas: c.cantidadTemas ?? 0,
    comentarios: c.cantidadComentarios ?? 0,
    ultimaPublicacion: c.ultimaPublicacion ?? null,
  };
}

function aTema(t: TemaResumenApi): Tema {
  return {
    id: t.id,
    categoriaId: t.categoriaId,
    categoriaNombre: t.categoria,
    autorId: t.autorId,
    autorNombre: t.autorNombre,
    titulo: t.titulo,
    extracto: t.extracto,
    estado: t.estado,
    comentarios: t.cantidadComentarios,
    fechaCreacion: t.fechaCreacion,
    fechaActualizacion: t.fechaActualizacion,
    ultimaActividad: t.ultimaActividad ?? t.fechaCreacion,
  };
}

function aDetalle(t: TemaDetalleApi): TemaDetalle {
  return {
    id: t.id,
    categoriaId: t.categoriaId,
    categoriaNombre: t.categoria,
    autorId: t.autorId,
    autorNombre: t.autorNombre,
    titulo: t.titulo,
    contenido: t.contenido,
    estado: t.estado,
    comentarios: t.cantidadComentarios,
    fechaCreacion: t.fechaCreacion,
    fechaActualizacion: t.fechaActualizacion,
    listaComentarios: t.comentarios,
  };
}
