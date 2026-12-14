import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { CLAVE_DE_PRUEBA } from '../../core/data/apariencia';
import { ErrorForo } from '../../core/models/modelos';
import { InterfazService } from '../../core/services/interfaz.service';
import { Simulados, crearPagina, estable, texto } from '../../../testing/simulados';
import { Ingresar } from './ingresar/ingresar';
import { Recuperar } from './recuperar/recuperar';
import { Registro } from './registro/registro';

/** Crea la pantalla sin sesión y deja espiados el router y los avisos. */
async function abrir<T>(tipo: new (...args: never[]) => T, antes?: (s: Simulados) => void) {
  const pagina = await crearPagina(tipo as never, { usuario: null, antes });
  await estable(pagina.fixture);
  const injector = pagina.fixture.componentRef.injector;
  const router = injector.get(Router);
  return {
    ...pagina,
    componente: pagina.componente as T,
    navegar: spyOn(router, 'navigate').and.resolveTo(true),
    navegarUrl: spyOn(router, 'navigateByUrl').and.resolveTo(true),
    exito: spyOn(injector.get(InterfazService), 'exito'),
  };
}

describe('Ingresar', () => {
  it('no envía un formulario incompleto', async () => {
    const { componente, s } = await abrir(Ingresar);
    await componente['ingresar']();
    expect(s.auth.iniciarSesion).not.toHaveBeenCalled();
    expect(componente['error']('email')).toBe('Este campo es obligatorio.');
  });

  it('las cuentas de ejemplo llenan el formulario', async () => {
    const { fixture, componente } = await abrir(Ingresar);
    expect(texto(fixture)).toContain('Moderador');
    componente['usarDemo']('admin@foro.cl');
    expect(componente['form'].getRawValue()).toEqual({ email: 'admin@foro.cl', password: CLAVE_DE_PRUEBA });
  });

  it('ingresa y vuelve a la página indicada', async () => {
    const { fixture, componente, s, navegarUrl, exito } = await abrir(Ingresar);
    fixture.componentRef.setInput('volver', '/temas/nuevo');
    componente['usarDemo']('diego@foro.cl');
    await componente['ingresar']();
    expect(s.auth.iniciarSesion).toHaveBeenCalledWith('diego@foro.cl', CLAVE_DE_PRUEBA);
    expect(exito).toHaveBeenCalledWith('¡Hola de nuevo, Diego Soto!');
    expect(navegarUrl).toHaveBeenCalledWith('/temas/nuevo');
  });

  it('nunca vuelve a una página de otro sitio', async () => {
    for (const volver of ['//sitio-malo.com', 'https://sitio-malo.com', 5]) {
      const { fixture, componente, navegarUrl } = await abrir(Ingresar);
      fixture.componentRef.setInput('volver', volver);
      componente['usarDemo']('diego@foro.cl');
      await componente['ingresar']();
      expect(navegarUrl).withContext(String(volver)).toHaveBeenCalledWith('/');
      TestBed.resetTestingModule();
    }
  });

  it('con credenciales malas muestra el error y borra la contraseña', async () => {
    const { fixture, componente } = await abrir(Ingresar, (s) =>
      s.auth.iniciarSesion.and.rejectWith(new ErrorForo('Correo o contraseña incorrectos.', 401)),
    );
    componente['usarDemo']('diego@foro.cl');
    await componente['ingresar']();
    fixture.detectChanges();
    expect(texto(fixture)).toContain('Correo o contraseña incorrectos.');
    expect(componente['form'].controls.password.value).toBe('');
    expect(componente['enviando']()).toBeFalse();
  });
});

describe('Registro', () => {
  const datos = {
    nombre: 'Ana Pérez',
    email: 'ana@foro.cl',
    password: 'Segura2026!',
    confirmar: 'Segura2026!',
    aceptaNormas: true,
  };

  it('valida los campos y la confirmación de la contraseña', async () => {
    const { fixture, componente, s } = await abrir(Registro);
    await componente['registrar']();
    expect(s.usuarios.registrar).not.toHaveBeenCalled();
    expect(componente['error']('aceptaNormas')).toBeTruthy();

    componente['form'].setValue({ ...datos, confirmar: 'Otra2026!' });
    expect(componente['error']('confirmar')).toBe('Las contraseñas no coinciden.');
    componente['form'].controls.password.setValue('Otra2026!');
    expect(componente['form'].controls.confirmar.valid).toBeTrue();
    fixture.detectChanges();
  });

  it('crea la cuenta, ingresa y va al inicio', async () => {
    const { componente, s, navegar, exito } = await abrir(Registro);
    componente['form'].setValue(datos);
    await componente['registrar']();
    expect(s.usuarios.registrar).toHaveBeenCalledWith({ nombre: 'Ana Pérez', email: 'ana@foro.cl', password: 'Segura2026!' });
    expect(s.auth.iniciarSesion).toHaveBeenCalledWith('ana@foro.cl', 'Segura2026!');
    expect(exito).toHaveBeenCalled();
    expect(navegar).toHaveBeenCalledWith(['/']);
  });

  it('muestra el error de ms-usuarios (correo repetido)', async () => {
    const { fixture, componente, navegar } = await abrir(Registro, (s) =>
      s.usuarios.registrar.and.rejectWith(new ErrorForo('Ya existe una cuenta con ese correo.', 409)),
    );
    componente['form'].setValue(datos);
    await componente['registrar']();
    fixture.detectChanges();
    expect(texto(fixture)).toContain('Ya existe una cuenta con ese correo.');
    expect(navegar).not.toHaveBeenCalled();
  });
});

describe('Recuperar', () => {
  it('paso 1: valida el correo y pide el código', async () => {
    const { fixture, componente, s } = await abrir(Recuperar);
    await componente['enviarCodigo']();
    expect(s.auth.solicitarCodigo).not.toHaveBeenCalled();
    expect(componente['errorCorreo']()).toBe('Este campo es obligatorio.');

    componente['formCorreo'].setValue({ email: ' Diego@Foro.cl ' });
    await componente['enviarCodigo']();
    expect(s.auth.solicitarCodigo).toHaveBeenCalledWith('diego@foro.cl');
    expect(componente['paso']()).toBe(2);
    fixture.detectChanges();
    expect(texto(fixture)).toContain('123456');
  });

  it('paso 1: correo que no existe', async () => {
    const { componente } = await abrir(Recuperar, (s) =>
      s.auth.solicitarCodigo.and.rejectWith(new ErrorForo('No hay una cuenta con ese correo.', 404)),
    );
    componente['formCorreo'].setValue({ email: 'nadie@foro.cl' });
    await componente['enviarCodigo']();
    expect(componente['errorGeneral']()).toBe('No hay una cuenta con ese correo.');
    expect(componente['paso']()).toBe(1);
  });

  it('paso 2: el código tiene 6 dígitos y se comprueba en ms-usuarios', async () => {
    const { fixture, componente, s } = await abrir(Recuperar);
    componente['formCorreo'].setValue({ email: 'diego@foro.cl' });
    await componente['enviarCodigo']();

    await componente['comprobarCodigo']();
    expect(componente['errorCodigo']()).toBe('Este campo es obligatorio.');
    componente['formCodigo'].controls.codigo.setValue('12a');
    componente['formCodigo'].controls.codigo.markAsTouched();
    expect(componente['errorCodigo']()).toBe('El código tiene 6 dígitos.');
    expect(s.auth.verificarCodigo).not.toHaveBeenCalled();

    s.auth.verificarCodigo.and.rejectWith(new ErrorForo('El código no es correcto.'));
    componente['formCodigo'].controls.codigo.setValue('000000');
    await componente['comprobarCodigo']();
    expect(componente['errorGeneral']()).toBe('El código no es correcto.');

    s.auth.verificarCodigo.and.resolveTo();
    componente['formCodigo'].controls.codigo.setValue('123456');
    await componente['comprobarCodigo']();
    expect(componente['paso']()).toBe(3);
    fixture.detectChanges();

    componente['volverAlCorreo']();
    expect(componente['paso']()).toBe(1);
  });

  it('paso 3: guarda la contraseña nueva y va a ingresar', async () => {
    const { fixture, componente, s, navegar, exito } = await abrir(Recuperar);
    componente['formCorreo'].setValue({ email: 'diego@foro.cl' });
    componente['formCodigo'].setValue({ codigo: '123456' });
    componente['paso'].set(3);
    fixture.detectChanges();

    await componente['guardarClave']();
    expect(s.auth.restablecerClave).not.toHaveBeenCalled();
    expect(componente['errorClave']('password')).toBe('Este campo es obligatorio.');

    componente['formClave'].setValue({ password: 'Nueva2026!', confirmar: 'Nueva2026?' });
    expect(componente['errorClave']('confirmar')).toBe('Las contraseñas no coinciden.');
    componente['formClave'].controls.password.setValue('Nueva2026?');
    expect(componente['formClave'].valid).toBeTrue();

    s.auth.restablecerClave.and.rejectWith(new ErrorForo('El código venció.'));
    await componente['guardarClave']();
    expect(componente['errorGeneral']()).toBe('El código venció.');

    s.auth.restablecerClave.and.resolveTo();
    await componente['guardarClave']();
    expect(s.auth.restablecerClave).toHaveBeenCalledWith('diego@foro.cl', '123456', 'Nueva2026?');
    expect(exito).toHaveBeenCalled();
    expect(navegar).toHaveBeenCalledWith(['/ingresar']);
  });
});
