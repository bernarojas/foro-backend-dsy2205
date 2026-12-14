import { TestBed } from '@angular/core/testing';
import { CATEGORIAS, DETALLE, DIEGO, MODERADOR, ROLES, TEMA, TEMA_ANTIGUO, sesionDe } from '../../../testing/datos';
import { SesionStore } from '../api/sesion.store';
import { COLOR_SIN_CUENTA } from '../data/apariencia';
import { ErrorForo } from '../models/modelos';
import { ForoRepository } from '../repositories/foro.repository';
import { UsuariosRepository } from '../repositories/usuarios.repository';
import { ForoService, MINIMO_CATEGORIAS, normalizar, ordenar } from './foro.service';
import { UsuarioService } from './usuario.service';

describe('ForoService', () => {
  let foro: ForoService;
  let sesion: SesionStore;
  let api: jasmine.SpyObj<ForoRepository>;
  let usuariosApi: jasmine.SpyObj<UsuariosRepository>;
  let usuarios: jasmine.SpyObj<UsuarioService>;

  function crear(): void {
    TestBed.configureTestingModule({
      providers: [
        { provide: ForoRepository, useValue: api },
        { provide: UsuariosRepository, useValue: usuariosApi },
        { provide: UsuarioService, useValue: usuarios },
      ],
    });
    foro = TestBed.inject(ForoService);
    sesion = TestBed.inject(SesionStore);
  }

  beforeEach(async () => {
    localStorage.removeItem('tertulia.v2.sesion');
    api = jasmine.createSpyObj<ForoRepository>('ForoRepository', [
      'categorias',
      'crearCategoria',
      'modificarCategoria',
      'eliminarCategoria',
      'buscar',
      'masComentados',
      'misTemas',
      'tema',
      'publicarTema',
      'modificarTema',
      'eliminarTema',
      'comentar',
      'modificarComentario',
      'eliminarComentario',
      'misComentarios',
    ]);
    usuariosApi = jasmine.createSpyObj<UsuariosRepository>('UsuariosRepository', ['roles']);
    usuarios = jasmine.createSpyObj<UsuarioService>('UsuarioService', ['colores']);
    api.categorias.and.resolveTo(CATEGORIAS);
    usuariosApi.roles.and.resolveTo(ROLES);
    usuarios.colores.and.resolveTo(new Map([[3, '#1d4ed8']]));
    crear();
    await foro.cargarCategorias();
  });

  afterEach(() => sesion.limpiar());

  describe('categorías', () => {
    it('al crearse carga las categorías y los totales del foro', () => {
      expect(foro.categoriasCargadas()).toBeTrue();
      expect(foro.categoria(2)?.nombre).toBe('Videojuegos');
      expect(foro.totales()).toEqual({ temas: 6, comentarios: 9, miembros: 5, categorias: 6 });
    });

    it('dos cargas al mismo tiempo hacen una sola petición', async () => {
      api.categorias.calls.reset();
      await Promise.all([foro.cargarCategorias(), foro.cargarCategorias()]);
      expect(api.categorias).toHaveBeenCalledTimes(1);
    });

    it('si ms-usuarios no responde, igual muestra las categorías', async () => {
      usuariosApi.roles.and.rejectWith(new ErrorForo('x'));
      await foro.cargarCategorias();
      expect(foro.errorCategorias()).toBeNull();
      expect(foro.totales().miembros).toBe(5); // se mantiene el último valor
    });

    it('si ms-foro no responde, guarda el mensaje de error', async () => {
      api.categorias.and.rejectWith(new ErrorForo('No se pudo conectar con ms-foro.'));
      await foro.cargarCategorias();
      expect(foro.errorCategorias()).toBe('No se pudo conectar con ms-foro.');
      api.categorias.and.rejectWith(new Error('raro'));
      await foro.cargarCategorias();
      expect(foro.errorCategorias()).toBe('No se pudieron cargar las categorías.');
    });

    it('crear, modificar y eliminar avisan del cambio', async () => {
      const datos = { nombre: ' Cocina ', descripcion: ' Recetas ', icono: 'bi-cup-hot', color: '#b45309' };
      api.crearCategoria.and.resolveTo(CATEGORIAS[0]);
      api.modificarCategoria.and.resolveTo(CATEGORIAS[0]);
      api.eliminarCategoria.and.resolveTo();
      const antes = foro.cambios();

      await foro.crearCategoria(datos);
      expect(api.crearCategoria).toHaveBeenCalledWith({ ...datos, nombre: 'Cocina', descripcion: 'Recetas' });
      await foro.modificarCategoria(1, datos);
      expect(api.modificarCategoria).toHaveBeenCalled();
      await foro.eliminarCategoria(6);
      expect(api.eliminarCategoria).toHaveBeenCalledWith(6);
      expect(foro.cambios()).toBe(antes + 3);
    });

    it(`no deja bajar de ${MINIMO_CATEGORIAS} categorías`, async () => {
      api.categorias.and.resolveTo(CATEGORIAS.slice(0, 5));
      await foro.cargarCategorias();
      await expectAsync(foro.eliminarCategoria(1)).toBeRejectedWithError(ErrorForo, /al menos 5 categorías/);
      expect(api.eliminarCategoria).not.toHaveBeenCalled();
    });
  });

  describe('lecturas', () => {
    it('buscar agrega la categoría y el color del autor, y ordena', async () => {
      api.buscar.and.resolveTo([TEMA_ANTIGUO, TEMA]);
      const temas = await foro.buscar({ texto: 'spring', orden: 'comentados' });
      expect(api.buscar).toHaveBeenCalledWith({ texto: 'spring', categoriaId: undefined, autorId: undefined });
      expect(temas.map((t) => t.id)).toEqual([10, 11]);
      expect(temas[0].categoria?.nombre).toBe('Programación');
      expect(temas[0].autorColor).toBe('#1d4ed8');
      expect(temas[1].autorColor).toBe(COLOR_SIN_CUENTA);
    });

    it('si todavía no hay categorías, las pide antes de armar la vista', async () => {
      foro.categorias.set([]);
      api.masComentados.and.resolveTo([TEMA]);
      const [tema] = await foro.masComentados();
      expect(api.masComentados).toHaveBeenCalledWith(5);
      expect(tema.categoria).toBeDefined();
    });

    it('misTemas y misComentarios', async () => {
      api.misTemas.and.resolveTo([TEMA]);
      api.misComentarios.and.resolveTo([]);
      expect((await foro.misTemas()).length).toBe(1);
      expect(await foro.misComentarios()).toEqual([]);
    });

    it('tema arma la vista con los colores del autor y de quienes comentan', async () => {
      api.tema.and.resolveTo(DETALLE);
      usuarios.colores.and.resolveTo(new Map([[3, '#1d4ed8']]));
      const tema = await foro.tema(10);
      expect(usuarios.colores).toHaveBeenCalledWith([3, 1, 1]);
      expect(tema?.autorColor).toBe('#1d4ed8');
      expect(tema?.listaComentarios[0].autorColor).toBe(COLOR_SIN_CUENTA);
    });

    it('tema devuelve null con 404 y propaga los demás errores', async () => {
      api.tema.and.rejectWith(new ErrorForo('No existe', 404));
      expect(await foro.tema(99)).toBeNull();
      api.tema.and.rejectWith(new ErrorForo('Caído', 503));
      await expectAsync(foro.tema(99)).toBeRejectedWithError(ErrorForo, 'Caído');
    });
  });

  describe('permisos', () => {
    it('sin sesión no se puede modificar ni eliminar', () => {
      expect(foro.esAutor(TEMA)).toBeFalse();
      expect(foro.puedeModificar(TEMA)).toBeFalse();
      expect(foro.puedeEliminar(TEMA)).toBeFalse();
    });

    it('el autor modifica lo suyo mientras no esté baneado', () => {
      sesion.guardar(sesionDe(DIEGO));
      expect(foro.puedeModificar(TEMA)).toBeTrue();
      expect(foro.puedeModificar({ ...TEMA, estado: 'BANEADO' })).toBeFalse();
      expect(foro.puedeEliminar(TEMA)).toBeTrue();
    });

    it('la moderación puede eliminar lo de otros, pero no modificarlo', () => {
      sesion.guardar(sesionDe(MODERADOR));
      expect(foro.puedeEliminar(TEMA)).toBeTrue();
      expect(foro.puedeModificar(TEMA)).toBeFalse();
    });
  });

  describe('publicar y comentar', () => {
    it('sin sesión no se puede publicar', async () => {
      await expectAsync(foro.publicarTema({ categoriaId: 1, titulo: 'x', contenido: 'y' })).toBeRejectedWithError(ErrorForo);
      expect(api.publicarTema).not.toHaveBeenCalled();
    });

    it('con sesión limpia los datos y avisa del cambio', async () => {
      sesion.guardar(sesionDe(DIEGO));
      api.publicarTema.and.resolveTo(DETALLE);
      api.modificarTema.and.resolveTo(DETALLE);
      api.eliminarTema.and.resolveTo();
      api.comentar.and.resolveTo(DETALLE.listaComentarios[0]);
      api.modificarComentario.and.resolveTo(DETALLE.listaComentarios[0]);
      api.eliminarComentario.and.resolveTo();
      const antes = foro.cambios();

      await foro.publicarTema({ categoriaId: '1' as unknown as number, titulo: ' Título ', contenido: ' Texto ' });
      expect(api.publicarTema).toHaveBeenCalledWith({ categoriaId: 1, titulo: 'Título', contenido: 'Texto' });
      await foro.modificarTema(10, { categoriaId: 1, titulo: 'T', contenido: 'C' });
      await foro.eliminarTema(10);
      await foro.comentar(10, ' Hola ');
      expect(api.comentar).toHaveBeenCalledWith(10, 'Hola');
      await foro.modificarComentario(100, ' Chao ');
      expect(api.modificarComentario).toHaveBeenCalledWith(100, 'Chao');
      await foro.eliminarComentario(100);
      expect(foro.cambios()).toBe(antes + 6);
    });
  });

  describe('funciones de apoyo', () => {
    it('normalizar quita tildes, mayúsculas y espacios', () => {
      expect(normalizar('  Programación ')).toBe('programacion');
    });

    it('ordenar por fecha, actividad, comentarios y antigüedad', () => {
      const temas = [TEMA_ANTIGUO, TEMA];
      expect(ordenar(temas, 'recientes').map((t) => t.id)).toEqual([10, 11]);
      expect(ordenar(temas, 'antiguos').map((t) => t.id)).toEqual([11, 10]);
      expect(ordenar(temas, 'actividad').map((t) => t.id)).toEqual([11, 10]);
      expect(ordenar(temas, 'comentados').map((t) => t.id)).toEqual([10, 11]);
      expect(ordenar([TEMA_ANTIGUO, { ...TEMA, comentarios: 1 }], 'comentados').map((t) => t.id)).toEqual([10, 11]);
    });
  });
});
