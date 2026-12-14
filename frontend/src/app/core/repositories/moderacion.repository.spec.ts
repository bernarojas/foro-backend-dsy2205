import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ModeracionRepository } from './moderacion.repository';

const BASE = '/servicios/moderacion/moderacion';

describe('ModeracionRepository (ms-moderacion)', () => {
  let repo: ModeracionRepository;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    repo = TestBed.inject(ModeracionRepository);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('temas: el título y el tema son los del propio tema', async () => {
    const promesa = repo.publicaciones('TEMA');
    backend.expectOne(`${BASE}/temas`).flush([
      { tipo: 'TEMA', id: 10, titulo: 'Spring', contenido: 'x', autorId: 3, autorNombre: 'Diego', estado: 'PUBLICADO', fechaCreacion: 'f' },
      { tipo: 'TEMA', id: 11, contenido: 'x', autorId: 3, autorNombre: 'Diego', estado: 'PUBLICADO', fechaCreacion: 'f' },
    ]);
    const [tema, sinTitulo] = await promesa;
    expect(tema).toEqual(jasmine.objectContaining({ temaId: 10, titulo: 'Spring', fecha: 'f' }));
    expect(sinTitulo.titulo).toBe('');
  });

  it('comentarios: el título es el del tema donde están', async () => {
    const promesa = repo.publicaciones('COMENTARIO');
    backend.expectOne(`${BASE}/comentarios`).flush([
      { tipo: 'COMENTARIO', id: 100, temaId: 10, temaTitulo: 'Spring', contenido: 'Hola', autorId: 1, autorNombre: 'Admin', estado: 'BANEADO', fechaCreacion: 'f' },
      { tipo: 'COMENTARIO', id: 101, contenido: 'Hola', autorId: 1, autorNombre: 'Admin', estado: 'BANEADO', fechaCreacion: 'f' },
    ]);
    const [comentario, huerfano] = await promesa;
    expect(comentario).toEqual(jasmine.objectContaining({ temaId: 10, titulo: 'Spring' }));
    expect(huerfano.temaId).toBe(0);
  });

  it('banear y restaurar envían el motivo', async () => {
    const banear = repo.banear('TEMA', 10, 'Spam evidente');
    const put = backend.expectOne({ method: 'PUT', url: `${BASE}/temas/10/banear` });
    expect(put.request.body).toEqual({ motivo: 'Spam evidente' });
    put.flush({});
    await banear;

    const restaurar = repo.restaurar('COMENTARIO', 100);
    const req = backend.expectOne({ method: 'PUT', url: `${BASE}/comentarios/100/restaurar` });
    expect(req.request.body).toEqual({ motivo: null });
    req.flush({});
    await restaurar;

    const conMotivo = repo.restaurar('TEMA', 10, 'Revisado');
    const conTexto = backend.expectOne(`${BASE}/temas/10/restaurar`);
    expect(conTexto.request.body).toEqual({ motivo: 'Revisado' });
    conTexto.flush({});
    await conMotivo;
  });

  it('historial con y sin filtros', async () => {
    const todo = repo.historial();
    const sinFiltro = backend.expectOne((r) => r.url === `${BASE}/historial`);
    expect(sinFiltro.request.params.keys()).toEqual([]);
    sinFiltro.flush([]);
    await todo;

    const filtrado = repo.historial({ tipo: 'TEMA', publicacionId: 10 });
    const req = backend.expectOne((r) => r.url === `${BASE}/historial`);
    expect(req.request.params.get('tipo')).toBe('TEMA');
    expect(req.request.params.get('publicacionId')).toBe('10');
    req.flush([]);
    await filtrado;
  });

  it('resumen: ordena a los moderadores por cantidad de acciones', async () => {
    const promesa = repo.resumen();
    backend.expectOne(`${BASE}/resumen`).flush({
      temas: { publicados: 7, baneados: 1, total: 8 },
      comentarios: { publicados: 9, baneados: 0, total: 9 },
      totalAcciones: 3,
      moderadores: [
        { moderadorId: 2, moderadorNombre: 'Camila', baneos: 1, restauraciones: 0, total: 1 },
        { moderadorId: 1, moderadorNombre: 'Admin', baneos: 1, restauraciones: 1, total: 2 },
      ],
    });
    const resumen = await promesa;
    expect(resumen.temasBaneados).toBe(1);
    expect(resumen.acciones).toBe(3);
    expect(resumen.porModerador.map((m) => m.nombre)).toEqual(['Admin', 'Camila']);
  });

  it('un 403 se convierte en un error con el mensaje del microservicio', async () => {
    const promesa = repo.resumen();
    backend.expectOne(`${BASE}/resumen`).flush({ mensaje: 'No tienes permiso' }, { status: 403, statusText: 'Forbidden' });
    await expectAsync(promesa).toBeRejectedWithError('No tienes permiso.');
  });
});
