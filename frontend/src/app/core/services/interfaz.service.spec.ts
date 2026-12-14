import { TestBed } from '@angular/core/testing';
import { InterfazService } from './interfaz.service';

describe('InterfazService', () => {
  let interfaz: InterfazService;

  beforeEach(() => {
    jasmine.clock().install();
    interfaz = TestBed.inject(InterfazService);
  });

  afterEach(() => jasmine.clock().uninstall());

  it('muestra avisos de éxito, error e información', () => {
    interfaz.exito('Guardado');
    interfaz.error('Falló');
    interfaz.info('Ojo');
    expect(interfaz.avisos().map((a) => a.tipo)).toEqual(['exito', 'error', 'info']);
    expect(interfaz.avisos()[0].texto).toBe('Guardado');
  });

  it('cada aviso se cierra solo después de 4,5 segundos', () => {
    interfaz.exito('Guardado');
    jasmine.clock().tick(4499);
    expect(interfaz.avisos().length).toBe(1);
    jasmine.clock().tick(1);
    expect(interfaz.avisos().length).toBe(0);
  });

  it('un aviso se puede cerrar a mano', () => {
    interfaz.info('Uno');
    interfaz.info('Dos');
    interfaz.cerrarAviso(interfaz.avisos()[0].id);
    expect(interfaz.avisos().map((a) => a.texto)).toEqual(['Dos']);
  });

  it('confirmar abre el diálogo y entrega la respuesta', async () => {
    const respuesta = interfaz.confirmar({ titulo: 'Eliminar', mensaje: '¿Seguro?', textoConfirmar: 'Sí' });
    expect(interfaz.dialogo()?.titulo).toBe('Eliminar');
    interfaz.dialogo()?.resolver('');
    expect(await respuesta).toBe('');
    expect(interfaz.dialogo()).toBeNull();
  });

  it('cancelar el diálogo entrega null', async () => {
    const respuesta = interfaz.confirmar({ titulo: 'Banear', mensaje: 'x', textoConfirmar: 'Banear' });
    interfaz.dialogo()?.resolver(null);
    expect(await respuesta).toBeNull();
  });
});

