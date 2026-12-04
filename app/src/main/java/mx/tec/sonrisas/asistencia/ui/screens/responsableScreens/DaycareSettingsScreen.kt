package mx.tec.sonrisas.asistencia.ui.screens.responsableScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import mx.tec.sonrisas.asistencia.ui.components.DelayThresholds
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasOutlinedButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPrimaryButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasStepper
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTopBar
import mx.tec.sonrisas.asistencia.ui.theme.AccentRed
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurple
import mx.tec.sonrisas.asistencia.ui.theme.InkPrimary
import mx.tec.sonrisas.asistencia.ui.theme.InkSoft
import mx.tec.sonrisas.asistencia.ui.theme.LineColor
import mx.tec.sonrisas.asistencia.ui.theme.RadiusLg
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.Spacing
import mx.tec.sonrisas.asistencia.ui.theme.StatusRedTint
import mx.tec.sonrisas.asistencia.ui.theme.SurfaceWhite

// Tolerancias de retardo (RF-06) y ubicacion de la estancia. Solo la responsable la edita.

private const val MAX_MINUTES = 240 // mismo tope que el backend
private const val MINUTES_STEP = 1
private const val RADIUS_STEP = 25
private val RadiusRange = 50..500

@Composable
fun DaycareSettingsScreen(
    daycareName: String,
    thresholds: DelayThresholds,
    onThresholdsChange: (DelayThresholds) -> Unit,
    hasLocation: Boolean,
    radiusMeters: Int,
    onRadiusChange: (Int) -> Unit,
    onUseCurrentLocationClick: () -> Unit,
    onSaveClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    isSaving: Boolean = false,
    isLocating: Boolean = false,
    errorMessage: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgCream)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xl),
    ) {
        Spacer(Modifier.height(Spacing.md))
        SonrisasTopBar(title = "Tolerancias y ubicación", onBack = onBack)
        Spacer(Modifier.height(Spacing.sm))
        Text(text = daycareName, style = SonrisasTextStyle.Body, color = InkSoft)

        if (isLoading) {
            Spacer(Modifier.height(Spacing.xxl))
            CircularProgressIndicator(color = BrandPurple, modifier = Modifier.align(Alignment.CenterHorizontally))
            return@Column
        }

        Spacer(Modifier.height(Spacing.xl))
        SectionTitle("Minutos después de la entrada del turno")
        Spacer(Modifier.height(Spacing.sm))
        SettingsCard {
            ThresholdRow(
                label = "Retardo menor desde",
                value = thresholds.lowDelay,
                range = 0..thresholds.mediumDelay,
                onValueChange = { onThresholdsChange(thresholds.copy(lowDelay = it)) },
            )
            HorizontalDivider(color = LineColor)
            ThresholdRow(
                label = "Retardo mayor desde",
                value = thresholds.mediumDelay,
                range = thresholds.lowDelay..thresholds.absence,
                onValueChange = { onThresholdsChange(thresholds.copy(mediumDelay = it)) },
            )
            HorizontalDivider(color = LineColor)
            ThresholdRow(
                label = "Falta desde",
                value = thresholds.absence,
                range = thresholds.mediumDelay..MAX_MINUTES,
                onValueChange = { onThresholdsChange(thresholds.copy(absence = it)) },
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        ThresholdSummary(thresholds)

        Spacer(Modifier.height(Spacing.xl))
        SectionTitle("Ubicación de la estancia")
        Spacer(Modifier.height(Spacing.sm))
        SettingsCard {
            Text(
                text = if (hasLocation) {
                    "Las entradas fuera de $radiusMeters m se marcan para revisión."
                } else {
                    "Sin ubicación registrada: las entradas no se pueden comparar con la estancia."
                },
                style = SonrisasTextStyle.Body,
                color = InkPrimary,
                modifier = Modifier.padding(vertical = Spacing.md),
            )
            HorizontalDivider(color = LineColor)
            ThresholdRow(
                label = "Radio permitido (m)",
                value = radiusMeters,
                range = RadiusRange,
                step = RADIUS_STEP,
                onValueChange = onRadiusChange,
            )
        }
        Spacer(Modifier.height(Spacing.md))
        SonrisasOutlinedButton(
            text = if (isLocating) "Obteniendo ubicación…" else "Usar mi ubicación actual",
            onClick = onUseCurrentLocationClick,
            leadingIcon = Icons.Outlined.MyLocation,
            enabled = !isLocating && !isSaving,
        )
        Text(
            text = "Úsalo estando dentro de la estancia.",
            style = SonrisasTextStyle.Caption,
            color = InkSoft,
            modifier = Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.xs),
        )

        errorMessage?.let {
            Spacer(Modifier.height(Spacing.lg))
            SonrisasNoticeBanner(
                icon = Icons.Outlined.ErrorOutline,
                message = it,
                containerColor = StatusRedTint,
                iconTint = AccentRed,
            )
        }

        Spacer(Modifier.height(Spacing.xl))
        SonrisasPrimaryButton(
            text = if (isSaving) "Guardando…" else "Guardar cambios",
            onClick = onSaveClick,
            enabled = !isSaving && !isLocating,
            elevated = true,
        )
        Spacer(Modifier.height(Spacing.xl))
    }
}

@Composable
private fun SectionTitle(text: String) {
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
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(SurfaceWhite)
            .padding(horizontal = Spacing.lg),
    ) {
        content()
    }
}

@Composable
private fun ThresholdRow(
    label: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    step: Int = MINUTES_STEP,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = SonrisasTextStyle.Body,
            color = InkPrimary,
            modifier = Modifier.weight(1f),
        )
        SonrisasStepper(value = value, onValueChange = onValueChange, label = label, valueRange = range, step = step)
    }
}

// "A tiempo 0–4 · Retardo menor 5–14 · ..." con los valores elegidos.
@Composable
private fun ThresholdSummary(thresholds: DelayThresholds) {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        DelayThresholds.States.zip(thresholds.rangeLabels()).forEach { (status, range) ->
            Text(
                text = "${status.label}: $range min",
                style = SonrisasTextStyle.Caption,
                color = status.ink,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun DaycareSettingsScreenPreview() {
    SonrisasAsistenciasTheme {
        var thresholds by remember { mutableStateOf(DelayThresholds.Default) }
        DaycareSettingsScreen(
            daycareName = "Sonrisas Cristal - Apodaca",
            thresholds = thresholds,
            onThresholdsChange = { thresholds = it },
            hasLocation = true,
            radiusMeters = 150,
            onRadiusChange = {},
            onUseCurrentLocationClick = {},
            onSaveClick = {},
            onBack = {},
        )
    }
}
