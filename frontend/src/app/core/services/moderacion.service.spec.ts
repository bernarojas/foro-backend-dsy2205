import { TestBed } from '@angular/core/testing';
import {
  DIEGO,
  MODERADOR,
  PUBLICACION_COMENTARIO,
  PUBLICACION_TEMA,
  REGISTRO_BANEO,
  RESUMEN_MODERACION,
  sesionDe,
} from '../../../testing/datos';
import { SesionStore } from '../api/sesion.store';
import { ErrorForo } from '../models/modelos';
import { ModeracionRepository } from '../repositories/moderacion.repository';
import { ForoService } from './foro.service';
import { ModeracionService } from './moderacion.service';

describe('ModeracionService', () => {
  let moderacion: ModeracionService;
  let sesion: SesionStore;
  let api: jasmine.SpyObj<ModeracionRepository>;
  let foro: jasmine.SpyObj<ForoService>;

  beforeEach(() => {
    localStorage.removeItem('tertulia.v2.sesion');
    api = jasmine.createSpyObj<ModeracionRepository>('ModeracionRepository', [
      'publicaciones',
      'historial',
      'resumen',
      'banear',
      'restaurar',
    ]);
    foro = jasmine.createSpyObj<ForoService>('ForoService', ['notificarCambio']);
    api.publicaciones.withArgs('TEMA').and.resolveTo([PUBLICACION_TEMA]);
    api.publicaciones.withArgs('COMENTARIO').and.resolveTo([PUBLICACION_COMENTARIO]);
    api.historial.and.resolveTo([
      { ...REGISTRO_BANEO, id: 1, motivo: 'Primer baneo', fecha: '2026-10-03T08:00:00' },
      REGISTRO_BANEO,
      { ...REGISTRO_BANEO, id: 3, tipo: 'TEMA', publicacionId: 10, accion: 'RESTAURAR' },
      { ...REGISTRO_BANEO, id: 4, tipo: 'TEMA', publicacionId: 77 },
    ]);
    TestBed.configureTestingModule({
      providers: [
        { provide: ModeracionRepository, useValue: api },
        { provide: ForoService, useValue: foro },
      ],
    });
    moderacion = TestBed.inject(ModeracionService);
    sesion = TestBed.inject(SesionStore);
  });

  afterEach(() => sesion.limpiar());

  describe('sin permisos', () => {
    it('sin sesión o con rol USUARIO no puede moderar', async () => {
      await expectAsync(moderacion.publicaciones()).toBeRejectedWithError(ErrorForo, /iniciar sesión/);
      sesion.guardar(sesionDe(DIEGO));
      await expectAsync(moderacion.resumen()).toBeRejectedWithError(ErrorForo, /moderadores y administradores/);
      await expectAsync(moderacion.historial()).toBeRejectedWithError(ErrorForo);
      expect(api.resumen).not.toHaveBeenCalled();
    });

    it('ultimoMotivo devuelve null sin consultar el historial', async () => {
      sesion.guardar(sesionDe(DIEGO));
      expect(await moderacion.ultimoMotivo('TEMA', 10)).toBeNull();
      expect(api.historial).not.toHaveBeenCalled();
    });
  });

  describe('como moderador', () => {
    beforeEach(() => sesion.guardar(sesionDe(MODERADOR)));

    it('publicaciones junta temas y comentarios, lo más nuevo primero, con el motivo del baneo', async () => {
      const lista = await moderacion.publicaciones();
      expect(lista.map((p) => p.tipo)).toEqual(['COMENTARIO', 'TEMA']);
      expect(lista[0].motivo).toBe('Publicidad no solicitada'); // el baneo más reciente
      expect(lista[1].motivo).toBeNull();
    });

    it('historial agrega una referencia legible a cada publicación', async () => {
      api.publicaciones.withArgs('COMENTARIO').and.resolveTo([{ ...PUBLICACION_COMENTARIO, contenido: 'x'.repeat(70) }]);
      const historial = await moderacion.historial();
      expect(historial[1].referencia).toBe('x'.repeat(60) + '…');
      expect(historial[2].referencia).toBe('¿Spring Boot o Quarkus?');
      expect(historial[3].referencia).toBe('Publicación eliminada');

      api.publicaciones.withArgs('COMENTARIO').and.resolveTo([PUBLICACION_COMENTARIO]);
      expect((await moderacion.historial())[1].referencia).toBe('Spam');
    });

    it('resumen y ultimoMotivo', async () => {
      api.resumen.and.resolveTo(RESUMEN_MODERACION);
      expect((await moderacion.resumen()).acciones).toBe(2);
      expect(await moderacion.ultimoMotivo('COMENTARIO', 101)).toBe('Publicidad no solicitada');
      expect(await moderacion.ultimoMotivo('COMENTARIO', 555)).toBeNull();
    });

    it('banear exige un motivo de al menos 10 caracteres', async () => {
      await expectAsync(moderacion.banear('TEMA', 10, ' corto ')).toBeRejectedWithError(ErrorForo, /al menos 10/);
      api.banear.and.resolveTo();
      await moderacion.banear('TEMA', 10, '  Spam evidente  ');
      expect(api.banear).toHaveBeenCalledWith('TEMA', 10, 'Spam evidente');
      expect(foro.notificarCambio).toHaveBeenCalled();
    });

    it('restaurar usa un motivo por defecto', async () => {
      api.restaurar.and.resolveTo();
      await moderacion.restaurar('COMENTARIO', 101);
      expect(api.restaurar).toHaveBeenCalledWith('COMENTARIO', 101, 'Restaurado tras la revisión.');
      await moderacion.restaurar('TEMA', 10, ' Revisado ');
      expect(api.restaurar).toHaveBeenCalledWith('TEMA', 10, 'Revisado');
      expect(foro.notificarCambio).toHaveBeenCalledTimes(2);
    });
  });
});
