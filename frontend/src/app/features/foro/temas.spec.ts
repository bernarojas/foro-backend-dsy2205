import { Router } from '@angular/router';
import { ErrorForo } from '../../core/models/modelos';
import { InterfazService } from '../../core/services/interfaz.service';
import { DETALLE, MODERADOR, detalleVista } from '../../../testing/datos';
import { Simulados, crearPagina, estable, texto } from '../../../testing/simulados';
import { TemaDetalle } from './tema-detalle/tema-detalle';
import { TemaForm } from './tema-form/tema-form';

describe('TemaDetalle', () => {
  async function abrir(opciones: Parameters<typeof crearPagina>[1] = {}) {
    const pagina = await crearPagina(TemaDetalle, opciones);
    pagina.fixture.componentRef.setInput('id', 10);
    await estable(pagina.fixture);
    const interfaz = pagina.fixture.componentRef.injector.get(InterfazService);
    return { ...pagina, interfaz };
  }

  it('muestra el tema, sus comentarios, el perfil del autor y temas relacionados', async () => {
    const { fixture, componente, s } = await abrir();
    expect(s.foro.tema).toHaveBeenCalledWith(10);
    expect(texto(fixture)).toContain('Quiero armar microservicios');
    expect(texto(fixture)).toContain('Spring Boot tiene más documentación.');
    expect(texto(fixture)).toContain('Backend con Java.'); // biografía del autor
    expect(s.foro.buscar).toHaveBeenCalledWith({ autorId: 3 });
    expect(componente['comentarios']().length).toBe(2);
    expect(texto(fixture)).toContain('Oracle Cloud con wallet'); // relacionado
  });

  it('un usuario no consulta motivos de baneo (el historial es de la moderación)', async () => {
    const { fixture, s } = await abrir();
    expect(s.moderacion.ultimoMotivo).not.toHaveBeenCalled();
    expect(texto(fixture)).toContain('solo lo ves tú');
  });

  it('la moderación ve el motivo de cada baneo', async () => {
    const baneado = { ...DETALLE, estado: 'BANEADO' as const };
    const { fixture, componente, s } = await abrir({
      usuario: MODERADOR,
      antes: (s) => s.foro.tema.and.resolveTo(detalleVista(baneado)),
    });
    expect(s.moderacion.ultimoMotivo).toHaveBeenCalledWith('TEMA', 10);
    expect(s.moderacion.ultimoMotivo).toHaveBeenCalledWith('COMENTARIO', 101);
    expect(componente['motivoDe']('TEMA', 10)).toBe('Publicidad no solicitada');
    expect(componente['motivoDe']('TEMA', 999)).toBeNull();
    expect(texto(fixture)).toContain('Publicidad no solicitada');
  });

  it('un tema que no existe o no se puede ver', async () => {
    const { fixture, componente } = await abrir({ antes: (s) => s.foro.tema.and.resolveTo(null) });
    expect(componente['tema']()).toBeNull();
    expect(componente['comentarios']()).toEqual([]);
    expect(fixture.nativeElement.querySelector('#nuevoComentario')).toBeNull();
  });

  it('si ms-foro falla muestra el error y permite reintentar', async () => {
    const { fixture, s } = await abrir({ antes: (s) => s.foro.tema.and.rejectWith(new ErrorForo('ms-foro caído')) });
    expect(texto(fixture)).toContain('ms-foro caído');
    s.foro.tema.and.resolveTo(detalleVista());
    (fixture.nativeElement.querySelector('app-error-carga button') as HTMLButtonElement).click();
    await estable(fixture);
    expect(texto(fixture)).toContain('Quiero armar microservicios');
  });

  it('si ms-usuarios no responde, lo dice en el perfil del autor', async () => {
    const { fixture } = await abrir({ antes: (s) => s.usuarios.perfiles.and.rejectWith(new ErrorForo('x')) });
    expect(texto(fixture)).toContain('No se pudo consultar el perfil');
  });

  it('una cuenta eliminada', async () => {
    const { fixture } = await abrir({ antes: (s) => s.usuarios.perfiles.and.resolveTo(new Map()) });
    expect(texto(fixture)).toContain('Esta cuenta ya no existe.');
  });

  describe('comentarios', () => {
    it('comentar valida el texto, publica y limpia el campo', async () => {
      const { componente, s, interfaz } = await abrir();
      const exito = spyOn(interfaz, 'exito');
      await componente['comentar']();
      expect(s.foro.comentar).not.toHaveBeenCalled();
      expect(componente['error'](componente['nuevo'])).toBe('Este campo es obligatorio.');

      componente['nuevo'].setValue('Muy buen tema');
      await componente['comentar']();
      expect(s.foro.comentar).toHaveBeenCalledWith(10, 'Muy buen tema');
      expect(exito).toHaveBeenCalledWith('Tu comentario quedó publicado.');
      expect(componente['nuevo'].value).toBe('');
    });

    it('si ms-foro rechaza el comentario, muestra el error y deja el texto', async () => {
      const { componente, interfaz } = await abrir({
        antes: (s) => s.foro.comentar.and.rejectWith(new ErrorForo('El tema está baneado.')),
      });
      const error = spyOn(interfaz, 'error');
      componente['nuevo'].setValue('Hola a todos');
      await componente['comentar']();
      expect(error).toHaveBeenCalledWith('El tema está baneado.');
      expect(componente['nuevo'].value).toBe('Hola a todos');
      expect(componente['enviando']()).toBeFalse();
    });

    it('modificar un comentario', async () => {
      const { fixture, componente, s } = await abrir();
      const comentario = componente['comentarios']()[0];
      componente['empezarEdicion'](comentario);
      fixture.detectChanges();
      expect(componente['editando']()).toBe(100);
      expect(componente['edicion'].value).toBe(comentario.contenido);

      componente['edicion'].setValue('');
      await componente['guardarEdicion']();
      expect(s.foro.modificarComentario).not.toHaveBeenCalled();

      componente['edicion'].setValue('Corregido');
      await componente['guardarEdicion']();
      expect(s.foro.modificarComentario).toHaveBeenCalledWith(100, 'Corregido');
      expect(componente['editando']()).toBeNull();

      componente['empezarEdicion'](comentario);
      componente['cancelarEdicion']();
      expect(componente['editando']()).toBeNull();
      await componente['guardarEdicion'](); // sin edición abierta no hace nada
      expect(s.foro.modificarComentario).toHaveBeenCalledTimes(1);
    });

    it('eliminar pide confirmación', async () => {
      const { componente, s, interfaz } = await abrir();
      const confirmar = spyOn(interfaz, 'confirmar').and.resolveTo(null);
      const comentario = componente['comentarios']()[0];
      await componente['eliminarComentario'](comentario);
      expect(s.foro.eliminarComentario).not.toHaveBeenCalled();
      confirmar.and.resolveTo('');
      await componente['eliminarComentario'](comentario);
      expect(s.foro.eliminarComentario).toHaveBeenCalledWith(100);
    });

    it('banear pide un motivo; restaurar no', async () => {
      const { componente, s, interfaz } = await abrir({ usuario: MODERADOR });
      const confirmar = spyOn(interfaz, 'confirmar').and.resolveTo(null);
      const [publicado, baneado] = componente['comentarios']();
      await componente['banearComentario'](publicado);
      expect(s.moderacion.banear).not.toHaveBeenCalled();
      confirmar.and.resolveTo('Spam evidente');
      await componente['banearComentario'](publicado);
      expect(s.moderacion.banear).toHaveBeenCalledWith('COMENTARIO', 100, 'Spam evidente');
      await componente['restaurarComentario'](baneado);
      expect(s.moderacion.restaurar).toHaveBeenCalledWith('COMENTARIO', 101);
    });
  });

  describe('el tema', () => {
    it('eliminar pide confirmación y vuelve a la categoría', async () => {
      const { fixture, componente, s, interfaz } = await abrir();
      const navegar = spyOn(fixture.componentRef.injector.get(Router), 'navigate').and.resolveTo(true);
      const confirmar = spyOn(interfaz, 'confirmar').and.resolveTo(null);
      await componente['eliminarTema']();
      expect(s.foro.eliminarTema).not.toHaveBeenCalled();
      confirmar.and.resolveTo('');
      await componente['eliminarTema']();
      expect(s.foro.eliminarTema).toHaveBeenCalledWith(10);
      expect(navegar).toHaveBeenCalledWith(['/categorias', 1]);
    });

    it('si no se pudo eliminar, se queda en el tema', async () => {
      const { fixture, componente, interfaz } = await abrir({
        antes: (s) => s.foro.eliminarTema.and.rejectWith(new ErrorForo('No tienes permiso.')),
      });
      const navegar = spyOn(fixture.componentRef.injector.get(Router), 'navigate');
      spyOn(interfaz, 'confirmar').and.resolveTo('');
      await componente['eliminarTema']();
      expect(navegar).not.toHaveBeenCalled();
    });

    it('banear y restaurar el tema', async () => {
      const { componente, s, interfaz } = await abrir({ usuario: MODERADOR });
      const confirmar = spyOn(interfaz, 'confirmar').and.resolveTo(null);
      await componente['banearTema']();
      expect(s.moderacion.banear).not.toHaveBeenCalled();
      confirmar.and.resolveTo('Fuera de tema total');
      await componente['banearTema']();
      expect(s.moderacion.banear).toHaveBeenCalledWith('TEMA', 10, 'Fuera de tema total');
      await componente['restaurarTema']();
      expect(s.moderacion.restaurar).toHaveBeenCalledWith('TEMA', 10);
    });

    it('sin tema cargado, eliminar y banear no hacen nada', async () => {
      const { componente, s } = await abrir({ antes: (s) => s.foro.tema.and.resolveTo(null) });
      await componente['eliminarTema']();
      await componente['banearTema']();
      expect(s.foro.eliminarTema).not.toHaveBeenCalled();
      expect(s.moderacion.banear).not.toHaveBeenCalled();
    });
  });
});

describe('TemaForm', () => {
  async function abrir(entradas: Record<string, unknown> = {}, antes?: (s: Simulados) => void) {
    const pagina = await crearPagina(TemaForm, { antes });
    for (const [nombre, valor] of Object.entries(entradas)) pagina.fixture.componentRef.setInput(nombre, valor);
    await estable(pagina.fixture);
    const navegar = spyOn(pagina.fixture.componentRef.injector.get(Router), 'navigate').and.resolveTo(true);
    return { ...pagina, navegar };
  }

  it('nuevo tema: sugiere la categoría de la dirección', async () => {
    const { componente } = await abrir({ categoria: '2' });
    expect(componente['esEdicion']()).toBeFalse();
    expect(componente['form'].controls.categoriaId.value).toBe(2);
  });

  it('una categoría sugerida que no existe se ignora', async () => {
    const { componente } = await abrir({ categoria: '99' });
    expect(componente['form'].controls.categoriaId.value).toBe(0);
  });

  it('valida los campos y publica', async () => {
    const { fixture, componente, s, navegar } = await abrir();
    await componente['guardar']();
    expect(s.foro.publicarTema).not.toHaveBeenCalled();
    expect(componente['error']('categoriaId')).toBe('Elige una opción de la lista.');
    expect(componente['error']('titulo')).toBe('Este campo es obligatorio.');

    componente['form'].setValue({ categoriaId: 1, titulo: '  Duda con Angular  ', contenido: 'Cómo pruebo un resource?' });
    expect(componente['largoDe']('titulo')).toBe(16);
    await componente['guardar']();
    expect(s.foro.publicarTema).toHaveBeenCalled();
    expect(navegar).toHaveBeenCalledWith(['/temas', 10]);
    fixture.detectChanges();
  });

  it('muestra el error del microservicio', async () => {
    const { fixture, componente } = await abrir({}, (s) =>
      s.foro.publicarTema.and.rejectWith(new ErrorForo('La categoría no existe.')),
    );
    componente['form'].setValue({ categoriaId: 1, titulo: 'Título válido', contenido: 'Contenido válido' });
    await componente['guardar']();
    fixture.detectChanges();
    expect(texto(fixture)).toContain('La categoría no existe.');
    expect(componente['guardando']()).toBeFalse();
  });

  it('modificar: carga el tema y guarda los cambios', async () => {
    const { componente, s, navegar } = await abrir({ id: '10' });
    expect(componente['esEdicion']()).toBeTrue();
    expect(s.foro.tema).toHaveBeenCalledWith(10);
    expect(componente['form'].controls.titulo.value).toBe(DETALLE.titulo);
    expect(componente['puedeEditar']()).toBeTrue();
    await componente['guardar']();
    expect(s.foro.modificarTema).toHaveBeenCalledWith(10, jasmine.objectContaining({ titulo: DETALLE.titulo }));
    expect(navegar).toHaveBeenCalledWith(['/temas', 10]);
  });

  it('modificar un tema ajeno o baneado no está permitido', async () => {
    const { fixture, componente } = await abrir({ id: '10' }, (s) => s.foro.puedeModificar.and.returnValue(false));
    expect(componente['puedeEditar']()).toBeFalse();
    expect(texto(fixture)).toContain('No puedes modificar este tema');
  });

  it('modificar un tema que no existe', async () => {
    const inexistente = await abrir({ id: '10' }, (s) => s.foro.tema.and.resolveTo(null));
    expect(inexistente.componente['puedeEditar']()).toBeFalse();
  });

  it('muestra el error si no se pudo traer el tema', async () => {
    const { fixture } = await abrir({ id: '10' }, (s) => s.foro.tema.and.rejectWith(new ErrorForo('ms-foro caído')));
    expect(texto(fixture)).toContain('ms-foro caído');
  });
});
