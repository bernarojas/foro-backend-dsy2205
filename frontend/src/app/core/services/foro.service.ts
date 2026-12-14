import { Injectable, computed, inject, signal } from '@angular/core';
import { COLOR_SIN_CUENTA } from '../data/apariencia';
import { Categoria, Comentario, ErrorForo, MiComentario, Tema, TemaDetalle } from '../models/modelos';
import { DatosCategoria, DatosTema, ForoRepository } from '../repositories/foro.repository';
import { UsuariosRepository } from '../repositories/usuarios.repository';
import { AuthService } from './auth.service';
import { UsuarioService } from './usuario.service';

/** Un tema con lo que la pantalla necesita mostrar a su lado. */
export interface TemaVista extends Tema {
  categoria: Categoria | undefined;
  autorColor: string;
}

export interface ComentarioVista extends Comentario {
  autorColor: string;
}

export interface TemaDetalleVista extends Omit<TemaDetalle, 'listaComentarios'> {
  categoria: Categoria | undefined;
  autorColor: string;
  listaComentarios: ComentarioVista[];
}

export type OrdenTemas = 'recientes' | 'actividad' | 'comentados' | 'antiguos';

export interface FiltroTemas {
  texto?: string;
  categoriaId?: number | null;
  autorId?: number | null;
  orden?: OrdenTemas;
}

export type { DatosCategoria, DatosTema };

/** Mínimo de categorías que debe tener el foro (lo pide el caso). */
export const MINIMO_CATEGORIAS = 5;

/**
 * Búsqueda, visualización, publicación y comentarios de temas, más las categorías.
 * Se comunica con ms-foro (/api/categorias, /api/temas, /api/comentarios) y pide a
 * ms-usuarios el color del avatar de cada autor.
 *
 * PATRÓN FACADE: las pantallas hablan solo con este servicio; él coordina los
 * repositorios HTTP y arma los datos listos para mostrar.
 */
@Injectable({ providedIn: 'root' })
export class ForoService {
  private readonly api = inject(ForoRepository);
  private readonly usuariosApi = inject(UsuariosRepository);
  private readonly usuarios = inject(UsuarioService);
  private readonly auth = inject(AuthService);

  /**
   * Cambia cada vez que se publica, modifica, elimina, banea o restaura algo.
   * Las pantallas lo leen dentro de sus `resource` para volver a pedir los datos.
   */
  readonly cambios = signal(0);

  /** Categorías con su cantidad de temas y comentarios publicados (GET /api/categorias). */
  readonly categorias = signal<Categoria[]>([]);
  readonly categoriasCargadas = signal(false);
  readonly errorCategorias = signal<string | null>(null);

  /** Cuentas registradas (suma de GET /api/roles). */
  private readonly miembros = signal(0);

  readonly totales = computed(() => ({
    temas: this.categorias().reduce((suma, c) => suma + c.temas, 0),
    comentarios: this.categorias().reduce((suma, c) => suma + c.comentarios, 0),
    miembros: this.miembros(),
    categorias: this.categorias().length,
  }));

  private cargaCategorias: Promise<void> | null = null;

  constructor() {
    void this.cargarCategorias();
  }

  /** Pide las categorías y el total de miembros. Si ya hay una carga en curso, espera esa misma. */
  cargarCategorias(): Promise<void> {
    this.cargaCategorias ??= this.pedirCategorias().finally(() => (this.cargaCategorias = null));
    return this.cargaCategorias;
  }

  private async pedirCategorias(): Promise<void> {
    try {
      const [categorias, roles] = await Promise.all([this.api.categorias(), this.usuariosApi.roles().catch(() => null)]);
      this.categorias.set(categorias);
      if (roles) this.miembros.set(roles.reduce((suma, r) => suma + r.cantidadUsuarios, 0));
      this.errorCategorias.set(null);
    } catch (e) {
      this.errorCategorias.set(e instanceof ErrorForo ? e.message : 'No se pudieron cargar las categorías.');
    } finally {
      this.categoriasCargadas.set(true);
    }
  }

  categoria(id: number): Categoria | undefined {
    return this.categorias().find((c) => c.id === id);
  }

  /** Avisa a las pantallas que algo cambió y actualiza las cifras de las categorías. */
  notificarCambio(): void {
    this.cambios.update((n) => n + 1);
    void this.cargarCategorias();
  }

  // ---------------------------------------------------------------- Lecturas

  /** Búsqueda en ms-foro por texto, categoría y autor; el orden se aplica aquí. */
  async buscar(filtro: FiltroTemas = {}): Promise<TemaVista[]> {
    const temas = await this.api.buscar({ texto: filtro.texto, categoriaId: filtro.categoriaId, autorId: filtro.autorId });
    return ordenar(await this.aVistas(temas), filtro.orden ?? 'recientes');
  }

  async masComentados(limite = 5): Promise<TemaVista[]> {
    return this.aVistas(await this.api.masComentados(limite));
  }

  /**
   * Un tema con sus comentarios, o null si no existe o no se puede ver (un tema baneado
   * solo lo ven su autor y la moderación: ms-foro responde 404 a los demás).
   */
  async tema(id: number): Promise<TemaDetalleVista | null> {
    let tema: TemaDetalle;
    try {
      tema = await this.api.tema(id);
    } catch (e) {
      if (e instanceof ErrorForo && e.codigo === 404) return null;
      throw e;
    }
    await this.asegurarCategorias();
    const colores = await this.usuarios.colores([tema.autorId, ...tema.listaComentarios.map((c) => c.autorId)]);
    return {
      ...tema,
      categoria: this.categoria(tema.categoriaId),
      autorColor: colores.get(tema.autorId) ?? COLOR_SIN_CUENTA,
      listaComentarios: tema.listaComentarios.map((c) => ({ ...c, autorColor: colores.get(c.autorId) ?? COLOR_SIN_CUENTA })),
    };
  }

  /** Temas del usuario de la sesión, incluidos los baneados. */
  async misTemas(): Promise<TemaVista[]> {
    return this.aVistas(await this.api.misTemas());
  }

  /** Comentarios del usuario de la sesión, incluidos los baneados. */
  misComentarios(): Promise<MiComentario[]> {
    return this.api.misComentarios();
  }

  // ---------------------------------------------------------------- Permisos (para mostrar u ocultar botones)

  esAutor(publicacion: { autorId: number }): boolean {
    return this.auth.usuario()?.id === publicacion.autorId;
  }

  /** Modificar: solo el autor, y solo si la publicación no está baneada. */
  puedeModificar(publicacion: { autorId: number; estado: string }): boolean {
    return this.esAutor(publicacion) && publicacion.estado === 'PUBLICADO';
  }

  /** Eliminar: el autor, un moderador o un administrador. */
  puedeEliminar(publicacion: { autorId: number }): boolean {
    return this.esAutor(publicacion) || this.auth.puedeModerar();
  }

  // ---------------------------------------------------------------- Temas

  async publicarTema(datos: DatosTema): Promise<TemaDetalle> {
    this.auth.exigirSesion();
    const tema = await this.api.publicarTema(limpiar(datos));
    this.notificarCambio();
    return tema;
  }

  async modificarTema(id: number, datos: DatosTema): Promise<TemaDetalle> {
    this.auth.exigirSesion();
    const tema = await this.api.modificarTema(id, limpiar(datos));
    this.notificarCambio();
    return tema;
  }

  /** Elimina el tema y sus comentarios (ms-foro los borra juntos). */
  async eliminarTema(id: number): Promise<void> {
    this.auth.exigirSesion();
    await this.api.eliminarTema(id);
    this.notificarCambio();
  }

  // ---------------------------------------------------------------- Comentarios

  async comentar(temaId: number, contenido: string): Promise<Comentario> {
    this.auth.exigirSesion();
    const comentario = await this.api.comentar(temaId, contenido.trim());
    this.notificarCambio();
    return comentario;
  }

  async modificarComentario(id: number, contenido: string): Promise<void> {
    this.auth.exigirSesion();
    await this.api.modificarComentario(id, contenido.trim());
    this.notificarCambio();
  }

  async eliminarComentario(id: number): Promise<void> {
    this.auth.exigirSesion();
    await this.api.eliminarComentario(id);
    this.notificarCambio();
  }

  // ---------------------------------------------------------------- Categorías (solo ADMINISTRADOR)

  async crearCategoria(datos: DatosCategoria): Promise<Categoria> {
    const categoria = await this.api.crearCategoria(limpiarCategoria(datos));
    this.notificarCambio();
    return categoria;
  }

  async modificarCategoria(id: number, datos: DatosCategoria): Promise<void> {
    await this.api.modificarCategoria(id, limpiarCategoria(datos));
    this.notificarCambio();
  }

  /** ms-foro no deja eliminar una categoría con temas; aquí además se exige que queden al menos 5. */
  async eliminarCategoria(id: number): Promise<void> {
    if (this.categorias().length <= MINIMO_CATEGORIAS) {
      throw new ErrorForo(`El foro debe mantener al menos ${MINIMO_CATEGORIAS} categorías.`);
    }
    await this.api.eliminarCategoria(id);
    this.notificarCambio();
  }

  // ---------------------------------------------------------------- Apoyo

  private async asegurarCategorias(): Promise<void> {
    if (this.categorias().length === 0) await this.cargarCategorias();
  }

  /** Agrega a cada tema su categoría (ícono y color) y el color del avatar de su autor. */
  private async aVistas(temas: Tema[]): Promise<TemaVista[]> {
    await this.asegurarCategorias();
    const colores = await this.usuarios.colores(temas.map((t) => t.autorId));
    return temas.map((t) => ({
      ...t,
      categoria: this.categoria(t.categoriaId),
      autorColor: colores.get(t.autorId) ?? COLOR_SIN_CUENTA,
    }));
  }
}

/** Minúsculas y sin tildes, para que "programacion" encuentre "Programación". */
export function normalizar(texto: string): string {
  return texto
    .trim()
    .toLowerCase()
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '');
}

export function ordenar<T extends Tema>(temas: T[], orden: OrdenTemas): T[] {
  const copia = [...temas];
  switch (orden) {
    case 'actividad':
      return copia.sort((a, b) => b.ultimaActividad.localeCompare(a.ultimaActividad));
    case 'comentados':
      return copia.sort((a, b) => b.comentarios - a.comentarios || b.fechaCreacion.localeCompare(a.fechaCreacion));
    case 'antiguos':
      return copia.sort((a, b) => a.fechaCreacion.localeCompare(b.fechaCreacion));
    default:
      return copia.sort((a, b) => b.fechaCreacion.localeCompare(a.fechaCreacion));
  }
}

function limpiar(datos: DatosTema): DatosTema {
  return { categoriaId: Number(datos.categoriaId), titulo: datos.titulo.trim(), contenido: datos.contenido.trim() };
}

function limpiarCategoria(datos: DatosCategoria): DatosCategoria {
  return { ...datos, nombre: datos.nombre.trim(), descripcion: datos.descripcion.trim() };
}
