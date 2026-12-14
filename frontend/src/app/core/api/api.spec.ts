import { HttpErrorResponse } from '@angular/common/http';
import { ErrorForo, mensajeDe } from '../models/modelos';
import { MICROSERVICIOS, aErrorForo, servicioDe } from './api';

function errorHttp(status: number, cuerpo: unknown = null, url = '/servicios/foro/temas'): HttpErrorResponse {
  return new HttpErrorResponse({ status, error: cuerpo, url });
}

describe('api', () => {
  it('cada microservicio tiene su ruta bajo /servicios', () => {
    expect(MICROSERVICIOS.usuarios.ruta).toBe('/servicios/usuarios');
    expect(MICROSERVICIOS.foro.puerto).toBe(8082);
    expect(MICROSERVICIOS.moderacion.nombre).toBe('ms-moderacion');
  });

  it('servicioDe reconoce a qué microservicio va una dirección', () => {
    expect(servicioDe('/servicios/usuarios/auth/login')).toBe('usuarios');
    expect(servicioDe('/servicios/foro/temas?texto=a')).toBe('foro');
    expect(servicioDe('/servicios/moderacion/estado')).toBe('moderacion');
    expect(servicioDe('/logo.svg')).toBeNull();
  });

  describe('aErrorForo', () => {
    it('deja pasar un ErrorForo tal cual', () => {
      const error = new ErrorForo('Regla del FrontEnd', 0);
      expect(aErrorForo(error)).toBe(error);
    });

    it('un error que no es HTTP da un mensaje genérico', () => {
      expect(aErrorForo(new Error('x')).message).toContain('error inesperado');
    });

    it('sin respuesta o con el proxy caído dice qué microservicio no respondió', () => {
      for (const status of [0, 502, 503, 504]) {
        const error = aErrorForo(errorHttp(status));
        expect(error.message).toBe('No se pudo conectar con ms-foro. Revisa que el microservicio esté en ejecución.');
        expect(error.codigo).toBe(status);
      }
      expect(aErrorForo(errorHttp(0, null, 'http://otro')).message).toContain('el BackEnd');
    });

    it('usa el mensaje del microservicio y le agrega el punto final', () => {
      const error = aErrorForo(errorHttp(404, { mensaje: 'Tema no encontrado' }));
      expect(error.message).toBe('Tema no encontrado.');
      expect(error.codigo).toBe(404);
      expect(aErrorForo(errorHttp(400, { mensaje: '¿Seguro?' })).message).toBe('¿Seguro?');
    });

    it('prefiere el mensaje del primer campo inválido', () => {
      const error = aErrorForo(errorHttp(400, { mensaje: 'Datos inválidos', campos: { titulo: 'El título es obligatorio' } }));
      expect(error.message).toBe('El título es obligatorio.');
    });

    it('sin mensaje informa el código HTTP', () => {
      expect(aErrorForo(errorHttp(500, 'texto plano')).message).toBe('ms-foro respondió con un error (HTTP 500).');
    });
  });

  it('mensajeDe muestra el mensaje de un ErrorForo y uno genérico para lo demás', () => {
    expect(mensajeDe(new ErrorForo('Hola'))).toBe('Hola');
    expect(mensajeDe('raro')).toContain('error inesperado');
  });
});
