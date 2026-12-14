import { Router } from '@angular/router';
import { ErrorForo } from '../../core/models/modelos';
import { CATEGORIAS, TEMA, vista } from '../../../testing/datos';
import { crearPagina, estable, texto } from '../../../testing/simulados';
import { Buscar } from './buscar/buscar';
import { CategoriaPagina } from './categoria/categoria';
import { Inicio } from './inicio/inicio';

describe('Inicio', () => {
  it('muestra las cifras, las categorías, lo reciente y lo más comentado', async () => {
    const { fixture, s } = await crearPagina(Inicio);
    await estable(fixture);
    expect(s.foro.buscar).toHaveBeenCalledWith({ orden: 'actividad' });
    expect(s.foro.masComentados).toHaveBeenCalledWith(5);
    expect(texto(fixture)).toContain('Videojuegos');
    expect(texto(fixture)).toContain('Oracle Cloud con wallet');
    expect(fixture.nativeElement.querySelectorAll('.lista-compacta li').length).toBe(1);
  });

  it('mientras cargan las categorías lo indica, y si fallan ofrece reintentar', async () => {
    const { fixture, s } = await crearPagina(Inicio, {
      antes: (s) => {
        s.foro.categoriasCargadas.set(false);
        s.foro.categorias.set([]);
      },
    });
    await estable(fixture);
    expect(texto(fixture)).toContain('Consultando las categorías');

    s.foro.errorCategorias.set('No se pudo conectar con ms-foro.');
    fixture.detectChanges();
    expect(texto(fixture)).toContain('No se pudo conectar con ms-foro.');
    (fixture.nativeElement.querySelector('.alert button') as HTMLButtonElement).click();
    expect(s.foro.cargarCategorias).toHaveBeenCalled();
  });

  it('si ms-foro no responde muestra el error en cada lista', async () => {
    const { fixture, s } = await crearPagina(Inicio, {
      antes: (s) => {
        s.foro.buscar.and.rejectWith(new ErrorForo('No se pudo conectar con ms-foro.'));
        s.foro.masComentados.and.rejectWith(new ErrorForo('No se pudo conectar con ms-foro.'));
      },
    });
    await estable(fixture);
    expect(fixture.nativeElement.querySelectorAll('app-error-carga').length).toBe(2);

    s.foro.buscar.and.resolveTo([vista(TEMA)]);
    s.foro.masComentados.and.resolveTo([]);
    for (const boton of fixture.nativeElement.querySelectorAll('app-error-carga button')) (boton as HTMLButtonElement).click();
    await estable(fixture);
    expect(fixture.nativeElement.querySelectorAll('app-error-carga').length).toBe(0);
  });

  it('el buscador de la portada lleva a /buscar', async () => {
    const { fixture, componente } = await crearPagina(Inicio);
    await estable(fixture);
    const navegar = spyOn(fixture.componentRef.injector.get(Router), 'navigate').and.resolveTo(true);
    const campo = document.createElement('input');
    campo.value = ' guitarra ';
    componente['buscar'](new Event('submit'), campo);
    expect(navegar).toHaveBeenCalledWith(['/buscar'], { queryParams: { q: 'guitarra' } });
    campo.value = '';
    componente['buscar'](new Event('submit'), campo);
    expect(navegar).toHaveBeenCalledWith(['/buscar'], { queryParams: {} });
  });
});

describe('CategoriaPagina', () => {
  it('lista los temas de la categoría y los reordena sin volver a pedirlos', async () => {
    const { fixture, componente, s } = await crearPagina(CategoriaPagina);
    fixture.componentRef.setInput('id', 1);
    await estable(fixture);
    expect(s.foro.buscar).toHaveBeenCalledWith({ categoriaId: 1 });
    expect(texto(fixture)).toContain('Programación');
    expect(componente['ordenados']().map((t) => t.id)).toEqual([11, 10]); // por actividad

    const select = document.createElement('select');
    select.innerHTML = '<option value="antiguos">a</option>';
    select.value = 'antiguos';
    componente['cambiarOrden']({ target: select } as unknown as Event);
    expect(componente['ordenados']().map((t) => t.id)).toEqual([11, 10]);
    expect(s.foro.buscar).toHaveBeenCalledTimes(1);
  });

  it('una categoría sin temas invita a publicar', async () => {
    const { fixture } = await crearPagina(CategoriaPagina, { antes: (s) => s.foro.buscar.and.resolveTo([]) });
    fixture.componentRef.setInput('id', 6);
    await estable(fixture);
    expect(fixture.nativeElement.querySelector('app-lista-temas')).toBeNull();
  });

  it('error al buscar los temas', async () => {
    const { fixture } = await crearPagina(CategoriaPagina, {
      antes: (s) => s.foro.buscar.and.rejectWith(new ErrorForo('ms-foro caído')),
    });
    fixture.componentRef.setInput('id', 1);
    await estable(fixture);
    expect(texto(fixture)).toContain('ms-foro caído');
  });

  it('una categoría que no existe', async () => {
    const { fixture } = await crearPagina(CategoriaPagina);
    fixture.componentRef.setInput('id', 99);
    await estable(fixture);
    expect(texto(fixture)).toContain('Esa categoría no existe');
  });

  it('mientras cargan las categorías, y si fallan', async () => {
    const { fixture, s } = await crearPagina(CategoriaPagina, {
      antes: (s) => {
        s.foro.categorias.set([]);
        s.foro.categoriasCargadas.set(false);
      },
    });
    fixture.componentRef.setInput('id', 1);
    await estable(fixture);
    expect(texto(fixture)).toContain('Consultando la categoría');
    s.foro.errorCategorias.set('Sin conexión');
    fixture.detectChanges();
    expect(texto(fixture)).toContain('Sin conexión');
    (fixture.nativeElement.querySelector('.alert button') as HTMLButtonElement).click();
    expect(s.foro.cargarCategorias).toHaveBeenCalled();
  });
});

describe('Buscar', () => {
  async function crear(entradas: Record<string, unknown> = {}) {
    const pagina = await crearPagina(Buscar);
    for (const [nombre, valor] of Object.entries(entradas)) pagina.fixture.componentRef.setInput(nombre, valor);
    await estable(pagina.fixture);
    return pagina;
  }

  it('busca con los filtros de la dirección y lista los autores', async () => {
    const { fixture, componente, s } = await crear({ q: 'spring', categoria: '1', autor: '3', orden: 'comentados' });
    expect(s.foro.buscar).toHaveBeenCalledWith(jasmine.objectContaining({ texto: 'spring', categoriaId: 1, autorId: 3 }));
    expect(componente['form'].getRawValue()).toEqual({ texto: 'spring', categoriaId: 1, autorId: 3, orden: 'comentados' });
    expect(componente['autores']().map((a) => a.nombre)).toEqual(['Administrador Foro', 'Diego Soto']);
    expect(componente['hayFiltros']()).toBeTrue();
    expect(texto(fixture)).toContain('2 temas encontrados');
  });

  it('un orden desconocido vuelve a "recientes"', async () => {
    const { componente } = await crear({ orden: 'cualquiera', q: 5 });
    expect(componente['form'].controls.orden.value).toBe('recientes');
    expect(componente['form'].controls.texto.value).toBe('');
    expect(componente['hayFiltros']()).toBeFalse();
  });

  it('con un solo resultado lo dice en singular', async () => {
    const uno = await crearPagina(Buscar, { antes: (s) => s.foro.buscar.and.resolveTo([vista(TEMA)]) });
    await estable(uno.fixture);
    expect(texto(uno.fixture)).toContain('1 tema encontrado');
  });

  it('sin resultados invita a abrir un tema', async () => {
    const { fixture } = await crearPagina(Buscar, { antes: (s) => s.foro.buscar.and.resolveTo([]) });
    await estable(fixture);
    expect(texto(fixture)).toContain('No encontramos temas con esos filtros');
  });

  it('si ms-foro falla muestra el error', async () => {
    const { fixture } = await crearPagina(Buscar, { antes: (s) => s.foro.buscar.and.rejectWith(new ErrorForo('Caído')) });
    await estable(fixture);
    expect(texto(fixture)).toContain('Caído');
  });

  it('buscar pone los filtros en la dirección y limpia los vacíos', async () => {
    const { fixture, componente } = await crear();
    const navegar = spyOn(fixture.componentRef.injector.get(Router), 'navigate').and.resolveTo(true);
    componente['form'].setValue({ texto: ' java ', categoriaId: 2, autorId: 0, orden: 'antiguos' }, { emitEvent: false });
    componente['buscar']();
    expect(navegar).toHaveBeenCalledWith(['/buscar'], {
      queryParams: { q: 'java', categoria: 2, autor: null, orden: 'antiguos' },
    });

    // Cambiar la categoría busca de inmediato
    componente['form'].controls.categoriaId.setValue(CATEGORIAS[2].id);
    expect(navegar).toHaveBeenCalledTimes(2);
  });

  it('un texto de 1 letra no se busca y muestra el error', async () => {
    const { fixture, componente } = await crear();
    const navegar = spyOn(fixture.componentRef.injector.get(Router), 'navigate').and.resolveTo(true);
    componente['form'].controls.texto.setValue('a');
    componente['buscar']();
    expect(navegar).not.toHaveBeenCalled();
    expect(componente['errorTexto']()).toContain('al menos 2');
  });

  it('limpiar vuelve a /buscar sin filtros', async () => {
    const { fixture, componente } = await crear({ q: 'spring' });
    const navegar = spyOn(fixture.componentRef.injector.get(Router), 'navigate').and.resolveTo(true);
    componente['limpiar']();
    expect(navegar).toHaveBeenCalledWith(['/buscar']);
    expect(componente['form'].controls.texto.value).toBe('');
  });
});
