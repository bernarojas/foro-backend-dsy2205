import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { ADMIN, DIEGO, TEMA, vista } from '../../testing/datos';
import { crearPagina, estable, texto } from '../../testing/simulados';
import { App } from '../app';
import { NoEncontrada } from '../features/no-encontrada/no-encontrada';
import { Normas } from '../features/foro/normas/normas';
import { InterfazService } from '../core/services/interfaz.service';
import { ListaTemas } from './lista-temas';
import { Navbar } from './navbar/navbar';

describe('Navbar', () => {
  it('sin sesión ofrece ingresar y crear cuenta, y lista las categorías', async () => {
    const { fixture } = await crearPagina(Navbar, { usuario: null });
    await estable(fixture);
    expect(texto(fixture)).toContain('Ingresar');
    expect(texto(fixture)).toContain('Crear cuenta');
    expect(texto(fixture)).toContain('Videojuegos');
    expect(texto(fixture)).not.toContain('Panel de moderación');
  });

  it('como administrador muestra moderación y administración', async () => {
    const { fixture } = await crearPagina(Navbar, { usuario: ADMIN });
    await estable(fixture);
    expect(texto(fixture)).toContain('Panel de moderación');
    expect(texto(fixture)).toContain('Conexión con el BackEnd');
  });

  it('como usuario no muestra moderación', async () => {
    const { fixture } = await crearPagina(Navbar, { usuario: DIEGO });
    await estable(fixture);
    expect(texto(fixture)).toContain('Mi perfil');
    expect(texto(fixture)).not.toContain('Panel de moderación');
  });

  it('abre y cierra el menú del celular, y lo cierra al navegar', async () => {
    const { fixture, componente } = await crearPagina(Navbar);
    await estable(fixture);
    const boton: HTMLButtonElement = fixture.nativeElement.querySelector('.navbar-toggler');
    boton.click();
    fixture.detectChanges();
    expect(componente['abierto']()).toBeTrue();
    await fixture.componentRef.injector.get(Router).navigateByUrl('/');
    expect(componente['abierto']()).toBeFalse();
  });

  it('el buscador lleva a /buscar con el texto', async () => {
    const { fixture } = await crearPagina(Navbar);
    await estable(fixture);
    const navegar = spyOn(fixture.componentRef.injector.get(Router), 'navigate').and.resolveTo(true);
    const campo: HTMLInputElement = fixture.nativeElement.querySelector('#buscarNav');
    campo.value = '  spring  ';
    fixture.nativeElement.querySelector('form[role=search]').dispatchEvent(new Event('submit'));
    expect(navegar).toHaveBeenCalledWith(['/buscar'], { queryParams: { q: 'spring' } });
    expect(campo.value).toBe('');

    fixture.nativeElement.querySelector('form[role=search]').dispatchEvent(new Event('submit'));
    expect(navegar).toHaveBeenCalledWith(['/buscar'], { queryParams: {} });
  });

  it('cerrar sesión avisa y vuelve al inicio', async () => {
    const { fixture, componente, s } = await crearPagina(Navbar);
    await estable(fixture);
    const navegar = spyOn(fixture.componentRef.injector.get(Router), 'navigate').and.resolveTo(true);
    const info = spyOn(fixture.componentRef.injector.get(InterfazService), 'info');
    componente['cerrarSesion']();
    expect(s.auth.cerrarSesion).toHaveBeenCalled();
    expect(info).toHaveBeenCalled();
    expect(navegar).toHaveBeenCalledWith(['/']);
  });
});

describe('App, ListaTemas y páginas estáticas', () => {
  it('App dibuja la barra, la página y el pie', async () => {
    const { fixture } = await crearPagina(App);
    await estable(fixture);
    expect(fixture.nativeElement.querySelector('app-navbar')).not.toBeNull();
    expect(texto(fixture)).toContain(String(new Date().getFullYear()));
  });

  it('App sin sesión ofrece crear una cuenta en el pie', async () => {
    const { fixture } = await crearPagina(App, { usuario: null });
    await estable(fixture);
    expect(texto(fixture)).toContain('Crear cuenta');
  });

  it('ListaTemas muestra cada tema con su categoría, estado y respuestas', async () => {
    const { fixture } = await crearPagina(ListaTemas);
    const baneado = { ...vista(TEMA), id: 12, estado: 'BANEADO' as const, comentarios: 1 };
    const sinRespuestas = { ...vista(TEMA), id: 13, comentarios: 0 };
    fixture.componentRef.setInput('temas', [vista(TEMA), baneado, sinRespuestas]);
    await estable(fixture);
    expect(fixture.nativeElement.querySelectorAll('.tema-fila').length).toBe(3);
    expect(texto(fixture)).toContain('Baneado');
    expect(texto(fixture)).toContain('Programación');
    expect(texto(fixture)).toContain('1 respuesta');
    expect(texto(fixture)).toContain('3 respuestas');

    fixture.componentRef.setInput('mostrarCategoria', false);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.etiqueta-categoria')).toBeNull();
  });

  it('Normas y NoEncontrada se dibujan', async () => {
    const normas = await crearPagina(Normas);
    await estable(normas.fixture);
    expect(texto(normas.fixture)).toContain('Respeto entre usuarios');

    TestBed.resetTestingModule();
    const { fixture } = await crearPagina(NoEncontrada);
    await estable(fixture);
    expect(texto(fixture)).toContain('No encontramos esa página');
  });
});
