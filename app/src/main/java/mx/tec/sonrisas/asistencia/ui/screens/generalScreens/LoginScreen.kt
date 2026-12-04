package mx.tec.sonrisas.asistencia.ui.screens.generalScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPrimaryButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTextField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTextLink
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTintedButton
import mx.tec.sonrisas.asistencia.ui.theme.AccentRed
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurpleDeep
import mx.tec.sonrisas.asistencia.ui.theme.InkFaint
import mx.tec.sonrisas.asistencia.ui.theme.InkPrimary
import mx.tec.sonrisas.asistencia.ui.theme.InkSoft
import mx.tec.sonrisas.asistencia.ui.theme.RadiusLg
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.Spacing
import mx.tec.sonrisas.asistencia.ui.theme.SurfaceWhite

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    // Segundos que faltan del bloqueo por intentos fallidos; 0 = sin bloqueo.
    lockedSeconds: Int = 0,
    onLogin: (email: String, password: String) -> Unit = { _, _ -> },
    onForgotPassword: () -> Unit = {},
    onInviteCode: () -> Unit = {},
) {
    // rememberSaveable: los campos sobreviven a la rotacion.
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    Column(
        // correction para el fondo
        modifier = modifier
            .fillMaxSize()
            .background(BgCream)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.xxl, bottom = Spacing.lg)
                .clip(RadiusLg)
                .background(BrandPurpleDeep)
                .padding(Spacing.lg),
        ) {
            Text(
                text = "Hola de nuevo",
                style = SonrisasTextStyle.Title,
                color = SurfaceWhite,
            )
            Text(
                text = "Sonrisas de Cristal · Personal",
                style = SonrisasTextStyle.Caption,
                color = SurfaceWhite.copy(alpha = 0.72f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RadiusLg)
                .background(SurfaceWhite)
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        ) {
            SonrisasTextField(
                value = email,
                onValueChange = { email = it },
                label = "Correo electrónico",
                icon = Icons.Outlined.Email,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
            )
            Spacer(modifier = Modifier.height(Spacing.md))
            SonrisasTextField(
                value = password,
                onValueChange = { password = it },
                label = "Contraseña",
                icon = Icons.Outlined.Lock,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onLogin(email, password) }),
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingContent = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) {
                                Icons.Outlined.Visibility
                            } else {
                                Icons.Outlined.VisibilityOff
                            },
                            contentDescription = if (passwordVisible) {
                                "Ocultar contraseña"
                            } else {
                                "Mostrar contraseña"
                            },
                            tint = InkFaint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        }

        if (lockedSeconds > 0) {
            Spacer(modifier = Modifier.height(Spacing.md))
            LoginLockedTab(secondsLeft = lockedSeconds)
        } else if (errorMessage != null) {
            Spacer(modifier = Modifier.height(Spacing.md))
            SonrisasNoticeBanner(icon = Icons.Outlined.ErrorOutline, message = errorMessage)
        }

        Spacer(modifier = Modifier.height(Spacing.lg))
        SonrisasPrimaryButton(
            text = if (isLoading) "Entrando..." else "Entrar",
            enabled = !isLoading && lockedSeconds == 0,
            onClick = { onLogin(email, password) },
        )
        Spacer(modifier = Modifier.height(Spacing.sm))
        SonrisasTextLink(
            text = "¿Olvidaste tu contraseña?",
            onClick = onForgotPassword,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(Spacing.sm))
        SonrisasTintedButton(text = "Código de invitación", onClick = onInviteCode)
        Spacer(modifier = Modifier.height(Spacing.xxl))
    }
}

// Aviso de bloqueo dentro del Login; liveRegion hace que el lector de pantalla lo anuncie.
@Composable
private fun LoginLockedTab(secondsLeft: Int, modifier: Modifier = Modifier) {
    val countdown = "%d:%02d".format(secondsLeft / SECONDS_PER_MINUTE, secondsLeft % SECONDS_PER_MINUTE)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(AccentRed.copy(alpha = 0.12f))
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = AccentRed,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(Spacing.md))
        Column {
            Text(text = "Demasiados intentos", style = SonrisasTextStyle.Button, color = InkPrimary)
            Text(
                text = "Por seguridad, espera $countdown para volver a intentar.",
                style = SonrisasTextStyle.Body,
                color = InkSoft,
            )
        }
    }
}

private const val SECONDS_PER_MINUTE = 60

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun LoginScreenPreview() {
    SonrisasAsistenciasTheme {
        LoginScreen()
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun LoginScreenLockedPreview() {
    SonrisasAsistenciasTheme {
        LoginScreen(lockedSeconds = 42)
    }
}
