import { Type } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ErrorForo, NombreRol } from '../core/models/modelos';
import { InterfazService } from '../core/services/interfaz.service';
import { Avatar, Avisos, Cargando, Dialogo, ErrorCarga, EtiquetaRol, HaceCuantoPipe, RequisitosClave } from './compartidos';

function haceSegundos(segundos: number): string {
  return new Date(Date.now() - segundos * 1000).toISOString();
}

describe('HaceCuantoPipe', () => {
  const pipe = new HaceCuantoPipe();
  const MIN = 60;
  const HORA = 3600;
  const DIA = 86400;

  it('describe el tiempo transcurrido en palabras', () => {
    expect(pipe.transform(null)).toBe('');
    expect(pipe.transform(haceSegundos(10))).toBe('hace un momento');
    expect(pipe.transform(haceSegundos(5 * MIN))).toBe('hace 5 min');
    expect(pipe.transform(haceSegundos(HORA))).toBe('hace 1 hora');
    expect(pipe.transform(haceSegundos(3 * HORA))).toBe('hace 3 horas');
    expect(pipe.transform(haceSegundos(DIA))).toBe('ayer');
    expect(pipe.transform(haceSegundos(4 * DIA))).toBe('hace 4 días');
    expect(pipe.transform(haceSegundos(30 * DIA))).toBe('hace 1 mes');
    expect(pipe.transform(haceSegundos(90 * DIA))).toBe('hace 3 meses');
    expect(pipe.transform(haceSegundos(365 * DIA))).toBe('hace 1 año');
    expect(pipe.transform(haceSegundos(800 * DIA))).toBe('hace 2 años');
  });

  it('una fecha futura cuenta como "hace un momento"', () => {
    expect(pipe.transform(new Date(Date.now() + 60_000).toISOString())).toBe('hace un momento');
  });
});

describe('componentes pequeños', () => {
  function crear<T>(tipo: Type<T>, inputs: Record<string, unknown> = {}): ComponentFixture<T> {
    const fixture = TestBed.createComponent(tipo);
    for (const [nombre, valor] of Object.entries(inputs)) fixture.componentRef.setInput(nombre, valor);
    fixture.detectChanges();
    return fixture;
  }

  it('Avatar muestra las iniciales del primer nombre y el último apellido', () => {
    const fixture = crear(Avatar, { nombre: 'diego  soto rojas', color: '#123456' });
    const span: HTMLElement = fixture.nativeElement.querySelector('.avatar');
    expect(span.textContent).toBe('DR');
    expect(span.style.backgroundColor).toBe('rgb(18, 52, 86)');
    fixture.componentRef.setInput('nombre', 'Ana');
    fixture.detectChanges();
    expect(span.textContent).toBe('A');
    fixture.componentRef.setInput('nombre', '  ');
    fixture.detectChanges();
    expect(span.textContent).toBe('?');
  });

  it('EtiquetaRol traduce los roles conocidos y formatea los nuevos', () => {
    const fixture = crear(EtiquetaRol, { rol: 'MODERADOR' });
    expect(fixture.nativeElement.textContent.trim()).toBe('Moderador');
    fixture.componentRef.setInput('rol', 'EDITOR_JEFE' as NombreRol);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent.trim()).toBe('Editor jefe');
  });

  it('Cargando muestra el texto indicado', () => {
    expect(crear(Cargando).nativeElement.textContent).toContain('Cargando…');
    expect(crear(Cargando, { texto: 'Consultando…' }).nativeElement.textContent).toContain('Consultando…');
  });

  it('ErrorCarga muestra el mensaje y avisa al reintentar', () => {
    const fixture = crear(ErrorCarga, { error: new ErrorForo('No se pudo conectar con ms-foro.') });
    expect(fixture.nativeElement.textContent).toContain('No se pudo conectar con ms-foro.');
    let reintentos = 0;
    fixture.componentInstance.reintentar.subscribe(() => reintentos++);
    fixture.nativeElement.querySelector('button').click();
    expect(reintentos).toBe(1);
  });

  it('RequisitosClave marca los requisitos cumplidos y calcula la seguridad', () => {
    const fixture = crear(RequisitosClave);
    const textoDe = () => fixture.nativeElement.textContent as string;
    expect(textoDe()).toContain('sin escribir');

    const niveles: [string, string][] = [
      [' ', 'débil'],
      ['abcdefgh', 'regular'],
      ['Abcdefg1', 'buena'],
      ['Abcdef1!', 'segura'],
    ];
    for (const [valor, etiqueta] of niveles) {
      fixture.componentRef.setInput('valor', valor);
      fixture.detectChanges();
      expect(textoDe()).withContext(valor).toContain(etiqueta);
    }
    expect(fixture.nativeElement.querySelectorAll('li.cumple').length).toBe(7);
  });
});

describe('Avisos', () => {
  it('dibuja los avisos y los cierra con su botón', () => {
    const interfaz = TestBed.inject(InterfazService);
    const fixture = TestBed.createComponent(Avisos);
    interfaz.exito('Guardado');
    interfaz.error('Falló');
    fixture.detectChanges();
    const avisos = fixture.nativeElement.querySelectorAll('.aviso');
    expect(avisos.length).toBe(2);
    expect(avisos[1].classList).toContain('aviso-error');
    avisos[0].querySelector('button').click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('.aviso').length).toBe(1);
  });
});

describe('Dialogo', () => {
  let interfaz: InterfazService;
  let fixture: ComponentFixture<Dialogo>;

  beforeEach(() => {
    interfaz = TestBed.inject(InterfazService);
    fixture = TestBed.createComponent(Dialogo);
    fixture.detectChanges();
  });

  function boton(texto: string): HTMLButtonElement {
    const botones = [...fixture.nativeElement.querySelectorAll('button')] as HTMLButtonElement[];
    return botones.find((b) => b.textContent?.trim() === texto)!;
  }

  function escribir(valor: string): void {
    const campo = fixture.nativeElement.querySelector('#dialogoCampo') as HTMLInputElement;
    campo.value = valor;
    campo.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function enviar(): void {
    fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('sin campo: confirmar entrega una cadena vacía', async () => {
    const respuesta = interfaz.confirmar({ titulo: 'Eliminar', mensaje: '¿Seguro?', textoConfirmar: 'Eliminar', peligro: true });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('¿Seguro?');
    expect(boton('Eliminar').classList).toContain('btn-danger');
    enviar();
    expect(await respuesta).toBe('');
  });

  it('cancelar, la X o un clic fuera entregan null', async () => {
    for (const accion of ['Cancelar', 'Cerrar', 'fuera']) {
      const respuesta = interfaz.confirmar({ titulo: 'T', mensaje: 'M', textoConfirmar: 'OK' });
      fixture.detectChanges();
      if (accion === 'Cancelar') boton('Cancelar').click();
      else if (accion === 'Cerrar') fixture.nativeElement.querySelector('.btn-close').click();
      else fixture.nativeElement.querySelector('.modal').click();
      expect(await respuesta).withContext(accion).toBeNull();
      fixture.detectChanges();
    }
  });

  it('con un campo de texto valida el largo antes de confirmar', async () => {
    const respuesta = interfaz.confirmar({
      titulo: 'Banear',
      mensaje: 'Motivo',
      textoConfirmar: 'Banear',
      campo: { etiqueta: 'Motivo', tipo: 'texto', minimo: 10, maximo: 20, ayuda: 'Entre 10 y 20' },
    });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Entre 10 y 20');

    enviar();
    expect(fixture.nativeElement.textContent).toContain('Este campo es obligatorio.');
    escribir('   corto   ');
    enviar();
    expect(fixture.nativeElement.textContent).toContain('al menos 10 caracteres (llevas 5)');
    escribir('x'.repeat(25));
    enviar();
    expect(fixture.nativeElement.textContent).toContain('No puede superar 20 caracteres.');
    escribir('  Spam evidente  ');
    enviar();
    expect(await respuesta).toBe('Spam evidente');
  });

  it('con un campo de contraseña no recorta los espacios', async () => {
    const respuesta = interfaz.confirmar({
      titulo: 'Eliminar cuenta',
      mensaje: 'Confirma',
      textoConfirmar: 'Eliminar',
      campo: { etiqueta: 'Contraseña', tipo: 'clave', minimo: 1, maximo: 60 },
    });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('input[type=password]')).not.toBeNull();
    escribir(' Duoc2026! ');
    enviar();
    expect(await respuesta).toBe(' Duoc2026! ');
  });

  it('confirmar sin diálogo abierto no hace nada', () => {
    expect(() => fixture.componentInstance['confirmar']()).not.toThrow();
  });
});

