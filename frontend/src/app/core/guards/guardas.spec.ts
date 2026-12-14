import { EnvironmentInjector, runInInjectionContext } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { ADMIN, DIEGO, MODERADOR } from '../../../testing/datos';
import { AuthSimulado, authSimulado } from '../../../testing/simulados';
import { Usuario } from '../models/modelos';
import { AuthService } from '../services/auth.service';
import { InterfazService } from '../services/interfaz.service';
import { conRol, conSesion, soloInvitados } from './guardas';

describe('guardas', () => {
  let auth: AuthSimulado;

  function preparar(usuario: Usuario | null): void {
    auth = authSimulado(usuario);
    TestBed.configureTestingModule({ providers: [provideRouter([]), { provide: AuthService, useValue: auth }] });
  }

  function ejecutar(guarda: typeof conSesion, url = '/perfil'): boolean | UrlTree {
    const estado = { url } as RouterStateSnapshot;
    return runInInjectionContext(TestBed.inject(EnvironmentInjector), () =>
      guarda({} as ActivatedRouteSnapshot, estado),
    ) as boolean | UrlTree;
  }

  function url(resultado: boolean | UrlTree): string {
    return TestBed.inject(Router).serializeUrl(resultado as UrlTree);
  }

  describe('conSesion', () => {
    it('deja pasar con sesión', () => {
      preparar(DIEGO);
      expect(ejecutar(conSesion)).toBeTrue();
    });

    it('sin sesión manda a "Ingresar" recordando a dónde iba', () => {
      preparar(null);
      expect(url(ejecutar(conSesion, '/temas/nuevo'))).toBe('/ingresar?volver=%2Ftemas%2Fnuevo');
    });
  });

  describe('soloInvitados', () => {
    it('deja pasar sin sesión', () => {
      preparar(null);
      expect(ejecutar(soloInvitados)).toBeTrue();
    });

    it('con sesión manda al inicio', () => {
      preparar(DIEGO);
      expect(url(ejecutar(soloInvitados))).toBe('/');
    });
  });

  describe('conRol', () => {
    const soloModeracion = conRol('MODERADOR', 'ADMINISTRADOR');

    it('deja pasar a los roles indicados', () => {
      preparar(MODERADOR);
      expect(ejecutar(soloModeracion)).toBeTrue();
      auth.actual.set(ADMIN);
      expect(ejecutar(soloModeracion)).toBeTrue();
    });

    it('a otro rol lo manda al inicio con un aviso', () => {
      preparar(DIEGO);
      const error = spyOn(TestBed.inject(InterfazService), 'error');
      expect(url(ejecutar(soloModeracion))).toBe('/');
      expect(error).toHaveBeenCalledWith('Tu rol no tiene permiso para entrar a esa sección.');
    });

    it('sin sesión manda a "Ingresar"', () => {
      preparar(null);
      expect(url(ejecutar(conRol('ADMINISTRADOR'), '/admin/usuarios'))).toBe('/ingresar?volver=%2Fadmin%2Fusuarios');
    });
  });
});
