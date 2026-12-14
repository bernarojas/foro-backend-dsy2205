import { registerLocaleData } from '@angular/common';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import localeEsCl from '@angular/common/locales/es-CL';
import {
  ApplicationConfig,
  LOCALE_ID,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideRouter, withComponentInputBinding, withInMemoryScrolling } from '@angular/router';
import { registroInterceptor, tokenInterceptor } from './core/api/interceptores';
import { AuthService } from './core/services/auth.service';
import { ForoService } from './core/services/foro.service';
import { routes } from './app.routes';

// Fechas y números con formato chileno ("23 de noviembre de 2026", "1.250").
registerLocaleData(localeEsCl);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(
      routes,
      // Los parámetros de la ruta (/temas/:id) llegan a la página como input().
      withComponentInputBinding(),
      withInMemoryScrolling({ scrollPositionRestoration: 'top', anchorScrolling: 'enabled' }),
    ),
    // Toda la información viene de los microservicios. El orden importa: primero se anota
    // la petición (para medir el tiempo completo) y después se le agrega el token.
    provideHttpClient(withFetch(), withInterceptors([registroInterceptor, tokenInterceptor])),
    // Si había una sesión guardada, se confirma con ms-usuarios antes de mostrar la primera página.
    provideAppInitializer(() => inject(AuthService).refrescar()),
    // Las categorías se piden al partir, sin esperar la respuesta para mostrar la página.
    provideAppInitializer(() => {
      void inject(ForoService).cargarCategorias();
    }),
    { provide: LOCALE_ID, useValue: 'es-CL' },
  ],
};
