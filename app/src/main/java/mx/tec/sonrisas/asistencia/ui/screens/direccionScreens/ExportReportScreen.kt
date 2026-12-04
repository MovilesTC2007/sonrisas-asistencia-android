package mx.tec.sonrisas.asistencia.ui.screens.direccionScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.tec.sonrisas.asistencia.ui.components.SonrisasDateField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasDropdownField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasFilterChip
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasOutlinedButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPeriodNavigator
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPrimaryButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasRadioButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasSegmentedControl
import mx.tec.sonrisas.asistencia.ui.theme.AccentGreen
import mx.tec.sonrisas.asistencia.ui.theme.AccentRed
import mx.tec.sonrisas.asistencia.ui.theme.InkPrimary
import mx.tec.sonrisas.asistencia.ui.theme.InkSoft
import mx.tec.sonrisas.asistencia.ui.theme.LineColor
import mx.tec.sonrisas.asistencia.ui.theme.RadiusLg
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.Spacing
import mx.tec.sonrisas.asistencia.ui.theme.StatusGreenTint
import mx.tec.sonrisas.asistencia.ui.theme.StatusRedTint
import mx.tec.sonrisas.asistencia.ui.theme.SurfaceWhite

enum class ReportType(val label: String, val detail: String) {
    Attendance("Asistencias", "Entrada, salida y estado de cada persona por día"),
    Incidents("Faltas, retardos e incidencias", "Solo faltas, retardos y salidas anticipadas"),
    Coverage("Cobertura por estancia", "Presentes contra requeridos por estancia y día"),
    Turnover("Rotación: altas, bajas y ausentismo", "Resumen por estancia en el periodo"),
    StaffMovements("Movimientos de personal", "Altas, bajas y cambios con quién los registró"),
}

enum class ReportPeriod(val label: String) {
    Week("Semana"),
    Month("Mes"),
    Custom("Rango"),
}

enum class ReportFormat(val label: String) { Pdf("PDF"), Excel("Excel") }

// Estado de la última descarga.
sealed interface ExportStatus {
    data object Idle : ExportStatus
    data object Downloading : ExportStatus
    data class Failed(val message: String) : ExportStatus
    data class Saved(val fileName: String, val inDownloads: Boolean) : ExportStatus
}

// rangeLabel: texto del periodo elegido ("30 nov – 6 dic", "Noviembre 2026").
// Para Semana/Mes se navega con onPrevious/onNext; para Rango se eligen las dos fechas.
@Composable
fun ExportContent(
    reportType: ReportType,
    onReportTypeChange: (ReportType) -> Unit,
    estancia: String,
    estanciaOptions: List<String>,
    onEstanciaChange: (String) -> Unit,
    period: ReportPeriod,
    onPeriodChange: (ReportPeriod) -> Unit,
    rangeLabel: String,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    customFromLabel: String,
    customToLabel: String,
    onCustomFromClick: () -> Unit,
    onCustomToClick: () -> Unit,
    format: ReportFormat,
    onFormatChange: (ReportFormat) -> Unit,
    status: ExportStatus,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
) {
    val downloading = status is ExportStatus.Downloading

    Column(modifier = modifier) {
        FieldLabel(text = "Qué reporte")
        Spacer(Modifier.height(Spacing.sm))
        ReportTypeCard(selected = reportType, onSelect = onReportTypeChange)

        Spacer(Modifier.height(Spacing.xl))
        FieldLabel(text = "Estancias")
        Spacer(Modifier.height(Spacing.sm))
        SonrisasDropdownField(
            value = estancia,
            options = estanciaOptions,
            onSelect = onEstanciaChange,
            label = "estancias",
        )

        Spacer(Modifier.height(Spacing.xl))
        FieldLabel(text = "Periodo")
        Spacer(Modifier.height(Spacing.sm))
        SonrisasSegmentedControl(
            options = ReportPeriod.entries,
            selected = period,
            onSelect = onPeriodChange,
            label = { it.label },
        )
        Spacer(Modifier.height(Spacing.md))
        if (period == ReportPeriod.Custom) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SonrisasDateField(
                    value = customFromLabel,
                    label = "Desde",
                    onClick = onCustomFromClick,
                    modifier = Modifier.weight(1f),
                    showIcon = false,
                )
                SonrisasDateField(
                    value = customToLabel,
                    label = "Hasta",
                    onClick = onCustomToClick,
                    modifier = Modifier.weight(1f),
                    showIcon = false,
                )
            }
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = "Máximo 93 días. Las fechas futuras no se incluyen.",
                style = SonrisasTextStyle.Caption,
                color = InkSoft,
                modifier = Modifier.padding(horizontal = Spacing.xs),
            )
        } else {
            SonrisasPeriodNavigator(
                label = rangeLabel,
                onPrevious = onPrevious,
                onNext = onNext,
                previousDescription = if (period == ReportPeriod.Week) "Semana anterior" else "Mes anterior",
                nextDescription = if (period == ReportPeriod.Week) "Semana siguiente" else "Mes siguiente",
            )
        }

        Spacer(Modifier.height(Spacing.xl))
        FieldLabel(text = "Formato")
        Spacer(Modifier.height(Spacing.xs))
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            ReportFormat.entries.forEach { option ->
                SonrisasFilterChip(
                    text = option.label,
                    selected = option == format,
                    onClick = { onFormatChange(option) },
                )
            }
        }
        if (format == ReportFormat.Pdf) {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = "Para periodos largos con todas las estancias conviene Excel.",
                style = SonrisasTextStyle.Caption,
                color = InkSoft,
                modifier = Modifier.padding(horizontal = Spacing.xs),
            )
        }

        ExportResult(status = status, onOpenClick = onOpenClick, onShareClick = onShareClick)

        Spacer(Modifier.height(Spacing.xl))
        SonrisasPrimaryButton(
            text = when (status) {
                ExportStatus.Downloading -> "Generando reporte…"
                is ExportStatus.Failed -> "Reintentar"
                else -> "Descargar reporte"
            },
            onClick = onDownloadClick,
            leadingIcon = Icons.Outlined.Download,
            enabled = !downloading,
            elevated = true,
        )
    }
}

// Aviso de error, o de reporte guardado con sus botones para abrirlo o compartirlo.
@Composable
private fun ExportResult(status: ExportStatus, onOpenClick: () -> Unit, onShareClick: () -> Unit) {
    when (status) {
        is ExportStatus.Failed -> {
            Spacer(Modifier.height(Spacing.xl))
            SonrisasNoticeBanner(
                icon = Icons.Outlined.ErrorOutline,
                message = status.message,
                containerColor = StatusRedTint,
                iconTint = AccentRed,
            )
        }

        is ExportStatus.Saved -> {
            Spacer(Modifier.height(Spacing.xl))
            SonrisasNoticeBanner(
                icon = Icons.Outlined.CheckCircle,
                message = if (status.inDownloads) {
                    "Guardado en Descargas: ${status.fileName}"
                } else {
                    "Reporte listo: ${status.fileName}"
                },
                containerColor = StatusGreenTint,
                iconTint = AccentGreen,
            )
            Spacer(Modifier.height(Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SonrisasOutlinedButton(
                    text = "Abrir",
                    onClick = onOpenClick,
                    leadingIcon = Icons.Outlined.OpenInNew,
                    modifier = Modifier.weight(1f),
                )
                SonrisasOutlinedButton(
                    text = "Compartir",
                    onClick = onShareClick,
                    leadingIcon = Icons.Outlined.Share,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        else -> Unit
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = SonrisasTextStyle.Body,
        color = InkSoft,
        modifier = Modifier
            .padding(horizontal = Spacing.xs)
            .semantics { heading() },
    )
}

@Composable
private fun ReportTypeCard(
    selected: ReportType,
    onSelect: (ReportType) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(SurfaceWhite)
            .selectableGroup(),
    ) {
        val options = ReportType.entries
        options.forEachIndexed { index, option ->
            ReportTypeRow(
                label = option.label,
                detail = option.detail,
                selected = option == selected,
                onClick = { onSelect(option) },
            )
            if (index < options.lastIndex) {
                HorizontalDivider(
                    color = LineColor,
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                )
            }
        }
    }
}

@Composable
private fun ReportTypeRow(label: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SonrisasRadioButton(selected = selected)
        Spacer(Modifier.width(Spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = SonrisasTextStyle.Body.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = InkPrimary,
            )
            Text(
                text = detail,
                style = SonrisasTextStyle.Caption,
                color = InkSoft,
            )
        }
    }
}
