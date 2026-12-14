import { Router } from '@angular/router';
import { ErrorForo } from '../../core/models/modelos';
import { InterfazService } from '../../core/services/interfaz.service';

import { Simulados, crearPagina, estable, texto } from '../../../testing/simulados';
import { MisPublicaciones } from './mis-publicaciones/mis-publicaciones';
import { Perfil } from './perfil/perfil';

describe('Perfil', () => {
  async function abrir(antes?: (s: Simulados) => void) {
    const pagina = await crearPagina(Perfil, { antes });
    await estable(pagina.fixture);
    const injector = pagina.fixture.componentRef.injector;
    const interfaz = injector.get(InterfazService);
    return {
      ...pagina,
      interfaz,
      exito: spyOn(interfaz, 'exito'),
      navegar: spyOn(injector.get(Router), 'navigate').and.resolveTo(true),
    };
  }

  it('muestra los datos de la cuenta y cuántas publicaciones tiene', async () => {
    const { fixture, componente } = await abrir();
    expect(componente['formDatos'].getRawValue()).toEqual({
      nombre: 'Diego Soto',
      email: 'diego@foro.cl',
      biografia: 'Backend con Java.',
      color: '#1d4ed8',
    });
    expect(componente['cifras'].value()).toEqual({ temas: 1, comentarios: 1 });
    expect(texto(fixture)).toContain('diego@foro.cl');
  });

  it('si ms-foro no responde, lo dice en las cifras', async () => {
    const { fixture } = await abrir((s) => s.foro.misTemas.and.rejectWith(new ErrorForo('Sin conexión')));
    expect(fixture.nativeElement.querySelector('app-error-carga, .text-danger')).not.toBeNull();
  });

  it('guardar datos valida, guarda y avisa', async () => {
    const { componente, s, exito } = await abrir();
    componente['formDatos'].controls.nombre.setValue('D');
    await componente['guardarDatos']();
    expect(s.usuarios.actualizarPerfil).not.toHaveBeenCalled();
    expect(componente['errorDe']('nombre')).toContain('al menos 3');

    componente['formDatos'].controls.nombre.setValue('Diego Soto Rojas');
    componente['elegirColor']('#7c3aed');
    expect(componente['formDatos'].controls.color.dirty).toBeTrue();
    await componente['guardarDatos']();
    expect(s.usuarios.actualizarPerfil).toHaveBeenCalledWith(jasmine.objectContaining({ nombre: 'Diego Soto Rojas', color: '#7c3aed' }));
    expect(exito).toHaveBeenCalledWith('Tu perfil quedó actualizado.');
  });

  it('guardar datos muestra el error de ms-usuarios', async () => {
    const { fixture, componente } = await abrir((s) =>
      s.usuarios.actualizarPerfil.and.rejectWith(new ErrorForo('Ese correo ya está en uso.')),
    );
    await componente['guardarDatos']();
    fixture.detectChanges();
    expect(texto(fixture)).toContain('Ese correo ya está en uso.');
    expect(componente['guardando']()).toBeFalse();
  });

  it('cambiar contraseña: la nueva debe ser distinta y coincidir', async () => {
    const { componente, s, exito } = await abrir();
    await componente['cambiarClave']();
    expect(s.usuarios.cambiarClave).not.toHaveBeenCalled();

    const { actual, nueva, confirmar } = componente['formClave'].controls;
    nueva.setValue('Duoc2026!');
    actual.setValue('Duoc2026!');
    expect(componente['errorDeClave']('nueva')).toBeTruthy();
    nueva.setValue('Nueva2026!');
    confirmar.setValue('Nueva2026!');
    expect(componente['formClave'].valid).toBeTrue();

    await componente['cambiarClave']();
    expect(s.usuarios.cambiarClave).toHaveBeenCalledWith('Duoc2026!', 'Nueva2026!');
    expect(exito).toHaveBeenCalledWith('Contraseña cambiada.');
    expect(actual.value).toBe('');
  });

  it('cambiar contraseña con la actual equivocada', async () => {
    const { componente } = await abrir((s) =>
      s.usuarios.cambiarClave.and.rejectWith(new ErrorForo('La contraseña actual no es correcta.')),
    );
    componente['formClave'].setValue({ actual: 'Mala2026!', nueva: 'Nueva2026!', confirmar: 'Nueva2026!' });
    await componente['cambiarClave']();
    expect(componente['errorClave']()).toBe('La contraseña actual no es correcta.');
  });

  it('eliminar la cuenta pide la contraseña', async () => {
    const { componente, s, interfaz, navegar } = await abrir();
    const confirmar = spyOn(interfaz, 'confirmar').and.resolveTo(null);
    const error = spyOn(interfaz, 'error');
    await componente['eliminarCuenta']();
    expect(s.usuarios.eliminarMiCuenta).not.toHaveBeenCalled();

    confirmar.and.resolveTo('Duoc2026!');
    s.usuarios.eliminarMiCuenta.and.rejectWith(new ErrorForo('La contraseña no es correcta.'));
    await componente['eliminarCuenta']();
    expect(error).toHaveBeenCalledWith('La contraseña no es correcta.');

    s.usuarios.eliminarMiCuenta.and.resolveTo();
    await componente['eliminarCuenta']();
    expect(navegar).toHaveBeenCalledWith(['/']);
  });

  it('sin sesión no rellena el formulario', async () => {
    const { componente } = await crearPagina(Perfil, { usuario: null });
    componente['cargarDatos']();
    expect(componente['formDatos'].controls.nombre.value).toBe('');
  });
});

describe('MisPublicaciones', () => {
  it('muestra los temas y, en la otra pestaña, los comentarios con su estado', async () => {
    const { fixture, componente } = await crearPagina(MisPublicaciones);
    await estable(fixture);
    expect(texto(fixture)).toContain('¿Spring Boot o Quarkus?');
    componente['pestana'].set('comentarios');
    fixture.detectChanges();
    expect(texto(fixture)).toContain('Spring Boot tiene más documentación.');
    expect(texto(fixture)).toContain('Baneado');
  });

  it('sin publicaciones invita a participar', async () => {
    const { fixture, componente } = await crearPagina(MisPublicaciones, {
      antes: (s) => {
        s.foro.misTemas.and.resolveTo([]);
        s.foro.misComentarios.and.resolveTo([]);
      },
    });
    await estable(fixture);
    const vacio = texto(fixture);
    componente['pestana'].set('comentarios');
    fixture.detectChanges();
    expect(texto(fixture)).not.toBe(vacio);
  });

  it('si ms-foro falla muestra el error', async () => {
    const { fixture } = await crearPagina(MisPublicaciones, {
      antes: (s) => s.foro.misTemas.and.rejectWith(new ErrorForo('ms-foro caído')),
    });
    await estable(fixture);
    expect(texto(fixture)).toContain('ms-foro caído');
  });

  it('eliminar un comentario pide confirmación', async () => {
    const { fixture, componente, s } = await crearPagina(MisPublicaciones);
    await estable(fixture);
    const interfaz = fixture.componentRef.injector.get(InterfazService);
    const confirmar = spyOn(interfaz, 'confirmar').and.resolveTo(null);
    const error = spyOn(interfaz, 'error');
    await componente['eliminarComentario'](100);
    expect(s.foro.eliminarComentario).not.toHaveBeenCalled();

    confirmar.and.resolveTo('');
    await componente['eliminarComentario'](100);
    expect(s.foro.eliminarComentario).toHaveBeenCalledWith(100);

    s.foro.eliminarComentario.and.rejectWith(new ErrorForo('Ya no existe.'));
    await componente['eliminarComentario'](100);
    expect(error).toHaveBeenCalledWith('Ya no existe.');
  });
});
