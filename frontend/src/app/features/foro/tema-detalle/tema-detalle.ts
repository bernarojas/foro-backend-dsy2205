import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, numberAttribute, resource, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { mensajeDe } from '../../../core/models/modelos';
import { AuthService } from '../../../core/services/auth.service';
import { ComentarioVista, ForoService } from '../../../core/services/foro.service';
import { InterfazService } from '../../../core/services/interfaz.service';
import { ModeracionService } from '../../../core/services/moderacion.service';
import { UsuarioService } from '../../../core/services/usuario.service';
import { largo, mensajeDeError, obligatorio } from '../../../core/validators/validadores';
import { Avatar, Cargando, ErrorCarga, EtiquetaRol, HaceCuantoPipe } from '../../../shared/compartidos';

const LARGO_MAXIMO = 2000;

/** Un tema con sus comentarios: comentar, modificar, eliminar y (según el rol) banear o restaurar. */
@Component({
  selector: 'app-tema-detalle',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, Avatar, EtiquetaRol, HaceCuantoPipe, Cargando, ErrorCarga],
  templateUrl: './tema-detalle.html',
})
export class TemaDetalle {
  protected readonly foro = inject(ForoService);
  protected readonly auth = inject(AuthService);
  private readonly moderacion = inject(ModeracionService);
  private readonly usuarios = inject(UsuarioService);
  private readonly interfaz = inject(InterfazService);
  private readonly router = inject(Router);

  /** Viene de la ruta /temas/:id */
  readonly id = input.required({ transform: numberAttribute });

  protected readonly largoMaximo = LARGO_MAXIMO;

  /** GET /api/temas/{id} (ms-foro): el tema con sus comentarios. null si no existe o no se puede ver. */
  protected readonly detalle = resource({
    params: () => ({ id: this.id(), cambios: this.foro.cambios(), usuario: this.auth.usuario()?.id }),
    loader: ({ params }) => this.foro.tema(params.id),
  });

  protected readonly tema = computed(() => (this.detalle.hasValue() ? this.detalle.value() : null));
  protected readonly comentarios = computed(() => this.tema()?.listaComentarios ?? []);

  /** Perfil público del autor (GET /api/usuarios/perfiles en ms-usuarios). */
  protected readonly autor = resource({
    params: () => this.tema()?.autorId,
    loader: async ({ params }) => (await this.usuarios.perfiles([params])).get(params) ?? null,
  });

  /** Cuántos temas publicados tiene el autor y otros temas de la misma categoría (ms-foro). */
  protected readonly lateral = resource({
    params: () => {
      const tema = this.tema();
      return tema ? { autorId: tema.autorId, categoriaId: tema.categoriaId, id: tema.id } : undefined;
    },
    loader: async ({ params }) => {
      const [delAutor, deLaCategoria] = await Promise.all([
        this.foro.buscar({ autorId: params.autorId }),
        this.foro.buscar({ categoriaId: params.categoriaId, orden: 'actividad' }),
      ]);
      return {
        temasDelAutor: delAutor.length,
        relacionados: deLaCategoria.filter((t) => t.id !== params.id).slice(0, 4),
      };
    },
  });

  /** Motivo del baneo: el historial de ms-moderacion solo lo puede leer la moderación. */
  protected readonly motivos = resource({
    params: () => {
      const tema = this.tema();
      if (!tema || !this.auth.puedeModerar()) return undefined;
      const baneados = tema.listaComentarios.filter((c) => c.estado === 'BANEADO').map((c) => c.id);
      return { tema: tema.estado === 'BANEADO' ? tema.id : null, comentarios: baneados };
    },
    loader: async ({ params }) => {
      const motivos = new Map<string, string | null>();
      if (params.tema !== null) motivos.set(`TEMA-${params.tema}`, await this.moderacion.ultimoMotivo('TEMA', params.tema));
      for (const id of params.comentarios) {
        motivos.set(`COMENTARIO-${id}`, await this.moderacion.ultimoMotivo('COMENTARIO', id));
      }
      return motivos;
    },
  });

  /** Comentario nuevo */
  protected readonly nuevo = new FormControl('', { nonNullable: true, validators: [obligatorio, largo(2, LARGO_MAXIMO)] });
  /** Comentario que se está modificando */
  protected readonly edicion = new FormControl('', { nonNullable: true, validators: [obligatorio, largo(2, LARGO_MAXIMO)] });
  protected readonly editando = signal<number | null>(null);
  /** Hay una petición en curso: los botones se desactivan para no enviarla dos veces. */
  protected readonly enviando = signal(false);

  protected error(control: FormControl<string>): string | null {
    return mensajeDeError(control);
  }

  protected motivoDe(tipo: 'TEMA' | 'COMENTARIO', id: number): string | null {
    return this.motivos.hasValue() ? (this.motivos.value().get(`${tipo}-${id}`) ?? null) : null;
  }

  // ---------------------------------------------------------------- Comentarios

  protected async comentar(): Promise<void> {
    if (this.nuevo.invalid) {
      this.nuevo.markAsTouched();
      return;
    }
    const hecho = await this.intentar(() => this.foro.comentar(this.id(), this.nuevo.value), 'Tu comentario quedó publicado.');
    if (hecho) this.nuevo.reset();
  }

  protected empezarEdicion(comentario: ComentarioVista): void {
    this.edicion.reset(comentario.contenido);
    this.editando.set(comentario.id);
  }

  protected cancelarEdicion(): void {
    this.editando.set(null);
  }

  protected async guardarEdicion(): Promise<void> {
    const id = this.editando();
    if (id === null) return;
    if (this.edicion.invalid) {
      this.edicion.markAsTouched();
      return;
    }
    const hecho = await this.intentar(() => this.foro.modificarComentario(id, this.edicion.value), 'Comentario modificado.');
    if (hecho) this.editando.set(null);
  }

  protected async eliminarComentario(comentario: ComentarioVista): Promise<void> {
    const respuesta = await this.interfaz.confirmar({
      titulo: 'Eliminar comentario',
      mensaje: `Se eliminará el comentario de ${comentario.autorNombre}. Esta acción no se puede deshacer.`,
      textoConfirmar: 'Eliminar',
      peligro: true,
    });
    if (respuesta === null) return;
    await this.intentar(() => this.foro.eliminarComentario(comentario.id), 'Comentario eliminado.');
  }

  protected async banearComentario(comentario: ComentarioVista): Promise<void> {
    const motivo = await this.pedirMotivo('Banear comentario', `El comentario de ${comentario.autorNombre} dejará de verse en el foro.`);
    if (motivo === null) return;
    await this.intentar(
      () => this.moderacion.banear('COMENTARIO', comentario.id, motivo),
      'Comentario baneado. Quedó registrado en el historial.',
    );
  }

  protected async restaurarComentario(comentario: ComentarioVista): Promise<void> {
    await this.intentar(() => this.moderacion.restaurar('COMENTARIO', comentario.id), 'Comentario restaurado.');
  }

  // ---------------------------------------------------------------- Tema

  protected async eliminarTema(): Promise<void> {
    const tema = this.tema();
    if (!tema) return;
    const respuesta = await this.interfaz.confirmar({
      titulo: 'Eliminar tema',
      mensaje: `Se eliminará "${tema.titulo}" junto con sus ${tema.comentarios} respuestas. Esta acción no se puede deshacer.`,
      textoConfirmar: 'Eliminar tema',
      peligro: true,
    });
    if (respuesta === null) return;
    const hecho = await this.intentar(() => this.foro.eliminarTema(tema.id), 'Tema eliminado.');
    if (hecho) void this.router.navigate(['/categorias', tema.categoriaId]);
  }

  protected async banearTema(): Promise<void> {
    const tema = this.tema();
    if (!tema) return;
    const motivo = await this.pedirMotivo('Banear tema', `"${tema.titulo}" dejará de verse en el foro y no se podrá comentar.`);
    if (motivo === null) return;
    await this.intentar(() => this.moderacion.banear('TEMA', tema.id, motivo), 'Tema baneado. Quedó registrado en el historial.');
  }

  protected async restaurarTema(): Promise<void> {
    await this.intentar(() => this.moderacion.restaurar('TEMA', this.id()), 'Tema restaurado: vuelve a verse en el foro.');
  }

  // ---------------------------------------------------------------- Apoyo

  private pedirMotivo(titulo: string, mensaje: string): Promise<string | null> {
    return this.interfaz.confirmar({
      titulo,
      mensaje,
      textoConfirmar: 'Banear',
      peligro: true,
      campo: {
        etiqueta: 'Motivo (queda en el historial de moderación)',
        tipo: 'texto',
        minimo: 10,
        maximo: 300,
        ayuda: 'Indica qué norma del foro incumple. Entre 10 y 300 caracteres.',
      },
    });
  }

  /** Ejecuta la acción contra el microservicio y muestra el resultado. Devuelve si salió bien. */
  private async intentar(accion: () => Promise<unknown>, mensajeExito: string): Promise<boolean> {
    this.enviando.set(true);
    try {
      await accion();
      this.interfaz.exito(mensajeExito);
      return true;
    } catch (e) {
      this.interfaz.error(mensajeDe(e));
      return false;
    } finally {
      this.enviando.set(false);
    }
  }
}
