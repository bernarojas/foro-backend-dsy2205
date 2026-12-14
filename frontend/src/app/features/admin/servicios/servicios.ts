import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { MICROSERVICIOS, Microservicio, Servicio, aErrorForo } from '../../../core/api/api';
import { RegistroPeticiones } from '../../../core/api/registro-peticiones';
import { SesionStore } from '../../../core/api/sesion.store';
import { ErrorForo } from '../../../core/models/modelos';
import { ForoRepository } from '../../../core/repositories/foro.repository';
import { ModeracionRepository } from '../../../core/repositories/moderacion.repository';
import { UsuariosRepository } from '../../../core/repositories/usuarios.repository';

interface Dato {
  etiqueta: string;
  valor: string;
}

interface TarjetaServicio extends Microservicio {
  /** null mientras no se ha consultado. */
  enLinea: boolean | null;
  codigo: number;
  milisegundos: number;
  /** Lo que respondió, ya resumido para mostrar. */
  datos: Dato[];
  /** Consultas que exigen el token JWT de la sesión. */
  protegidos: Dato[];
  error: string | null;
}

/**
 * Conexión con el BackEnd (solo ADMINISTRADOR). Toda la aplicación trabaja con los tres
 * microservicios; esta pantalla muestra si cada uno responde, qué datos entrega de Oracle
 * y la lista en vivo de las peticiones HTTP que hizo el FrontEnd (las anota el interceptor).
 */
@Component({
  selector: 'app-admin-servicios',
  imports: [RouterLink, DatePipe],
  templateUrl: './servicios.html',
})
export class AdminServicios implements OnInit {
  protected readonly registro = inject(RegistroPeticiones);
  protected readonly sesion = inject(SesionStore);
  private readonly http = inject(HttpClient);
  private readonly usuariosApi = inject(UsuariosRepository);
  private readonly foroApi = inject(ForoRepository);
  private readonly moderacionApi = inject(ModeracionRepository);

  protected readonly tarjetas = signal<TarjetaServicio[]>(
    Object.values(MICROSERVICIOS).map((ms) => ({
      ...ms,
      enLinea: null,
      codigo: 0,
      milisegundos: 0,
      datos: [],
      protegidos: [],
      error: null,
    })),
  );
  protected readonly consultando = signal(false);

  ngOnInit(): void {
    void this.consultar();
  }

  /** Una consulta pública y otra con el token de la sesión a cada microservicio, en paralelo. */
  protected async consultar(): Promise<void> {
    this.consultando.set(true);
    await Promise.all([
      this.probar(
        'usuarios',
        async () => {
          const roles = await this.usuariosApi.roles();
          return [
            { etiqueta: 'Roles en FORO_ROL', valor: String(roles.length) },
            { etiqueta: 'Usuarios en FORO_USUARIO', valor: String(roles.reduce((suma, r) => suma + r.cantidadUsuarios, 0)) },
          ];
        },
        async () => {
          const filas = await this.usuariosApi.resumenPorRol();
          return filas.map((f) => ({ etiqueta: `${f.rol}`, valor: `${f.activos} activos · ${f.bloqueados} bloq.` }));
        },
      ),
      this.probar(
        'foro',
        async () => {
          const categorias = await this.foroApi.categorias();
          return [
            { etiqueta: 'Categorías en FORO_CATEGORIA', valor: String(categorias.length) },
            { etiqueta: 'Temas publicados', valor: String(categorias.reduce((suma, c) => suma + c.temas, 0)) },
            { etiqueta: 'Comentarios publicados', valor: String(categorias.reduce((suma, c) => suma + c.comentarios, 0)) },
          ];
        },
        async () => [
          { etiqueta: 'Mis temas (GET /temas/mios)', valor: String((await this.foroApi.misTemas()).length) },
        ],
      ),
      this.probar(
        'moderacion',
        async () => {
          const estado = await firstValueFrom(
            this.http.get<{ servicio: string; hora: string }>(`${MICROSERVICIOS.moderacion.ruta}/estado`),
          ).catch((e: unknown) => {
            throw aErrorForo(e);
          });
          return [
            { etiqueta: 'Servicio', valor: estado.servicio },
            { etiqueta: 'Hora del contenedor', valor: estado.hora.slice(11, 19) },
          ];
        },
        async () => {
          const r = await this.moderacionApi.resumen();
          return [
            { etiqueta: 'Temas baneados', valor: String(r.temasBaneados) },
            { etiqueta: 'Comentarios baneados', valor: String(r.comentariosBaneados) },
            { etiqueta: 'Acciones en FORO_MODERACION', valor: String(r.acciones) },
          ];
        },
      ),
    ]);
    this.consultando.set(false);
  }

  private async probar(servicio: Servicio, publica: () => Promise<Dato[]>, protegida: () => Promise<Dato[]>): Promise<void> {
    const inicio = performance.now();
    try {
      const datos = await publica();
      const milisegundos = Math.round(performance.now() - inicio);
      let protegidos: Dato[] = [];
      try {
        protegidos = await protegida();
      } catch (e) {
        protegidos = [{ etiqueta: 'Consulta con token', valor: e instanceof ErrorForo ? `HTTP ${e.codigo}` : 'error' }];
      }
      this.actualizar(servicio, { enLinea: true, codigo: 200, milisegundos, datos, protegidos, error: null });
    } catch (e) {
      const error = e instanceof ErrorForo ? e : new ErrorForo('Error inesperado.');
      this.actualizar(servicio, {
        enLinea: false,
        codigo: error.codigo,
        milisegundos: Math.round(performance.now() - inicio),
        datos: [],
        protegidos: [],
        error: error.message,
      });
    }
  }

  private actualizar(servicio: Servicio, cambios: Partial<TarjetaServicio>): void {
    this.tarjetas.update((lista) => lista.map((t) => (t.servicio === servicio ? { ...t, ...cambios } : t)));
  }
}
