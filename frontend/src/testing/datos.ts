/**
 * Datos de prueba para las pruebas unitarias: los mismos registros que crea
 * database/02_script_foro.sql, ya convertidos a los modelos del FrontEnd.
 */
import {
  Categoria,
  Comentario,
  MiComentario,
  PerfilPublico,
  Publicacion,
  RegistroModeracion,
  ResumenModeracion,
  ResumenRol,
  Rol,
  Sesion,
  Tema,
  TemaDetalle,
  Usuario,
} from '../app/core/models/modelos';
import { TemaDetalleVista, TemaVista } from '../app/core/services/foro.service';

export const ADMIN: Usuario = {
  id: 1,
  nombre: 'Administrador Foro',
  email: 'admin@foro.cl',
  rolId: 1,
  rol: 'ADMINISTRADOR',
  estado: 'ACTIVO',
  fechaRegistro: '2026-09-01T10:00:00',
  biografia: 'Cuenta de administración de Tertulia.',
  color: '#14213d',
};

export const MODERADOR: Usuario = {
  ...ADMIN,
  id: 2,
  nombre: 'Camila Rojas',
  email: 'moderador@foro.cl',
  rolId: 2,
  rol: 'MODERADOR',
  biografia: '',
  color: '#0f766e',
};

export const DIEGO: Usuario = {
  ...ADMIN,
  id: 3,
  nombre: 'Diego Soto',
  email: 'diego@foro.cl',
  rolId: 3,
  rol: 'USUARIO',
  biografia: 'Backend con Java.',
  color: '#1d4ed8',
};

export function sesionDe(usuario: Usuario, horas = 8): Sesion {
  return {
    token: `token-de-${usuario.id}`,
    expira: new Date(Date.now() + horas * 3_600_000).toISOString(),
    usuario,
  };
}

export const ROLES: Rol[] = [
  { id: 1, nombre: 'ADMINISTRADOR', descripcion: 'Todo', cantidadUsuarios: 1 },
  { id: 2, nombre: 'MODERADOR', descripcion: 'Modera', cantidadUsuarios: 1 },
  { id: 3, nombre: 'USUARIO', descripcion: 'Publica', cantidadUsuarios: 3 },
];

export const RESUMEN_ROLES: ResumenRol[] = [
  { rolId: 1, rol: 'ADMINISTRADOR', total: 1, activos: 1, bloqueados: 0 },
  { rolId: 3, rol: 'USUARIO', total: 3, activos: 2, bloqueados: 1 },
];

export const PERFIL_DIEGO: PerfilPublico = {
  id: 3,
  nombre: 'Diego Soto',
  rol: 'USUARIO',
  biografia: 'Backend con Java.',
  color: '#1d4ed8',
  fechaRegistro: '2026-09-03T10:00:00',
};

export const CATEGORIAS: Categoria[] = [
  { id: 1, nombre: 'Programación', descripcion: 'Código', icono: 'bi-code-slash', color: '#1d4ed8', temas: 2, comentarios: 4, ultimaPublicacion: '2026-10-05T09:00:00' },
  { id: 2, nombre: 'Videojuegos', descripcion: 'Juegos', icono: 'bi-controller', color: '#7c3aed', temas: 1, comentarios: 2, ultimaPublicacion: '2026-10-04T09:00:00' },
  { id: 3, nombre: 'Cine y Series', descripcion: 'Cine', icono: 'bi-film', color: '#be123c', temas: 1, comentarios: 1, ultimaPublicacion: null },
  { id: 4, nombre: 'Deportes', descripcion: 'Deporte', icono: 'bi-trophy', color: '#15803d', temas: 1, comentarios: 1, ultimaPublicacion: null },
  { id: 5, nombre: 'Música', descripcion: 'Música', icono: 'bi-music-note-beamed', color: '#b45309', temas: 1, comentarios: 1, ultimaPublicacion: null },
  { id: 6, nombre: 'Tecnología', descripcion: 'Hardware', icono: 'bi-cpu', color: '#0f766e', temas: 0, comentarios: 0, ultimaPublicacion: null },
];

export const TEMA: Tema = {
  id: 10,
  categoriaId: 1,
  categoriaNombre: 'Programación',
  autorId: 3,
  autorNombre: 'Diego Soto',
  titulo: '¿Spring Boot o Quarkus?',
  extracto: 'Quiero armar microservicios…',
  estado: 'PUBLICADO',
  comentarios: 3,
  fechaCreacion: '2026-10-01T10:00:00',
  fechaActualizacion: null,
  ultimaActividad: '2026-10-05T09:00:00',
};

export const TEMA_ANTIGUO: Tema = {
  ...TEMA,
  id: 11,
  titulo: 'Oracle Cloud con wallet',
  autorId: 1,
  autorNombre: 'Administrador Foro',
  comentarios: 1,
  fechaCreacion: '2026-09-15T10:00:00',
  ultimaActividad: '2026-10-06T09:00:00',
};

export function vista(tema: Tema): TemaVista {
  return { ...tema, categoria: CATEGORIAS.find((c) => c.id === tema.categoriaId), autorColor: '#1d4ed8' };
}

export const COMENTARIO: Comentario = {
  id: 100,
  temaId: 10,
  autorId: 1,
  autorNombre: 'Administrador Foro',
  contenido: 'Spring Boot tiene más documentación.',
  estado: 'PUBLICADO',
  fechaCreacion: '2026-10-02T10:00:00',
};

export const COMENTARIO_BANEADO: Comentario = { ...COMENTARIO, id: 101, estado: 'BANEADO', contenido: 'Spam' };

export const DETALLE: TemaDetalle = {
  id: 10,
  categoriaId: 1,
  categoriaNombre: 'Programación',
  autorId: 3,
  autorNombre: 'Diego Soto',
  titulo: '¿Spring Boot o Quarkus?',
  contenido: 'Quiero armar microservicios y no sé cuál elegir.',
  estado: 'PUBLICADO',
  comentarios: 1,
  fechaCreacion: '2026-10-01T10:00:00',
  fechaActualizacion: null,
  listaComentarios: [COMENTARIO, COMENTARIO_BANEADO],
};

export function detalleVista(detalle: TemaDetalle = DETALLE): TemaDetalleVista {
  return {
    ...detalle,
    categoria: CATEGORIAS.find((c) => c.id === detalle.categoriaId),
    autorColor: '#1d4ed8',
    listaComentarios: detalle.listaComentarios.map((c) => ({ ...c, autorColor: '#14213d' })),
  };
}

export const MI_COMENTARIO: MiComentario = {
  id: 100,
  temaId: 10,
  temaTitulo: '¿Spring Boot o Quarkus?',
  contenido: 'Spring Boot tiene más documentación.',
  estado: 'BANEADO',
  fechaCreacion: '2026-10-02T10:00:00',
};

export const PUBLICACION_TEMA: Publicacion = {
  tipo: 'TEMA',
  id: 10,
  temaId: 10,
  titulo: '¿Spring Boot o Quarkus?',
  contenido: 'Quiero armar microservicios',
  autorId: 3,
  autorNombre: 'Diego Soto',
  estado: 'PUBLICADO',
  fecha: '2026-10-01T10:00:00',
};

export const PUBLICACION_COMENTARIO: Publicacion = {
  tipo: 'COMENTARIO',
  id: 101,
  temaId: 10,
  titulo: '¿Spring Boot o Quarkus?',
  contenido: 'Spam',
  autorId: 1,
  autorNombre: 'Administrador Foro',
  estado: 'BANEADO',
  fecha: '2026-10-03T10:00:00',
};

export const REGISTRO_BANEO: RegistroModeracion = {
  id: 1,
  tipo: 'COMENTARIO',
  publicacionId: 101,
  accion: 'BANEAR',
  motivo: 'Publicidad no solicitada',
  moderadorId: 2,
  moderadorNombre: 'Camila Rojas',
  fecha: '2026-10-03T11:00:00',
};

export const RESUMEN_MODERACION: ResumenModeracion = {
  temasPublicados: 7,
  temasBaneados: 0,
  comentariosPublicados: 8,
  comentariosBaneados: 1,
  acciones: 2,
  porModerador: [{ nombre: 'Camila Rojas', baneos: 1, restauraciones: 1, acciones: 2 }],
};
