import { Injectable, signal } from '@angular/core';
import { Servicio } from './api';

/** Una petición HTTP que el FrontEnd hizo a un microservicio. */
export interface Peticion {
  id: number;
  servicio: Servicio;
  metodo: string;
  /** Ruta dentro del microservicio, por ejemplo "/temas?categoriaId=1". */
  ruta: string;
  /** Código HTTP; 0 si el microservicio no respondió. */
  codigo: number;
  milisegundos: number;
  hora: string;
  /** La petición llevaba el token JWT de la sesión. */
  conToken: boolean;
}

const MAXIMO = 60;

/**
 * Las últimas peticiones que hizo toda la aplicación a los microservicios.
 * Las anota el interceptor y las muestra la pantalla "Conexión con el BackEnd",
 * para ver en vivo qué API usa cada acción.
 */
@Injectable({ providedIn: 'root' })
export class RegistroPeticiones {
  private contador = 0;

  /** De la más nueva a la más antigua. */
  readonly lista = signal<Peticion[]>([]);

  anotar(peticion: Omit<Peticion, 'id'>): void {
    const nueva = { ...peticion, id: ++this.contador };
    this.lista.update((lista) => [nueva, ...lista].slice(0, MAXIMO));
  }

  limpiar(): void {
    this.lista.set([]);
  }
}
