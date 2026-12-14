import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ErrorForo } from '../models/modelos';
import { UsuariosRepository } from './usuarios.repository';

const BASE = '/servicios/usuarios';

const USUARIO_API = {
  id: 3,
  nombre: 'Diego Soto',
  email: 'diego@foro.cl',
  rolId: 3,
  rol: 'USUARIO',
  estado: 'ACTIVO',
  fechaRegistro: '2026-09-03T10:00:00',
  biografia: null,
  color: '#1d4ed8',
};

describe('UsuariosRepository (ms-usuarios)', () => {
  let repo: UsuariosRepository;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    repo = TestBed.inject(UsuariosRepository);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('login: POST /auth/login y devuelve la sesión', async () => {
    const promesa = repo.login('diego@foro.cl', 'Duoc2026!');
    const req = backend.expectOne(`${BASE}/auth/login`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ email: 'diego@foro.cl', password: 'Duoc2026!' });
    req.flush({ token: 'abc', expira: '2026-10-01T18:00:00', usuario: USUARIO_API });
    const sesion = await promesa;
    expect(sesion.token).toBe('abc');
    expect(sesion.usuario.biografia).toBe(''); // null → ''
  });

  it('login con clave errónea: el error trae el mensaje y el código', async () => {
    const promesa = repo.login('diego@foro.cl', 'mala');
    backend
      .expectOne(`${BASE}/auth/login`)
      .flush({ mensaje: 'Correo o contraseña incorrectos' }, { status: 401, statusText: 'Unauthorized' });
    await expectAsync(promesa).toBeRejectedWith(new ErrorForo('Correo o contraseña incorrectos.', 401));
  });

  it('yo: GET /auth/me', async () => {
    const promesa = repo.yo();
    backend.expectOne({ method: 'GET', url: `${BASE}/auth/me` }).flush(USUARIO_API);
    expect((await promesa).nombre).toBe('Diego Soto');
  });

  it('recuperar contraseña en tres pasos', async () => {
    const codigo = repo.pedirCodigo('diego@foro.cl');
    backend.expectOne(`${BASE}/auth/recuperar`).flush({ email: 'diego@foro.cl', codigo: '123456', expira: 'x', mensaje: 'ok' });
    expect((await codigo).codigo).toBe('123456');

    const verificar = repo.verificarCodigo('diego@foro.cl', '123456');
    const req = backend.expectOne(`${BASE}/auth/verificar-codigo`);
    expect(req.request.body).toEqual({ email: 'diego@foro.cl', codigo: '123456' });
    req.flush(null, { status: 204, statusText: 'No Content' });
    await verificar;

    const restablecer = repo.restablecer('diego@foro.cl', '123456', 'Nueva2026!');
    const cambio = backend.expectOne(`${BASE}/auth/restablecer`);
    expect(cambio.request.body.password).toBe('Nueva2026!');
    cambio.flush(null, { status: 204, statusText: 'No Content' });
    await restablecer;
  });

  it('roles: GET /roles, con descripción vacía si no tiene', async () => {
    const promesa = repo.roles();
    backend.expectOne(`${BASE}/roles`).flush([{ id: 1, nombre: 'ADMINISTRADOR', descripcion: null, cantidadUsuarios: 1 }]);
    expect(await promesa).toEqual([{ id: 1, nombre: 'ADMINISTRADOR', descripcion: '', cantidadUsuarios: 1 }]);
  });

  it('listar y resumen por rol', async () => {
    const lista = repo.listar();
    backend.expectOne(`${BASE}/usuarios`).flush([USUARIO_API]);
    expect((await lista)[0].email).toBe('diego@foro.cl');

    const resumen = repo.resumenPorRol();
    backend
      .expectOne(`${BASE}/usuarios/resumen-roles`)
      .flush([{ rolId: 3, rol: 'USUARIO', totalUsuarios: 3, activos: 2, bloqueados: 1 }]);
    expect(await resumen).toEqual([{ rolId: 3, rol: 'USUARIO', total: 3, activos: 2, bloqueados: 1 }]);
  });

  it('perfiles: una sola petición con los ids separados por coma', async () => {
    expect(await repo.perfiles([])).toEqual([]);

    const promesa = repo.perfiles([1, 3]);
    const req = backend.expectOne((r) => r.url === `${BASE}/usuarios/perfiles`);
    expect(req.request.params.get('ids')).toBe('1,3');
    req.flush([{ id: 3, nombre: 'Diego Soto', rol: 'USUARIO', biografia: null, color: '#1d4ed8', fechaRegistro: 'x' }]);
    expect((await promesa)[0].biografia).toBe('');
  });

  it('crear, actualizar y eliminar', async () => {
    const crear = repo.crear({ nombre: 'Ana', email: 'ana@foro.cl', password: 'Duoc2026!' });
    const post = backend.expectOne({ method: 'POST', url: `${BASE}/usuarios` });
    expect(post.request.body.nombre).toBe('Ana');
    post.flush({ ...USUARIO_API, nombre: 'Ana' });
    expect((await crear).nombre).toBe('Ana');

    const actualizar = repo.actualizar(3, { estado: 'BLOQUEADO' });
    const req = backend.expectOne({ method: 'PUT', url: `${BASE}/usuarios/3` });
    expect(req.request.body).toEqual({ estado: 'BLOQUEADO' });
    req.flush({ ...USUARIO_API, estado: 'BLOQUEADO' });
    expect((await actualizar).estado).toBe('BLOQUEADO');

    const eliminar = repo.eliminar(3);
    backend.expectOne({ method: 'DELETE', url: `${BASE}/usuarios/3` }).flush(null, { status: 204, statusText: 'No Content' });
    await eliminar;
  });

  it('crear devuelve el usuario creado', async () => {
    const crear = repo.crear({ nombre: 'Ana', email: 'ana@foro.cl', password: 'Duoc2026!', rolId: 2 });
    backend.expectOne(`${BASE}/usuarios`).flush({ ...USUARIO_API, id: 9, nombre: 'Ana', rolId: 2, rol: 'MODERADOR' });
    expect((await crear).rol).toBe('MODERADOR');
  });
});
