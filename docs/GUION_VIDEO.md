# Guion para la presentación final en Kaltura (máximo 10 minutos)

Sumativa 3, "Presentando el desarrollo Full Stack Final" (Semana 8). El video dura **como máximo 10
minutos** y muestra todo **en tiempo real y de forma local**. Según la pauta, debe cubrir:

- **Pruebas unitarias**: la ejecución de las pruebas de Angular con Karma.
- **Cobertura en SonarQube**: al menos un 80 %, con SonarQube **instalado en el equipo, no en Docker**.
- **Funcionamiento y comunicación** del FrontEnd con el BackEnd, en el equipo.
- **Características, diseño y funcionalidades** de todas las opciones del FrontEnd y del BackEnd.
- **Patrones de diseño y arquetipo**.

Este es el guion de la entrega final. El de la Semana 5 (Docker con Oracle Cloud) sigue en el
historial de git.

## Antes de grabar

- [ ] **SonarQube local** iniciado. En una terminal de PowerShell:

  ```powershell
  $env:SONAR_JAVA_PATH = 'C:\sonarqube\jdk-21.0.13.1+2\bin\java.exe'
  & 'C:\sonarqube\sonarqube-26.12.0.136340\bin\windows-x86-64\StartSonar.bat'
  ```

  Esperar a que http://localhost:9000 muestre la página de inicio de sesión. Después, entrar con
  `admin` y dejar abierto el proyecto **Tertulia - FrontEnd Angular**.
- [ ] **Aplicación local**: Docker Desktop abierto y, desde la raíz del repositorio, levantar Oracle
      Free, los tres microservicios y el FrontEnd en el equipo:

  ```bash
  docker compose --profile apps up -d --build
  docker compose ps
  ```

  Los cinco contenedores tienen que quedar arriba. Los microservicios tardan entre 15 y 40 segundos.
- [ ] El FrontEnd en http://localhost:8084, sin sesión iniciada.
- [ ] **Postman** con la colección `postman/Foro-DSY2205.postman_collection.json` importada.
- [ ] **El IDE** abierto en el repositorio, con estas pestañas: `frontend/karma.conf.js`,
      `frontend/sonar-project.properties`, un `*.spec.ts` (por ejemplo,
      `frontend/src/app/core/services/foro.service.spec.ts`), `frontend/src/app/core/repositories/`
      y `arquetipo/`.
- [ ] **Una terminal** en `frontend/`, para ejecutar las pruebas en vivo.
- [ ] **El repositorio en GitHub** abierto en el navegador.
- [ ] **F12 → modo dispositivo** listo para cambiar el tamaño de pantalla.
- [ ] El token de SonarQube y las claves fuera de cámara. En la terminal, el token se define con
      `$env:SONAR_TOKEN` antes de grabar, para que no aparezca en el video.

## Guion

| Tiempo | Qué mostrar | Qué decir |
|---|---|---|
| 0:00 a 0:30 | README en GitHub | Presentarse y el caso: Sistema de Foros en Línea, **Tertulia**. FrontEnd en Angular 22, tres microservicios Spring Boot y base Oracle. Todo corre en el equipo, y en esta entrega se suman las pruebas unitarias del FrontEnd y el análisis con SonarQube. |
| 0:30 a 1:00 | Terminal: `docker compose ps` · Docker Desktop | **Ejecución local**: Oracle Free, `ms-usuarios` (8081), `ms-foro` (8082), `ms-moderacion` (8083) y el FrontEnd (8084), todo en este equipo. |
| 1:00 a 2:15 | IDE: `karma.conf.js` y un `*.spec.ts` · Terminal: `npm run test:ci` | **Pruebas unitarias con Karma y Jasmine**: hay 236, en un archivo `.spec.ts` junto a cada parte: validaciones, interceptores, guardas, repositorios (con `HttpTestingController`, sin llamar al BackEnd), servicios y todas las pantallas. `karma.conf.js` exige un 80 % de cobertura o el comando falla. Ejecutarlas en vivo y mostrar **236 SUCCESS** y el resumen: 99,92 % de sentencias, 96,21 % de ramas, 100 % de funciones y 100 % de líneas. |
| 2:15 a 3:15 | Navegador: http://localhost:9000 (SonarQube) · IDE: `sonar-project.properties` | **SonarQube instalado en el equipo, no en Docker**: corre desde `C:\sonarqube` en el puerto 9000. `npm run sonar` envía el código y el `lcov.info` de Karma. En el panel: **quality gate aprobado**, **98,9 % de cobertura**, 0 bugs, 0 vulnerabilidades, 0 *code smells* y 0 % de duplicación. En **Activity**: el primer análisis encontró 14 problemas (navegaciones sin `void` y cargas dentro de constructores), se corrigieron y el segundo quedó en 0. Mostrar **Measures → Coverage** por archivo. |
| 3:15 a 4:00 | FrontEnd como administrador: **Conexión con el BackEnd** | **Comunicación FrontEnd → BackEnd → Oracle**: los tres microservicios en línea con datos de la base, una consulta pública y otra con token a cada uno. El registro de peticiones HTTP, con su código y su tiempo. El proxy reenvía `/servicios/...` a cada microservicio y el interceptor agrega el token JWT. |
| 4:00 a 4:40 | FrontEnd sin sesión: portada, una categoría, buscar, abrir un tema · F12: celular, tablet, escritorio | **Diseño**: nombre, logo, colores e ilustraciones propias. Búsqueda por texto, categoría y autor. **Tres tamaños** con la grilla de 12 columnas: 1, 2 y 3 columnas de categorías, menú desplegable y tablas apiladas en celular. |
| 4:40 a 5:20 | Registro y Recuperar contraseña | **Validaciones**: campos vacíos, correo mal escrito y los 7 requisitos de la contraseña marcándose mientras se escribe. Crear la cuenta (`POST /usuarios` en ms-usuarios). Recuperar contraseña: correo, código y contraseña nueva. |
| 5:20 a 6:05 | Ingresar como Usuario (botón de prueba) | **Rol USUARIO**: publicar un tema y comentar (ms-foro), modificar y eliminar lo propio. **Perfil**: cambiar nombre, color y contraseña. **Mis publicaciones**. |
| 6:05 a 6:40 | Ingresar como Moderador | **Rol MODERADOR**: el menú cambia. Banear un comentario con motivo obligatorio (ms-moderacion), panel de moderación, restaurar e historial. Al intentar entrar a `/admin/usuarios`, no tiene permiso. |
| 6:40 a 7:15 | Ingresar como Administrador | **Rol ADMINISTRADOR**: usuarios (crear, cambiar rol, bloquear) y categorías (crear una con ícono y color). No se puede quitar al último administrador. |
| 7:15 a 8:05 | IDE: `frontend/src/app/core` y `arquetipo/` | **Patrones**. En el FrontEnd: Repository (uno por microservicio), servicios Singleton como fachada, signals (Observer), interceptores y MVVM en las pantallas. En el BackEnd: capas Controller → Service → Repository con DTO y Strategy en la moderación. **Arquetipo Maven**: las capas comunes, `mvn install` y cómo se generó `ms-moderacion` con `mvn archetype:generate`. |
| 8:05 a 9:25 | Postman, carpetas 0, 2, 4 y 6 | **BackEnd con Postman**: login (token y rol), crear un usuario, publicar un tema con el token de un usuario y comentarlo. Un USUARIO intenta banear y recibe 403; el moderador banea con motivo y el tema deja de verse en ms-foro (404); restaurar. Volver al FrontEnd y mostrar que los cambios se ven ahí: los dos lados usan la misma base. |
| 9:25 a 10:00 | GitHub: ramas, commits y etiquetas | **Git**: `main`, `develop` y una rama `feature/*` por funcionalidad, incluidas `feature/pruebas-sonarqube` y `feature/correcciones-sonarqube`, unidas con merge. Cierre: cobertura sobre el 80 %, quality gate aprobado y todo funcionando en local. |

Si el tiempo queda justo, la parte de Postman puede reemplazarse por el **Runner** de la colección
completa (93 solicitudes) y mostrar solo el resumen.

## Frases útiles

- "Las pruebas no llaman a los microservicios: los repositorios se prueban con `HttpTestingController`, que simula las respuestas HTTP, y las pantallas con servicios simulados."
- "Karma mide la cobertura y SonarQube la lee desde `lcov.info`; si baja del 80 %, `npm run test:ci` falla."
- "SonarQube está instalado en `C:\sonarqube`, con su propio Java: no usa Docker."
- "Las pruebas encontraron dos errores reales: el registro de peticiones no marcaba las que llevaban token, y dos pantallas se caían si un microservicio fallaba. Los dos quedaron corregidos."
- "El FrontEnd no guarda datos propios: cada pantalla lee y escribe a través de los tres microservicios."
- "Los tres microservicios validan el mismo token; ninguno necesita llamar a otro."
- "El microservicio de moderación nació del arquetipo: por eso tiene las mismas capas, la misma seguridad y el mismo formato de errores que los otros dos."
