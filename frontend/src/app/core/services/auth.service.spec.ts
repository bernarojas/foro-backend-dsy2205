import { TestBed } from '@angular/core/testing';
import { ADMIN, DIEGO, MODERADOR, sesionDe } from '../../../testing/datos';
import { SesionStore } from '../api/sesion.store';
import { ErrorForo } from '../models/modelos';
import { UsuariosRepository } from '../repositories/usuarios.repository';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let auth: AuthService;
  let sesion: SesionStore;
  let api: jasmine.SpyObj<UsuariosRepository>;

  beforeEach(() => {
    localStorage.removeItem('tertulia.v2.sesion');
    api = jasmine.createSpyObj<UsuariosRepository>('UsuariosRepository', [
      'login',
      'yo',
      'pedirCodigo',
      'verificarCodigo',
      'restablecer',
    ]);
    TestBed.configureTestingModule({ providers: [{ provide: UsuariosRepository, useValue: api }] });
    auth = TestBed.inject(AuthService);
    sesion = TestBed.inject(SesionStore);
  });

  afterEach(() => sesion.limpiar());

  it('parte sin sesión', () => {
    expect(auth.haySesion()).toBeFalse();
    expect(auth.rol()).toBeNull();
    expect(auth.puedeModerar()).toBeFalse();
  });

  it('iniciarSesion normaliza el correo y guarda el token', async () => {
    api.login.and.resolveTo(sesionDe(DIEGO));
    const usuario = await auth.iniciarSesion('  Diego@Foro.CL ', 'Duoc2026!');
    expect(api.login).toHaveBeenCalledWith('diego@foro.cl', 'Duoc2026!');
    expect(usuario.id).toBe(3);
    expect(sesion.token()).toBe('token-de-3');
    expect(auth.haySesion()).toBeTrue();
    expect(auth.esAdministrador()).toBeFalse();
  });

  it('los permisos dependen del rol', () => {
    sesion.guardar(sesionDe(MODERADOR));
    expect(auth.puedeModerar()).toBeTrue();
    expect(auth.esAdministrador()).toBeFalse();
    sesion.guardar(sesionDe(ADMIN));
    expect(auth.esAdministrador()).toBeTrue();
  });

  it('cerrarSesion borra la sesión', () => {
    sesion.guardar(sesionDe(DIEGO));
    auth.cerrarSesion();
    expect(auth.usuario()).toBeNull();
  });

  describe('refrescar', () => {
    it('sin sesión no consulta nada', async () => {
      await auth.refrescar();
      expect(api.yo).not.toHaveBeenCalled();
    });

    it('trae los datos al día desde /auth/me', async () => {
      sesion.guardar(sesionDe(DIEGO));
      api.yo.and.resolveTo({ ...DIEGO, rol: 'MODERADOR' });
      await auth.refrescar();
      expect(auth.rol()).toBe('MODERADOR');
    });

    it('cierra la sesión si la cuenta ya no sirve (401, 403 o 404)', async () => {
      for (const codigo of [401, 403, 404]) {
        sesion.guardar(sesionDe(DIEGO));
        api.yo.and.rejectWith(new ErrorForo('No', codigo));
        await auth.refrescar();
        expect(auth.haySesion()).withContext(`HTTP ${codigo}`).toBeFalse();
      }
    });

    it('si el BackEnd no responde, mantiene la sesión guardada', async () => {
      sesion.guardar(sesionDe(DIEGO));
      api.yo.and.rejectWith(new ErrorForo('Sin conexión', 0));
      await auth.refrescar();
      expect(auth.haySesion()).toBeTrue();
    });
  });

  it('actualizarUsuario solo cambia la cuenta de la sesión', () => {
    sesion.guardar(sesionDe(DIEGO));
    auth.actualizarUsuario({ ...ADMIN, nombre: 'Otro' });
    expect(auth.usuario()?.nombre).toBe('Diego Soto');
    auth.actualizarUsuario({ ...DIEGO, nombre: 'Diego S.' });
    expect(auth.usuario()?.nombre).toBe('Diego S.');
  });

  it('exigirSesion falla sin sesión', () => {
    expect(() => auth.exigirSesion()).toThrowError(ErrorForo, 'Debes iniciar sesión para hacer esto.');
    sesion.guardar(sesionDe(DIEGO));
    expect(auth.exigirSesion().id).toBe(3);
  });

  it('recuperar contraseña normaliza correo y código', async () => {
    api.pedirCodigo.and.resolveTo({ email: 'diego@foro.cl', codigo: '123456', expira: 'x', mensaje: '' });
    api.verificarCodigo.and.resolveTo();
    api.restablecer.and.resolveTo();

    expect((await auth.solicitarCodigo(' DIEGO@foro.cl')).codigo).toBe('123456');
    expect(api.pedirCodigo).toHaveBeenCalledWith('diego@foro.cl');

    await auth.verificarCodigo('Diego@foro.cl', ' 123456 ');
    expect(api.verificarCodigo).toHaveBeenCalledWith('diego@foro.cl', '123456');

    await auth.restablecerClave('Diego@foro.cl', '123456 ', 'Nueva2026!');
    expect(api.restablecer).toHaveBeenCalledWith('diego@foro.cl', '123456', 'Nueva2026!');
  });
});
