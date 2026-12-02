# Contexto y plan Sprint 3 — Sonrisas de Cristal

> Dump de referencia de toda la planeación del equipo para esta semana. Generado a partir de `plan_sprint3.tex` / `plan_dia1.tex` y de la revisión de PRs en GitHub. Úsalo como fuente si necesitas retomar el contexto completo del equipo en otra conversación.

Repositorio: `MovilesTC2007/sonrisas-asistencia-android`.

## Equipo (GitHub)

| Persona | GitHub | Frente | Commits previos en el repo |
|---|---|---|---|
| Jorge | `jorgenavarro13` | Auth/Login, seguridad, hardening de red | Sí (PR #21, #12) |
| Nicté | `Nicte286` | Grafana/observabilidad + pantallas Responsable | Sí (PR #16, #19) |
| Erick | `eriktor37` | Estancias/Ubicación (Administrador) | Sí, amplio (ui/screens, components) |
| Valente (Valentín) | `Valiente5tr` | Navegación + Reportes (Administrador) | Sí, el más activo en navegación |
| Fernando | `a00841135` | Asistencia + sincronización offline | **No** — nuevo en el repo |
| Mariana | `elioid` | Pantallas principales de Administrador | **No** — nueva en el repo |

Rol "Administrador" = `UserRole.Direccion` en código. Todas sus pantallas viven en `ui/screens/direccionScreens/` y se registran en `ui/navigation/DirectionNavGraph.kt`.

## Día 1 — Lunes 30 nov (HOY)

- 🔴 **Urgente — Nicté**: Grafana caído, se llevó todos los servicios del backend (error arrastrado del sprint pasado). Ya no hay VM → desplegar en servicio en línea (Grafana Cloud u otro gestionado). No bloquea la demo de hoy, pero es obligatorio resolverlo. Entregable: evidencia/demo de que el dashboard funciona con datos reales. → Issue [#22](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/22).

- **Jorge** — feedback de la revisión del PR de login ([#21](https://github.com/MovilesTC2007/sonrisas-asistencia-android/pull/21)):
  - `AndroidManifest.xml`: `allowBackup="true"` → `false` (M9: Insecure Data Storage). → [#23](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/23)
  - `data/AuthRepository.kt`: `logout()` debe llamar `POST auth/logout` en el backend (dentro de `runCatching`). → [#24](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/24)
  - `data/local/TokenStore.kt`: exponer `StateFlow` de sesión expirada; validar al arrancar con `GET /users/me` o `exp` del JWT. → [#25](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/25)
  - `network/HttpClientProvider.kt` / `AuthInterceptor.kt`: HTTPS vía `network_security_config` (debug) + túnel Cloudflare (release), `buildConfigField` por build type. → [#26](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/26)
  - `network/HttpClientProvider.kt`: timeouts explícitos en `OkHttpClient`. → [#27](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/27)

- **Mariana** (nueva en el repo) — `ui/screens/direccionScreens/ManagementDashboardScreen.kt` (home de Administrador, tab `Inicio` en `DirectionNavGraph.kt`): reemplazar `MockData.kt` por datos reales. No hay ViewModel en el proyecto todavía; replicar el patrón simple de `AuthRepository.kt`. → [#28](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/28)

- **Fernando** (nuevo en el repo) — Integrar API de Asistencia (`empleadoScreens/AttendanceScreen.kt`, `AttendanceConfirmationScreen.kt`). No existe entidad `Attendance` ni Room aún — trabajo nuevo. Dejar UUID + estado de sincronización (RF-08). DTOs en `data/remote/ApiModels.kt`, endpoints en `SonrisasApiService.kt`. → [#29](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/29)

- **Erick** — `direccionScreens/EstanciasListScreen.kt` y `EstanciaDetailScreen.kt`: conectar al API real cubriendo error/sin conexión/retardo/fuera de rango. → [#30](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/30)

- **Valente** — `direccionScreens/ReportsScreen.kt` + navegación del rol Administrador a datos reales; apoyo puntual a Jorge en `network_security_config`. → [#31](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/31)

> Nota pendiente (no bloqueante hoy): la app debe operar sin internet incluso usando Room directo; falta definir cuándo se encola una acción offline para sincronizar al volver la conexión. Se retoma después de cerrar las llamadas correctas al API.

## Día 2 — Martes 1 dic

- Mariana: pantallas secundarias de Administrador (`PersonDetailScreen.kt`, configuración en `DireccionProfileScreen.kt`). → [#32](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/32)
- Fernando: RF-09 (quién capturó la asistencia) + `MyAttendanceScreen.kt`. → [#33](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/33)
- Erick: `ChangeHistoryScreen.kt` / `ChangeEventDetailScreen.kt`. → [#34](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/34)
- Valente: selección de perfil en login + "Cerrar sesión" funcional (hoy el rol viene fijo de `AuthRepository.cachedRole()`). → [#35](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/35)
- Nicté: dashboards básicos en Grafana ya estabilizado. → [#36](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/36)
- Jorge: documentar propuesta de refresh token (access 30 min / refresh 7 días, sugerida por Valente en el PR #21) — solo diseño. → [#37](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/37)

## Día 3 — Miércoles 2 dic (testing + demo socio formador)

Casos de prueba por módulo para UAT semana 8: Nicté (Grafana/Responsable) [#38](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/38), Fernando (Asistencia, incl. offline) [#39](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/39), Erick (Estancias) [#40](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/40), Valente (Reportes/Navegación) [#41](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/41), Mariana (Administrador) [#42](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/42).

Jorge: preparar y ensayar la demo con el socio formador. → [#43](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/43)

## Día 4 — Jueves 3 dic

- Code review cruzado + pulido UI/UX. → [#44](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/44)
- Jorge: consolidar RTM. → [#45](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/45)

## Día 5 — Viernes 4 dic

- Jorge: documento final del Sprint 3 + manual de usuario. → [#46](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/46)
- Cierre de pruebas + reporte de incidentes. → [#47](https://github.com/MovilesTC2007/sonrisas-asistencia-android/issues/47)
- Seguridad y Ética: se dan por completadas (secciones reservadas a esos profesores).

## Estándares mínimos de calidad (trabajo agéntico)

1. `ktlint` + `detekt` deben pasar antes de pedir review.
2. ≥1 aprobación humana + hilos resueltos antes de mergear. Squash merge a `main`, nunca push directo.
3. Commits profesionales, formato `tipo(alcance): descripción`.
4. Sin URLs/llaves/secretos hardcodeados — usar `BuildConfig` por build type.
5. Toda llamada de red con timeouts y manejo explícito de error/sin conexión.
6. Entidades Room offline-first con UUID + estado de sincronización (+ quién generó el registro si aplica).
7. Pruebas unitarias para ViewModels/UseCases/Repositories con lógica nueva.
8. PRs pequeños y enfocados en un solo tema.

## Documentos relacionados

- `docs/plan-sprint3/plan_sprint3.tex` — plan completo del sprint (todos los días).
- `docs/plan-sprint3/plan_dia1.tex` — plan de hoy, enviado al equipo.
- Issues GitHub #22–#47 en `MovilesTC2007/sonrisas-asistencia-android`.
