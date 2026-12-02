package mx.tec.sonrisas.asistencia.ui.screens.responsableScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import mx.tec.sonrisas.asistencia.data.StaffAreaOption
import mx.tec.sonrisas.asistencia.data.StaffDaycareOption
import mx.tec.sonrisas.asistencia.ui.components.SonrisasBackStyle
import mx.tec.sonrisas.asistencia.ui.components.SonrisasButtonSize
import mx.tec.sonrisas.asistencia.ui.components.SonrisasDateField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasDropdownField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasFormField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasInfoCard
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPersonCard
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPrimaryButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasRouteCard
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTopBar
import mx.tec.sonrisas.asistencia.ui.components.sonrisasCardShadow
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.Spacing

// Traslado entre estancias (RF-27 · CU03, flujo alterno).

@Composable
fun TransferStaffScreen(
    modifier: Modifier = Modifier,
    personName: String = "Ana Martínez López",
    personDetail: String = "Maestra · Lactantes",
    originCenter: String = "Arcoíris",
    destinationCenter: String = "Rayito de Sol",
    startDate: String = "16 nov 2026",
    daycares: List<StaffDaycareOption> = emptyList(),
    selectedDaycareId: String? = null,
    areas: List<StaffAreaOption> = emptyList(),
    selectedAreaId: String? = null,
    onDaycareSelected: (String) -> Unit = {},
    onAreaSelected: (String) -> Unit = {},
    onStartDateClick: () -> Unit = {},
    onSaveClick: () -> Unit = {},
    onBack: () -> Unit = {},
    isLoading: Boolean = false,
    isSaving: Boolean = false,
    errorMessage: String? = null,
    canSave: Boolean = true,
    onRetry: () -> Unit = {},
) {
    val selectedDaycare = daycares.firstOrNull { it.id == selectedDaycareId }
    val selectedArea = areas.firstOrNull { it.id == selectedAreaId }
    val displayedDestination = selectedDaycare?.name ?: destinationCenter
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgCream)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xl),
        ) {
            Spacer(Modifier.height(Spacing.md))
            SonrisasTopBar(
                title = "Trasladar",
                onBack = onBack,
                backStyle = SonrisasBackStyle.Plain,
            )

            Spacer(Modifier.height(Spacing.lg))
            SonrisasPersonCard(name = personName, detail = personDetail)

            Spacer(Modifier.height(Spacing.xl))
            SonrisasFormField(label = "Estancia destino") {
                SonrisasDropdownField(
                    value = selectedDaycare?.name.orEmpty(),
                    options = daycares.map { it.name },
                    onSelect = { name ->
                        daycares.firstOrNull { it.name == name }?.let { onDaycareSelected(it.id) }
                    },
                    label = "Estancia destino",
                )
            }

            Spacer(Modifier.height(Spacing.xl))
            SonrisasRouteCard(
                from = originCenter,
                to = displayedDestination,
                modifier = Modifier.sonrisasCardShadow(),
            )

            Spacer(Modifier.height(Spacing.xl))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                SonrisasFormField(label = "A partir del", modifier = Modifier.weight(1f)) {
                    SonrisasDateField(
                        value = startDate,
                        label = "A partir del",
                        onClick = onStartDateClick,
                        showIcon = false,
                    )
                }
                SonrisasFormField(label = "Área nueva", modifier = Modifier.weight(1f)) {
                    SonrisasDropdownField(
                        value = selectedArea?.name.orEmpty(),
                        options = areas.map { it.name },
                        onSelect = { name ->
                            areas.firstOrNull { it.name == name }?.let { onAreaSelected(it.id) }
                        },
                        label = "Área nueva",
                    )
                }
            }

            if (isLoading) {
                Spacer(Modifier.height(Spacing.lg))
                CircularProgressIndicator()
            }
            if (errorMessage != null) {
                Spacer(Modifier.height(Spacing.lg))
                SonrisasNoticeBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    message = errorMessage,
                )
                SonrisasPrimaryButton(text = "Reintentar", onClick = onRetry)
            }

            Spacer(Modifier.height(Spacing.xl))
            SonrisasInfoCard(
                message = "El traslado a $displayedDestination se aplicará al confirmar y conservará su historial.",
            )

            Spacer(Modifier.height(Spacing.xxl + Spacing.sm))
            SonrisasPrimaryButton(
                text = if (isSaving) "Trasladando..." else "Confirmar traslado",
                onClick = {
                    onSaveClick()
                },
                enabled = canSave &&
                    !isLoading &&
                    !isSaving &&
                    selectedDaycareId != null &&
                    selectedAreaId != null,
                size = SonrisasButtonSize.Large,
                elevated = true,
            )
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

@Preview(name = "Trasladar", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun TransferStaffScreenPreview() {
    SonrisasAsistenciasTheme {
        TransferStaffScreen()
    }
}
