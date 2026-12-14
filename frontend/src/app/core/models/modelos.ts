/**
 * Modelos del foro tal como los usa el FrontEnd. Los arman los repositorios
 * (core/repositories) a partir del JSON que devuelven los microservicios.
 * Las fechas llegan como texto ISO ("2026-10-05T09:12:00").
 */

export type NombreRol = 'ADMINISTRADOR' | 'MODERADOR' | 'USUARIO';
export type EstadoUsuario = 'ACTIVO' | 'BLOQUEADO';
export type EstadoPublicacion = 'PUBLICADO' | 'BANEADO';
export type TipoPublicacion = 'TEMA' | 'COMENTARIO';
export type AccionModerar = 'BANEAR' | 'RESTAURAR';

// ------------------------------------------------------------------ ms-usuarios

export interface Rol {
  id: number;
  nombre: NombreRol;
  descripcion: string;
  cantidadUsuarios: number;
}

/** Una cuenta completa: la propia, o cualquiera vista por la administración. */
export interface Usuario {
  id: number;
  nombre: string;
  email: string;
  rolId: number;
  rol: NombreRol;
  estado: EstadoUsuario;
  fechaRegistro: string;
  biografia: string;
  /** Color del avatar con las iniciales. */
  color: string;
}

/** Lo que cualquiera puede ver de una cuenta (sin correo ni estado). */
export interface PerfilPublico {
  id: number;
  nombre: string;
  rol: NombreRol;
  biografia: string;
  color: string;
  fechaRegistro: string;
}

export interface Sesion {
  token: string;
  expira: string;
  usuario: Usuario;
}

export interface ResumenRol {
  rolId: number;
  rol: NombreRol;
  total: number;
  activos: number;
  bloqueados: number;
}

/** Respuesta al pedir un código de recuperación ("correo simulado"). */
export interface CodigoRecuperacion {
  email: string;
  codigo: string;
  expira: string;
  mensaje: string;
}

// ------------------------------------------------------------------ ms-foro

export interface Categoria {
  id: number;
  nombre: string;
  descripcion: string;
  /** Clase de Bootstrap Icons, por ejemplo "bi-controller". */
  icono: string;
  color: string;
  /** Temas publicados. */
  temas: number;
  /** Comentarios publicados en sus temas. */
  comentarios: number;
  ultimaPublicacion: string | null;
}

/** Un tema en un listado (el contenido viene recortado). */
export interface Tema {
  id: number;
  categoriaId: number;
  categoriaNombre: string;
  autorId: number;
  autorNombre: string;
  titulo: string;
  extracto: string;
  estado: EstadoPublicacion;
  /** Comentarios publicados. */
  comentarios: number;
  fechaCreacion: string;
  fechaActualizacion: string | null;
  /** Fecha del último comentario publicado, o la del tema si nadie ha comentado. */
  ultimaActividad: string;
}

export interface Comentario {
  id: number;
  temaId: number;
  autorId: number;
  autorNombre: string;
  contenido: string;
  estado: EstadoPublicacion;
  fechaCreacion: string;
}

/** Un tema completo con sus comentarios. */
export interface TemaDetalle extends Omit<Tema, 'extracto' | 'ultimaActividad'> {
  contenido: string;
  listaComentarios: Comentario[];
}

/** Un comentario propio, con el título del tema donde se escribió. */
export interface MiComentario {
  id: number;
  temaId: number;
  temaTitulo: string;
  contenido: string;
  estado: EstadoPublicacion;
  fechaCreacion: string;
}

// ------------------------------------------------------------------ ms-moderacion

/** Un tema o un comentario visto desde la moderación (incluye los baneados). */
export interface Publicacion {
  tipo: TipoPublicacion;
  id: number;
  /** Para un comentario, el tema donde está. */
  temaId: number;
  /** Título del tema (o del tema del comentario). */
  titulo: string;
  contenido: string;
  autorId: number;
  autorNombre: string;
  estado: EstadoPublicacion;
  fecha: string;
}

export interface RegistroModeracion {
  id: number;
  tipo: TipoPublicacion;
  publicacionId: number;
  accion: AccionModerar;
  motivo: string | null;
  moderadorId: number;
  moderadorNombre: string;
  fecha: string;
}

export interface ResumenModeracion {
  temasPublicados: number;
  temasBaneados: number;
  comentariosPublicados: number;
  comentariosBaneados: number;
  acciones: number;
  porModerador: { nombre: string; baneos: number; restauraciones: number; acciones: number }[];
}

// ------------------------------------------------------------------ Errores

/**
 * Error que se muestra tal cual en la pantalla: una regla del FrontEnd o el mensaje
 * que devolvió un microservicio. `codigo` es el código HTTP (0 si no hubo respuesta).
 */
export class ErrorForo extends Error {
  constructor(
    mensaje: string,
    readonly codigo = 0,
  ) {
    super(mensaje);
    this.name = 'ErrorForo';
  }
}

export function mensajeDe(error: unknown): string {
  return error instanceof ErrorForo ? error.message : 'Ocurrió un error inesperado. Inténtalo de nuevo.';
}
