package mx.tec.sonrisas.asistencia.ui.screens.responsableScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import mx.tec.sonrisas.asistencia.data.ManagerHomeData
import mx.tec.sonrisas.asistencia.data.ManagerHomeRepository
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPrimaryButton
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.Spacing

@Composable
fun ResponsableHomeScreen(
    onMovePersonClick: () -> Unit = {},
    onViewTodayListClick: () -> Unit = {},
    onIncidenceClick: () -> Unit = {},
    onRequestsClick: () -> Unit = {},
    onRegisterMultipleClick: () -> Unit = {},
) {
    var dashboard by remember { mutableStateOf<ManagerHomeData?>(null) }
    var isLoading by rememberSaveable { mutableStateOf(true) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var retryKey by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(retryKey) {
        dashboard = null
        isLoading = true
        errorMessage = null
        ManagerHomeRepository.getManagerHomeData()
            .onSuccess { dashboard = it }
            .onFailure { errorMessage = it.message ?: "No se pudo cargar el inicio." }
        isLoading = false
    }

    val loadedDashboard = dashboard
    when {
        isLoading -> ManagerHomeLoadingState()
        loadedDashboard == null -> ManagerHomeErrorState(
            message = errorMessage ?: "No se pudo cargar el inicio.",
            onRetry = { retryKey++ },
        )
        else -> ManagerHomeScreen(
            managerName = loadedDashboard.managerName,
            daycareName = loadedDashboard.daycareName,
            presentCount = loadedDashboard.presentCount,
            delayedCount = loadedDashboard.delayedCount,
            absentCount = loadedDashboard.absentCount,
            coverage = loadedDashboard.coverage.map {
                AreaCoverage(
                    areaName = it.areaName,
                    presentCount = it.presentCount,
                    requiredCount = it.requiredCount,
                )
            },
            pendingRequestsCount = loadedDashboard.pendingRequestsCount,
            staffingAlert = loadedDashboard.staffingAlert?.let {
                StaffingAlert(
                    areaName = it.areaName,
                    presentCount = it.presentCount,
                    requiredCount = it.requiredCount,
                    missingPersonName = it.missingPersonName,
                )
            },
            onMovePersonClick = onMovePersonClick,
            onViewTodayListClick = onViewTodayListClick,
            onIncidenceClick = onIncidenceClick,
            onRequestsClick = onRequestsClick,
            onRegisterMultipleClick = onRegisterMultipleClick,
        )
    }
}

@Composable
private fun ManagerHomeLoadingState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCream)
            .statusBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ManagerHomeErrorState(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCream)
            .statusBarsPadding()
            .padding(horizontal = Spacing.xl),
        verticalArrangement = Arrangement.Center,
    ) {
        SonrisasNoticeBanner(
            icon = Icons.Outlined.ErrorOutline,
            message = message,
        )
        Spacer(Modifier.height(Spacing.lg))
        SonrisasPrimaryButton(text = "Reintentar", onClick = onRetry)
    }
}
