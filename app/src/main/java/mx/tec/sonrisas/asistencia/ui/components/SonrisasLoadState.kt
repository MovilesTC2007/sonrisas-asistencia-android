package mx.tec.sonrisas.asistencia.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import mx.tec.sonrisas.asistencia.data.LoadState
import mx.tec.sonrisas.asistencia.data.remote.ApiException
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurple
import mx.tec.sonrisas.asistencia.ui.theme.InkPrimary
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.Spacing

// Resultado de una carga de red más la forma de repetirla.
data class LoadController<T>(val state: LoadState<T>, val isRefreshing: Boolean, val reload: () -> Unit)

// Lanza la carga al entrar a la pantalla (y otra vez si cambia `key` o se pide reintentar).
@Composable
fun <T> rememberLoad(key: Any? = null, load: suspend () -> Result<T>): LoadController<T> {
    var attempt by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var state by remember { mutableStateOf<LoadState<T>>(LoadState.Loading) }

    LaunchedEffect(key, attempt) {
        if (state is LoadState.Success) refreshing = true else state = LoadState.Loading
        load().fold(
            onSuccess = { state = LoadState.Success(it) },
            onFailure = {
                if (state !is LoadState.Success) {
                    state = LoadState.Error((it as? ApiException)?.message ?: "No se pudo conectar con el servidor")
                }
            },
        )
        refreshing = false
    }
    return LoadController(state, refreshing) { attempt++ }
}

// Muestra carga, error con reintento, o el contenido cuando ya hay datos.
@Composable
fun <T> LoadStateContent(
    controller: LoadController<T>,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
    content: @Composable (T) -> Unit,
) {
    val frame = if (embedded) {
        modifier.fillMaxWidth().padding(vertical = Spacing.xxl)
    } else {
        modifier.fillMaxSize().background(BgCream).padding(Spacing.xl)
    }

    when (val state = controller.state) {
        LoadState.Loading -> Box(frame, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = BrandPurple)
        }

        is LoadState.Error -> Column(
            modifier = frame,
            verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = state.message,
                style = SonrisasTextStyle.Body,
                color = InkPrimary,
                textAlign = TextAlign.Center,
            )
            SonrisasPrimaryButton(text = "Reintentar", onClick = controller.reload)
        }

        is LoadState.Success -> content(state.data)
    }
}
