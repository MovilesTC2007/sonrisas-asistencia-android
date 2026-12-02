package mx.tec.sonrisas.asistencia.ui.navigation

import mx.tec.sonrisas.asistencia.ui.screens.direccionScreens.EstanciaListItem
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestHistoryItem
import mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens.RequestStatus

// ESTO SE VA A DEJAR MIENTRAS AGREGAMOS EL BACKEND CORRECTAMENTE, MIENTRAS TANTO PARTE DE LOS DATOS SE TOMARAN DUMMY DESDE AQUI
internal object MockData {

    // Empleado
    // El backend aun no manda horario ni puesto por turno, solo el id del turno.
    const val SHIFT_SCHEDULE = "8:00 – 16:00"
    const val SHIFT_ROLE = "Maestra · Lactantes"

    const val REQUEST_DATE = "12 de octubre de 2026"
    val requestHistory = listOf(
        RequestHistoryItem("Permiso · 12 oct", RequestStatus.Pending),
        RequestHistoryItem("Cambio de turno · 25 sep", RequestStatus.Approved),
        RequestHistoryItem("Falta · 10 ago", RequestStatus.Rejected),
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
}
