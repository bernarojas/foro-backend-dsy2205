import { FormControl, FormGroup } from '@angular/forms';
import {
  REQUISITOS_CLAVE,
  claveSegura,
  correo,
  distintoDe,
  igualA,
  largo,
  mensajeDeError,
  nombrePersona,
  obligatorio,
} from './validadores';

describe('validadores', () => {
  describe('obligatorio', () => {
    it('rechaza vacío, null y un texto con puros espacios', () => {
      expect(obligatorio(new FormControl(''))).toEqual({ obligatorio: true });
      expect(obligatorio(new FormControl(null))).toEqual({ obligatorio: true });
      expect(obligatorio(new FormControl('   '))).toEqual({ obligatorio: true });
    });

    it('acepta un texto con contenido', () => {
      expect(obligatorio(new FormControl('hola'))).toBeNull();
    });
  });

  describe('largo', () => {
    const entre3y5 = largo(3, 5);

    it('no revisa un campo vacío (de eso se encarga obligatorio)', () => {
      expect(entre3y5(new FormControl(''))).toBeNull();
    });

    it('marca el mínimo y el máximo sin contar los espacios de los extremos', () => {
      expect(entre3y5(new FormControl('  ab  '))).toEqual({ minimo: { requerido: 3, actual: 2 } });
      expect(entre3y5(new FormControl('abcdef'))).toEqual({ maximo: { requerido: 5, actual: 6 } });
      expect(entre3y5(new FormControl(' abcd '))).toBeNull();
    });
  });

  describe('correo', () => {
    it('exige usuario, arroba y dominio con punto', () => {
      expect(correo(new FormControl('a@b'))).toEqual({ correo: true });
      expect(correo(new FormControl('sin arroba.cl'))).toEqual({ correo: true });
      expect(correo(new FormControl('diego@foro.cl'))).toBeNull();
      expect(correo(new FormControl(''))).toBeNull();
    });
  });

  describe('nombrePersona', () => {
    it('acepta letras con tildes, ñ, apóstrofo y guion', () => {
      expect(nombrePersona(new FormControl("Matías O'Higgins-Muñoz"))).toBeNull();
      expect(nombrePersona(new FormControl(''))).toBeNull();
    });

    it('rechaza números y símbolos', () => {
      expect(nombrePersona(new FormControl('Diego 2'))).toEqual({ nombrePersona: true });
    });
  });

  describe('claveSegura', () => {
    it('acepta una clave que cumple los 7 requisitos', () => {
      expect(claveSegura(new FormControl('Duoc2026!'))).toBeNull();
      expect(claveSegura(new FormControl(''))).toBeNull();
    });

    it('marca cada requisito que falta', () => {
      const errores = claveSegura(new FormControl('abc def'));
      expect(errores).toEqual(
        jasmine.objectContaining({
          claveMinimo: true,
          claveMayuscula: true,
          claveNumero: true,
          claveEspecial: true,
          claveEspacios: true,
        }),
      );
      expect(claveSegura(new FormControl('A'.repeat(19) + 'a1!'))).toEqual({ claveMaximo: true });
    });

    it('tiene al menos 4 requisitos, como pide la actividad', () => {
      expect(REQUISITOS_CLAVE.length).toBeGreaterThanOrEqual(4);
    });
  });

  describe('igualA y distintoDe', () => {
    function formulario(a: string, b: string): FormGroup {
      const grupo = new FormGroup({
        clave: new FormControl(a),
        confirmar: new FormControl(b, [igualA('clave')]),
        nueva: new FormControl(b, [distintoDe('clave')]),
      });
      // Al crearse, los controles todavía no conocen a su formulario: se revisan de nuevo.
      grupo.controls.confirmar.updateValueAndValidity();
      grupo.controls.nueva.updateValueAndValidity();
      return grupo;
    }

    it('igualA exige que la confirmación coincida', () => {
      expect(formulario('Duoc2026!', 'otra').controls['confirmar'].errors).toEqual({ noCoincide: true });
      expect(formulario('Duoc2026!', 'Duoc2026!').controls['confirmar'].errors).toBeNull();
    });

    it('distintoDe exige que la clave nueva sea distinta', () => {
      expect(formulario('Duoc2026!', 'Duoc2026!').controls['nueva'].errors).toEqual({ igualAlAnterior: true });
      expect(formulario('Duoc2026!', 'Otra2026!').controls['nueva'].errors).toBeNull();
    });

    it('no revisan un control vacío o sin formulario', () => {
      expect(igualA('clave')(new FormControl('x'))).toBeNull();
      expect(distintoDe('clave')(new FormControl('x'))).toBeNull();
      expect(formulario('a', '').controls['confirmar'].errors).toBeNull();
    });
  });

  describe('mensajeDeError', () => {
    function tocado(valor: unknown, errores: Record<string, unknown>): FormControl {
      const control = new FormControl(valor);
      control.setErrors(errores);
      control.markAsTouched();
      return control;
    }

    it('no muestra nada si el campo está bien o no se ha tocado', () => {
      expect(mensajeDeError(null)).toBeNull();
      expect(mensajeDeError(new FormControl('ok'))).toBeNull();
      const sinTocar = new FormControl('');
      sinTocar.setErrors({ obligatorio: true });
      expect(mensajeDeError(sinTocar)).toBeNull();
    });

    it('traduce cada error a un mensaje en español', () => {
      expect(mensajeDeError(tocado('', { obligatorio: true }))).toBe('Este campo es obligatorio.');
      expect(mensajeDeError(tocado(false, { required: true }))).toBe('Debes aceptar para continuar.');
      expect(mensajeDeError(tocado('x', { correo: true }))).toContain('correo válido');
      expect(mensajeDeError(tocado('x', { nombrePersona: true }))).toBe('Usa solo letras y espacios.');
      expect(mensajeDeError(tocado('x', { minimo: { requerido: 3, actual: 1 } }))).toContain('al menos 3');
      expect(mensajeDeError(tocado('x', { maximo: { requerido: 3, actual: 5 } }))).toContain('superar 3');
      expect(mensajeDeError(tocado(0, { min: true }))).toBe('Elige una opción de la lista.');
      expect(mensajeDeError(tocado('x', { pattern: true }))).toBe('El formato no es válido.');
      expect(mensajeDeError(tocado('x', { claveNumero: true }))).toContain('un número');
      expect(mensajeDeError(tocado('x', { noCoincide: true }))).toBe('Las contraseñas no coinciden.');
      expect(mensajeDeError(tocado('x', { igualAlAnterior: true }))).toContain('distinta');
      expect(mensajeDeError(tocado('x', { otro: true }))).toBe('El valor no es válido.');
    });
  });
});
