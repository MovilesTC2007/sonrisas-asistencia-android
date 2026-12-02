package mx.tec.sonrisas.asistencia.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.DaycareAreaRecord
import mx.tec.sonrisas.asistencia.data.StaffRepository
import mx.tec.sonrisas.asistencia.ui.components.rememberSonrisasToast
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.AreaMinimunScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.NewAreaScreen
import mx.tec.sonrisas.asistencia.ui.screens.responsableScreens.StaffArea

@Composable
internal fun AreasDestination(onAddAreaClick: () -> Unit) {
    val scope = rememberCoroutineScope()
    val showSaved = rememberSonrisasToast("Cambios guardados")
    var areas by remember { mutableStateOf<List<DaycareAreaRecord>>(emptyList()) }
    var originalAreas by remember { mutableStateOf<List<DaycareAreaRecord>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(retryKey) {
        isLoading = true
        errorMessage = null
        StaffRepository.getDaycareAreas()
            .onSuccess {
                areas = it
                originalAreas = it
            }
            .onFailure { errorMessage = it.message ?: "No se pudieron cargar las áreas." }
        isLoading = false
    }

    AreaMinimunScreen(
        areas = areas.map { StaffArea(it.name, "", it.minimumActiveStaff, it.id) },
        onMinimumChange = { index, value ->
            areas = areas.mapIndexed { areaIndex, area ->
                if (areaIndex == index) area.copy(minimumActiveStaff = value) else area
            }
        },
        isLoading = isLoading,
        isSaving = isSaving,
        isSaveEnabled = areas != originalAreas && areas.isNotEmpty(),
        errorMessage = errorMessage,
        onRetry = { retryKey++ },
        onAddAreaClick = onAddAreaClick,
        onSaveClick = {
            scope.launch {
                isSaving = true
                errorMessage = null
                for ((edited, original) in areas.zip(originalAreas)) {
                    if (edited == original) continue
                    val result = StaffRepository.updateArea(edited)
                    if (result.isFailure) {
                        errorMessage = result.exceptionOrNull()?.message ?: "No se pudieron guardar las áreas."
                        break
                    }
                }
                if (errorMessage == null) {
                    originalAreas = areas.toList()
                    showSaved()
                }
                isSaving = false
            }
        },
    )
}

internal fun NavGraphBuilder.areaRoutes(navController: NavHostController) {
    pushComposable(ManagementRoutes.NEW_AREA) { entry ->
        val scope = rememberCoroutineScope()
        val showSaved = rememberSonrisasToast("Área agregada")
        var existingNames by remember { mutableStateOf(emptyList<String>()) }
        var isLoading by remember { mutableStateOf(true) }
        var isSaving by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }
        var retryKey by rememberSaveable { mutableIntStateOf(0) }

        LaunchedEffect(retryKey) {
            isLoading = true
            errorMessage = null
            StaffRepository.getDaycareAreas()
                .onSuccess { existingNames = it.map(DaycareAreaRecord::name) }
                .onFailure { errorMessage = it.message ?: "No se pudieron cargar las áreas." }
            isLoading = false
        }

        NewAreaScreen(
            existingNames = existingNames,
            isLoading = isLoading,
            isSaving = isSaving,
            errorMessage = errorMessage,
            onRetry = { retryKey++ },
            onBack = { entry.ifResumed { navController.popBackStack() } },
            onSave = { name, minimum ->
                scope.launch {
                    isSaving = true
                    errorMessage = null
                    StaffRepository.createArea(name, minimum)
                        .onSuccess {
                            showSaved()
                            entry.ifResumed { navController.popBackStack() }
                        }
                        .onFailure { errorMessage = it.message ?: "No se pudo crear el área." }
                    isSaving = false
                }
            },
        )
    }
}
