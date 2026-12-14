/**
 * Servicios simulados para probar las pantallas sin llamar a los microservicios.
 * Cada método es un "spy" de Jasmine: la prueba puede cambiar lo que devuelve
 * y comprobar con qué datos se llamó.
 */
import { EnvironmentProviders, Provider, Type, computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { NombreRol, Usuario } from '../app/core/models/modelos';
import { AuthService } from '../app/core/services/auth.service';
import { ForoService } from '../app/core/services/foro.service';
import { ModeracionService } from '../app/core/services/moderacion.service';
import { UsuarioService } from '../app/core/services/usuario.service';
import {
  ADMIN,
  CATEGORIAS,
  COMENTARIO,
  DETALLE,
  DIEGO,
  MI_COMENTARIO,
  PERFIL_DIEGO,
  PUBLICACION_COMENTARIO,
  PUBLICACION_TEMA,
  REGISTRO_BANEO,
  RESUMEN_MODERACION,
  RESUMEN_ROLES,
  ROLES,
  TEMA,
  TEMA_ANTIGUO,
  detalleVista,
  vista,
} from './datos';

export type AuthSimulado = ReturnType<typeof authSimulado>;
export type ForoSimulado = ReturnType<typeof foroSimulado>;
export type UsuarioSimulado = ReturnType<typeof usuarioSimulado>;
export type ModeracionSimulada = ReturnType<typeof moderacionSimulada>;

export function authSimulado(usuario: Usuario | null = null) {
  const actual = signal<Usuario | null>(usuario);
  const rol = computed<NombreRol | null>(() => actual()?.rol ?? null);
  return {
    /** Para cambiar la sesión desde la prueba. */
    actual,
    usuario: computed(() => actual()),
    rol,
    haySesion: computed(() => actual() !== null),
    esAdministrador: computed(() => rol() === 'ADMINISTRADOR'),
    puedeModerar: computed(() => rol() === 'ADMINISTRADOR' || rol() === 'MODERADOR'),
    iniciarSesion: jasmine.createSpy('iniciarSesion').and.callFake(async () => {
      actual.set(usuario ?? DIEGO);
      return actual();
    }),
    cerrarSesion: jasmine.createSpy('cerrarSesion').and.callFake(() => actual.set(null)),
    refrescar: jasmine.createSpy('refrescar').and.resolveTo(),
    actualizarUsuario: jasmine.createSpy('actualizarUsuario'),
    exigirSesion: jasmine.createSpy('exigirSesion').and.callFake(() => actual()),
    solicitarCodigo: jasmine
      .createSpy('solicitarCodigo')
      .and.resolveTo({ email: 'diego@foro.cl', codigo: '123456', expira: '2026-10-01T10:15:00', mensaje: '' }),
    verificarCodigo: jasmine.createSpy('verificarCodigo').and.resolveTo(),
    restablecerClave: jasmine.createSpy('restablecerClave').and.resolveTo(),
  };
}

export function foroSimulado() {
  const categorias = signal(CATEGORIAS);
  return {
    cambios: signal(0),
    categorias,
    categoriasCargadas: signal(true),
    errorCategorias: signal<string | null>(null),
    totales: computed(() => ({ temas: 7, comentarios: 9, miembros: 5, categorias: categorias().length })),
    cargarCategorias: jasmine.createSpy('cargarCategorias').and.resolveTo(),
    categoria: (id: number) => categorias().find((c) => c.id === id),
    notificarCambio: jasmine.createSpy('notificarCambio'),
    buscar: jasmine.createSpy('buscar').and.resolveTo([vista(TEMA), vista(TEMA_ANTIGUO)]),
    masComentados: jasmine.createSpy('masComentados').and.resolveTo([vista(TEMA)]),
    tema: jasmine.createSpy('tema').and.resolveTo(detalleVista()),
    misTemas: jasmine.createSpy('misTemas').and.resolveTo([vista(TEMA)]),
    misComentarios: jasmine.createSpy('misComentarios').and.resolveTo([MI_COMENTARIO]),
    esAutor: jasmine.createSpy('esAutor').and.returnValue(true),
    puedeModificar: jasmine.createSpy('puedeModificar').and.returnValue(true),
    puedeEliminar: jasmine.createSpy('puedeEliminar').and.returnValue(true),
    publicarTema: jasmine.createSpy('publicarTema').and.resolveTo(DETALLE),
    modificarTema: jasmine.createSpy('modificarTema').and.resolveTo(DETALLE),
    eliminarTema: jasmine.createSpy('eliminarTema').and.resolveTo(),
    comentar: jasmine.createSpy('comentar').and.resolveTo(COMENTARIO),
    modificarComentario: jasmine.createSpy('modificarComentario').and.resolveTo(),
    eliminarComentario: jasmine.createSpy('eliminarComentario').and.resolveTo(),
    crearCategoria: jasmine.createSpy('crearCategoria').and.resolveTo(CATEGORIAS[0]),
    modificarCategoria: jasmine.createSpy('modificarCategoria').and.resolveTo(),
    eliminarCategoria: jasmine.createSpy('eliminarCategoria').and.resolveTo(),
  };
}

export function usuarioSimulado() {
  return {
    roles: signal(ROLES),
    cargarRoles: jasmine.createSpy('cargarRoles').and.resolveTo(ROLES),
    listar: jasmine.createSpy('listar').and.resolveTo([
      { ...ADMIN, temas: 1, comentarios: 2 },
      { ...DIEGO, temas: 3, comentarios: 4 },
    ]),
    resumenPorRol: jasmine.createSpy('resumenPorRol').and.resolveTo(RESUMEN_ROLES),
    perfiles: jasmine.createSpy('perfiles').and.resolveTo(new Map([[3, PERFIL_DIEGO]])),
    colores: jasmine.createSpy('colores').and.resolveTo(new Map([[3, '#1d4ed8']])),
    registrar: jasmine.createSpy('registrar').and.resolveTo(DIEGO),
    actualizarPerfil: jasmine.createSpy('actualizarPerfil').and.resolveTo(DIEGO),
    cambiarClave: jasmine.createSpy('cambiarClave').and.resolveTo(),
    cambiarRol: jasmine.createSpy('cambiarRol').and.resolveTo(DIEGO),
    cambiarEstado: jasmine.createSpy('cambiarEstado').and.resolveTo(DIEGO),
    eliminarMiCuenta: jasmine.createSpy('eliminarMiCuenta').and.resolveTo(),
    eliminar: jasmine.createSpy('eliminar').and.resolveTo(),
  };
}

export function moderacionSimulada() {
  return {
    publicaciones: jasmine
      .createSpy('publicaciones')
      .and.resolveTo([
        { ...PUBLICACION_COMENTARIO, motivo: 'Publicidad no solicitada' },
        { ...PUBLICACION_TEMA, motivo: null },
      ]),
    historial: jasmine.createSpy('historial').and.resolveTo([{ ...REGISTRO_BANEO, referencia: 'Spam' }]),
    resumen: jasmine.createSpy('resumen').and.resolveTo(RESUMEN_MODERACION),
    ultimoMotivo: jasmine.createSpy('ultimoMotivo').and.resolveTo('Publicidad no solicitada'),
    banear: jasmine.createSpy('banear').and.resolveTo(),
    restaurar: jasmine.createSpy('restaurar').and.resolveTo(),
  };
}

export interface Simulados {
  auth: AuthSimulado;
  foro: ForoSimulado;
  usuarios: UsuarioSimulado;
  moderacion: ModeracionSimulada;
}

/**
 * Prepara TestBed para una pantalla con los cuatro servicios simulados y crea el componente.
 * `antes` permite cambiar algún simulado antes de que el componente se cree.
 */
export async function crearPagina<T>(
  componente: Type<T>,
  opciones: { usuario?: Usuario | null; providers?: (Provider | EnvironmentProviders)[]; antes?: (s: Simulados) => void } = {},
): Promise<{ fixture: ComponentFixture<T>; componente: T; s: Simulados }> {
  const s: Simulados = {
    auth: authSimulado(opciones.usuario === undefined ? DIEGO : opciones.usuario),
    foro: foroSimulado(),
    usuarios: usuarioSimulado(),
    moderacion: moderacionSimulada(),
  };
  opciones.antes?.(s);
  await TestBed.configureTestingModule({
    imports: [componente],
    providers: [
      provideRouter([]),
      { provide: AuthService, useValue: s.auth },
      { provide: ForoService, useValue: s.foro },
      { provide: UsuarioService, useValue: s.usuarios },
      { provide: ModeracionService, useValue: s.moderacion },
      ...(opciones.providers ?? []),
    ],
  }).compileComponents();
  const fixture = TestBed.createComponent(componente);
  return { fixture, componente: fixture.componentInstance, s };
}

/** Espera a que terminen las cargas (resource) y vuelve a dibujar. */
export async function estable(fixture: ComponentFixture<unknown>): Promise<void> {
  fixture.detectChanges();
  await fixture.whenStable();
  fixture.detectChanges();
}

/** Texto visible del componente, con los espacios normalizados. */
export function texto(fixture: ComponentFixture<unknown>): string {
  return (fixture.nativeElement as HTMLElement).textContent?.replace(/\s+/g, ' ') ?? '';
}
