import { Component, inject, resource } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { ForoService } from '../../../core/services/foro.service';
import { Cargando, ErrorCarga, HaceCuantoPipe } from '../../../shared/compartidos';
import { ListaTemas } from '../../../shared/lista-temas';

/** Portada del foro: buscador, categorías, conversaciones recientes y temas más comentados. */
@Component({
  selector: 'app-inicio',
  imports: [RouterLink, ListaTemas, HaceCuantoPipe, Cargando, ErrorCarga],
  templateUrl: './inicio.html',
})
export class Inicio {
  protected readonly foro = inject(ForoService);
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** GET /api/temas (ms-foro), ordenados por actividad. Se vuelve a pedir si algo cambia. */
  protected readonly recientes = resource({
    params: () => ({ cambios: this.foro.cambios() }),
    loader: async () => (await this.foro.buscar({ orden: 'actividad' })).slice(0, 6),
  });

  /** GET /api/temas/mas-comentados (ms-foro). */
  protected readonly masComentados = resource({
    params: () => ({ cambios: this.foro.cambios() }),
    loader: () => this.foro.masComentados(5),
  });

  protected buscar(evento: Event, campo: HTMLInputElement): void {
    evento.preventDefault();
    const texto = campo.value.trim();
    void this.router.navigate(['/buscar'], { queryParams: texto ? { q: texto } : {} });
  }
}
