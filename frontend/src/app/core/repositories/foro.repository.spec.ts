import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ErrorForo } from '../models/modelos';
import { ForoRepository } from './foro.repository';

const BASE = '/servicios/foro';

const TEMA_API = {
  id: 10,
  titulo: '¿Spring Boot o Quarkus?',
  extracto: 'Quiero armar…',
  categoriaId: 1,
  categoria: 'Programación',
  autorId: 3,
  autorNombre: 'Diego Soto',
  estado: 'PUBLICADO',
  cantidadComentarios: 3,
  fechaCreacion: '2026-10-01T10:00:00',
  fechaActualizacion: null,
  ultimaActividad: '2026-10-05T09:00:00',
};

const DETALLE_API = {
  ...TEMA_API,
  contenido: 'Contenido completo',
  cantidadComentarios: 1,
  comentarios: [{ id: 100, temaId: 10, autorId: 1, autorNombre: 'Admin', contenido: 'Hola', estado: 'PUBLICADO', fechaCreacion: 'x' }],
};

const CATEGORIA_API = { id: 1, nombre: 'Programación', descripcion: null, icono: 'bi-code-slash', color: '#1d4ed8' };

describe('ForoRepository (ms-foro)', () => {
  let repo: ForoRepository;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    repo = TestBed.inject(ForoRepository);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('categorías: convierte las cifras y completa lo que falta', async () => {
    const promesa = repo.categorias();
    backend.expectOne(`${BASE}/categorias`).flush([
      { ...CATEGORIA_API, cantidadTemas: 2, cantidadComentarios: 4, ultimaPublicacion: '2026-10-05T09:00:00' },
      CATEGORIA_API,
    ]);
    const [conCifras, sinCifras] = await promesa;
    expect(conCifras).toEqual(jasmine.objectContaining({ temas: 2, comentarios: 4, descripcion: '' }));
    expect(sinCifras).toEqual(jasmine.objectContaining({ temas: 0, comentarios: 0, ultimaPublicacion: null }));
  });

  it('crear, modificar y eliminar categorías', async () => {
    const datos = { nombre: 'Cocina', descripcion: 'Recetas', icono: 'bi-cup-hot', color: '#b45309' };
    const crear = repo.crearCategoria(datos);
    const post = backend.expectOne({ method: 'POST', url: `${BASE}/categorias` });
    expect(post.request.body).toEqual(datos);
    post.flush({ ...CATEGORIA_API, id: 7, nombre: 'Cocina' });
    expect((await crear).id).toBe(7);

    const modificar = repo.modificarCategoria(7, datos);
    backend.expectOne({ method: 'PUT', url: `${BASE}/categorias/7` }).flush({ ...CATEGORIA_API, id: 7 });
    await modificar;

    const eliminar = repo.eliminarCategoria(7);
    backend.expectOne({ method: 'DELETE', url: `${BASE}/categorias/7` }).flush(null);
    await eliminar;
  });

  it('buscar: solo envía los filtros que vienen', async () => {
    const todos = repo.buscar();
    const sinFiltros = backend.expectOne((r) => r.url === `${BASE}/temas`);
    expect(sinFiltros.request.params.keys()).toEqual([]);
    sinFiltros.flush([TEMA_API]);
    const [tema] = await todos;
    expect(tema).toEqual(jasmine.objectContaining({ categoriaNombre: 'Programación', comentarios: 3 }));

    const filtrado = repo.buscar({ texto: '  spring ', categoriaId: 1, autorId: 3 });
    const req = backend.expectOne((r) => r.url === `${BASE}/temas`);
    expect(req.request.params.get('texto')).toBe('spring');
    expect(req.request.params.get('categoriaId')).toBe('1');
    expect(req.request.params.get('autorId')).toBe('3');
    req.flush([{ ...TEMA_API, ultimaActividad: null }]);
    expect((await filtrado)[0].ultimaActividad).toBe(TEMA_API.fechaCreacion);
  });

  it('más comentados y mis temas', async () => {
    const mas = repo.masComentados(5);
    const req = backend.expectOne((r) => r.url === `${BASE}/temas/mas-comentados`);
    expect(req.request.params.get('limite')).toBe('5');
    req.flush([TEMA_API]);
    expect((await mas).length).toBe(1);

    const mios = repo.misTemas();
    backend.expectOne(`${BASE}/temas/mios`).flush([{ ...TEMA_API, estado: 'BANEADO' }]);
    expect((await mios)[0].estado).toBe('BANEADO');
  });

  it('tema: el detalle con su lista de comentarios', async () => {
    const promesa = repo.tema(10);
    backend.expectOne(`${BASE}/temas/10`).flush(DETALLE_API);
    const tema = await promesa;
    expect(tema.contenido).toBe('Contenido completo');
    expect(tema.listaComentarios.length).toBe(1);
    expect(tema.comentarios).toBe(1);
  });

  it('tema inexistente: ErrorForo con código 404', async () => {
    const promesa = repo.tema(99);
    backend.expectOne(`${BASE}/temas/99`).flush({ mensaje: 'Tema no encontrado' }, { status: 404, statusText: 'Not Found' });
    await expectAsync(promesa).toBeRejectedWith(new ErrorForo('Tema no encontrado.', 404));
  });

  it('publicar, modificar y eliminar temas', async () => {
    const datos = { categoriaId: 1, titulo: 'Título', contenido: 'Contenido de prueba' };
    const publicar = repo.publicarTema(datos);
    const post = backend.expectOne({ method: 'POST', url: `${BASE}/temas` });
    expect(post.request.body).toEqual(datos);
    post.flush(DETALLE_API);
    expect((await publicar).id).toBe(10);

    const modificar = repo.modificarTema(10, datos);
    backend.expectOne({ method: 'PUT', url: `${BASE}/temas/10` }).flush(DETALLE_API);
    await modificar;

    const eliminar = repo.eliminarTema(10);
    backend.expectOne({ method: 'DELETE', url: `${BASE}/temas/10` }).flush(null);
    await eliminar;
  });

  it('comentarios: comentar, modificar, eliminar y los míos', async () => {
    const comentar = repo.comentar(10, 'Hola');
    const post = backend.expectOne({ method: 'POST', url: `${BASE}/temas/10/comentarios` });
    expect(post.request.body).toEqual({ contenido: 'Hola' });
    post.flush(DETALLE_API.comentarios[0]);
    expect((await comentar).id).toBe(100);

    const modificar = repo.modificarComentario(100, 'Chao');
    backend.expectOne({ method: 'PUT', url: `${BASE}/comentarios/100` }).flush(DETALLE_API.comentarios[0]);
    await modificar;

    const eliminar = repo.eliminarComentario(100);
    backend.expectOne({ method: 'DELETE', url: `${BASE}/comentarios/100` }).flush(null);
    await eliminar;

    const mios = repo.misComentarios();
    backend.expectOne(`${BASE}/comentarios/mios`).flush([]);
    expect(await mios).toEqual([]);
  });
});
