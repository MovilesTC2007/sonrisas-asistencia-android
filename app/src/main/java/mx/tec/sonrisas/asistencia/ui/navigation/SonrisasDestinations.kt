package mx.tec.sonrisas.asistencia.ui.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.ui.graphics.vector.ImageVector
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNavItem

enum class UserRole {
    Empleado,
    Responsable,
    Direccion,
    ;

    val tabs: List<SonrisasTab>
        get() = when (this) {
            Empleado -> listOf(
                SonrisasTab.Inicio,
                SonrisasTab.Asistencias,
                SonrisasTab.Solicitudes,
                SonrisasTab.Perfil,
            )
            Responsable -> listOf(
                SonrisasTab.Inicio,
                SonrisasTab.Personal,
                SonrisasTab.Turnos,
                SonrisasTab.Perfil,
            )
            Direccion -> listOf(
                SonrisasTab.Inicio,
                SonrisasTab.Estancias,
                SonrisasTab.Reportes,
                SonrisasTab.Perfil,
            )
        }
}

// delegacion para inico de cada rol
enum class SonrisasTab(
    override val label: String,
    override val icon: ImageVector,
    val route: String,
) : SonrisasNavItem {
    Inicio("Inicio", Icons.Outlined.Home, "inicio"),
    Asistencias("Asistencias", Icons.Outlined.CalendarMonth, "asistencias"),
    Personal("Personal", Icons.Outlined.People, "personal"),
    Turnos("Turnos", Icons.Outlined.Schedule, "turnos"),
    Solicitudes("Solicitudes", Icons.Outlined.Description, "solicitudes"),
    Estancias("Estancias", Icons.Outlined.Apartment, "estancias"),
    Reportes("Reportes", Icons.Outlined.BarChart, "reportes"),
    Historial("Historial", Icons.Outlined.History, "historial"),
    Perfil("Perfil", Icons.Outlined.Person, "perfil"),
}

// Rutas de pantallas sin barra inferior (las que se abren encima de una pestaña).
object SonrisasRoutes {
    const val ACCESS_GRAPH = "acceso"
    const val MAIN_GRAPH = "principal"

    const val WELCOME = "bienvenida"
    const val LOGIN = "login"
    const val CREATE_ACCOUNT = "crear-cuenta"
    const val ACCOUNT_READY = "cuenta-lista"
    const val PRIVACY_NOTICE = "aviso-privacidad"
    const val LOCATION_PERMISSION = "permiso-ubicacion"
    const val TIME_ARG = "hora"
    const val STATUS_ARG = "estado"
    const val PLACE_ARG = "lugar"
    const val SHIFT_ARG = "turno"
    const val ATTENDANCE_CONFIRMATION = "confirmacion-registro?hora={hora}&estado={estado}&lugar={lugar}&turno={turno}"
    const val LOCATION_REVIEW = "ubicacion-revision?hora={hora}"
    const val REGISTER_STAFF = "registrar-personal"
    const val REPORTS_VIEW_ARG = "vista"
    const val REPORTS_ESTANCIA_ARG = "estanciaId"
    const val NO_ESTANCIA = ""
    const val REPORTS_HOME = "reportes/inicio?vista={vista}&estanciaId={estanciaId}"

    // el staffID van vacias se llenan al pasar las pantallas con las rutas
    const val STAFF_ID_ARG = "staffId"
    const val STAFF_DETAIL = "personal/detalle/{staffId}"

    // Grafo para EstanciasListScreen
    const val ESTANCIAS_FILTER_ARG = "filtro"
    const val ESTANCIAS_LIST = "estancias/lista?filtro={filtro}"
    const val ESTANCIA_ID_ARG = "estanciaId"
    const val ESTANCIA_DETAIL = "estancias/detalle/{estanciaId}"
    const val HISTORY_ESTANCIA_ARG = "estanciaId"
    const val HISTORY_LIST = "historial/lista?estanciaId={estanciaId}"
    const val HISTORY_EVENT_ID_ARG = "eventId"
    const val HISTORY_EVENT = "historial/evento/{eventId}"
    const val PERSON_ID_ARG = "personId"
    const val PERSON_DETAIL = "estancias/persona/{personId}"
    const val DIRECCION_PROFILE = "direccion/perfil"
    const val RESPONSABLE_NAME_ARG = "nombre"
    const val RESPONSABLE_ESTANCIA_ARG = "estancia"
    const val NEW_RESPONSABLE = "direccion/nuevo-responsable"
    const val RESPONSABLE_CODE_ARG = "codigo"
    const val RESPONSABLE_INVITE =
        "direccion/nuevo-responsable/codigo?nombre={nombre}&estancia={estancia}&codigo={codigo}"

    fun responsableInvite(name: String, estancia: String, code: String) =
        "direccion/nuevo-responsable/codigo?nombre=${Uri.encode(name)}&estancia=${Uri.encode(estancia)}" +
            "&codigo=${Uri.encode(code)}"

    fun historyList(estanciaId: String? = null) =
        if (estanciaId == null) "historial/lista" else "historial/lista?estanciaId=$estanciaId"

    fun historyEvent(eventId: String) = "historial/evento/$eventId"

    fun personDetail(personId: String) = "estancias/persona/$personId"

    // armado ruta
    fun estanciasList(filter: String? = null) =
        if (filter == null) "estancias/lista" else "estancias/lista?filtro=$filter"

    fun estanciaDetail(estanciaId: String) = "estancias/detalle/$estanciaId"
    fun staffDetail(staffId: String) = "personal/detalle/$staffId"
    fun reports(view: String? = null, estanciaId: String? = null): String {
        val params = listOfNotNull(
            view?.let { "vista=$it" },
            estanciaId?.let { "estanciaId=$it" },
        )
        return if (params.isEmpty()) "reportes/inicio" else "reportes/inicio?" + params.joinToString("&")
    }
}
