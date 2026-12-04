package mx.tec.sonrisas.asistencia.ui.navigation

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.DaycareRepository
import mx.tec.sonrisas.asistencia.data.remote.DaycareDto
import mx.tec.sonrisas.asistencia.location.currentLocation
import mx.tec.sonrisas.asistencia.ui.components.DelayThresholds
import mx.tec.sonrisas.asistencia.ui.components.rememberSonrisasToast
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.DaycareSettingsScreen

// RF-06: la responsable ajusta tolerancias y ubicacion de su estancia (PUT /daycares/{id}).
// Los cambios aplican a los registros nuevos; los ya guardados conservan su estado.
@Composable
internal fun DaycareSettingsDestination(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showSaved = rememberSonrisasToast("Cambios guardados")
    var daycare by remember { mutableStateOf<DaycareDto?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var isLocating by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        DaycareRepository.currentUserDaycare()
            .onSuccess { daycare = it }
            .onFailure { errorMessage = it.message ?: "No se pudo cargar la estancia" }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            errorMessage = "Se necesita el permiso de ubicación"
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            isLocating = true
            errorMessage = null
            val location = currentLocation(context)
            isLocating = false
            if (location == null) {
                errorMessage = "No se pudo obtener tu ubicación. Revisa que el GPS esté activo."
            } else {
                daycare = daycare?.copy(latitude = location.latitude, longitude = location.longitude)
            }
        }
    }

    val current = daycare
    DaycareSettingsScreen(
        daycareName = current?.name.orEmpty(),
        thresholds = current?.let { DelayThresholds(it.lowDelay, it.mediumDelay, it.absence) }
            ?: DelayThresholds.Default,
        onThresholdsChange = { t ->
            daycare = current?.copy(lowDelay = t.lowDelay, mediumDelay = t.mediumDelay, absence = t.absence)
        },
        hasLocation = current?.latitude != null && current.longitude != null,
        radiusMeters = current?.geofenceRadiusMeters ?: 0,
        onRadiusChange = { daycare = current?.copy(geofenceRadiusMeters = it) },
        onUseCurrentLocationClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
        onSaveClick = onSave@{
            val toSave = current ?: return@onSave
            isSaving = true
            errorMessage = null
            scope.launch {
                DaycareRepository.update(toSave)
                    .onSuccess {
                        showSaved()
                        onBack()
                    }
                    .onFailure { errorMessage = it.message ?: "No se pudieron guardar los cambios" }
                isSaving = false
            }
        },
        onBack = onBack,
        isLoading = current == null && errorMessage == null,
        isSaving = isSaving,
        isLocating = isLocating,
        errorMessage = errorMessage,
    )
}
