package mx.tec.sonrisas.asistencia.ui.screens.responsableScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.components.LocationIssue
import mx.tec.sonrisas.asistencia.ui.components.SonrisasBackStyle
import mx.tec.sonrisas.asistencia.ui.components.SonrisasButtonSize
import mx.tec.sonrisas.asistencia.ui.components.SonrisasCoverageRow
import mx.tec.sonrisas.asistencia.ui.components.SonrisasDateField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasFormField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasInfoCard
import mx.tec.sonrisas.asistencia.ui.components.SonrisasInfoTone
import mx.tec.sonrisas.asistencia.ui.components.SonrisasListCard
import mx.tec.sonrisas.asistencia.ui.components.SonrisasLocationNotice
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasOutlinedButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPersonCard
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPrimaryButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasRadioButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasStatCard
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTintedButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTopBar
import mx.tec.sonrisas.asistencia.ui.components.timeGreeting
import mx.tec.sonrisas.asistencia.ui.theme.AccentRed
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurpleDeep
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurpleDeepText
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurpleLight
import mx.tec.sonrisas.asistencia.ui.theme.InkPrimary
import mx.tec.sonrisas.asistencia.ui.theme.InkSoft
import mx.tec.sonrisas.asistencia.ui.theme.RadiusLg
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.Spacing
import mx.tec.sonrisas.asistencia.ui.theme.StatusRedTint

// Dar de baja (RF-11 · CU03). Los motivos deben coincidir con los que acepta el backend.

private val DeactivationReasons = listOf(
    "Renuncia",
    "Término de contrato",
    "Despido",
    "Abandono de trabajo",
    "Otro",
)

@Composable
fun DeactivateStaffScreen(
    modifier: Modifier = Modifier,
    personName: String = "Julia Morales Soto",
    personDetail: String = "Limpieza · Apoyo",
    initialReason: String = "Renuncia",
    lastDay: String = "30 de octubre de 2026",
    onSaveClick: (String) -> Unit = {},
    onBack: () -> Unit = {},
    onLastDayClick: () -> Unit = {},
    isLoading: Boolean = false,
    isSaving: Boolean = false,
    errorMessage: String? = null,
    canSave: Boolean = true,
    onRetry: () -> Unit = {},
) {
    var reason by rememberSaveable { mutableStateOf(initialReason) }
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
                title = "Dar de baja",
                onBack = onBack,
                backStyle = SonrisasBackStyle.Plain,
            )

            Spacer(Modifier.height(Spacing.lg))
            SonrisasPersonCard(name = personName, detail = personDetail)

            Spacer(Modifier.height(Spacing.xxl))
            SonrisasFormField(label = "Motivo") {
                SonrisasListCard(
                    items = DeactivationReasons,
                    verticalPadding = Spacing.xs,
                    modifier = Modifier
                        .shadow(
                            elevation = 8.dp,
                            shape = RadiusLg,
                            ambientColor = BrandPurpleDeep.copy(alpha = 0.08f),
                            spotColor = BrandPurpleDeep.copy(alpha = 0.12f),
                        )
                        .selectableGroup(),
                ) { option ->
                    ReasonRow(
                        text = option,
                        selected = option == reason,
                        onSelect = { reason = option },
                    )
                }
            }

            Spacer(Modifier.height(Spacing.xxl))
            SonrisasFormField(label = "Último día") {
                SonrisasDateField(
                    value = lastDay,
                    label = "Último día",
                    onClick = onLastDayClick,
                )
            }

            if (isLoading) {
                Spacer(Modifier.height(Spacing.md))
                CircularProgressIndicator()
            }
            if (errorMessage != null) {
                Spacer(Modifier.height(Spacing.md))
                SonrisasNoticeBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    message = errorMessage,
                )
                SonrisasPrimaryButton(text = "Reintentar", onClick = onRetry)
            }

            Spacer(Modifier.height(Spacing.xl))
            SonrisasInfoCard(
                message = "Su historial se conserva y cuenta en el reporte de rotación.",
                tone = SonrisasInfoTone.Blue,
            )

            Spacer(Modifier.height(Spacing.xxl + Spacing.sm))
            SonrisasOutlinedButton(
                text = if (isSaving) "Guardando..." else "Confirmar baja",
                onClick = { onSaveClick(reason) },
                leadingIcon = Icons.Outlined.PersonRemove,
                destructive = true,
                enabled = canSave && !isLoading && !isSaving,
                size = SonrisasButtonSize.Large,
            )
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

@Composable
private fun ReasonRow(
    text: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SonrisasRadioButton(selected = selected)
        Spacer(Modifier.width(Spacing.lg))
        Text(
            text = text,
            style = SonrisasTextStyle.Body.copy(
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = InkPrimary,
        )
    }
}

@Preview(name = "Dar de baja", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun DeactivateStaffScreenPreview() {
    SonrisasAsistenciasTheme {
        DeactivateStaffScreen()
    }
}

@Preview(name = "Dar de baja · otro motivo", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun DeactivateStaffScreenOtherReasonPreview() {
    SonrisasAsistenciasTheme {
        DeactivateStaffScreen(initialReason = "Otro")
    }
}

data class AreaCoverage(
    val areaName: String,
    val presentCount: Int,
    val requiredCount: Int,
)

data class StaffingAlert(
    val areaName: String,
    val presentCount: Int,
    val requiredCount: Int,
    val missingPersonName: String?,
)

@Composable
fun ManagerHomeScreen(
    managerName: String,
    daycareName: String = "",
    presentCount: Int,
    delayedCount: Int,
    absentCount: Int,
    coverage: List<AreaCoverage>,
    pendingRequestsCount: Int,
    modifier: Modifier = Modifier,
    staffingAlert: StaffingAlert? = null,
    locationIssue: LocationIssue? = null,
    onMovePersonClick: () -> Unit = {},
    onViewTodayListClick: () -> Unit = {},
    onIncidenceClick: () -> Unit = {},
    onRequestsClick: () -> Unit = {},
    onRegisterMultipleClick: () -> Unit = {},
) {
    val requestsLabel = if (pendingRequestsCount > 0) "Solicitudes ($pendingRequestsCount)" else "Solicitudes"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgCream)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xl),
    ) {
        Spacer(Modifier.height(Spacing.md))
        SonrisasTopBar(title = "${timeGreeting()}, $managerName")
        if (daycareName.isNotBlank()) {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = "Estancia $daycareName",
                style = SonrisasTextStyle.Body,
                color = InkSoft,
            )
        }
        if (locationIssue != null) {
            Spacer(Modifier.height(Spacing.lg))
            SonrisasLocationNotice(issue = locationIssue)
        }
        Spacer(Modifier.height(Spacing.lg))
        if (staffingAlert != null) {
            StaffingAlertCard(alert = staffingAlert)
            Spacer(Modifier.height(Spacing.xl))
            SonrisasPrimaryButton(
                text = "Mover a alguien de área",
                onClick = onMovePersonClick,
            )
            Spacer(Modifier.height(Spacing.md))
            SonrisasTintedButton(
                text = "Ver lista de hoy",
                onClick = onViewTodayListClick,
            )
            Spacer(Modifier.height(Spacing.xxl))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            SonrisasStatCard(
                value = presentCount,
                label = "Presentes",
                status = AttendanceStatus.OnTime,
                modifier = Modifier.weight(1f),
            )
            SonrisasStatCard(
                value = delayedCount,
                label = "Retardos",
                status = AttendanceStatus.MinorDelay,
                modifier = Modifier.weight(1f),
            )
            SonrisasStatCard(
                value = absentCount,
                label = "Faltas",
                status = AttendanceStatus.Absent,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(Spacing.xxl))
        Text(
            text = "Cobertura de hoy",
            style = SonrisasTextStyle.Title,
            color = InkPrimary,
        )
        Spacer(Modifier.height(Spacing.md))
        if (coverage.isEmpty()) {
            Text(
                text = "No hay áreas registradas en esta estancia.",
                style = SonrisasTextStyle.Body,
                color = InkSoft,
            )
        } else {
            SonrisasListCard(items = coverage) { area ->
                SonrisasCoverageRow(
                    label = area.areaName,
                    presentCount = area.presentCount,
                    requiredCount = area.requiredCount,
                    unit = "personas",
                )
            }
        }
        Spacer(Modifier.height(Spacing.xxl))
        Text(
            text = "Organiza tu estancia",
            style = SonrisasTextStyle.Title,
            color = InkPrimary,
        )
        Spacer(Modifier.height(Spacing.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            ShortcutTile(
                icon = Icons.Outlined.WarningAmber,
                label = "Incidencia",
                onClick = onIncidenceClick,
                modifier = Modifier.weight(1f),
            )
            ShortcutTile(
                icon = Icons.Outlined.CheckCircle,
                label = "Reg. Varias Personas",
                onClick = onRegisterMultipleClick,
                modifier = Modifier.weight(1f),
            )
            ShortcutTile(
                icon = Icons.Outlined.Description,
                label = requestsLabel,
                onClick = onRequestsClick,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(Spacing.xl))
    }
}

@Composable
private fun StaffingAlertCard(
    alert: StaffingAlert,
    modifier: Modifier = Modifier,
) {
    val message = alert.missingPersonName?.takeIf(String::isNotBlank)?.let {
        "Hay ${alert.presentCount} de ${alert.requiredCount} personas. " +
            "$it no ha registrado entrada."
    } ?: "Hay ${alert.presentCount} de ${alert.requiredCount} personas registradas hoy."

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(StatusRedTint)
            .padding(Spacing.lg),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(
            imageVector = Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = AccentRed,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${alert.areaName} está por debajo del mínimo",
                style = SonrisasTextStyle.Title,
                color = InkPrimary,
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = message,
                style = SonrisasTextStyle.Body,
                color = InkSoft,
            )
        }
    }
}

@Composable
private fun ShortcutTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RadiusLg,
        color = BrandPurpleLight,
        contentColor = BrandPurpleDeepText,
        modifier = modifier.heightIn(min = 104.dp),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = label,
                style = SonrisasTextStyle.Body.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ManagerHomeScreenPreview() {
    SonrisasAsistenciasTheme {
        ManagerHomeScreen(
            managerName = "Elena",
            presentCount = 17,
            delayedCount = 2,
            absentCount = 1,
            coverage = emptyList(),
            pendingRequestsCount = 2,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ManagerHomeScreenAlertPreview() {
    SonrisasAsistenciasTheme {
        ManagerHomeScreen(
            managerName = "Elena",
            presentCount = 17,
            delayedCount = 2,
            absentCount = 1,
            coverage = emptyList(),
            pendingRequestsCount = 2,
            staffingAlert = StaffingAlert(
                areaName = "Maternales",
                presentCount = 1,
                requiredCount = 2,
                missingPersonName = "Sofía Ramírez",
            ),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ManagerHomeScreenLocationPreview() {
    SonrisasAsistenciasTheme {
        ManagerHomeScreen(
            managerName = "Elena",
            presentCount = 17,
            delayedCount = 2,
            absentCount = 1,
            coverage = emptyList(),
            pendingRequestsCount = 2,
            staffingAlert = StaffingAlert(
                areaName = "Maternales",
                presentCount = 1,
                requiredCount = 2,
                missingPersonName = "Sofía Ramírez",
            ),
            locationIssue = LocationIssue.Suspicious,
        )
    }
}
