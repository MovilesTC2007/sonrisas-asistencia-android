package mx.tec.sonrisas.asistencia.ui.screens.responsableScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mx.tec.sonrisas.asistencia.ui.components.SonrisasAvatar
import mx.tec.sonrisas.asistencia.ui.components.SonrisasDropdownField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPrimaryButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasShiftSchedule
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTextField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTopBar
import mx.tec.sonrisas.asistencia.ui.components.WeekDay
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.InkFaint
import mx.tec.sonrisas.asistencia.ui.theme.InkPrimary
import mx.tec.sonrisas.asistencia.ui.theme.InkSoft
import mx.tec.sonrisas.asistencia.ui.theme.LineColor
import mx.tec.sonrisas.asistencia.ui.theme.RadiusLg
import mx.tec.sonrisas.asistencia.ui.theme.RadiusMd
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTypography
import mx.tec.sonrisas.asistencia.ui.theme.Spacing
import mx.tec.sonrisas.asistencia.ui.theme.SurfaceLilac
import mx.tec.sonrisas.asistencia.ui.theme.SurfaceWhite

@Composable
fun AssignShiftScreen(
    staffName: String,
    onStaffNameChange: (String) -> Unit,
    roleName: String,
    roleOptions: List<String>,
    onRoleSelected: (String) -> Unit,
    selectedDays: Set<WeekDay>,
    onDayToggle: (WeekDay) -> Unit,
    entryTime: String,
    exitTime: String,
    areaName: String,
    areaOptions: List<String>,
    onAreaSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    coverageWarning: String? = null,
    timeError: String? = null,
    onBackClick: () -> Unit = {},
    onEntryTimeClick: () -> Unit = {},
    onExitTimeClick: () -> Unit = {},
    onSaveClick: () -> Unit = {},
    isLoading: Boolean = false,
    isSaving: Boolean = false,
    errorMessage: String? = null,
    canSave: Boolean = true,
    onRetry: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgCream)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xl),
    ) {
        Spacer(Modifier.height(Spacing.md))
        SonrisasTopBar(title = "Editar personal", onBack = onBackClick)
        Spacer(Modifier.height(Spacing.lg))
        StaffSummaryCard(name = staffName, roleSummary = "$roleName · $areaName")
        Spacer(Modifier.height(Spacing.lg))
        FieldLabel(text = "Modificar nombre")
        Spacer(Modifier.height(Spacing.sm))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RadiusMd)
                .background(SurfaceWhite)
                .border(width = 1.dp, color = LineColor, shape = RadiusMd)
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        ) {
            SonrisasTextField(
                value = staffName,
                onValueChange = onStaffNameChange,
                label = "Nombre completo",
                icon = Icons.Outlined.Person,
            )
        }
        Spacer(Modifier.height(Spacing.lg))
        FieldLabel(text = "Puesto")
        Spacer(Modifier.height(Spacing.sm))
        SonrisasDropdownField(
            value = roleName,
            options = roleOptions,
            onSelect = onRoleSelected,
            label = "Puesto",
        )
        Spacer(Modifier.height(Spacing.lg))
        SonrisasShiftSchedule(
            selectedDays = selectedDays,
            onDayToggle = onDayToggle,
            entryTime = entryTime,
            exitTime = exitTime,
            onEntryTimeClick = onEntryTimeClick,
            onExitTimeClick = onExitTimeClick,
        )
        if (timeError != null) {
            Spacer(Modifier.height(Spacing.md))
            SonrisasNoticeBanner(
                icon = Icons.Outlined.ErrorOutline,
                message = timeError,
            )
        }
        Spacer(Modifier.height(Spacing.lg))
        FieldLabel(text = "Área")
        Spacer(Modifier.height(Spacing.sm))
        SonrisasDropdownField(
            value = areaName,
            options = areaOptions,
            onSelect = onAreaSelected,
            label = "Área",
        )
        if (coverageWarning != null) {
            Spacer(Modifier.height(Spacing.lg))
            SonrisasNoticeBanner(
                icon = Icons.Outlined.ErrorOutline,
                message = coverageWarning,
            )
        }
        Spacer(Modifier.height(Spacing.lg))
        Text(
            text = "La hora de entrada es la que se usa para calcular retardos.",
            style = SonrisasTextStyle.Body,
            color = InkFaint,
        )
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
        SonrisasPrimaryButton(
            text = if (isSaving) "Guardando..." else "Guardar cambios",
            onClick = onSaveClick,
            enabled = canSave &&
                !isLoading &&
                !isSaving &&
                staffName.isNotBlank() &&
                selectedDays.isNotEmpty() &&
                timeError == null,
        )
        Spacer(Modifier.height(Spacing.xxl))
    }
}

@Composable
private fun StaffSummaryCard(
    name: String,
    roleSummary: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(SurfaceLilac)
            .padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        SonrisasAvatar(name = name)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = SonrisasTextStyle.Title,
                color = InkPrimary,
            )
            Text(
                text = roleSummary,
                style = SonrisasTextStyle.Body,
                color = InkSoft,
            )
        }
    }
}

@Composable
private fun FieldLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = SonrisasTypography.titleMedium,
        color = InkFaint,
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun EditStaffScreenPreview() {
    SonrisasAsistenciasTheme {
        var staffName by remember { mutableStateOf("María Torres Díaz") }
        var selectedDays by remember {
            mutableStateOf(
                setOf(
                    WeekDay.Monday,
                    WeekDay.Tuesday,
                    WeekDay.Wednesday,
                    WeekDay.Thursday,
                    WeekDay.Friday,
                ),
            )
        }
        AssignShiftScreen(
            staffName = staffName,
            onStaffNameChange = { staffName = it },
            roleName = "Maestra",
            roleOptions = listOf("Maestra", "Asistente", "Cocina"),
            onRoleSelected = {},
            selectedDays = selectedDays,
            onDayToggle = { day ->
                selectedDays = if (day in selectedDays) selectedDays - day else selectedDays + day
            },
            entryTime = "8:00",
            exitTime = "16:00",
            areaName = "Preescolar",
            areaOptions = listOf("Lactantes", "Maternales", "Preescolar"),
            onAreaSelected = {},
            coverageWarning = "Si mueves a María a Preescolar, Maternales queda con 1 de 2 personas.",
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun EditStaffScreenNoDaysPreview() {
    SonrisasAsistenciasTheme {
        var staffName by remember { mutableStateOf("María Torres Díaz") }
        var selectedDays by remember { mutableStateOf(emptySet<WeekDay>()) }
        AssignShiftScreen(
            staffName = staffName,
            onStaffNameChange = { staffName = it },
            roleName = "Maestra",
            roleOptions = listOf("Maestra", "Asistente", "Cocina"),
            onRoleSelected = {},
            selectedDays = selectedDays,
            onDayToggle = { day ->
                selectedDays = if (day in selectedDays) selectedDays - day else selectedDays + day
            },
            entryTime = "8:00",
            exitTime = "16:00",
            areaName = "Maternales",
            areaOptions = listOf("Lactantes", "Maternales", "Preescolar"),
            onAreaSelected = {},
        )
    }
}
