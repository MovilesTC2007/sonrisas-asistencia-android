package mx.tec.sonrisas.asistencia.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GpsNotFixed
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.WrongLocation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import mx.tec.sonrisas.asistencia.data.remote.ApiError
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.Spacing

// Aviso de ubicación para el registro de asistencia. Reutiliza SonrisasNoticeBanner,
// así que se ve igual que el de "Sin conexión" (fondo durazno, icono naranja).
// Las pantallas reciben un LocationIssue? y solo lo muestran cuando no es null.
enum class LocationIssue(val icon: ImageVector, val message: String) {
    // Los cuatro estados del issue #30 al validar la ubicación contra el API.
    Error(
        icon = Icons.Outlined.ErrorOutline,
        message = "No se pudo obtener la ubicación · Intenta de nuevo",
    ),
    NoConnection(
        icon = Icons.Outlined.CloudOff,
        message = "Sin conexión · No se pudo validar la ubicación",
    ),
    Delay(
        icon = Icons.Outlined.HourglassEmpty,
        message = "La ubicación está tardando · Reintentando…",
    ),
    OutOfRange(
        icon = Icons.Outlined.WrongLocation,
        message = "Fuera del rango de la estancia · El registro se marcará para revisión",
    ),

    // Estados previos (se conservan para avisos de calidad del GPS).
    Imprecise(
        icon = Icons.Outlined.GpsNotFixed,
        message = "Ubicación poco precisa · El registro se marcará para revisión",
    ),
    Suspicious(
        icon = Icons.Outlined.WrongLocation,
        message = "Ubicación sospechosa · No coincide con la estancia. Se marcará para revisión",
    ),
    ;

    companion object {
        // Traduce un fallo de red al aviso de ubicación correspondiente.
        fun fromApiError(error: ApiError?): LocationIssue = when (error) {
            ApiError.NoConnection -> NoConnection
            ApiError.Timeout -> Delay
            is ApiError.Server, null -> Error
        }
    }
}

@Composable
fun SonrisasLocationNotice(
    issue: LocationIssue,
    modifier: Modifier = Modifier,
    // Opcional: tocar el aviso reintenta (ej. sin conexion o retardo).
    onClick: (() -> Unit)? = null,
) {
    SonrisasNoticeBanner(
        icon = issue.icon,
        message = issue.message,
        modifier = modifier,
        onClick = onClick,
    )
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SonrisasLocationNoticePreview() {
    SonrisasAsistenciasTheme {
        Column(
            modifier = Modifier.padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            SonrisasLocationNotice(issue = LocationIssue.Imprecise)
            SonrisasLocationNotice(issue = LocationIssue.Suspicious)
        }
    }
}
