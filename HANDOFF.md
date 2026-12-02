# Handoff — Sonrisas de Cristal Android

Branch: `integration/2026-12-02` (pushed, NOT merged to main). Includes:
`issue-33-registro-captura` + `DirectionNav` + `feature/30-estancias-frontend` +
`DatosRealesResponsable` (PR #52) + location/geofence commits.

Backend: `~/sonrisas-cristal-backend`, branch `integration/2026-12-02` (pushed, NOT
merged). Includes `feature/33-attendance-read-endpoints` + `Direction_endpoints` +
`endpointsResponsable` (PR #52). 86/86 pytest passing.

## Fixed this session

- **Backend PR #52 compile error**: `fpdf` import crashed the API on boot — `uv sync`
  just hadn't picked up the new dependency after merge; resolved by restarting the
  container (forces `uv sync --locked`).
- **`/daycares` route collision** between feature/30 (simple list) and
  Direction_endpoints (rich dashboard): moved the dashboard one to `GET /reports/daycares`.
- **Postgres silently missing new SQL functions**: init scripts only run once on an
  empty volume — any new `functions.sql` content added to a running stack is ignored
  until `docker volume rm sonrisas-cristal-backend_postgres_data` + rebuild.
- **Login showed raw Java/OkHttp exception text** ("failed to connect to /10.0.2.2...")
  instead of a friendly message on no-connection/timeout: `AuthRepository.apiCall` only
  translated `HttpException`, not `IOException`/`SocketTimeoutException`. Fixed — this
  also fixes the same leak in ~20 Responsable screens that reuse this function.
- **Registrar incidencia was 100% mock** (candidate list + save button did nothing):
  wired to `StaffRepository.getIncidenceCandidates()` (real dashboard data) and
  `registerIncidence()` (`POST /personnel-history`). Verified end-to-end — confirmed a
  real row in the `personnel_history` table from an on-device test.
- **Dar de baja / Trasladar / Corregir registro**: already wired to real endpoints from
  the `DatosRealesResponsable` merge — verified `DeactivateStaffScreen` loads a real
  profile (`StaffRepository.getDetails`) on-device. Did not tap "Confirmar baja" (would
  permanently deactivate a real seed user in the shared dev DB).
- Deleted now-dead `MockData.incidenceCandidates/incidenceCandidate/managerRequests/
  managerRequest/responsableProfile/PENDING_REQUESTS/areaCoverage/staffRoles/areas` —
  nothing referenced them anymore after the above merges.

## Still mock (scoped, not done — see reasons)

- `MockData.SHIFT_SCHEDULE`/`SHIFT_ROLE` (Empleado home + profile "Horario"/puesto) —
  backend has the data (shift entry/exit hours, position) but needs a few calls
  (`getUserShifts`→`getShift`, `getPosition`) wired in; skipped for time.
- `MockData.estancias` + `RESPONSABLE_INVITE_CODE` ("Nuevo responsable" flow, Dirección
  inviting an encargado): the daycare dropdown could use `DaycareRepository.list()`
  today, but the "generate code" button doesn't call the backend at all — it needs
  `POST /invitations` with a real `role_id` for "encargado". **Blocker**: there's no
  `GET /roles` list endpoint on the backend (only `GET /roles/{id}`), so Android has no
  way to resolve the role description → id. Needs a backend endpoint first.
- Empleado `REQUEST_DATE`/`requestHistory` — `GET /users/{id}/requests` exists
  (`api.getUserRequests` → list of ids, then `GET /requests/{id}` per id) but not wired.

## Local dev gotchas

- Backend: `docker compose -f compose.yml -f compose.dev.yml up --build -d`.
- After adding new SQL functions/tables to an already-running stack:
  `docker compose -f compose.yml -f compose.dev.yml down && docker volume rm
  sonrisas-cristal-backend_postgres_data && docker compose -f compose.yml -f
  compose.dev.yml up --build -d`, wait for `docker logs sonrisas-cristal-backend-db-1`
  to show `listening on IPv4 address`, then `docker restart sonrisas-cristal-backend-api-1`.
- If a new Python dependency was added (e.g. for PDF export), `docker restart
  sonrisas-cristal-backend-api-1` after rebuild to force `uv sync`.
- Android crash on launch with `Migration didn't properly handle: attendance(...)`:
  stale Room DB from another branch's schema — `adb uninstall
  mx.tec.sonrisas.asistencia` then reinstall.
