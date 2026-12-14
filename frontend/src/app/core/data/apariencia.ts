/**
 * Valores fijos de la interfaz. Los datos del foro (usuarios, categorías, temas,
 * comentarios y moderación) ya no viven aquí: se piden a los microservicios.
 */

/** Clave de las cuentas de prueba que crea database/02_script_foro.sql. */
export const CLAVE_DE_PRUEBA = 'Duoc2026!';

/** Colores disponibles para el avatar y para las categorías (los mismos que acepta el BackEnd). */
export const COLORES_AVATAR = ['#14213d', '#1d4ed8', '#0f766e', '#15803d', '#b45309', '#be123c', '#9d174d', '#7c3aed'];

/** Color de una cuenta que ya no existe o que todavía no se ha consultado. */
export const COLOR_SIN_CUENTA = '#8a8f9c';

/** Íconos que el administrador puede elegir para una categoría. */
export const ICONOS_CATEGORIA = [
  'bi-code-slash', 'bi-controller', 'bi-film', 'bi-trophy', 'bi-music-note-beamed', 'bi-cpu',
  'bi-book', 'bi-camera', 'bi-airplane', 'bi-cup-hot', 'bi-palette', 'bi-heart-pulse',
  'bi-briefcase', 'bi-car-front', 'bi-globe-americas', 'bi-chat-dots',
];
