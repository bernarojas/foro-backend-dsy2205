import { TestBed } from '@angular/core/testing';
import { ADMIN, DIEGO, sesionDe } from '../../../testing/datos';
import { SesionStore } from './sesion.store';

const CLAVE = 'tertulia.v2.sesion';

describe('SesionStore', () => {
  beforeEach(() => localStorage.removeItem(CLAVE));
  afterEach(() => localStorage.removeItem(CLAVE));

  function crear(): SesionStore {
    return TestBed.inject(SesionStore);
  }

  it('parte sin sesión si no hay nada guardado', () => {
    const store = crear();
    expect(store.token()).toBeNull();
    expect(store.usuario()).toBeNull();
    expect(store.expira()).toBeNull();
  });

  it('guarda la sesión y la copia al almacenamiento del navegador', () => {
    const store = crear();
    const sesion = sesionDe(DIEGO);
    store.guardar(sesion);
    expect(store.token()).toBe('token-de-3');
    expect(store.usuario()?.nombre).toBe('Diego Soto');
    expect(store.expira()).toBe(sesion.expira);
    expect(JSON.parse(localStorage.getItem(CLAVE) ?? '{}').token).toBe('token-de-3');
  });

  it('recupera una sesión vigente al recargar la página', () => {
    localStorage.setItem(CLAVE, JSON.stringify(sesionDe(ADMIN)));
    expect(crear().usuario()?.rol).toBe('ADMINISTRADOR');
  });

  it('descarta una sesión vencida, incompleta o dañada', () => {
    localStorage.setItem(CLAVE, JSON.stringify(sesionDe(ADMIN, -1)));
    expect(crear().token()).toBeNull();

    TestBed.resetTestingModule();
    localStorage.setItem(CLAVE, JSON.stringify({ token: 'x' }));
    expect(crear().token()).toBeNull();

    TestBed.resetTestingModule();
    localStorage.setItem(CLAVE, '{no es json');
    expect(crear().token()).toBeNull();
  });

  it('actualiza el usuario sin tocar el token', () => {
    const store = crear();
    store.actualizarUsuario(DIEGO); // sin sesión no hace nada
    expect(store.usuario()).toBeNull();

    store.guardar(sesionDe(DIEGO));
    store.actualizarUsuario({ ...DIEGO, nombre: 'Diego S.' });
    expect(store.usuario()?.nombre).toBe('Diego S.');
    expect(store.token()).toBe('token-de-3');
  });

  it('limpiar cierra la sesión y la borra del navegador', () => {
    const store = crear();
    store.guardar(sesionDe(DIEGO));
    store.limpiar();
    expect(store.token()).toBeNull();
    expect(localStorage.getItem(CLAVE)).toBeNull();
  });

  it('sigue funcionando si el navegador no deja guardar', () => {
    const store = crear();
    spyOn(localStorage, 'setItem').and.throwError('modo privado');
    expect(() => store.guardar(sesionDe(DIEGO))).not.toThrow();
    expect(store.token()).toBe('token-de-3');
  });
});
