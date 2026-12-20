# Tertulia · Sistema de Foros en Línea

Actividad sumativa **"Presentando el desarrollo Full Stack Final"** (Desarrollo Full Stack III,
DSY2205, Experiencia 3, Semana 8). Continúa las entregas de las Semanas 2 y 5 y agrega las
**pruebas unitarias del FrontEnd con Karma** y su análisis con **SonarQube instalado en el equipo**
(cobertura de 98,9 %, quality gate aprobado y 0 problemas; ver [Pruebas unitarias y SonarQube](#pruebas-unitarias-y-sonarqube)).

Aplicación Full Stack de un foro en línea:

| Parte | Tecnología | Puerto local | Qué hace |
|---|---|---|---|
| `frontend` | Angular 22 + Bootstrap 5 | 8084 | La aplicación web **Tertulia**: todas las pantallas y validaciones; lee y guarda toda su información a través de los tres microservicios |
| `ms-usuarios` | Spring Boot 3.3 | 8081 | Control de usuarios (crear, modificar, eliminar), roles e **inicio de sesión** |
| `ms-foro` | Spring Boot 3.3 | 8082 | **Búsqueda, visualización, publicación y comentarios** de temas, más sus categorías |
| `ms-moderacion` | Spring Boot 3.3 | 8083 | **Gestión de publicaciones y comentarios** por el equipo de moderación: banear, restaurar e historial |
| `arquetipo` | Maven Archetype | | El arquetipo con el que se generan los microservicios |
| `database` | Oracle | 1521 | Script de la base (usuario `FORO`, 6 tablas y datos de prueba) |

**El FrontEnd maneja toda su información a través de las APIs**: cada pantalla llama por HTTP a
`ms-usuarios`, `ms-foro` o `ms-moderacion`, que leen y guardan en Oracle. No quedan datos en arreglos.
El BackEnd también se prueba con Postman, y el administrador tiene la pantalla **Conexión con el
BackEnd**, que muestra el estado de cada microservicio y, en vivo, cada petición que hace la aplicación.

```
        Navegador                                Postman
            │                                       │
            ▼                          Authorization: Bearer <token>
   ┌─────────────────┐            ┌────────────┬────────────┬───────────────┐
   │ frontend :8084  │ /servicios │ms-usuarios │  ms-foro   │ ms-moderacion │
   │ Angular + nginx │ ─────────► │   :8081    │   :8082    │     :8083     │
   │ datos: las APIs │  (proxy)   └─────┬──────┴─────┬──────┴───────┬───────┘
   └─────────────────┘                  │ JPA        │ JPA          │ JPA
                                        ▼            ▼              ▼
                                  ┌───────────────────────────────────────┐
                                  │ Oracle · esquema FORO                 │
                                  │ (Oracle Cloud, o Oracle Free local)   │
                                  │ FORO_ROL, FORO_USUARIO      ← usuarios│
                                  │ FORO_CATEGORIA, FORO_TEMA,            │
                                  │ FORO_COMENTARIO             ← foro    │
                                  │ FORO_MODERACION             ← moderac.│
                                  └───────────────────────────────────────┘
```

Los tres microservicios validan el mismo token (JWT) que entrega `ms-usuarios` al iniciar sesión:
ninguno necesita llamar a otro.

---

## Estructura del repositorio

```
foro-backend/
├── frontend/                     # aplicación Angular (Tertulia)
├── arquetipo/                    # arquetipo Maven de los microservicios + cómo usarlo
├── ms-usuarios/                  # microservicio de usuarios e inicio de sesión
├── ms-foro/                      # microservicio del foro
├── ms-moderacion/                # microservicio de moderación (generado con el arquetipo)
├── database/
│   ├── 01_crear_usuario.sql      # crea el usuario/esquema FORO (como SYSTEM o ADMIN)
│   ├── 02_script_foro.sql        # tablas + datos de prueba (como FORO)
│   ├── 03_agregar_perfil_y_apariencia.sql  # agrega biografía/color e ícono/color a una base ya cargada
│   └── cargar_en_oracle_cloud.sh # carga 02_script_foro.sql en Oracle Cloud con Docker y el wallet
├── postman/Foro-DSY2205.postman_collection.json
├── docs/
│   ├── ORACLE_CLOUD.md           # Docker Desktop con la base en Oracle Cloud, paso a paso
│   ├── GUION_VIDEO.md            # guion para la presentación final en Kaltura (máximo 10 min)
│   ├── FLUJO_GIT.md              # cómo se organizó el trabajo en git
│   └── capturas/                 # evidencia de las pruebas unitarias y de SonarQube
├── docker-compose.yml            # todo en Docker: Oracle Free + 3 microservicios + frontend
├── docker-compose.oracle-cloud.yml   # 3 microservicios + frontend contra Oracle Cloud (wallet)
└── .env.example                  # variables de la conexión a Oracle Cloud
```

---

## Cómo ejecutarlo

Todo corre en **Docker Desktop**. Hay dos formas, según dónde esté la base de datos.

### Con la base en Oracle Cloud (la de la entrega)

Requiere crear la base, descargar su wallet en `wallet/` y completar `.env`; los pasos están en
[docs/ORACLE_CLOUD.md](docs/ORACLE_CLOUD.md). Después:

```bash
docker compose -f docker-compose.oracle-cloud.yml up -d --build
```

### Con la base Oracle también en Docker (para desarrollar)

```bash
docker compose --profile apps up -d --build
```

La primera vez Oracle tarda alrededor de un minuto (crea el usuario `FORO` y ejecuta el script).

### Direcciones

Los microservicios quedan listos entre 15 y 40 segundos después de arrancar.

- FrontEnd: http://localhost:8084 (como administrador: menú de la cuenta → **Conexión con el BackEnd**)
- ms-usuarios: http://localhost:8081/api/roles
- ms-foro: http://localhost:8082/api/categorias
- ms-moderacion: http://localhost:8083/api/estado

Si el puerto 8084 está ocupado: `FRONTEND_PORT=8090 docker compose --profile apps up -d`.

Comandos útiles: `docker compose ps` (estado de los contenedores), `docker logs foro-ms-foro`
(registros de un microservicio) y `docker compose --profile apps down` (detener todo).

### Usuarios de prueba

Sirven en el FrontEnd y en el BackEnd. Todos con la clave **`Duoc2026!`**

| Correo | Rol |
|---|---|
| admin@foro.cl | ADMINISTRADOR |
| moderador@foro.cl | MODERADOR |
| diego@foro.cl | USUARIO |
| valentina@foro.cl | USUARIO |
| matias@foro.cl | USUARIO (bloqueado) |

En la pantalla "Ingresar" hay tres botones que rellenan el formulario con una cuenta de cada rol.

---

## FrontEnd (carpeta `frontend/`)

Angular 22 (componentes independientes, signals, formularios reactivos, rutas con carga diferida),
HTML, CSS, Bootstrap 5.3 (grilla de 12 columnas y su JavaScript para los menús) y Bootstrap Icons.

Para trabajar en él sin Docker (Node 22 o superior):

```bash
cd frontend
npm install
npm start          # http://localhost:4200
```

`npm start` usa `proxy.conf.json`: `/servicios/usuarios`, `/servicios/foro` y `/servicios/moderacion` van
a `localhost:8081`, `8082` y `8083`, así que los microservicios deben estar en ejecución (por ejemplo
con `docker compose -f docker-compose.oracle-cloud.yml up -d ms-usuarios ms-foro ms-moderacion`).
Si uno no responde, la pantalla lo dice y ofrece reintentar.

### Pantallas

| Pantalla | Ruta | Quién entra |
|---|---|---|
| Portada: buscador, categorías, actividad reciente, más comentados | `/` | todos |
| Temas de una categoría | `/categorias/:id` | todos |
| Búsqueda por texto, categoría, autor y orden | `/buscar` | todos |
| Tema con sus comentarios | `/temas/:id` | todos |
| Normas del foro | `/normas` | todos |
| **Inicio de sesión** | `/ingresar` | sin sesión |
| **Registro de usuarios** | `/registro` | sin sesión |
| **Recuperar contraseña** (correo → código → contraseña nueva) | `/recuperar` | sin sesión |
| **Modificación de perfil** (datos, contraseña, eliminar cuenta) | `/perfil` | con sesión |
| Mis publicaciones | `/mis-publicaciones` | con sesión |
| Publicar y modificar un tema | `/temas/nuevo`, `/temas/:id/editar` | con sesión |
| Panel de moderación: banear, restaurar, historial | `/moderacion` | MODERADOR, ADMINISTRADOR |
| Usuarios: crear, cambiar rol, bloquear, eliminar | `/admin/usuarios` | ADMINISTRADOR |
| Categorías: crear, modificar, eliminar | `/admin/categorias` | ADMINISTRADOR |
| Conexión con el BackEnd: estado de los 3 microservicios, inicio de sesión real con token y registro de peticiones HTTP | `/admin/servicios` | ADMINISTRADOR |

### Roles y privilegios

| Acción | Visitante | USUARIO | MODERADOR | ADMINISTRADOR |
|---|:-:|:-:|:-:|:-:|
| Leer y buscar temas y comentarios | ✔ | ✔ | ✔ | ✔ |
| Registrarse, iniciar sesión, recuperar contraseña | ✔ | | | |
| Publicar temas y comentar; modificar y eliminar lo propio | | ✔ | ✔ | ✔ |
| Modificar su perfil, cambiar su contraseña, eliminar su cuenta | | ✔ | ✔ | ✔ |
| Banear y restaurar temas y comentarios; ver el historial | | | ✔ | ✔ |
| Eliminar temas y comentarios de otros | | | ✔ | ✔ |
| Administrar cuentas (rol, bloqueo, alta, baja) y categorías | | | | ✔ |

Reglas extra: una cuenta bloqueada no puede iniciar sesión; siempre queda al menos un administrador
activo; un tema baneado solo lo ven su autor y el equipo de moderación, y no acepta comentarios; un
comentario baneado se muestra como "retirado por moderación"; no se puede eliminar una categoría con
temas y el foro mantiene al menos 5 categorías.

### Validaciones

Todos los formularios validan cada campo y muestran el mensaje bajo el campo
(`core/validators/validadores.ts`): obligatorios, largos mínimo y máximo, formato de correo, nombres
solo con letras, correo y nombre de categoría sin repetir, código de 6 dígitos, aceptar las normas.

La **contraseña** tiene 7 validaciones de seguridad, que se van marcando mientras se escribe:
mínimo 8 caracteres, máximo 20, una mayúscula, una minúscula, un número, un carácter especial y
sin espacios. Además debe repetirse igual y, al cambiarla, ser distinta de la anterior.

### Tres tamaños de pantalla

Diseño adaptable sobre la grilla de 12 columnas de Bootstrap:

| Tamaño | Ancho | Ejemplos |
|---|---|---|
| Celular | menos de 768px | una columna, menú desplegable, tablas como tarjetas apiladas |
| Tablet | 768px a 991px | categorías en 2 columnas, formularios en 2 columnas |
| Escritorio | 992px o más | categorías en 3 columnas, contenido 8/12 + lateral 4/12, tablas completas |

### Patrón de diseño del FrontEnd

La aplicación está organizada por capas, con estos patrones:

| Patrón | Dónde | Para qué |
|---|---|---|
| **Repository** | `core/repositories/` | Un repositorio por microservicio (`UsuariosRepository`, `ForoRepository`, `ModeracionRepository`): cada método es un endpoint, hace la petición con `HttpClient`, convierte el JSON en los modelos del FrontEnd y los errores HTTP en un mensaje para la pantalla |
| **Singleton + inyección de dependencias** | `@Injectable({ providedIn: 'root' })` | Una sola instancia de cada repositorio y servicio: toda la aplicación comparte la misma sesión y las mismas categorías |
| **Facade (capa de servicios)** | `core/services/` | `AuthService`, `UsuarioService`, `ForoService` y `ModeracionService` coordinan los repositorios (por ejemplo, un tema de ms-foro con el color de su autor de ms-usuarios) y deciden qué botones mostrar según el rol; las pantallas solo hablan con ellos |
| **Observer** | signals (`signal`, `computed`, `resource`) | Las pantallas se actualizan solas cuando cambia la sesión, y vuelven a pedir los datos después de publicar, moderar o eliminar algo |
| **Interceptor (cadena de responsabilidad)** | `core/api/interceptores.ts` | Agrega el token JWT a cada petición, cierra la sesión si un microservicio responde 401 y anota cada petición para la pantalla "Conexión con el BackEnd" |
| **MVVM** | `features/` | Cada pantalla es un componente: la plantilla HTML es la vista y la clase es su modelo de vista |

```
frontend/src/app/
├── core/
│   ├── models/          # modelos (mismos campos que las tablas de Oracle)
│   ├── api/             # rutas de los microservicios, sesión (token), interceptores y registro de peticiones
│   ├── data/            # colores, íconos y la clave de las cuentas de prueba
│   ├── repositories/    # patrón Repository: las llamadas HTTP a cada microservicio
│   ├── services/        # fachadas que usan las pantallas, permisos por rol
│   ├── guards/          # quién puede entrar a cada ruta
│   └── validators/      # validaciones de los formularios y sus mensajes
├── shared/              # barra de navegación, avisos, diálogo, avatar, lista de temas
└── features/            # las pantallas: auth, cuenta, foro, moderacion, admin
```

Lo único que guarda el navegador es la sesión (el token JWT y los datos de la cuenta), para no tener
que ingresar de nuevo al recargar. Al abrir la aplicación se confirma con `GET /api/auth/me`; si el
token venció o la cuenta fue bloqueada, la sesión se cierra.

### Comunicación con el BackEnd

Todas las pantallas usan los microservicios. El navegador pide `/servicios/<microservicio>/...` al mismo
nginx que sirve el FrontEnd, y nginx lo reenvía por la red de Docker Compose al contenedor que
corresponde (`/servicios/foro/categorias` → `ms-foro:8082/api/categorias`). Así no hay problemas de
CORS y el FrontEnd no necesita conocer los puertos de los microservicios. En desarrollo (`npm start`)
hace lo mismo `proxy.conf.json`.

| Pantalla | Microservicio y endpoints |
|---|---|
| Inicio, categoría, búsqueda | ms-foro: `GET /categorias`, `GET /temas`, `GET /temas/mas-comentados` · ms-usuarios: `GET /roles` (miembros), `GET /usuarios/perfiles` (color de cada autor) |
| Tema | ms-foro: `GET /temas/{id}`, `POST /temas/{id}/comentarios`, `PUT`/`DELETE` de temas y comentarios · ms-moderacion: banear y restaurar, motivo desde `/moderacion/historial` |
| Nuevo tema / modificar tema | ms-foro: `POST /temas`, `PUT /temas/{id}` |
| Ingresar, registro | ms-usuarios: `POST /auth/login`, `POST /usuarios` |
| Recuperar contraseña | ms-usuarios: `POST /auth/recuperar`, `/auth/verificar-codigo`, `/auth/restablecer` |
| Mi perfil | ms-usuarios: `PUT /usuarios/{id}` (datos, color, contraseña con la actual), `DELETE /usuarios/{id}` |
| Mis publicaciones | ms-foro: `GET /temas/mios`, `GET /comentarios/mios` (incluidos los baneados) |
| Moderación | ms-moderacion: `/moderacion/temas`, `/comentarios`, `/historial`, `/resumen`, banear y restaurar |
| Admin · usuarios | ms-usuarios: `GET /usuarios`, `/usuarios/resumen-roles`, `POST`/`PUT`/`DELETE /usuarios` · ms-moderacion: publicaciones de cada uno |
| Admin · categorías | ms-foro: `POST`/`PUT`/`DELETE /categorias` |
| Conexión con el BackEnd | una consulta pública y otra con token a cada microservicio, y la lista de todas las peticiones que hizo la aplicación con su código y su tiempo |

Si un microservicio no responde, la pantalla muestra "No se pudo conectar con ms-…" y un botón para
reintentar; los errores de validación muestran el mensaje que envió el microservicio.

### Pruebas unitarias y SonarQube

El FrontEnd tiene **236 pruebas unitarias con Karma y Jasmine** (archivos `*.spec.ts` junto a cada
archivo): validaciones, interceptores, guardas, repositorios (con `HttpTestingController`), servicios y
todas las pantallas. Desde `frontend/`, `npm run test:ci` las ejecuta en Chrome sin ventana y mide la
cobertura, que debe ser de al menos un 80 % o el comando falla:

| Sentencias | Ramas | Funciones | Líneas |
|---|---|---|---|
| 99,92 % | 96,21 % | 100 % | 100 % |

El análisis estático se hace con **SonarQube Community Build 26.12 instalado en el equipo** (sin
Docker), con `frontend/sonar-project.properties` y `npm run sonar`. Los pasos están en
[frontend/README.md](frontend/README.md#análisis-con-sonarqube-instalado-en-el-equipo-sin-docker).
Resultado del último análisis:

| Quality gate | Cobertura | Bugs | Vulnerabilidades | Code smells | Security hotspots | Duplicación |
|---|---|---|---|---|---|---|
| **Aprobado** | **98,9 %** | 0 (A) | 0 (A) | 0 (A) | 0 | 0,0 % |

El primer análisis encontró 11 *bugs* (navegaciones de Angular sin marcar con `void`) y 3 *code
smells* (cargas asíncronas dentro de constructores). Se corrigieron en la rama
`feature/correcciones-sonarqube` y el segundo análisis quedó sin problemas.

**Evidencia** (carpeta [docs/capturas](docs/capturas)):

| Captura | Qué muestra |
|---|---|
| [01](docs/capturas/01-pruebas-karma-terminal.png) | `npm run test:ci`: 236 pruebas exitosas y el resumen de cobertura |
| [02](docs/capturas/02-informe-cobertura-karma.png) | Informe HTML de cobertura de Karma, por carpeta |
| [03](docs/capturas/03-sonarqube-panel-principal.png) | Panel del proyecto en SonarQube: quality gate aprobado |
| [04](docs/capturas/04-sonarqube-cobertura-por-archivo.png) | Cobertura por archivo en SonarQube |
| [05](docs/capturas/05-sonarqube-issues-sin-problemas.png) | Sin *issues* abiertos |
| [06](docs/capturas/06-sonarqube-instalado-local-sin-docker.png) | SonarQube corriendo desde `C:\sonarqube` (puerto 9000), sin contenedores Docker |
| [07](docs/capturas/07-analisis-sonarqube-terminal.png) | `npm run sonar` terminando con *ANALYSIS SUCCESSFUL* |
| [08](docs/capturas/08-sonarqube-actividad-analisis.png) | Actividad: los problemas bajan de 14 a 0 entre análisis |
| [09](docs/capturas/09-sonarqube-version-y-estado.png) | Versión del servidor y estado |

---

## BackEnd

- Java 21, Spring Boot 3.3 (Web, Data JPA, Validation), Maven (cada microservicio incluye `mvnw`)
- Oracle Database (driver `ojdbc11`; funciona con Oracle Free local o con Oracle Cloud y wallet)
- JWT (`jjwt`) para la sesión y BCrypt para las claves
- Respuestas y errores siempre en JSON, con el código HTTP que corresponde

### Arquetipo

Los microservicios siguen el arquetipo de `arquetipo/foro-microservicio-archetype`
(ver [arquetipo/README.md](arquetipo/README.md)). Genera un microservicio que compila y arranca tal
cual, con esta organización por capas:

```
cl.duoc.foro.<servicio>
├── controller   # endpoints REST (GET, POST, PUT, DELETE)
├── service      # reglas de negocio y permisos por rol
├── repository   # acceso a Oracle con Spring Data JPA (+ consultas JPQL)
├── model        # entidades mapeadas a las tablas
├── dto          # lo que entra y sale en JSON (con validaciones)
├── security     # validación del token JWT
├── exception    # errores como JSON con el código HTTP correcto
└── config       # configuración web
```

`ms-moderacion` se generó con el arquetipo:

```bash
cd arquetipo/foro-microservicio-archetype && mvn install && cd ../..
mvn archetype:generate -B -DarchetypeCatalog=local \
  -DarchetypeGroupId=cl.duoc.foro -DarchetypeArtifactId=foro-microservicio-archetype -DarchetypeVersion=1.0.0 \
  -DgroupId=cl.duoc.foro -DartifactId=ms-moderacion -Dversion=1.0.0 \
  -Dpackage=cl.duoc.foro.moderacion -Dpuerto=8083
```

### Patrón de diseño en los microservicios

- **Capas** Controller → Service → Repository con **DTO**, en los tres.
- **Strategy** en `ms-moderacion` (`service/estrategia/`): moderar un tema y moderar un comentario son
  la misma operación sobre tablas distintas. `EstrategiaModeracion` es la interfaz,
  `EstrategiaModeracionTema` y `EstrategiaModeracionComentario` sus implementaciones, y
  `ModeracionService` elige la estrategia según el tipo de publicación, sin `if` por tipo.

### Base de datos

Un esquema `FORO` con seis tablas. Cada microservicio es dueño de las suyas:

| Microservicio | Tabla | Registros de prueba |
|---|---|---|
| ms-usuarios | `FORO_ROL` | 3 (ADMINISTRADOR, MODERADOR, USUARIO) |
| ms-usuarios | `FORO_USUARIO` | 5 (uno bloqueado), con biografía y color del avatar |
| ms-foro | `FORO_CATEGORIA` | 6 (Programación, Videojuegos, Cine y Series, Deportes, Música, Tecnología y Hardware), con ícono y color |
| ms-foro | `FORO_TEMA` | 7 |
| ms-foro | `FORO_COMENTARIO` | 9 |
| ms-moderacion | `FORO_MODERACION` | 2 (historial de baneos y restauraciones) |

Entre microservicios **no hay llaves foráneas**: el tema, el comentario y el registro de moderación
guardan el id y el nombre de la persona que vienen en el token. `ms-moderacion` solo cambia la columna
`ESTADO` (`PUBLICADO` / `BANEADO`) de temas y comentarios, y `ms-foro` deja de mostrar lo baneado.

Para conectarse con SQL Developer en local: host `localhost`, puerto `1521`, servicio `FREEPDB1`,
usuario `FORO`, clave `Foro_Duoc_2026`. Para volver los datos a su estado inicial basta con ejecutar
otra vez `02_script_foro.sql`.

Si la base ya estaba cargada con una versión anterior del script (sin las columnas `BIOGRAFIA`, `COLOR`
de `FORO_USUARIO` ni `ICONO`, `COLOR` de `FORO_CATEGORIA`), `03_agregar_perfil_y_apariencia.sql` las
agrega sin borrar los datos. Se puede ejecutar más de una vez.

### Configuración

| Variable | Valor por defecto | Para qué |
|---|---|---|
| `DB_URL` | `jdbc:oracle:thin:@//localhost:1521/FREEPDB1` | conexión a Oracle |
| `DB_USER` / `DB_PASSWORD` | `FORO` / `Foro_Duoc_2026` | usuario de la base |
| `JWT_SECRET` | una clave de desarrollo | firma del token; **la misma en los tres microservicios** |
| `JWT_HORAS` | `8` | duración de la sesión |
| `SHOW_SQL` | `false` | `true` muestra en consola el SQL que se ejecuta en Oracle |

Con Oracle Cloud: `DB_URL=jdbc:oracle:thin:@<nombre_base>_tp?TNS_ADMIN=<carpeta del wallet>`.

### Endpoints

Los marcados con 🔒 requieren la cabecera `Authorization: Bearer <token>`.
El token se obtiene con `POST /api/auth/login`.

**ms-usuarios (http://localhost:8081)**

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/auth/login` | Inicio de sesión: devuelve el token y los datos del usuario |
| GET 🔒 | `/api/auth/me` | La cuenta de la sesión actual |
| POST | `/api/auth/recuperar` | Genera un código de 6 dígitos para cambiar la contraseña (vale 15 minutos; como no hay correo, viene en la respuesta) |
| POST | `/api/auth/verificar-codigo` | Comprueba el código (máximo 5 intentos) |
| POST | `/api/auth/restablecer` | Guarda la contraseña nueva con el código |
| GET 🔒 | `/api/usuarios?texto=&rol=&estado=` | Listar y filtrar usuarios (ADMINISTRADOR, MODERADOR) |
| GET 🔒 | `/api/usuarios/resumen-roles` | Cuántos usuarios hay por rol, activos y bloqueados |
| GET | `/api/usuarios/perfiles?ids=1,2,3` | Perfil público de varias cuentas: nombre, rol, biografía y color del avatar |
| GET 🔒 | `/api/usuarios/{id}` | Ver una cuenta (la propia, o ADMINISTRADOR/MODERADOR) |
| POST | `/api/usuarios` | Registrarse (un ADMINISTRADOR puede indicar `rolId`) |
| PUT 🔒 | `/api/usuarios/{id}` | Modificar (la propia; rol y estado solo ADMINISTRADOR). Para cambiar la propia contraseña se envía también `passwordActual` |
| DELETE 🔒 | `/api/usuarios/{id}` | Eliminar (la propia, o ADMINISTRADOR) |
| GET | `/api/roles` · `/api/roles/{id}` | Listar y ver roles |
| POST · PUT · DELETE 🔒 | `/api/roles` · `/api/roles/{id}` | Administrar roles (ADMINISTRADOR) |

**ms-foro (http://localhost:8082)**

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/categorias` · `/api/categorias/{id}` | Categorías con cantidad de temas, comentarios y última publicación |
| POST · PUT · DELETE 🔒 | `/api/categorias` · `/api/categorias/{id}` | Administrar categorías (ADMINISTRADOR) |
| GET | `/api/temas?texto=&categoriaId=&autorId=` | Buscar temas (texto en el título o el contenido) |
| GET | `/api/temas/mas-comentados?limite=5` | Los temas con más comentarios |
| GET 🔒 | `/api/temas/mios` | Los temas del usuario de la sesión, incluidos los baneados |
| GET | `/api/temas/{id}` | Ver un tema completo con sus comentarios |
| POST 🔒 | `/api/temas` | Publicar un tema |
| PUT 🔒 | `/api/temas/{id}` | Modificar un tema (el autor) |
| DELETE 🔒 | `/api/temas/{id}` | Eliminar un tema (el autor, MODERADOR o ADMINISTRADOR) |
| GET | `/api/temas/{id}/comentarios` | Comentarios de un tema |
| POST 🔒 | `/api/temas/{id}/comentarios` | Comentar un tema |
| GET 🔒 | `/api/comentarios/mios` | Los comentarios del usuario de la sesión, con el título del tema e incluidos los baneados |
| GET | `/api/comentarios/{id}` | Ver un comentario |
| PUT 🔒 | `/api/comentarios/{id}` | Modificar un comentario (el autor) |
| DELETE 🔒 | `/api/comentarios/{id}` | Eliminar un comentario (el autor, MODERADOR o ADMINISTRADOR) |

**ms-moderacion (http://localhost:8083)** · todo `/api/moderacion` exige MODERADOR o ADMINISTRADOR

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/estado` | Nombre del servicio y hora (viene del arquetipo) |
| GET 🔒 | `/api/moderacion/temas?estado=&texto=` | Temas para revisión, incluidos los baneados |
| PUT 🔒 | `/api/moderacion/temas/{id}/banear` | Banea el tema; cuerpo `{"motivo": "..."}` obligatorio |
| PUT 🔒 | `/api/moderacion/temas/{id}/restaurar` | Lo vuelve a publicar (motivo opcional) |
| GET 🔒 | `/api/moderacion/comentarios?estado=&texto=` | Comentarios para revisión, con el tema donde están |
| PUT 🔒 | `/api/moderacion/comentarios/{id}/banear` | Banea el comentario; motivo obligatorio |
| PUT 🔒 | `/api/moderacion/comentarios/{id}/restaurar` | Lo vuelve a publicar |
| GET 🔒 | `/api/moderacion/historial?tipo=&accion=&moderadorId=&publicacionId=` | Historial de acciones, lo más reciente primero |
| GET 🔒 | `/api/moderacion/resumen` | Publicados y baneados por tipo, y acciones por moderador |

### Respuestas de error

Todos los errores salen en JSON con la misma forma:

```json
{
  "fecha": "2026-11-23T13:45:10.123",
  "status": 400,
  "error": "Bad Request",
  "mensaje": "Hay datos inválidos en la solicitud",
  "ruta": "/api/moderacion/temas/4/banear",
  "campos": { "motivo": "El motivo es obligatorio" }
}
```

| Código | Cuándo |
|---|---|
| 200 / 201 / 204 | Consulta correcta / creado / eliminado |
| 400 | Datos inválidos |
| 401 | Falta el token, es inválido o expiró, o el correo o la clave son incorrectos |
| 403 | El rol no tiene permiso, o la cuenta está bloqueada |
| 404 | No existe |
| 409 | Conflicto: correo o nombre repetido, rol o categoría en uso, último administrador, publicación ya baneada o ya publicada |

### Pruebas unitarias del BackEnd y SonarQube

Cada microservicio tiene sus pruebas unitarias con **JUnit 5, Mockito y MockMvc** en `src/test/java`,
y la cobertura la mide **JaCoCo**. No necesitan la base de datos: los repositorios se simulan con
Mockito y los controladores se prueban con `@WebMvcTest`, enviando un token JWT real.

| Qué se prueba | Cómo |
|---|---|
| Reglas de negocio (`service`) | Servicios con los repositorios simulados: permisos por rol, conflictos (409), no encontrados (404), lo que se guarda (`ArgumentCaptor`) |
| Endpoints (`controller`) | MockMvc: ruta, JSON de respuesta, código HTTP, `Location` al crear, validaciones con `$.campos` |
| Seguridad (`security`) | Token válido, vencido, firmado con otra clave o mal formado; interceptor y usuario de la sesión |
| Errores (`exception`) | Todas las respuestas de `GlobalExceptionHandler`: 400, 401, 403, 404, 405, 409 y 500 |
| Patrón Strategy (ms-moderacion) | Cada estrategia por separado y `ModeracionService` eligiendo la del tipo |

Desde la carpeta de cada microservicio:

```powershell
.\mvnw.cmd verify
```

Ejecuta las pruebas, deja el informe de cobertura en `target/site/jacoco/index.html` (y el XML que lee
SonarQube) y **falla si la cobertura de líneas queda bajo el 80 %**. Resultado:

| Microservicio | Pruebas | Líneas | Ramas |
|---|---|---|---|
| ms-usuarios | 142 | 100 % | 100 % |
| ms-foro | 133 | 100 % | 100 % |
| ms-moderacion | 52 | 99,6 % | 100 % |
| **Total** | **327** | | |

La clase `*Application` (solo arranca Spring y necesita Oracle) queda fuera de la medición.

**Análisis en SonarQube** (el mismo SonarQube instalado en el equipo que usa el FrontEnd). Cada `pom.xml`
ya trae la dirección y la clave del proyecto (`foro-ms-usuarios`, `foro-ms-foro`, `foro-ms-moderacion`):

1. Iniciar SonarQube y entrar a http://localhost:9000.
2. Generar un token de tipo *Global Analysis Token* (*My Account → Security → Generate Tokens*).
   Con ese tipo de token, el primer análisis crea solo el proyecto.
3. En cada microservicio:

   ```powershell
   $env:SONAR_TOKEN = "el-token-generado"
   .\mvnw.cmd verify sonar:sonar
   ```

Resultado del análisis (SonarQube Community Build 26.12, el mismo del FrontEnd):

| Proyecto | Quality gate | Cobertura | Bugs | Vulnerabilidades | Code smells | Security hotspots | Duplicación |
|---|---|---|---|---|---|---|---|
| Tertulia - ms-usuarios | **Aprobado** | **100 %** | 0 (A) | 0 (A) | 0 (A) | 0 | 0,0 % |
| Tertulia - ms-foro | **Aprobado** | **100 %** | 0 (A) | 0 (A) | 0 (A) | 0 | 0,9 % |
| Tertulia - ms-moderacion | **Aprobado** | **99,6 %** | 0 (A) | 0 (A) | 0 (A) | 0 | 0,0 % |
| Tertulia - FrontEnd Angular | **Aprobado** | **98,9 %** | 0 (A) | 0 (A) | 0 (A) | 0 | 0,0 % |

Los cuatro proyectos quedan juntos en la página *Projects* de SonarQube.

### Pruebas con Postman

1. Importar `postman/Foro-DSY2205.postman_collection.json`.
2. Ejecutar la carpeta **0. Inicio de sesión**: guarda los tokens en variables de la colección.
3. Ejecutar el resto de las carpetas en orden, o toda la colección con el **Runner**.

Cada solicitud trae pruebas automáticas (código HTTP y contenido). La colección completa son
**93 solicitudes y 211 verificaciones** sobre los tres microservicios, y al terminar deja los temas y
comentarios como estaban, así que se puede repetir. Funciona igual con la base local o con Oracle
Cloud, porque siempre llama a los microservicios en `localhost`; si se ejecutan en otro equipo, basta
con cambiar las variables `baseUsuarios`, `baseForo` y `baseModeracion` de la colección.

También se puede correr desde la consola: `npx newman run postman/Foro-DSY2205.postman_collection.json`.
