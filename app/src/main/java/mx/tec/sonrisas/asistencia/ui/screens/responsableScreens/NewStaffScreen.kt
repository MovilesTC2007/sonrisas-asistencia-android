package mx.tec.sonrisas.asistencia.ui.screens.responsableScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import mx.tec.sonrisas.asistencia.data.NewStaffOptions
import mx.tec.sonrisas.asistencia.data.StaffPositionOption
import mx.tec.sonrisas.asistencia.data.StaffRepository
import mx.tec.sonrisas.asistencia.ui.components.SonrisasFilterChip
import mx.tec.sonrisas.asistencia.ui.components.SonrisasFormField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasInfoCard
import mx.tec.sonrisas.asistencia.ui.components.SonrisasInputField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPrimaryButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTextLink
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTopBar
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurple
import mx.tec.sonrisas.asistencia.ui.theme.RadiusPill
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.Spacing

@Composable
fun NewStaffScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onSaveClick: (name: String, detail: String, code: String) -> Unit = { _, _, _ -> },
) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var selectedPositionId by rememberSaveable { mutableStateOf<String?>(null) }
    var options by remember { mutableStateOf<NewStaffOptions?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(retryKey) {
        isLoading = true
        errorMessage = null
        StaffRepository.getNewStaffOptions()
            .onSuccess { loaded ->
                options = loaded
                if (loaded.positions.none { it.id == selectedPositionId }) {
                    selectedPositionId = loaded.positions.firstOrNull()?.id
                }
            }
            .onFailure { errorMessage = it.message ?: "No se pudieron cargar los puestos." }
        isLoading = false
    }

    val selectedPosition = options?.positions?.firstOrNull { it.id == selectedPositionId }
    val canSubmit = !isLoading &&
        !isSaving &&
        name.trim().split(Regex("\\s+")).size >= 2 &&
        selectedPosition != null

    NewStaffContent(
        name = name,
        onNameChange = { name = it },
        positions = options?.positions.orEmpty(),
        selectedPositionId = selectedPositionId,
        onPositionSelected = { selectedPositionId = it },
        centerName = options?.daycareName.orEmpty(),
        isLoading = isLoading,
        isSaving = isSaving,
        errorMessage = errorMessage,
        canSubmit = canSubmit,
        onBack = onBack,
        onRetry = { retryKey++ },
        onSave = {
            val currentOptions = options
            val position = selectedPosition
            if (currentOptions != null && position != null && canSubmit) {
                scope.launch {
                    isSaving = true
                    errorMessage = null
                    StaffRepository.createInvitation(
                        options = currentOptions,
                        fullName = name,
                        positionId = position.id,
                    )
                        .onSuccess { code -> onSaveClick(name.trim(), position.description, code) }
                        .onFailure { errorMessage = it.message ?: "No se pudo crear la invitación." }
                    isSaving = false
                }
            }
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewStaffContent(
    name: String,
    onNameChange: (String) -> Unit,
    positions: List<StaffPositionOption>,
    selectedPositionId: String?,
    onPositionSelected: (String) -> Unit,
    centerName: String,
    isLoading: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    canSubmit: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            SonrisasTopBar(title = "Nueva persona", onBack = onBack)

            Spacer(Modifier.height(Spacing.lg))
            SonrisasFormField(label = "Nombre completo") {
                SonrisasInputField(
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = "Escribe el nombre y apellido",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                )
            }

            Spacer(Modifier.height(Spacing.lg))
            SonrisasFormField(label = "Puesto") {
                when {
                    isLoading -> CircularProgressIndicator()
                    positions.isEmpty() -> Text(
                        text = "No hay puestos disponibles para esta estancia.",
                        style = SonrisasTextStyle.Body,
                    )
                    else -> FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        positions.forEach { position ->
                            SonrisasFilterChip(
                                text = position.description,
                                selected = position.id == selectedPositionId,
                                onClick = { onPositionSelected(position.id) },
                            )
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Spacer(Modifier.height(Spacing.md))
                SonrisasNoticeBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    message = errorMessage,
                )
                if (!isSaving && positions.isEmpty()) {
                    SonrisasTextLink(text = "Reintentar", onClick = onRetry)
                }
            }

            Spacer(Modifier.height(Spacing.xl))
            SonrisasInfoCard(
                message = if (centerName.isBlank()) {
                    "Al guardar se genera un código de invitación para crear la cuenta."
                } else {
                    "Al guardar se genera su código de invitación y queda ligada a $centerName."
                },
            )
            Spacer(Modifier.height(Spacing.xxl))
            SonrisasPrimaryButton(
                text = if (isSaving) "Guardando..." else "Guardar y generar código",
                onClick = onSave,
                enabled = canSubmit,
                modifier = Modifier.shadow(
                    elevation = 12.dp,
                    shape = RadiusPill,
                    ambientColor = BrandPurple.copy(alpha = 0.25f),
                    spotColor = BrandPurple.copy(alpha = 0.35f),
                ),
            )
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

@Preview(name = "Nueva persona", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun NewStaffScreenPreview() {
    SonrisasAsistenciasTheme {
        NewStaffContent(
            name = "Patricia Gómez Ríos",
            onNameChange = {},
            positions = listOf(
                StaffPositionOption("preview-profesor", "profesor"),
                StaffPositionOption("preview-asistente", "asistente"),
            ),
            selectedPositionId = "preview-asistente",
            onPositionSelected = {},
            centerName = "Arcoíris",
            isLoading = false,
            isSaving = false,
            errorMessage = null,
            canSubmit = true,
            onBack = {},
            onRetry = {},
            onSave = {},
        )
    }
}
