# Handoff — Sonrisas de Cristal Android

Branch: `integration/2026-12-02` (pushed to origin, NOT merged to main).
Backend: `~/sonrisas-cristal-backend`, branch `integration/2026-12-02` (pushed to
origin, NOT merged to main/development) — merges `feature/33-attendance-read-endpoints`
+ `Direction_endpoints`. **This is the branch the local docker compose stack runs.**

Both are in a known-good state as of now: backend 80/80 pytest passing, Android
compile+detekt+ktlint+unit tests passing, and verified live on the emulator logged in
as director (`laura.gomez@sonrisascristal.com` / `Test1234!`) — Dirección Inicio,
Estancias (117 real daycares), Reportes/Estadísticas, Estancia detail all load real
data from the backend.

## Done (real backend data)

- **Login/session**: real, token-based, role from backend.
- **Empleado Inicio**: name, shift status, recent records from `myAttendance()`;
  online/pending from Room+NetworkMonitor. (`ui/navigation/EmpleadoNavGraph.kt`)
- **Mis asistencias / Lista de hoy (responsable)**: real, with registeredBy names.
  (`MyAttendanceRoute.kt`, `TodayListDestination.kt`)
- **Responsable Inicio**: present/delayed/absent counts from `daycareAttendance()`.
- **Staff (Personal tab)**: list/detail/new-staff real (`StaffRepository.kt`).
- **Estancias (Dirección)**: list + detail (header, areas, personnel, month summary) —
  all real, via `/daycares` (simple list, feature/30) and `/daycares/{id}/summary`
  (rich detail, Direction_endpoints).
- **Dirección dashboard/reportes/estadísticas/historial/perfil**: real, via
  `DireccionRepository.kt` + `/reports/*`.

## Two bugs fixed today (both resolved, verified)

1. **Backend `/daycares` route collision**: two branches each defined `GET /daycares`
   with a different response shape (feature/30's simple geolocation list vs
   Direction_endpoints' rich dashboard summary). Fixed by moving the dashboard one to
   `GET /reports/daycares` (see `api/routers/reports.py` / `daycares.py` on the
   backend's `integration/2026-12-02`).
2. **Android pointed at the old path**: `SonrisasApiService.getDireccionDaycares()`
   still had `@GET("daycares")` after the backend route moved — would have
   404/parse-failed. Fixed to `@GET("reports/daycares")`.

## Hardcoded/mock data still left (ui/navigation/MockData.kt)

- `SHIFT_SCHEDULE`, `SHIFT_ROLE` — backend has no per-shift schedule/role endpoint yet.
- Responsable: `areaCoverage`, `staffRoles`, `areas`, `managerRequests`/
  `PENDING_REQUESTS`, `incidenceCandidates` — backend has `areas.py`/`requests.py` but
  no Android wiring (CRUD, not just reads — bigger task).
- `RESPONSABLE_INVITE_CODE`, `estancias` (dropdown in "Nuevo responsable") — needs
  `POST /invitations` with role+position. **Only remaining mock piece in Dirección.**
- Empleado `REQUEST_DATE`, `requestHistory` — needs `/users/{id}/requests` wiring.
- Responsable `DeactivateStaffScreen`/`TransferStaffScreen` — no backend mutation wired.

## Not yet click-tested on-device (should work, not verified)

- Reportes → Exportar (file download/share).
- Historial (change history list + event detail).

## Local dev setup gotchas

- Backend: `docker compose -f compose.yml -f compose.dev.yml up --build -d` (plain
  `docker compose up` does NOT publish port 8000 → emulator can't reach it).
- **If any endpoint 500s right after adding new SQL (functions/tables) and the
  container was NOT freshly built**: Postgres only runs
  `/docker-entrypoint-initdb.d/*.sql` once, on an empty data volume — new SQL added to
  an existing running stack is silently ignored. Fix:
  ```
  docker compose -f compose.yml -f compose.dev.yml down
  docker volume rm sonrisas-cristal-backend_postgres_data
  docker compose -f compose.yml -f compose.dev.yml up --build -d
  ```
  Wait for `docker logs sonrisas-cristal-backend-db-1` to show `listening on IPv4
  address` (seed.sql is large, takes a few minutes), then
  `docker restart sonrisas-cristal-backend-api-1` (its DB connection pool doesn't
  self-heal if it started while the DB was mid-reinit).
- If the Android app crashes on launch with `Migration didn't properly handle:
  attendance(...)`, it's a stale Room DB from a different branch's schema —
  `adb uninstall mx.tec.sonrisas.asistencia` then reinstall. Not a code bug.

## For the demo

Backend + Dirección module are both in good shape now. Remaining gaps are scoped and
listed above (Responsable CRUD screens, invite flow) — none block a walkthrough of
Empleado, Responsable, or Dirección's core screens.
