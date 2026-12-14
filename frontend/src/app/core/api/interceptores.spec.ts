import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { DIEGO, sesionDe } from '../../../testing/datos';
import { InterfazService } from '../services/interfaz.service';
import { registroInterceptor, tokenInterceptor } from './interceptores';
import { RegistroPeticiones } from './registro-peticiones';
import { SesionStore } from './sesion.store';

describe('interceptores', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let sesion: SesionStore;
  let registro: RegistroPeticiones;

  beforeEach(() => {
    localStorage.removeItem('tertulia.v2.sesion');
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([registroInterceptor, tokenInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    sesion = TestBed.inject(SesionStore);
    registro = TestBed.inject(RegistroPeticiones);
  });

  afterEach(() => {
    backend.verify();
    sesion.limpiar();
  });

  describe('tokenInterceptor', () => {
    it('sin sesión no agrega el token', async () => {
      const respuesta = firstValueFrom(http.get('/servicios/foro/categorias'));
      const req = backend.expectOne('/servicios/foro/categorias');
      expect(req.request.headers.has('Authorization')).toBeFalse();
      req.flush([]);
      await respuesta;
    });

    it('con sesión agrega "Authorization: Bearer" a las peticiones de los microservicios', async () => {
      sesion.guardar(sesionDe(DIEGO));
      const respuesta = firstValueFrom(http.get('/servicios/foro/temas/mios'));
      const req = backend.expectOne('/servicios/foro/temas/mios');
      expect(req.request.headers.get('Authorization')).toBe('Bearer token-de-3');
      req.flush([]);
      await respuesta;
    });

    it('no envía el token a otras direcciones', async () => {
      sesion.guardar(sesionDe(DIEGO));
      const respuesta = firstValueFrom(http.get('/imagenes/vacio.svg', { responseType: 'text' }));
      const req = backend.expectOne('/imagenes/vacio.svg');
      expect(req.request.headers.has('Authorization')).toBeFalse();
      req.flush('');
      await respuesta;
    });

    it('un 401 con token cierra la sesión, avisa y manda a "Ingresar"', async () => {
      sesion.guardar(sesionDe(DIEGO));
      const router = TestBed.inject(Router);
      const navegar = spyOn(router, 'navigate').and.resolveTo(true);
      const aviso = spyOn(TestBed.inject(InterfazService), 'info');

      const respuesta = firstValueFrom(http.get('/servicios/usuarios/auth/me'));
      backend.expectOne('/servicios/usuarios/auth/me').flush({ mensaje: 'Token vencido' }, { status: 401, statusText: 'Unauthorized' });
      await expectAsync(respuesta).toBeRejected();

      expect(sesion.token()).toBeNull();
      expect(aviso).toHaveBeenCalledWith('Tu sesión venció. Ingresa de nuevo para continuar.');
      expect(navegar).toHaveBeenCalledWith(['/ingresar'], { queryParams: { volver: '/' } });
    });

    it('otros errores no cierran la sesión', async () => {
      sesion.guardar(sesionDe(DIEGO));
      const respuesta = firstValueFrom(http.get('/servicios/foro/temas/99'));
      backend.expectOne('/servicios/foro/temas/99').flush({}, { status: 404, statusText: 'Not Found' });
      await expectAsync(respuesta).toBeRejected();
      expect(sesion.token()).toBe('token-de-3');
    });
  });

  describe('registroInterceptor', () => {
    it('anota método, ruta, código y si llevaba token', async () => {
      sesion.guardar(sesionDe(DIEGO));
      const respuesta = firstValueFrom(http.post('/servicios/foro/temas', { titulo: 'x' }));
      backend.expectOne('/servicios/foro/temas').flush({ id: 1 }, { status: 201, statusText: 'Created' });
      await respuesta;

      const [peticion] = registro.lista();
      expect(peticion).toEqual(
        jasmine.objectContaining({ servicio: 'foro', metodo: 'POST', ruta: '/temas', codigo: 201, conToken: true }),
      );
    });

    it('anota también los errores con su código', async () => {
      const respuesta = firstValueFrom(http.get('/servicios/moderacion/estado', { params: { a: '1' } }));
      backend.expectOne((r) => r.url === '/servicios/moderacion/estado').flush(null, { status: 503, statusText: 'Down' });
      await expectAsync(respuesta).toBeRejected();
      expect(registro.lista()[0]).toEqual(jasmine.objectContaining({ codigo: 503, ruta: '/estado?a=1', conToken: false }));
    });

    it('no anota peticiones que no van a los microservicios', async () => {
      const respuesta = firstValueFrom(http.get('/logo.svg', { responseType: 'text' }));
      backend.expectOne('/logo.svg').flush('');
      await respuesta;
      expect(registro.lista().length).toBe(0);
    });
  });

  describe('RegistroPeticiones', () => {
    it('guarda las más nuevas primero, hasta 60, y se puede limpiar', () => {
      for (let i = 0; i < 65; i++) {
        registro.anotar({ servicio: 'foro', metodo: 'GET', ruta: `/${i}`, codigo: 200, milisegundos: 1, hora: '', conToken: false });
      }
      expect(registro.lista().length).toBe(60);
      expect(registro.lista()[0].ruta).toBe('/64');
      registro.limpiar();
      expect(registro.lista()).toEqual([]);
    });
  });
});
