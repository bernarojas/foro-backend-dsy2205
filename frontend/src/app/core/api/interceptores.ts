import { HttpErrorResponse, HttpInterceptorFn, HttpResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { finalize, tap } from 'rxjs';
import { InterfazService } from '../services/interfaz.service';
import { MICROSERVICIOS, servicioDe } from './api';
import { RegistroPeticiones } from './registro-peticiones';
import { SesionStore } from './sesion.store';

/**
 * Agrega "Authorization: Bearer <token>" a cada petición a los microservicios cuando hay sesión.
 * Si un microservicio responde 401 a una petición con token (venció o se cerró en otro lado),
 * la sesión se cierra y se manda a "Ingresar".
 */
export const tokenInterceptor: HttpInterceptorFn = (req, next) => {
  const sesion = inject(SesionStore);
  const token = sesion.token();
  if (!token || servicioDe(req.url) === null) return next(req);

  const conToken = req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  const interfaz = inject(InterfazService);
  const router = inject(Router);
  return next(conToken).pipe(
    tap({
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 401 && sesion.token() === token) {
          sesion.limpiar();
          interfaz.info('Tu sesión venció. Ingresa de nuevo para continuar.');
          void router.navigate(['/ingresar'], { queryParams: { volver: router.url } });
        }
      },
    }),
  );
};

/** Anota cada petición a los microservicios (método, ruta, código y tiempo) en RegistroPeticiones. */
export const registroInterceptor: HttpInterceptorFn = (req, next) => {
  const servicio = servicioDe(req.url);
  if (servicio === null) return next(req);

  const registro = inject(RegistroPeticiones);
  // Este interceptor corre antes que tokenInterceptor: la cabecera todavía no está,
  // así que se mira si hay sesión (con sesión, tokenInterceptor siempre la agrega).
  const conToken = req.headers.has('Authorization') || inject(SesionStore).token() !== null;
  const inicio = performance.now();
  let codigo = 0;
  return next(req).pipe(
    tap({
      next: (evento) => {
        if (evento instanceof HttpResponse) codigo = evento.status;
      },
      error: (error: unknown) => {
        codigo = error instanceof HttpErrorResponse ? error.status : 0;
      },
    }),
    finalize(() =>
      registro.anotar({
        servicio,
        metodo: req.method,
        ruta: req.urlWithParams.slice(MICROSERVICIOS[servicio].ruta.length) || '/',
        codigo,
        milisegundos: Math.round(performance.now() - inicio),
        hora: new Date().toISOString(),
        conToken,
      }),
    ),
  );
};
