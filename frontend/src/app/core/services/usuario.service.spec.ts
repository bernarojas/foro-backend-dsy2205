import { TestBed } from '@angular/core/testing';
import {
  ADMIN,
  DIEGO,
  PERFIL_DIEGO,
  PUBLICACION_COMENTARIO,
  PUBLICACION_TEMA,
  RESUMEN_ROLES,
  ROLES,
  sesionDe,
} from '../../../testing/datos';
import { SesionStore } from '../api/sesion.store';
import { COLOR_SIN_CUENTA } from '../data/apariencia';
import { ErrorForo } from '../models/modelos';
import { ModeracionRepository } from '../repositories/moderacion.repository';
import { UsuariosRepository } from '../repositories/usuarios.repository';
import { UsuarioService } from './usuario.service';

describe('UsuarioService', () => {
  let servicio: UsuarioService;
  let sesion: SesionStore;
  let api: jasmine.SpyObj<UsuariosRepository>;
  let moderacion: jasmine.SpyObj<ModeracionRepository>;

  beforeEach(() => {
    localStorage.removeItem('tertulia.v2.sesion');
    api = jasmine.createSpyObj<UsuariosRepository>('UsuariosRepository', [
      'roles',
      'listar',
      'resumenPorRol',
      'perfiles',
      'crear',
      'actualizar',
      'eliminar',
      'login',
    ]);
    moderacion = jasmine.createSpyObj<ModeracionRepository>('ModeracionRepository', ['publicaciones']);
    TestBed.configureTestingModule({
      providers: [
        { provide: UsuariosRepository, useValue: api },
        { provide: ModeracionRepository, useValue: moderacion },
      ],
    });
    servicio = TestBed.inject(UsuarioService);
    sesion = TestBed.inject(SesionStore);
  });

  afterEach(() => sesion.limpiar());

  it('cargarRoles guarda los roles en la signal', async () => {
    api.roles.and.resolveTo(ROLES);
    await servicio.cargarRoles();
    expect(servicio.roles().length).toBe(3);
  });

  it('listar suma los temas y comentarios de cada cuenta desde ms-moderacion', async () => {
    api.listar.and.resolveTo([ADMIN, DIEGO]);
    moderacion.publicaciones.withArgs('TEMA').and.resolveTo([PUBLICACION_TEMA]);
    moderacion.publicaciones.withArgs('COMENTARIO').and.resolveTo([PUBLICACION_COMENTARIO]);
    const [admin, diego] = await servicio.listar();
    expect(admin).toEqual(jasmine.objectContaining({ temas: 0, comentarios: 1 }));
    expect(diego).toEqual(jasmine.objectContaining({ temas: 1, comentarios: 0 }));
  });

  it('resumenPorRol consulta a ms-usuarios', async () => {
    api.resumenPorRol.and.resolveTo(RESUMEN_ROLES);
    expect(await servicio.resumenPorRol()).toBe(RESUMEN_ROLES);
  });

  describe('perfiles y colores', () => {
    it('pide solo los perfiles que no conoce', async () => {
      api.perfiles.and.resolveTo([PERFIL_DIEGO]);
      const primera = await servicio.perfiles([3, 99, 3]);
      expect(api.perfiles).toHaveBeenCalledOnceWith([3, 99]);
      expect(primera.get(3)?.nombre).toBe('Diego Soto');
      expect(primera.has(99)).toBeFalse();

      await servicio.perfiles([3, 99]);
      expect(api.perfiles).toHaveBeenCalledTimes(1);
    });

    it('colores usa gris para una cuenta que ya no existe', async () => {
      api.perfiles.and.resolveTo([PERFIL_DIEGO]);
      const colores = await servicio.colores([3, 99]);
      expect(colores.get(3)).toBe('#1d4ed8');
      expect(colores.get(99)).toBe(COLOR_SIN_CUENTA);
    });

    it('si ms-usuarios no responde, los colores quedan vacíos sin romper la pantalla', async () => {
      api.perfiles.and.rejectWith(new ErrorForo('Sin conexión'));
      expect((await servicio.colores([3])).size).toBe(0);
    });
  });

  describe('registrar', () => {
    it('limpia los datos antes de enviarlos', async () => {
      api.crear.and.resolveTo(DIEGO);
      await servicio.registrar({ nombre: ' Diego Soto ', email: ' Diego@Foro.cl ', password: 'Duoc2026!' });
      expect(api.crear).toHaveBeenCalledWith({ nombre: 'Diego Soto', email: 'diego@foro.cl', password: 'Duoc2026!', rolId: undefined });
    });

    it('solo un administrador puede elegir el rol', async () => {
      await expectAsync(servicio.registrar({ nombre: 'A', email: 'a@b.cl', password: 'x', rolId: 1 })).toBeRejectedWithError(
        ErrorForo,
        'Solo un administrador puede crear cuentas con otro rol.',
      );
      sesion.guardar(sesionDe(ADMIN));
      api.crear.and.resolveTo(DIEGO);
      await servicio.registrar({ nombre: 'A', email: 'a@b.cl', password: 'x', rolId: 2 });
      expect(api.crear).toHaveBeenCalled();
    });
  });

  describe('con la sesión de Diego', () => {
    beforeEach(() => sesion.guardar(sesionDe(DIEGO)));

    it('actualizarPerfil guarda y actualiza la sesión', async () => {
      api.actualizar.and.resolveTo({ ...DIEGO, nombre: 'Diego S.', color: '#7c3aed' });
      await servicio.actualizarPerfil({ nombre: ' Diego S. ', email: 'DIEGO@foro.cl', biografia: ' Hola ', color: '#7c3aed' });
      expect(api.actualizar).toHaveBeenCalledWith(3, {
        nombre: 'Diego S.',
        email: 'diego@foro.cl',
        biografia: 'Hola',
        color: '#7c3aed',
      });
      expect(sesion.usuario()?.nombre).toBe('Diego S.');
    });

    it('cambiarClave envía la actual y rechaza repetirla', async () => {
      await expectAsync(servicio.cambiarClave('Duoc2026!', 'Duoc2026!')).toBeRejectedWithError(ErrorForo);
      api.actualizar.and.resolveTo(DIEGO);
      await servicio.cambiarClave('Duoc2026!', 'Nueva2026!');
      expect(api.actualizar).toHaveBeenCalledWith(3, { password: 'Nueva2026!', passwordActual: 'Duoc2026!' });
    });

    it('no puede bloquearse ni eliminarse desde la administración', async () => {
      await expectAsync(servicio.cambiarEstado(3, 'BLOQUEADO')).toBeRejectedWithError(ErrorForo, 'No puedes bloquear tu propia cuenta.');
      await expectAsync(servicio.eliminar(3)).toBeRejectedWithError(ErrorForo);
    });

    it('eliminarMiCuenta confirma la clave con un inicio de sesión y luego elimina', async () => {
      api.login.and.resolveTo(sesionDe(DIEGO));
      api.eliminar.and.resolveTo();
      await servicio.eliminarMiCuenta('Duoc2026!');
      expect(api.login).toHaveBeenCalledWith('diego@foro.cl', 'Duoc2026!');
      expect(api.eliminar).toHaveBeenCalledWith(3);
      expect(sesion.usuario()).toBeNull();
    });

    it('eliminarMiCuenta con la clave mala no elimina', async () => {
      api.login.and.rejectWith(new ErrorForo('Correo o contraseña incorrectos.', 401));
      await expectAsync(servicio.eliminarMiCuenta('mala')).toBeRejectedWithError(ErrorForo, 'La contraseña no es correcta.');
      api.login.and.rejectWith(new ErrorForo('Sin conexión', 0));
      await expectAsync(servicio.eliminarMiCuenta('x')).toBeRejectedWithError(ErrorForo, 'Sin conexión');
      expect(api.eliminar).not.toHaveBeenCalled();
    });
  });

  describe('administración (ADMINISTRADOR)', () => {
    beforeEach(() => sesion.guardar(sesionDe(ADMIN)));

    it('cambiarRol, cambiarEstado y eliminar llaman a ms-usuarios', async () => {
      api.actualizar.and.resolveTo(DIEGO);
      api.eliminar.and.resolveTo();
      await servicio.cambiarRol(3, 2);
      expect(api.actualizar).toHaveBeenCalledWith(3, { rolId: 2 });
      await servicio.cambiarEstado(3, 'BLOQUEADO');
      expect(api.actualizar).toHaveBeenCalledWith(3, { estado: 'BLOQUEADO' });
      await servicio.eliminar(3);
      expect(api.eliminar).toHaveBeenCalledWith(3);
    });

    it('si el administrador se cambia a sí mismo, la sesión se actualiza', async () => {
      api.actualizar.and.resolveTo({ ...ADMIN, estado: 'ACTIVO', nombre: 'Admin 2' });
      await servicio.cambiarEstado(1, 'ACTIVO');
      expect(sesion.usuario()?.nombre).toBe('Admin 2');
    });
  });
});
