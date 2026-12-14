import { Component, computed, inject, input, numberAttribute, resource, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { ForoService, OrdenTemas, ordenar } from '../../../core/services/foro.service';
import { Cargando, ErrorCarga } from '../../../shared/compartidos';
import { ListaTemas } from '../../../shared/lista-temas';

/** Temas de una categoría, con el orden que elija el visitante. */
@Component({
  selector: 'app-categoria',
  imports: [RouterLink, ListaTemas, Cargando, ErrorCarga],
  templateUrl: './categoria.html',
})
export class CategoriaPagina {
  protected readonly foro = inject(ForoService);
  protected readonly auth = inject(AuthService);

  /** Viene de la ruta /categorias/:id */
  readonly id = input.required({ transform: numberAttribute });

  protected readonly orden = signal<OrdenTemas>('actividad');
  protected readonly categoria = computed(() => this.foro.categoria(this.id()));

  /** GET /api/temas?categoriaId= (ms-foro). Cambiar el orden no vuelve a pedir: se ordena aquí. */
  protected readonly temas = resource({
    params: () => ({ categoriaId: this.id(), cambios: this.foro.cambios() }),
    loader: ({ params }) => this.foro.buscar({ categoriaId: params.categoriaId }),
  });

  protected readonly ordenados = computed(() => (this.temas.hasValue() ? ordenar(this.temas.value(), this.orden()) : []));

  protected cambiarOrden(evento: Event): void {
    this.orden.set((evento.target as HTMLSelectElement).value as OrdenTemas);
  }
}
