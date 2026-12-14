-- =====================================================================
--  Sistema de Foros en Línea - Desarrollo Full Stack III (DSY2205)
--  Paso 3 (solo para una base que ya existía): columnas nuevas de la Sumativa 3.
--
--  El FrontEnd ahora guarda en Oracle, a través de los microservicios:
--    FORO_USUARIO.BIOGRAFIA y FORO_USUARIO.COLOR     (perfil y avatar, ms-usuarios)
--    FORO_CATEGORIA.ICONO y FORO_CATEGORIA.COLOR     (apariencia de la categoría, ms-foro)
--
--  02_script_foro.sql ya crea estas columnas. Este script sirve para agregarlas a
--  una base cargada antes, SIN borrar los datos. Se puede ejecutar más de una vez.
--  Ejecutar conectado como el usuario FORO.
-- =====================================================================

SET DEFINE OFF;

DECLARE
  PROCEDURE agregar(tabla VARCHAR2, columna VARCHAR2, tipo VARCHAR2) IS
    existe NUMBER;
  BEGIN
    SELECT COUNT(*) INTO existe FROM user_tab_columns
     WHERE table_name = tabla AND column_name = columna;
    IF existe = 0 THEN
      EXECUTE IMMEDIATE 'ALTER TABLE ' || tabla || ' ADD (' || columna || ' ' || tipo || ')';
    END IF;
  END;
BEGIN
  agregar('FORO_USUARIO',   'BIOGRAFIA', 'VARCHAR2(200)');
  agregar('FORO_USUARIO',   'COLOR',     'VARCHAR2(7)');
  agregar('FORO_CATEGORIA', 'ICONO',     'VARCHAR2(40)');
  agregar('FORO_CATEGORIA', 'COLOR',     'VARCHAR2(7)');
END;
/

-- Valores para los datos de prueba (solo donde todavía no hay uno)
UPDATE FORO_USUARIO SET BIOGRAFIA = 'Cuenta de administración de Tertulia.', COLOR = '#14213d' WHERE EMAIL = 'admin@foro.cl' AND COLOR IS NULL;
UPDATE FORO_USUARIO SET BIOGRAFIA = 'Moderadora. Si algo no cumple las normas, avísame.', COLOR = '#0f766e' WHERE EMAIL = 'moderador@foro.cl' AND COLOR IS NULL;
UPDATE FORO_USUARIO SET BIOGRAFIA = 'Desarrollador backend, corredor aficionado.', COLOR = '#b45309' WHERE EMAIL = 'diego@foro.cl' AND COLOR IS NULL;
UPDATE FORO_USUARIO SET BIOGRAFIA = 'Estudiante de informática. Guitarra y juegos cooperativos.', COLOR = '#9d174d' WHERE EMAIL = 'valentina@foro.cl' AND COLOR IS NULL;
UPDATE FORO_USUARIO SET COLOR = '#7c3aed' WHERE EMAIL = 'matias@foro.cl' AND COLOR IS NULL;

UPDATE FORO_CATEGORIA SET ICONO = 'bi-code-slash',        COLOR = '#1d4ed8' WHERE NOMBRE = 'Programación' AND ICONO IS NULL;
UPDATE FORO_CATEGORIA SET ICONO = 'bi-controller',        COLOR = '#7c3aed' WHERE NOMBRE = 'Videojuegos' AND ICONO IS NULL;
UPDATE FORO_CATEGORIA SET ICONO = 'bi-film',              COLOR = '#be123c' WHERE NOMBRE = 'Cine y Series' AND ICONO IS NULL;
UPDATE FORO_CATEGORIA SET ICONO = 'bi-trophy',            COLOR = '#15803d' WHERE NOMBRE = 'Deportes' AND ICONO IS NULL;
UPDATE FORO_CATEGORIA SET ICONO = 'bi-music-note-beamed', COLOR = '#c2410c' WHERE NOMBRE = 'Música' AND ICONO IS NULL;
UPDATE FORO_CATEGORIA SET ICONO = 'bi-cpu',               COLOR = '#0f766e' WHERE NOMBRE = 'Tecnología y Hardware' AND ICONO IS NULL;

COMMIT;
