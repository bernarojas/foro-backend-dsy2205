import { Injectable, inject } from '@angular/core';
import {
  ErrorForo,
  Publicacion,
  RegistroModeracion,
  ResumenModeracion,
  TipoPublicacion,
} from '../models/modelos';
import { ModeracionRepository } from '../repositories/moderacion.repository';
import { AuthService } from './auth.service';
import { ForoService } from './foro.service';

/** Una publicación en el panel, con el motivo de su último baneo. */
export interface PublicacionModerable extends Publicacion {
  motivo: string | null;
}

/** Una fila del historial, con una referencia legible a la publicación. */
export interface RegistroVista extends RegistroModeracion {
  referencia: string;
}

/**
 * Gestión de publicaciones y comentarios por parte del equipo de moderación:
 * banear lo que incumple las normas, restaurarlo y consultar el historial.
 * Se comunica con ms-moderacion (/api/moderacion).
 */
@Injectable({ providedIn: 'root' })
export class ModeracionService {
  private readonly api = inject(ModeracionRepository);
  private readonly auth = inject(AuthService);
  private readonly foro = inject(ForoService);

  /** Temas y comentarios en cualquier estado, de lo más nuevo a lo más antiguo, con el motivo del baneo. */
  async publicaciones(): Promise<PublicacionModerable[]> {
    this.exigirModerador();
    const [temas, comentarios, historial] = await Promise.all([
      this.api.publicaciones('TEMA'),
      this.api.publicaciones('COMENTARIO'),
      this.api.historial(),
    ]);
    return [...temas, ...comentarios]
      .map((p) => ({ ...p, motivo: p.estado === 'BANEADO' ? ultimoMotivo(historial, p.tipo, p.id) : null }))
      .sort((a, b) => b.fecha.localeCompare(a.fecha));
  }

  /** Historial completo (lo más reciente primero) con el título o el comienzo de cada publicación. */
  async historial(): Promise<RegistroVista[]> {
    this.exigirModerador();
    const [historial, temas, comentarios] = await Promise.all([
      this.api.historial(),
      this.api.publicaciones('TEMA'),
      this.api.publicaciones('COMENTARIO'),
    ]);
    return historial.map((r) => {
      const publicacion = (r.tipo === 'TEMA' ? temas : comentarios).find((p) => p.id === r.publicacionId);
      let referencia = 'Publicación eliminada';
      if (publicacion) referencia = r.tipo === 'TEMA' ? publicacion.titulo : recortar(publicacion.contenido, 60);
      return { ...r, referencia };
    });
  }

  async resumen(): Promise<ResumenModeracion> {
    this.exigirModerador();
    return this.api.resumen();
  }

  /**
   * Motivo del último baneo de una publicación. El historial es solo para la moderación:
   * para el resto de los usuarios devuelve null sin consultar.
   */
  async ultimoMotivo(tipo: TipoPublicacion, id: number): Promise<string | null> {
    if (!this.auth.puedeModerar()) return null;
    return ultimoMotivo(await this.api.historial({ tipo, publicacionId: id }), tipo, id);
  }

  async banear(tipo: TipoPublicacion, id: number, motivo: string): Promise<void> {
    this.exigirModerador();
    const texto = motivo.trim();
    if (texto.length < 10) {
      throw new ErrorForo('Explica el motivo del baneo con al menos 10 caracteres.');
    }
    await this.api.banear(tipo, id, texto);
    this.foro.notificarCambio();
  }

  async restaurar(tipo: TipoPublicacion, id: number, motivo = ''): Promise<void> {
    this.exigirModerador();
    await this.api.restaurar(tipo, id, motivo.trim() || 'Restaurado tras la revisión.');
    this.foro.notificarCambio();
  }

  private exigirModerador(): void {
    this.auth.exigirSesion();
    if (!this.auth.puedeModerar()) {
      throw new ErrorForo('Solo moderadores y administradores pueden hacer esto.');
    }
  }
}

function ultimoMotivo(historial: RegistroModeracion[], tipo: TipoPublicacion, id: number): string | null {
  const baneos = historial
    .filter((r) => r.tipo === tipo && r.publicacionId === id && r.accion === 'BANEAR')
    .sort((a, b) => b.fecha.localeCompare(a.fecha));
  return baneos[0]?.motivo ?? null;
}

function recortar(texto: string, largo: number): string {
  return texto.length > largo ? `${texto.slice(0, largo)}…` : texto;
}
