import { ErrorForo } from '../../core/models/modelos';
import { InterfazService } from '../../core/services/interfaz.service';
import { MODERADOR, PUBLICACION_TEMA as PUBLICACION } from '../../../testing/datos';

const PUBLICACION_TEMA = { ...PUBLICACION, motivo: null };
import { Simulados, crearPagina, estable, texto } from '../../../testing/simulados';
import { Moderacion } from './moderacion';

describe('Moderacion', () => {
  async function abrir(antes?: (s: Simulados) => void) {
    const pagina = await crearPagina(Moderacion, { usuario: MODERADOR, antes });
    await estable(pagina.fixture);
    const interfaz = pagina.fixture.componentRef.injector.get(InterfazService);
    return { ...pagina, interfaz, error: spyOn(interfaz, 'error'), exito: spyOn(interfaz, 'exito') };
  }

  it('muestra el resumen, las publicaciones y el historial', async () => {
    const { fixture, componente } = await abrir();
    expect(componente['publicaciones']().length).toBe(2);
    expect(texto(fixture)).toContain('Publicidad no solicitada');
    componente['pestana'].set('historial');
    fixture.detectChanges();
    expect(texto(fixture)).toContain('Spam');
  });

  it('filtra por tipo, estado y texto (sin importar tildes)', async () => {
    const { fixture, componente } = await abrir();
    componente['tipo'].set('TEMA');
    expect(componente['publicaciones']().map((p) => p.id)).toEqual([10]);
    componente['tipo'].set('');
    componente['estado'].set('BANEADO');
    expect(componente['publicaciones']().map((p) => p.id)).toEqual([101]);
    componente['estado'].set('');
    componente['texto'].set('DIEGO');
    expect(componente['publicaciones']().map((p) => p.id)).toEqual([10]);
    componente['texto'].set('microservícios');
    expect(componente['publicaciones']().length).toBe(1);
    componente['texto'].set('quarkus');
    expect(componente['publicaciones']().length).toBe(2);
    componente['texto'].set('nada que coincida');
    fixture.detectChanges();
    expect(componente['publicaciones']().length).toBe(0);

    componente['quitarFiltros']();
    expect(componente['publicaciones']().length).toBe(2);
  });

  it('valor lee el campo que cambió', async () => {
    const { componente } = await abrir();
    const campo = document.createElement('input');
    campo.value = 'abc';
    expect(componente['valor']({ target: campo } as unknown as Event)).toBe('abc');
  });

  it('banear pide el motivo', async () => {
    const { componente, s, interfaz, exito, error } = await abrir();
    const confirmar = spyOn(interfaz, 'confirmar').and.resolveTo(null);
    await componente['banear'](PUBLICACION_TEMA);
    expect(s.moderacion.banear).not.toHaveBeenCalled();

    confirmar.and.resolveTo('Fuera de las normas');
    await componente['banear'](PUBLICACION_TEMA);
    expect(s.moderacion.banear).toHaveBeenCalledWith('TEMA', 10, 'Fuera de las normas');
    expect(exito).toHaveBeenCalled();

    s.moderacion.banear.and.rejectWith(new ErrorForo('Ya estaba baneada.'));
    await componente['banear']({ ...PUBLICACION_TEMA, tipo: 'COMENTARIO' });
    expect(error).toHaveBeenCalledWith('Ya estaba baneada.');
    expect(componente['enviando']()).toBeFalse();
  });

  it('restaurar pide confirmación', async () => {
    const { componente, s, interfaz, exito, error } = await abrir();
    const confirmar = spyOn(interfaz, 'confirmar').and.resolveTo(null);
    await componente['restaurar'](PUBLICACION_TEMA);
    expect(s.moderacion.restaurar).not.toHaveBeenCalled();

    confirmar.and.resolveTo('');
    await componente['restaurar'](PUBLICACION_TEMA);
    expect(s.moderacion.restaurar).toHaveBeenCalledWith('TEMA', 10);
    expect(exito).toHaveBeenCalledWith('Publicación restaurada.');

    s.moderacion.restaurar.and.rejectWith(new ErrorForo('No se pudo.'));
    await componente['restaurar'](PUBLICACION_TEMA);
    expect(error).toHaveBeenCalledWith('No se pudo.');
  });

  it('si ms-moderacion no responde, cada sección muestra el error', async () => {
    const caido = new ErrorForo('No se pudo conectar con ms-moderacion.');
    const { fixture, componente } = await abrir((s) => {
      s.moderacion.resumen.and.rejectWith(caido);
      s.moderacion.publicaciones.and.rejectWith(caido);
      s.moderacion.historial.and.rejectWith(caido);
    });
    expect(componente['publicaciones']()).toEqual([]);
    expect(texto(fixture)).toContain('No se pudo conectar con ms-moderacion.');
    componente['pestana'].set('historial');
    fixture.detectChanges();
    expect(texto(fixture)).toContain('No se pudo conectar con ms-moderacion.');
  });

  it('historial vacío', async () => {
    const { fixture, componente } = await abrir((s) => s.moderacion.historial.and.resolveTo([]));
    componente['pestana'].set('historial');
    fixture.detectChanges();
    expect(texto(fixture)).toContain('Todavía no hay acciones de moderación.');
  });
});
