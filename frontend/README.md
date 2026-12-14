# Tertulia · FrontEnd

Aplicación Angular del Sistema de Foros en Línea (DSY2205). La descripción completa, las pantallas,
los roles y los patrones están en el [README principal](../README.md).

## Ejecutar

Con Docker, desde la raíz del repositorio (queda en http://localhost:8084):

```bash
docker compose --profile apps up -d --build frontend
```

En modo desarrollo (Node 22 o superior; queda en http://localhost:4200):

```bash
npm install
npm start
```

Compilar para producción: `npm run build` (deja los archivos en `dist/foro-frontend/browser`).

## Conexión con el BackEnd

Toda la información viene de los microservicios, en `/servicios/usuarios`, `/servicios/foro` y
`/servicios/moderacion`. En Docker los reenvía nginx a cada contenedor (`nginx.conf`); con `npm start`
lo hace `proxy.conf.json` hacia `localhost:8081`, `8082` y `8083`, así que deben estar en ejecución.
El token JWT de la sesión lo agrega un interceptor a cada petición. La pantalla `/admin/servicios`
(solo administrador) muestra el estado de cada microservicio y la lista de peticiones que hizo la aplicación.

## Pruebas unitarias (Karma + Jasmine)

Cada archivo `*.spec.ts` está junto al código que prueba: validaciones, interceptores, guardas,
repositorios (con `HttpTestingController`, sin llamar a los microservicios), servicios y todas las
pantallas (con servicios simulados de `src/testing/`). Se necesita Google Chrome.

```bash
npm test          # abre Chrome y vuelve a probar al guardar cambios
npm run test:ci   # una sola pasada, sin ventana, con cobertura
```

`npm run test:ci` deja el informe en `coverage/foro-frontend/lcov-report/index.html` y el archivo
`coverage/foro-frontend/lcov.info` que usa SonarQube. `karma.conf.js` exige al menos un 80 % de
sentencias, ramas, funciones y líneas: si la cobertura baja de eso, el comando falla.

## Análisis con SonarQube (instalado en el equipo, sin Docker)

1. Instalar un **JDK** 17 o 21 completo (por ejemplo, Eclipse Temurin; un JRE solo no basta, porque
   el motor de búsqueda necesita el módulo `jdk.jlink`) y descargar **SonarQube Community Build**
   desde https://www.sonarsource.com/products/sonarqube/downloads/. Descomprimirlo en una carpeta
   sin espacios, por ejemplo `C:\sonarqube`.
2. Iniciarlo con `C:\sonarqube\bin\windows-x86-64\StartSonar.bat` (en Linux o macOS,
   `bin/<sistema>/sonar.sh start`) y abrir http://localhost:9000. Si Java no está en el `PATH`,
   antes se indica cuál usar: `$env:SONAR_JAVA_PATH = "C:\ruta\al\jdk\bin\java.exe"`. El usuario inicial es `admin` / `admin`
   y pide cambiar la clave.
3. Crear el proyecto de forma local con la clave `foro-frontend` y generar un token
   (*My Account → Security → Generate Token*).
4. Desde esta carpeta, generar la cobertura y enviar el análisis. El escáner (`@sonar/scan`, ya incluido
   en `devDependencies`) lee `sonar-project.properties` y descarga lo que necesita:

```powershell
npm run test:ci
$env:SONAR_TOKEN = "el-token-generado"
npm run sonar
```

El resultado queda en http://localhost:9000/dashboard?id=foro-frontend (cobertura, bugs,
vulnerabilidades, *code smells* y duplicación). El último análisis aprobó el quality gate con
**98,9 % de cobertura** y 0 bugs, vulnerabilidades, *code smells* y duplicación; las capturas están
en [docs/capturas](../docs/capturas).

Si el servidor no arranca y `logs/es.log` dice que no hay espacio libre suficiente (Elasticsearch
exige que el disco tenga menos de un 90 % ocupado), en una instalación local se puede desactivar ese
umbral agregando esta línea al final de `conf/sonar.properties`:

```properties
sonar.search.javaAdditionalOpts=-Dcluster.routing.allocation.disk.threshold_enabled=false
```

## Cuentas de prueba

Todas con la clave `Duoc2026!`: `admin@foro.cl` (administrador), `moderador@foro.cl` (moderador) y
`diego@foro.cl` (usuario). La pantalla "Ingresar" tiene botones que las rellenan.

## Organización

```
src/
├── styles.css           # identidad visual y ajustes por tamaño de pantalla
├── index.html
├── testing/             # datos de ejemplo y servicios simulados para las pruebas
└── app/
    ├── app.routes.ts    # rutas con carga diferida y guardas por sesión y rol
    ├── core/
    │   ├── models/          # modelos
    │   ├── api/             # rutas de los microservicios, sesión, interceptores
    │   ├── data/            # colores, íconos y la clave de las cuentas de prueba
    │   ├── repositories/    # patrón Repository: llamadas HTTP a cada microservicio
    │   ├── services/        # fachadas para las pantallas y permisos
    │   ├── guards/          # acceso a las rutas
    │   └── validators/      # validaciones de formularios y sus mensajes
    ├── shared/              # barra de navegación, avisos, diálogo, avatar, lista de temas
    └── features/            # pantallas: auth, cuenta, foro, moderacion, admin
public/
├── logo.svg
└── imagenes/            # ilustraciones propias
```
