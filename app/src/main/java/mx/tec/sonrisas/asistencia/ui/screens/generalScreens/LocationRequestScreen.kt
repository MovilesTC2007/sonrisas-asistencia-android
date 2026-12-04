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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import mx.tec.sonrisas.asistencia.ui.components.SonrisasHeroBadge
import mx.tec.sonrisas.asistencia.ui.components.SonrisasIconChip
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasOutlinedButton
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

// Solo pide el permiso. La ubicacion se compara con la estancia al registrar la entrada.
// Sin permiso se puede seguir: esos registros se marcan para revision.
@Composable
fun LocationRequestScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onContinue: () -> Unit = {},
) {
    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) onContinue()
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
                text = "Solo usamos tu ubicación al momento de registrar tu entrada, " +
                    "para confirmar que estás en la estancia. No guardamos ni rastreamos tu ubicación.",
                style = SonrisasTextStyle.Body,
                color = InkSoft,
                modifier = Modifier.padding(horizontal = Spacing.xs),
            )

            Spacer(Modifier.height(Spacing.xxl))
            PrivacyNoteCard(
                text = "Tu privacidad importa. El permiso se usa únicamente en ese momento.",
            )
            Spacer(Modifier.height(Spacing.xxl))

            if (permissionDenied) {
                SonrisasNoticeBanner(
                    icon = Icons.Outlined.LocationOff,
                    message = "Permiso de ubicación denegado · Tus registros se marcarán para revisión",
                )
                Spacer(Modifier.height(Spacing.lg))
            }
        }

        SonrisasPrimaryButton(
            text = "Permitir ubicación",
            onClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
            leadingIcon = Icons.Outlined.LocationOn,
            modifier = Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.sm),
        )
        if (permissionDenied) {
            SonrisasOutlinedButton(
                text = "Continuar sin ubicación",
                onClick = onContinue,
                modifier = Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.sm),
            )
        }
        Spacer(Modifier.height(Spacing.lg))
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
            text = "Solo al registrar\ntu entrada",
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
