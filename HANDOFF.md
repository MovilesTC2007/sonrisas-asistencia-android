# Handoff — Sonrisas de Cristal Android

Branch: `integration/2026-12-02` (pushed to origin, NOT merged to main).
Backend: `~/sonrisas-cristal-backend`, branch `integration/2026-12-02` (pushed to origin,
NOT merged to main/development) — merges `feature/33-attendance-read-endpoints` +
`Direction_endpoints`. **This is the branch the local docker compose stack is running.**

## UPDATE (2026-12-02, later): critical blocker from below is RESOLVED

The `/daycares` route collision was fixed on the backend by moving the Dirección
dashboard's rich summary to `GET /reports/daycares` (was colliding with `GET /daycares`
from feature/30's simple geolocation list). Also fixed two unrelated local-dev-only
500s that were never a code bug: the Postgres container's data volume was created
*before* new SQL functions (`get_daycare_attendance_details`, `report_*`) were added to
`functions.sql` — Postgres only runs `/docker-entrypoint-initdb.d/*.sql` once, on an
empty volume. Fix each time this happens: `docker compose -f compose.yml -f
compose.dev.yml down && docker volume rm sonrisas-cristal-backend_postgres_data && 
docker compose -f compose.yml -f compose.dev.yml up --build -d`, wait for `docker logs
sonrisas-cristal-backend-db-1` to show "listening on IPv4 address", then `docker
restart sonrisas-cristal-backend-api-1` (the API's DB connection pool doesn't
self-heal after the DB was down during its own startup).

Also fixed a real Android bug this surfaced: `SonrisasApiService.getDireccionDaycares()`
had been left pointing at `@GET("daycares")` (the old path) instead of the new
`@GET("reports/daycares")` — it would have 404/parse-failed silently since `/daycares`
returns a different JSON shape. Fixed in `data/remote/SonrisasApiService.kt`.

Verified on-device, logged in as director (`laura.gomez@sonrisascristal.com` /
`Test1234!`): Dirección Inicio (overview), **Estancias tab (full list of 117, the
exact screen the bug above would have broken)**, Reportes/Estadísticas, and Estancia
detail (areas/personnel/month summary — previously empty placeholders, now real) all
load live data. Backend: 80/80 pytest passing.

**Still unverified on-device**: Exportar (file download), Historial, Nuevo responsable
invite flow (still the only mock piece in Dirección — see below).

## Done (real backend data, verified compile+detekt+ktlint+tests+emulator run)

- **Login/session**: real, token-based, role from backend.
- **Empleado Inicio**: name, shift status, recent records from `myAttendance()`; online/pending
  from Room+NetworkMonitor. (`ui/navigation/EmpleadoNavGraph.kt`)
- **Mis asistencias / Lista de hoy (responsable)**: real, with registeredBy names.
  (`MyAttendanceRoute.kt`, `TodayListDestination.kt`)
- **Responsable Inicio**: present/delayed/absent counts from `daycareAttendance()`.
  (`ResponsableNavGraph.kt` → `ManagerHomeDestination`)
- **Staff (Personal tab)**: list/detail/new-staff real (`StaffRepository.kt`).
- **Estancias (Dirección)**: list + detail header real (`DaycareRepository.kt`), but
  **areas/personnel/monthly metrics in Estancia detail are still empty placeholders**
  (feature/30 left them that way pending issue #30 wiring).
- **Dirección dashboard/reportes/estadísticas/historial/perfil**: just merged from
  `DirectionNav` branch — wired to `DireccionRepository.kt` + `/reports/*` + `/daycares/*`.
  Compiles and installs, **but see CRITICAL below — untested against a live backend**.

## RESOLVED — backend contract collision (see UPDATE above)

`GET /daycares` meant two different things on two backend branches (simple
geolocation list from feature/30 vs rich dashboard summary from Direction_endpoints).
Fixed by moving the dashboard one to `GET /reports/daycares`. Android's
`getDireccionDaycares()` now correctly calls `/reports/daycares` (was already
calling a method named that, just needed the backend route to exist there).

## Hardcoded/mock data still left (ui/navigation/MockData.kt)

- `SHIFT_SCHEDULE`, `SHIFT_ROLE` — backend has no per-shift schedule/role endpoint yet.
- Responsable: `areaCoverage`, `staffRoles`, `areas`, `managerRequests`/`PENDING_REQUESTS`,
  `incidenceCandidates` — backend has `areas.py`/`requests.py` but no Android wiring
  (CRUD, not just reads — bigger task).
- `RESPONSABLE_INVITE_CODE`, `estancias` (dropdown in "Nuevo responsable") — needs
  `POST /invitations` with role+position.
- Empleado `REQUEST_DATE`, `requestHistory` — needs `/users/{id}/requests` wiring.
- Responsable `DeactivateStaffScreen`/`TransferStaffScreen` — no backend mutation wired.

## Known good local dev setup gotchas

- Backend: `docker compose -f compose.yml -f compose.dev.yml up --build -d` (plain
  `docker compose up` does NOT publish port 8000 → emulator can't reach it).
- If the app crashes on launch with `Migration didn't properly handle: attendance(...)`,
  it's a stale Room DB from a different branch's schema — `adb uninstall
  mx.tec.sonrisas.asistencia` then reinstall. Not a code bug.

## For the demo, prioritize in this order

1. Resolve the backend `/daycares` + `/reports` branch collision (not an Android task).
2. Point `local.properties` `backend.debug.url` at whichever backend build has both
   attendance-details AND reports endpoints merged.
3. Everything else (Empleado, Responsable home/staff/attendance) already demos clean
   against the currently-running backend.
