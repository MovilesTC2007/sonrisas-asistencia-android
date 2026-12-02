package mx.tec.sonrisas.asistencia.ui.screens.generalScreens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.location.checkWithinDaycareRange
import mx.tec.sonrisas.asistencia.ui.components.LocationIssue
import mx.tec.sonrisas.asistencia.ui.components.SonrisasHeroBadge
import mx.tec.sonrisas.asistencia.ui.components.SonrisasIconChip
import mx.tec.sonrisas.asistencia.ui.components.SonrisasLocationNotice
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPrimaryButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTopBar
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurpleDeepText
import mx.tec.sonrisas.asistencia.ui.theme.InkSoft
import mx.tec.sonrisas.asistencia.ui.theme.RadiusLg
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.Spacing
import mx.tec.sonrisas.asistencia.ui.theme.SurfaceWhite

// se añade acciones
@Composable
fun LocationRequestScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onAllowLocation: () -> Unit = {},
    // Fuera del radio de la estancia: el registro se va a revision (issue #30).
    onOutOfRange: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(false) }
    var issue by remember { mutableStateOf<LocationIssue?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }

    // Con el permiso concedido valida la ubicacion contra la estancia.
    fun checkLocation() {
        scope.launch {
            isChecking = true
            issue = null
            val result = checkWithinDaycareRange(context)
            isChecking = false
            when (result) {
                null -> onAllowLocation()
                LocationIssue.OutOfRange -> onOutOfRange()
                else -> issue = result
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) checkLocation()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgCream)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xl),
        ) {
            Spacer(Modifier.height(Spacing.md))
            SonrisasTopBar(title = "Permisos de ubicación", onBack = onBack)

            Spacer(Modifier.height(Spacing.hero))
            LocationHero()

            Spacer(Modifier.height(Spacing.xxl))
            Text(
                text = "Solo usamos tu ubicación al momento de registrar tu entrada " +
                    "o salida, para confirmar que estás en la estancia. " +
                    "No rastreamos tu ubicación.",
                style = SonrisasTextStyle.Body,
                color = InkSoft,
                modifier = Modifier.padding(horizontal = Spacing.xs),
            )

            Spacer(Modifier.height(Spacing.xxl))
            PrivacyNoteCard(
                text = "Tu privacidad importa. El permiso se usa únicamente en ese momento.",
            )
            Spacer(Modifier.height(Spacing.xxl))

            // Avisos solo cuando algo fallo; tocarlos reintenta.
            if (permissionDenied) {
                SonrisasNoticeBanner(
                    icon = Icons.Outlined.LocationOff,
                    message = "Permiso de ubicación denegado · Lo necesitamos para registrar tu asistencia",
                )
                Spacer(Modifier.height(Spacing.lg))
            }
            issue?.let {
                SonrisasLocationNotice(issue = it, onClick = { checkLocation() })
                Spacer(Modifier.height(Spacing.lg))
            }
        }

        SonrisasPrimaryButton(
            text = if (isChecking) "Verificando ubicación…" else "Permitir ubicación",
            onClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
            enabled = !isChecking,
            leadingIcon = Icons.Outlined.LocationOn,
            modifier = Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.sm, bottom = Spacing.lg),
        )
    }
}

@Composable
private fun LocationHero() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SonrisasHeroBadge(icon = Icons.Outlined.LocationOn) // se llama al circulo
        Spacer(Modifier.height(Spacing.xxl))
        Text(
            text = "Solo al registrar\ntu entrada o salida",
            style = SonrisasTextStyle.Display,
            color = BrandPurpleDeepText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PrivacyNoteCard(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(SurfaceWhite)
            .padding(horizontal = Spacing.lg, vertical = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        SonrisasIconChip(icon = Icons.Outlined.Lock)
        Spacer(Modifier.width(Spacing.md))
        Text(
            text = text,
            style = SonrisasTextStyle.Caption,
            color = InkSoft,
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun LocationRequestScreenPreview() {
    SonrisasAsistenciasTheme {
        LocationRequestScreen()
    }
}
