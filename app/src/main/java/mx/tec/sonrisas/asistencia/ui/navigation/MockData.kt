package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.compose.runtime.mutableStateListOf
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaListItem
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.AttendanceRecord
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestHistoryItem
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestStatus
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.AreaCoverage
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.IncidenceCandidate
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.ManagerRequest
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.ManagerRequestStatus
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.ResponsableProfile
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.StaffArea

// ESTO SE VA A DEJAR MIENTRAS AGREGAMOS EL BACKEND CORRECTAMENTE, MIENTRAS TANTO PARTE DE LOS DATOS SE TOMARAN DUMMY DESDE AQUI
// Regla de detekt (ClassOrdering): primero todas las propiedades y al final todas las funciones.
internal object MockData {

    // Empleado
    const val EMPLOYEE_NAME = "Fernando"
    const val SHIFT_SCHEDULE = "8:00 – 16:00"
    const val SHIFT_ROLE = "Maestra · Lactantes"
    const val IS_ONLINE = true
    const val PENDING_RECORDS = 0
    val recentRecords = listOf(
        AttendanceRecord("Mié 7 oct", "7:58 – 16:02", AttendanceStatus.OnTime),
        AttendanceRecord("Mar 6 oct", "8:08 – 16:01", AttendanceStatus.MinorDelay),
        AttendanceRecord("Lun 5 oct", "7:55 – 16:00", AttendanceStatus.OnTime),
        AttendanceRecord("Vie 2 oct", "Sin registro", AttendanceStatus.Absent),
        AttendanceRecord("Jue 1 oct", "7:57 – 16:00", AttendanceStatus.OnTime),
    )

    const val REQUEST_DATE = "12 de octubre de 2026"
    val requestHistory = listOf(
        RequestHistoryItem("Permiso · 12 oct", RequestStatus.Pending),
        RequestHistoryItem("Cambio de turno · 25 sep", RequestStatus.Approved),
        RequestHistoryItem("Falta · 10 ago", RequestStatus.Rejected),
    )

    // Responsable
    const val MANAGER_NAME = "Elena"
    const val MANAGER_ESTANCIA = "Arcoíris"
    const val PRESENT_COUNT = 17
    const val DELAYED_COUNT = 2
    const val ABSENT_COUNT = 1
    const val PENDING_REQUESTS = 2
    val managerRequests = listOf(
        ManagerRequest(
            id = 1,
            personName = "Fernando Anckerman Ramírez",
            roleLabel = "Maestro · Lactantes",
            requestType = "Permiso por horas",
            whenLabel = "Lun 12 oct · 9:00 a 11:00",
            reason = "Tengo una cita médica de 9:00 a 11:00.",
            status = ManagerRequestStatus.Pending,
            coverageWarning = "Lactantes queda con 2 de 3 personas de 9:00 a 11:00.",
        ),
        ManagerRequest(
            id = 2,
            personName = "Lucía Hernández Ruiz",
            roleLabel = "Maestra · Lactantes",
            requestType = "Cambio de turno",
            whenLabel = "Mié 14 oct · turno de tarde",
            reason = "Por las mañanas llevo a mi hijo a la escuela.",
            status = ManagerRequestStatus.Pending,
        ),
        ManagerRequest(
            id = 3,
            personName = "Rosa Pérez García",
            roleLabel = "Auxiliar · Lactantes",
            requestType = "Falta justificada",
            whenLabel = "Vie 2 oct",
            reason = "Consulta médica, con comprobante.",
            status = ManagerRequestStatus.Approved,
        ),
        ManagerRequest(
            id = 4,
            personName = "Carmen López Vega",
            roleLabel = "Cocina",
            requestType = "Permiso por horas",
            whenLabel = "Mar 6 oct · 13:00 a 15:00",
            reason = "Trámite en el banco.",
            status = ManagerRequestStatus.Rejected,
        ),
        ManagerRequest(
            id = 5,
            personName = "Sofía Ramírez Cruz",
            roleLabel = "Maestra · Maternales",
            requestType = "Vacaciones",
            whenLabel = "19 al 23 oct",
            reason = "Vacaciones programadas.",
            status = ManagerRequestStatus.Approved,
        ),
    )
    val responsableProfile = ResponsableProfile(
        fullName = "Elena Ríos Salazar",
        email = "elena@gmail.com",
        estancia = MANAGER_ESTANCIA,
        staffCount = 18,
    )
    val incidenceCandidates = listOf(
        IncidenceCandidate(1, "Sofía Ramírez Cruz", "Maestra · Maternales", "8:00", AttendanceStatus.Absent),
        IncidenceCandidate(2, "Carmen López Vega", "Cocina", "7:00", AttendanceStatus.Absent),
        IncidenceCandidate(3, "Rosa Pérez García", "Auxiliar · Lactantes", "8:00", AttendanceStatus.MajorDelay, "8:22"),
        IncidenceCandidate(4, "María Torres Díaz", "Maestra · Maternales", "8:00", AttendanceStatus.MinorDelay, "8:09"),
        IncidenceCandidate(5, "Ana Martínez López", "Maestra · Lactantes", "8:00", AttendanceStatus.OnTime, "7:55"),
        IncidenceCandidate(6, "Lucía Hernández Ruiz", "Maestra · Lactantes", "8:00", AttendanceStatus.OnTime, "7:58"),
    )

    // Áreas de la estancia: lista observable para que Áreas y mínimos y Editar personal compartan los cambios.
    val areas = mutableStateListOf(
        StaffArea("Lactantes", "Sala 1 · 0 a 18 meses", minimum = 3),
        StaffArea("Maternales", "Sala 2 · 18 meses a 3 años", minimum = 2),
        StaffArea("Preescolar", "Sala 3 · 3 a 6 años", minimum = 4),
        StaffArea("Apoyo", "Cocina y limpieza", minimum = 6),
    )
    val staffRoles = listOf("Maestra", "Asistente", "Cocina", "Limpieza", "Administrativo")
    val areaCoverage = listOf(
        AreaCoverage("Lactantes", 3, 3),
        AreaCoverage("Maternales", 1, 2),
        AreaCoverage("Preescolar", 5, 5),
        AreaCoverage("Apoyo", 7, 8),
    )

    // Dirección: lo demás ya viene del backend. Esto solo lo usa "Nuevo responsable"
    // (el código de invitación real requiere el endpoint POST /invitations con rol y puesto).
    const val RESPONSABLE_INVITE_CODE = "RS7M 2K9Q"

    val estancias = listOf(
        EstanciaListItem("1", "Arcoíris", "Monterrey, N.L.", 17, 18),
        EstanciaListItem("2", "Rayito de Sol", "Guadalupe, N.L.", 16, 16),
        EstanciaListItem("3", "Los Girasoles", "Apodaca, N.L.", 14, 18),
        EstanciaListItem("4", "Luna Nueva", "San Nicolás, N.L.", 15, 15),
        EstanciaListItem("5", "Amanecer", "Escobedo, N.L.", 16, 17),
    )

    // Funciones
    fun incidenceCandidate(id: Int): IncidenceCandidate? = incidenceCandidates.firstOrNull { it.id == id }

    fun managerRequest(id: Int): ManagerRequest? = managerRequests.firstOrNull { it.id == id }
}
