[README.md](https://github.com/user-attachments/files/35890560/README.md)
# Sonrisas Asistencia
<img width="277" height="247" alt="image" src="https://github.com/user-attachments/assets/d1cdf61f-57c9-44e7-91fb-6c6bb22114b5" />

Aplicación móvil y servidor para el control de asistencia, turnos y personal de la **Fundación Estancias Infantiles Sonrisas de Cristal A.C.**, hecha por el Equipo 5 en el curso TC2007B.

[![Android CI](https://github.com/MovilesTC2007/sonrisas-asistencia-android/actions/workflows/android-ci.yml/badge.svg)](https://github.com/MovilesTC2007/sonrisas-asistencia-android/actions/workflows/android-ci.yml)
[![tests](https://github.com/MovilesTC2007/sonrisas-cristal-backend/actions/workflows/tests.yml/badge.svg)](https://github.com/MovilesTC2007/sonrisas-cristal-backend/actions/workflows/tests.yml)
[![linter](https://github.com/MovilesTC2007/sonrisas-cristal-backend/actions/workflows/linter.yml/badge.svg)](https://github.com/MovilesTC2007/sonrisas-cristal-backend/actions/workflows/linter.yml)
[![security](https://github.com/MovilesTC2007/sonrisas-cristal-backend/actions/workflows/security.yml/badge.svg)](https://github.com/MovilesTC2007/sonrisas-cristal-backend/actions/workflows/security.yml)
[![db](https://github.com/MovilesTC2007/sonrisas-cristal-backend/actions/workflows/db.yml/badge.svg)](https://github.com/MovilesTC2007/sonrisas-cristal-backend/actions/workflows/db.yml)

## Contenido

- [Documentación y enlaces](#documentación-y-enlaces)
- [Qué problema resuelve](#qué-problema-resuelve)
- [Funcionalidades por perfil](#funcionalidades-por-perfil)
- [Arquitectura](#arquitectura)
- [Tecnologías](#tecnologías)
- [Estructura de los repositorios](#estructura-de-los-repositorios)
- [Modelo de datos](#modelo-de-datos)
- [API del servidor](#api-del-servidor)
- [Seguridad](#seguridad)
- [Instalación y ejecución](#instalación-y-ejecución)
- [Pruebas y CI](#pruebas-y-ci)
- [Estado del proyecto](#estado-del-proyecto)
- [Equipo](#equipo)

## Documentación y enlaces

| Recurso | Enlace |
| --- | --- |
| Manual de usuario | [Abrir manual](https://docs.google.com/document/d/1KF9kTzSktMHw0h_u9LnnAa5MgrAff1vyRzp5W4UQXsg/edit?usp=sharing) |
| Documento del Sprint 3 | [Abrir Sprint 3](https://docs.google.com/document/d/1_eGmGCUYr_eK0fE6Bg__MBdR8fWeNfAf5G6XW76fKbU/edit?tab=t.0) |
| Repositorio del front-end (app Android) | [sonrisas-asistencia-android](https://github.com/MovilesTC2007/sonrisas-asistencia-android) |
| Repositorio del backend (API) | [sonrisas-cristal-backend](https://github.com/MovilesTC2007/sonrisas-cristal-backend) |

La guía paso a paso para levantar el servidor está en el archivo `DEVELOPMENT.md` del repositorio del backend.

## Qué problema resuelve

La fundación opera estancias infantiles en Nuevo León y Durango. Cada estancia llevaba la asistencia de su personal a su manera, casi siempre en papel, lo que dificultaba saber quién faltó, si había suficiente personal en cada área y cuántas altas y bajas había. Además, el internet de las estancias falla con frecuencia.

Sonrisas Asistencia reúne en un solo lugar el registro de entrada y salida, los turnos, las solicitudes de permiso y el historial del personal, y le da a la Dirección una vista consolidada sin que las estancias sientan que se les vigila. Los datos de las trabajadoras se tratan con base en la LFPDPPP, por lo que cada persona ve solo lo que le corresponde según su rol y su estancia.

## Funcionalidades por perfil

La aplicación tiene tres perfiles, que en el servidor se llaman `staff`, `encargado` y `director`.

| Perfil | Qué puede hacer |
| --- | --- |
| Empleada (`staff`) | Registrar su entrada y salida, ver sus asistencias y horarios, enviar solicitudes (vacaciones, incapacidad, permiso personal), consultar y corregir su nombre, apellidos y correo. |
| Responsable de estancia (`encargado`) | Gestionar su estancia: generar códigos de invitación, dar de alta y de baja al personal, asignar turnos y áreas con su mínimo de personal, revisar y resolver solicitudes, registrar incidencias, corregir registros de asistencia y trasladar personal. |
| Dirección (`director`) | Consultar todas las estancias en modo lectura: tablero de cobertura, estadísticas, historial de cambios, reportes y exportación a PDF o Excel. Solo la Dirección asigna roles. |

Reglas que el sistema garantiza:

- Solo la responsable de la misma estancia da de baja al personal, y solo a empleadas.
- La Dirección consulta, pero no edita datos de las estancias.
- Nadie puede cambiarse su propio rol ni su estancia.
- El servidor anota quién registró, aprobó o corrigió cada dato; la app no puede enviar ese dato.
- Un registro de asistencia fuera del rango de la estancia no se rechaza: queda en revisión de la responsable.
- Las cuentas solo se crean con un código de invitación de 6 caracteres, de un solo uso y con 3 días de vigencia.

## Arquitectura

```mermaid
flowchart TD
    app[App Android<br/>Kotlin + Jetpack Compose]
    cf[Cloudflare Tunnel]
    nginx[Nginx<br/>TLS, cabeceras de seguridad, límite de peticiones]
    api[FastAPI<br/>permisos con Oso/Polar]
    db[(PostgreSQL 16<br/>lógica en funciones SQL)]
    pgexp[postgres-exporter]
    prom[Prometheus]
    graf[Grafana]
    zap[OWASP ZAP<br/>solo con --profile security]

    app -->|HTTPS| cf
    cf --> nginx
    nginx --> api
    api -->|pool de conexiones| db
    pgexp --> db
    prom -->|/metrics| api
    prom --> pgexp
    graf --> prom
    zap -.->|escaneo manual| api
```

Cómo funciona, en pocas palabras:

1. La app Android habla con el servidor por HTTPS a través de un túnel de Cloudflare, así que no hace falta abrir puertos en el equipo donde corre el servidor.
2. Nginx termina el TLS, agrega cabeceras de seguridad y limita las peticiones, y reenvía a la API.
3. La API en FastAPI valida el token de sesión, carga el recurso de la base de datos y pregunta a la política de Oso si la acción está permitida.
4. La base PostgreSQL guarda los datos y contiene la lógica de negocio en funciones SQL; la API las llama con parámetros.
5. Prometheus, postgres-exporter y Grafana muestran métricas de la API y de la base.

En la app, las pantallas siguen el patrón de Jetpack Compose con navegación por perfil. La capa de datos usa Retrofit y OkHttp, con un interceptor que agrega el token a cada petición. La sesión se guarda cifrada con `EncryptedSharedPreferences` y se excluye de los respaldos de Android.

## Tecnologías

| Parte | Tecnologías |
| --- | --- |
| App Android | Kotlin 2.2, Jetpack Compose con Material 3 (BOM 2026.02.01), Navigation Compose, Retrofit 2.11, OkHttp 4.12, Gson, Coroutines, DataStore, security-crypto, ktlint y detekt. Android Gradle Plugin 9.4. |
| API | Python 3.11 o superior, FastAPI, psycopg 3 con pool de conexiones, python-jose (JWT), Oso/Polar (permisos), slowapi (límite de peticiones), prometheus-fastapi-instrumentator, fpdf y openpyxl (reportes). Dependencias con uv. |
| Base de datos | PostgreSQL 16 con pgcrypto, 68 funciones SQL, rol de aplicación con permisos limitados. |
| Infraestructura | Docker Compose, Nginx con TLS 1.2 y 1.3, Cloudflare Tunnel, Prometheus, postgres-exporter, Grafana, OWASP ZAP. |
| CI | GitHub Actions: ruff, pytest, pip-audit, Gitleaks y construcción de la base en el backend; ktlint y detekt en la app. |

Requisitos de la app: Android 8.0 o superior (`minSdk 26`, `compileSdk` y `targetSdk` 37).

## Estructura de los repositorios

### Front-end: `sonrisas-asistencia-android`

```text
app/src/main/java/mx/tec/sonrisas/asistencia/
├── MainActivity.kt, SonrisasApplication.kt
├── data/
│   ├── AuthRepository.kt, DaycareRepository.kt   Acceso a datos y sesión
│   ├── local/                                    TokenStore (sesión cifrada) y preferencias
│   └── remote/                                   Retrofit: API, modelos y cliente
├── network/                                      AuthInterceptor y cliente HTTP
└── ui/
    ├── components/                               Componentes reutilizables (tarjetas, botones, campos)
    ├── navigation/                               Rutas y grafos por perfil, MockData.kt
    ├── screens/
    │   ├── generalScreens/                       Bienvenida, inicio de sesión, crear cuenta, perfil, aviso de privacidad
    │   ├── empleadoScreens/                      Registro de asistencia, mis asistencias, solicitudes
    │   ├── responsableScreens/                   Personal, turnos, áreas, incidencias, solicitudes, invitaciones
    │   └── direccionScreens/                     Estancias, tablero, estadísticas, reportes y exportación
    └── theme/                                    Colores, tipografía, formas y espaciado
config/detekt/detekt.yml                          Reglas de análisis estático
.github/workflows/android-ci.yml                  ktlint y detekt en cada cambio
```

### Backend: `sonrisas-cristal-backend`

```text
api/
├── main.py             Aplicación FastAPI, middleware de cabeceras y métricas
├── security.py         JWT, revocación de tokens y autorización con Oso
├── policy.polar        Reglas de permisos por rol y estancia
├── rate_limit.py       Límite de peticiones con slowapi
├── schemas.py          Validación de datos con Pydantic
├── exports.py          Generación de reportes en PDF y Excel
├── routers/            Endpoints por recurso (auth, users, attendance, reports, ...)
└── tests/              Pruebas de la política de permisos y de los esquemas
database/postgre/       tables.sql, functions.sql, password-functions.sql, 04-api-role.sql, seed.sql
nginx/                  Imagen y configuración de Nginx
prometheus/, grafana/   Monitoreo
scripts/                generate-dev-cert.sh
compose.yml             Servidores en versión tipo producción
compose.dev.yml         Ajustes para desarrollo local
.github/workflows/      tests, linter, security y db
```

## Modelo de datos

| Tabla | Para qué sirve |
| --- | --- |
| `roles`, `positions` | Roles de la aplicación (director, encargado, staff) y puestos (profesor, asistente, limpieza, entre otros). |
| `daycare` | Estancias, con tolerancia de retardo, umbrales de retardo y falta, y ubicación (latitud, longitud y radio de la geocerca). |
| `area` | Áreas de cada estancia con el mínimo de personal activo. |
| `users` | Personas usuarias con rol, puesto, estancia, estado y contraseña protegida. |
| `invitation_code` | Códigos de invitación de un solo uso con vigencia. |
| `revoked_token` | Tokens cerrados (solo el identificador `jti`), para que el cierre de sesión sobreviva a reinicios. |
| `requests` | Solicitudes de vacaciones, incapacidad o permiso personal, con su estado y quién las resolvió. |
| `shift` | Turnos por persona, área y día de la semana, con vigencia. |
| `attendance` | Asistencia con entrada, salida, estado (a tiempo, retardo, falta, salida temprana), quién la registró y un identificador único para no duplicar registros reenviados. |
| `personnel_history` | Historial de altas, bajas, traslados y cambios, con el autor de cada uno. |

Los identificadores son UUID v4, para que no se puedan adivinar secuencialmente.

## API del servidor

Con el servidor en marcha, la documentación interactiva está en `/docs` (Swagger). Los grupos de endpoints son:

| Prefijo | Qué ofrece |
| --- | --- |
| `/auth` | Inicio de sesión (con límite de 5 intentos por minuto) y cierre de sesión que anula el token. |
| `/invitations` | Generar códigos de invitación y canjearlos para crear una cuenta. |
| `/roles`, `/positions` | Catálogos de roles y puestos. |
| `/daycares` | Estancias, su ubicación, áreas, personal, turnos, asistencia e historial. |
| `/areas` | Consulta y modificación de áreas y su personal. |
| `/users` | Perfil propio, consulta y modificación de personas, cambio de rol, baja, asistencias, solicitudes, turnos e historial. |
| `/requests` | Crear, consultar y resolver solicitudes. |
| `/shifts` | Crear, consultar y modificar turnos. |
| `/attendance` | Registrar entrada, salida e incidencias, y consultar o corregir registros. |
| `/personnel-history` | Historial de cambios del personal. |
| `/transfers` | Traslado de personal entre estancias. |
| `/reports` | Panorama general, estancias, estadísticas, historial y exportación de reportes. |
| `/health` | Estado de la base de datos y de las funciones requeridas. |

Reportes exportables: asistencia, incidencias, rotación, movimientos y cobertura, en PDF o Excel, con un periodo máximo de 93 días. El PDF se limita a 8,000 filas; para más datos se sugiere Excel.

## Seguridad

- **Permisos en el servidor.** Una política declarativa de Oso decide cada acción según el rol y la estancia; si no se cumple, la API responde 403. El rol se lee de la base en cada petición, no del teléfono.
- **Contraseñas.** Se guardan con bcrypt (costo 12) combinado con una clave secreta (pepper) que se entrega como Docker secret y no aparece en variables de entorno.
- **Sesiones.** Tokens JWT de 30 minutos con algoritmo fijo HS256 y una clave de al menos 32 caracteres, que el servidor exige al arrancar. El cierre de sesión revoca el token.
- **Inyección.** Toda la lógica está en funciones SQL llamadas con parámetros, y Pydantic valida tipo y longitud de cada dato.
- **Límite de peticiones.** Se aplica dos veces: en Nginx y en la API (`slowapi`) para el inicio de sesión y el canje de invitaciones.
- **Transporte.** HTTPS con TLS 1.2 y 1.3 y cabeceras HSTS, CSP, X-Frame-Options, nosniff y Referrer-Policy.
- **Contenedores.** Sistema de archivos de solo lectura, sin capacidades extra de Linux, sin escalar privilegios, con límites de recursos y la API con usuario sin privilegios.
- **Base de datos.** La API usa un rol con permisos limitados, no el administrador.
- **App.** La sesión se guarda cifrada, se excluye de los respaldos, y solo se permite HTTP sin cifrar hacia el emulador (`10.0.2.2`).
- **Análisis.** OWASP ZAP (perfil `security`), pip-audit y Gitleaks.

Límites conocidos: los tokens no se renuevan (no hay refresh token), el túnel gratuito de Cloudflare cambia de dirección al reiniciarse, y los flujos de CI corren en un runner propio.

## Instalación y ejecución

### Backend

Requisitos: Docker con Docker Compose v2 y OpenSSL. En Windows, usar Docker Desktop con WSL2 y una terminal Git Bash.

```bash
git clone https://github.com/MovilesTC2007/sonrisas-cristal-backend
cd sonrisas-cristal-backend
cp .env.example .env
```

1. **Configurar `.env`.** Los valores por defecto sirven para desarrollo. Cambia `POSTGRES_PASSWORD`, `API_DB_PASSWORD`, `SECRET_KEY` (al menos 32 caracteres) y `GRAFANA_ADMIN_PASSWORD`. Deja `CLOUDFLARED_ORIGIN_SERVER_NAME=localhost` en desarrollo.
2. **Crear el pepper de contraseñas.**

   ```bash
   mkdir -p secrets
   openssl rand -base64 32 | tr -d '\n' > secrets/password_pepper
   ```

3. **Generar el certificado local.**

   ```bash
   ./scripts/generate-dev-cert.sh
   ```

4. **Levantar el servidor.**

   ```bash
   # Desarrollo local: recarga automática y puertos de base y API publicados
   docker compose -f compose.yml -f compose.dev.yml up --build -d

   # Versión tipo producción
   docker compose up --build -d
   ```

   Pasa siempre los dos archivos juntos en desarrollo: `compose.dev.yml` solo modifica a `compose.yml`.

5. **Escaneo de seguridad (opcional).**

   ```bash
   docker compose --profile security run --rm zap
   ```

6. **Apagar.** `docker compose down`, o `docker compose down -v` para borrar también los volúmenes.

| Servicio | URL |
| --- | --- |
| Documentación de la API (Swagger) | `https://localhost/docs` (certificado autofirmado: el navegador avisará) |
| API directa, solo desarrollo | `http://localhost:8000/docs` |
| Grafana | `https://localhost/grafana/` (a través de Nginx; inicia sesión con el usuario y contraseña de `.env`) |
| Prometheus | `http://localhost:9090` |
| PostgreSQL, solo desarrollo | `localhost:5432` |
| Túnel de Cloudflare | `docker compose logs cloudflared \| grep trycloudflare.com` (la dirección cambia cada vez) |

La base de datos se crea sola al primer arranque, con tablas, funciones, rol limitado y datos de ejemplo.

### App Android

Requisitos: Android Studio reciente, JDK 17 y un emulador o teléfono con Android 8.0 o superior.

1. Clona el repositorio (o descomprime el ZIP) y ábrelo con Android Studio.
2. Configura `local.properties` (ver la sección siguiente).
3. Con el servidor en marcha y el emulador abierto, ejecuta:

   ```bash
   ./gradlew assembleDebug
   ```

   o presiona Run en Android Studio.

Comandos útiles:

```bash
./gradlew ktlintCheck     # revisión de formato
./gradlew detekt          # análisis estático
./gradlew test            # pruebas unitarias
```

La app se instala como APK, sin pasar por Google Play. Por eso conviene instalar solo el archivo entregado por el equipo.

#### Archivo `local.properties`

Este archivo va en la raíz del proyecto, junto a `settings.gradle.kts`. No viene en el repositorio ni en el ZIP porque guarda datos de cada computadora, así que cada quien lo crea. Si no existe, Android Studio lo genera al abrir el proyecto con la ruta del SDK; solo hay que agregarle las direcciones del servidor:

```properties
# Lo pone Android Studio; es la ruta del SDK en tu computadora
sdk.dir=C\:\\Users\\<usuario>\\AppData\\Local\\Android\\Sdk

# Servidor para la versión de depuración (Run en Android Studio)
backend.debug.url=http://10.0.2.2:8000/

# Servidor para la versión release (el APK que se instala en teléfonos)
backend.release.url=https://<direccion-del-servidor>/
```

| Clave | Para qué sirve | Si no se define |
|---|---|---|
| `sdk.dir` | Ruta del SDK de Android. | Android Studio la escribe solo. |
| `backend.debug.url` | Servidor al que se conecta la versión de depuración. `10.0.2.2` es como el emulador llega al servidor que corre en tu misma computadora. | Usa `http://10.0.2.2:8000/`, así que funciona con el backend local sin configurar nada. |
| `backend.release.url` | Servidor al que se conecta el APK release. Debe ser una dirección `https` accesible desde internet (túnel de Cloudflare o Tailscale). | Usa un túnel antiguo que ya no responde: la app release no podrá iniciar sesión. |

Notas:

- Las direcciones deben terminar en `/`.
- La versión de depuración solo permite HTTP sin cifrar hacia `10.0.2.2`. Para un teléfono físico o cualquier otro servidor se usa `https`.
- Después de cambiar el archivo hay que volver a compilar (Sync y luego Run, o `./gradlew assembleRelease`). La dirección queda fija dentro del APK.
- Para probar en un teléfono físico contra el backend local, usa la dirección del túnel en `backend.debug.url`, porque `10.0.2.2` solo existe dentro del emulador.

## Pruebas y CI

| Repositorio | Qué se ejecuta en cada cambio |
| --- | --- |
| Backend | `ruff` (estilo), `pytest` (pruebas de la política de permisos y de los esquemas, sin base de datos), construcción de la base con todas sus funciones, `pip-audit` y Gitleaks sobre el historial. |
| App | `ktlint` y `detekt`. Las pruebas de la app son todavía las de ejemplo y una de la geocerca de ubicación en desarrollo. |

Para correr las pruebas del servidor:

```bash
cd api
uv sync --locked
uv run pytest -q
uvx ruff check .
```

Falta una prueba de integración que levante la base y la API juntas y pruebe los endpoints reales.

## Estado del proyecto

El servidor cubre prácticamente todos los endpoints previstos, incluidos reportes con exportación a PDF y Excel, traslados de personal, tablero de cobertura y monitoreo. La app tiene diseñadas las pantallas de los tres perfiles, pero hoy solo el inicio de sesión, el cierre de sesión y la consulta del rol están conectados al servidor; el resto de las pantallas todavía lee datos de ejemplo (`MockData.kt`).

## Equipo

Equipo 5, "Los papus PRO", grupo 503, Tecnológico de Monterrey.

- Mariana Guerrero Pérez
- Fernando José Anckerman Ramírez
- Erik Sebastián Ayala Torres
- Jorge Arturo Montiel Navarro
- Juan Valentin Arenas Martinez
- Nicté Allelen Pineda Jiménez

Socio formador: Fundación Estancias Infantiles Sonrisas de Cristal A.C.
