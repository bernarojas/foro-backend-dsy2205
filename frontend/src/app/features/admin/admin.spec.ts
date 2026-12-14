import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ErrorForo } from '../../core/models/modelos';
import { ForoRepository } from '../../core/repositories/foro.repository';
import { ModeracionRepository } from '../../core/repositories/moderacion.repository';
import { UsuariosRepository } from '../../core/repositories/usuarios.repository';
import { InterfazService } from '../../core/services/interfaz.service';
import { ADMIN, CATEGORIAS, DIEGO, RESUMEN_MODERACION, RESUMEN_ROLES, ROLES, TEMA } from '../../../testing/datos';
import { Simulados, crearPagina, estable, texto } from '../../../testing/simulados';
import { AdminCategorias } from './categorias/categorias';
import { AdminServicios } from './servicios/servicios';
import { AdminUsuarios } from './usuarios/usuarios';

/** Crea una pantalla de administración y espía los avisos y el diálogo. */
async function abrir<T>(tipo: new (...args: never[]) => T, antes?: (s: Simulados) => void) {
  const pagina = await crearPagina(tipo as never, { usuario: ADMIN, antes });
  await estable(pagina.fixture);
  const interfaz = pagina.fixture.componentRef.injector.get(InterfazService);
  return {
    ...pagina,
    componente: pagina.componente as T,
    confirmar: spyOn(interfaz, 'confirmar').and.resolveTo(''),
    exito: spyOn(interfaz, 'exito'),
    error: spyOn(interfaz, 'error'),
  };
}

describe('AdminUsuarios', () => {
  it('lista las cuentas con sus cifras y el resumen por rol', async () => {
    const { fixture, componente, s } = await abrir(AdminUsuarios);
    expect(s.usuarios.cargarRoles).toHaveBeenCalled();
    expect(componente['lista']().map((u) => u.nombre)).toEqual(['Administrador Foro', 'Diego Soto']);
    expect(texto(fixture)).toContain('diego@foro.cl');
  });

  it('filtra por texto, rol y estado', async () => {
    const { componente } = await abrir(AdminUsuarios);
    componente['texto'].set('DIEGO');
    expect(componente['lista']().length).toBe(1);
    componente['texto'].set('');
    componente['rolId'].set(1);
    expect(componente['lista']().map((u) => u.id)).toEqual([1]);
    componente['rolId'].set(0);
    componente['estado'].set('BLOQUEADO');
    expect(componente['lista']()).toEqual([]);
    const campo = document.createElement('input');
    campo.value = 'x';
    expect(componente['valor']({ target: campo } as unknown as Event)).toBe('x');
  });

  it('si ms-usuarios no responde muestra el error', async () => {
    const { fixture, componente } = await abrir(AdminUsuarios, (s) => {
      s.usuarios.listar.and.rejectWith(new ErrorForo('No se pudo conectar con ms-usuarios.'));
      s.usuarios.resumenPorRol.and.rejectWith(new ErrorForo('No se pudo conectar con ms-usuarios.'));
      s.usuarios.cargarRoles.and.rejectWith(new ErrorForo('x'));
    });
    expect(componente['lista']()).toEqual([]);
    expect(texto(fixture)).toContain('No se pudo conectar con ms-usuarios.');
  });

  it('crear una cuenta con rol', async () => {
    const { fixture, componente, s, exito } = await abrir(AdminUsuarios);
    componente['abrirFormulario']();
    fixture.detectChanges();
    await componente['crear']();
    expect(s.usuarios.registrar).not.toHaveBeenCalled();
    expect(componente['error']('nombre')).toBe('Este campo es obligatorio.');

    componente['form'].setValue({ nombre: 'Ana Pérez', email: 'ana@foro.cl', rolId: 2, password: 'Segura2026!', confirmar: 'Otra' });
    componente['form'].controls.password.setValue('Otra2026!');
    componente['form'].controls.confirmar.setValue('Otra2026!');
    s.usuarios.registrar.and.rejectWith(new ErrorForo('Ya existe una cuenta con ese correo.'));
    await componente['crear']();
    expect(componente['errorCrear']()).toBe('Ya existe una cuenta con ese correo.');

    s.usuarios.registrar.and.resolveTo({ ...DIEGO, nombre: 'Ana Pérez' });
    await componente['crear']();
    expect(s.usuarios.registrar).toHaveBeenCalledWith({ nombre: 'Ana Pérez', email: 'ana@foro.cl', password: 'Otra2026!', rolId: 2 });
    expect(exito).toHaveBeenCalledWith('Se creó la cuenta de Ana Pérez.');
    expect(componente['creando']()).toBeFalse();
  });

  it('cambiar el rol, y deshacer la elección si falla', async () => {
    const { componente, s, exito, error } = await abrir(AdminUsuarios);
    const diego = componente['lista']()[1];
    const select = document.createElement('select');
    select.innerHTML = '<option value="2">M</option><option value="3">U</option>';
    select.value = '2';
    await componente['cambiarRol'](diego, { target: select } as unknown as Event);
    expect(s.usuarios.cambiarRol).toHaveBeenCalledWith(3, 2);
    expect(exito).toHaveBeenCalled();

    s.usuarios.cambiarRol.and.rejectWith(new ErrorForo('No puedes quitarte el rol de administrador.'));
    await componente['cambiarRol'](diego, { target: select } as unknown as Event);
    expect(select.value).toBe('3');
    expect(error).toHaveBeenCalledWith('No puedes quitarte el rol de administrador.');
  });

  it('bloquear y desbloquear', async () => {
    const { componente, s, confirmar, exito, error } = await abrir(AdminUsuarios);
    const diego = componente['lista']()[1];
    confirmar.and.resolveTo(null);
    await componente['cambiarEstado'](diego);
    expect(s.usuarios.cambiarEstado).not.toHaveBeenCalled();

    confirmar.and.resolveTo('');
    await componente['cambiarEstado'](diego);
    expect(s.usuarios.cambiarEstado).toHaveBeenCalledWith(3, 'BLOQUEADO');
    expect(exito).toHaveBeenCalledWith('Cuenta bloqueada.');
    await componente['cambiarEstado']({ ...diego, estado: 'BLOQUEADO' });
    expect(s.usuarios.cambiarEstado).toHaveBeenCalledWith(3, 'ACTIVO');
    expect(exito).toHaveBeenCalledWith('Cuenta desbloqueada.');

    s.usuarios.cambiarEstado.and.rejectWith(new ErrorForo('No puedes bloquear tu propia cuenta.'));
    await componente['cambiarEstado'](diego);
    expect(error).toHaveBeenCalledWith('No puedes bloquear tu propia cuenta.');
  });

  it('eliminar una cuenta', async () => {
    const { componente, s, confirmar, exito, error } = await abrir(AdminUsuarios);
    const diego = componente['lista']()[1];
    confirmar.and.resolveTo(null);
    await componente['eliminar'](diego);
    expect(s.usuarios.eliminar).not.toHaveBeenCalled();

    confirmar.and.resolveTo('');
    await componente['eliminar'](diego);
    expect(s.usuarios.eliminar).toHaveBeenCalledWith(3);
    expect(exito).toHaveBeenCalledWith('Cuenta eliminada.');

    s.usuarios.eliminar.and.rejectWith(new ErrorForo('No existe.'));
    await componente['eliminar'](diego);
    expect(error).toHaveBeenCalledWith('No existe.');
  });
});

describe('AdminCategorias', () => {
  it('lista las categorías', async () => {
    const { fixture } = await abrir(AdminCategorias);
    expect(texto(fixture)).toContain('Videojuegos');
  });

  it('mientras cargan las categorías lo indica', async () => {
    const { fixture } = await abrir(AdminCategorias, (s) => {
      s.foro.categoriasCargadas.set(false);
      s.foro.categorias.set([]);
    });
    expect(fixture.nativeElement.querySelector('app-cargando')).not.toBeNull();
  });

  it('crear una categoría', async () => {
    const { fixture, componente, s, exito } = await abrir(AdminCategorias);
    await componente['guardar'](); // formulario cerrado: no hace nada
    componente['nueva']();
    fixture.detectChanges();
    expect(componente['editando']()).toBe(0);

    await componente['guardar']();
    expect(s.foro.crearCategoria).not.toHaveBeenCalled();
    expect(componente['error']('nombre')).toBe('Este campo es obligatorio.');

    componente['form'].patchValue({ nombre: ' Cocina ', descripcion: 'Recetas y trucos de cocina' });
    await componente['guardar']();
    expect(s.foro.crearCategoria).toHaveBeenCalled();
    expect(exito).toHaveBeenCalledWith('Se creó la categoría "Cocina".');
    expect(componente['editando']()).toBeNull();
  });

  it('modificar una categoría y mostrar el error de ms-foro', async () => {
    const { fixture, componente, s, exito } = await abrir(AdminCategorias);
    componente['modificar'](CATEGORIAS[1]);
    fixture.detectChanges();
    expect(componente['form'].controls.nombre.value).toBe('Videojuegos');
    componente['form'].controls.descripcion.setValue('Consolas, PC y juegos de mesa');

    s.foro.modificarCategoria.and.rejectWith(new ErrorForo('Ya existe una categoría con ese nombre.'));
    await componente['guardar']();
    fixture.detectChanges();
    expect(texto(fixture)).toContain('Ya existe una categoría con ese nombre.');

    s.foro.modificarCategoria.and.resolveTo();
    await componente['guardar']();
    expect(s.foro.modificarCategoria).toHaveBeenCalledWith(2, jasmine.objectContaining({ nombre: 'Videojuegos' }));
    expect(exito).toHaveBeenCalledWith('Categoría modificada.');

    componente['modificar'](CATEGORIAS[1]);
    componente['cerrar']();
    expect(componente['editando']()).toBeNull();
  });

  it('eliminar una categoría', async () => {
    const { componente, s, confirmar, exito, error } = await abrir(AdminCategorias);
    confirmar.and.resolveTo(null);
    await componente['eliminar'](CATEGORIAS[5]);
    expect(s.foro.eliminarCategoria).not.toHaveBeenCalled();

    confirmar.and.resolveTo('');
    componente['modificar'](CATEGORIAS[5]);
    await componente['eliminar'](CATEGORIAS[5]);
    expect(s.foro.eliminarCategoria).toHaveBeenCalledWith(6);
    expect(componente['editando']()).toBeNull();
    expect(exito).toHaveBeenCalledWith('Categoría eliminada.');

    s.foro.eliminarCategoria.and.rejectWith(new ErrorForo('La categoría tiene temas.'));
    await componente['eliminar'](CATEGORIAS[0]);
    expect(error).toHaveBeenCalledWith('La categoría tiene temas.');
  });
});

describe('AdminServicios', () => {
  let usuariosApi: jasmine.SpyObj<UsuariosRepository>;
  let foroApi: jasmine.SpyObj<ForoRepository>;
  let moderacionApi: jasmine.SpyObj<ModeracionRepository>;

  beforeEach(() => {
    usuariosApi = jasmine.createSpyObj<UsuariosRepository>('UsuariosRepository', ['roles', 'resumenPorRol']);
    foroApi = jasmine.createSpyObj<ForoRepository>('ForoRepository', ['categorias', 'misTemas']);
    moderacionApi = jasmine.createSpyObj<ModeracionRepository>('ModeracionRepository', ['resumen']);
    usuariosApi.roles.and.resolveTo(ROLES);
    usuariosApi.resumenPorRol.and.resolveTo(RESUMEN_ROLES);
    foroApi.categorias.and.resolveTo(CATEGORIAS);
    foroApi.misTemas.and.resolveTo([TEMA]);
    moderacionApi.resumen.and.resolveTo(RESUMEN_MODERACION);
  });

  async function abrirServicios() {
    const pagina = await crearPagina(AdminServicios, {
      usuario: ADMIN,
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: UsuariosRepository, useValue: usuariosApi },
        { provide: ForoRepository, useValue: foroApi },
        { provide: ModeracionRepository, useValue: moderacionApi },
      ],
    });
    const backend = pagina.fixture.componentRef.injector.get(HttpTestingController);
    return { ...pagina, backend };
  }

  /** Responde la consulta pública de ms-moderacion y espera a que se dibuje. */
  async function responder(pagina: Awaited<ReturnType<typeof abrirServicios>>, cuerpo: object, estado = 200) {
    pagina.fixture.detectChanges();
    await new Promise((listo) => setTimeout(listo));
    for (const peticion of pagina.backend.match((r) => r.url.endsWith('/estado'))) {
      peticion.flush(cuerpo, { status: estado, statusText: estado === 200 ? 'OK' : 'Error' });
    }
    await new Promise((listo) => setTimeout(listo));
    await estable(pagina.fixture);
  }

  it('consulta los tres microservicios con y sin token', async () => {
    const pagina = await abrirServicios();
    await responder(pagina, { servicio: 'ms-moderacion', hora: '2026-12-14T13:05:09' });
    const tarjetas = pagina.componente['tarjetas']();
    expect(tarjetas.every((t) => t.enLinea)).toBeTrue();
    const foro = tarjetas.find((t) => t.servicio === 'foro')!;
    expect(foro.datos[0]).toEqual({ etiqueta: 'Categorías en FORO_CATEGORIA', valor: '6' });
    expect(foro.protegidos[0].valor).toBe('1');
    expect(texto(pagina.fixture)).toContain('13:05:09');
    expect(pagina.componente['consultando']()).toBeFalse();
    pagina.backend.verify();
  });

  it('marca como fuera de línea al que no responde, y anota el código de la consulta con token', async () => {
    foroApi.categorias.and.rejectWith(new Error('raro'));
    usuariosApi.resumenPorRol.and.rejectWith(new ErrorForo('Prohibido', 403));
    moderacionApi.resumen.and.rejectWith(new Error('raro'));
    const pagina = await abrirServicios();
    await responder(pagina, {}, 503);
    const porNombre = new Map(pagina.componente['tarjetas']().map((t) => [t.servicio, t]));
    expect(porNombre.get('foro')!.enLinea).toBeFalse();
    expect(porNombre.get('foro')!.error).toBe('Error inesperado.');
    expect(porNombre.get('moderacion')!.enLinea).toBeFalse();
    expect(porNombre.get('moderacion')!.codigo).toBe(503);
    expect(porNombre.get('usuarios')!.protegidos).toEqual([{ etiqueta: 'Consulta con token', valor: 'HTTP 403' }]);
  });

  it('una consulta con token que falla sin código queda como "error"', async () => {
    moderacionApi.resumen.and.rejectWith(new Error('raro'));
    const pagina = await abrirServicios();
    await responder(pagina, { servicio: 'ms-moderacion', hora: '2026-12-14T13:05:09' });
    const moderacion = pagina.componente['tarjetas']().find((t) => t.servicio === 'moderacion')!;
    expect(moderacion.protegidos[0].valor).toBe('error');
  });
});
