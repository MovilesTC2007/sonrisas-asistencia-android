package mx.tec.sonrisas.asistencia.ui.screens.responsableScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import mx.tec.sonrisas.asistencia.data.DaycareWorkedDays
import mx.tec.sonrisas.asistencia.data.StaffDetails
import mx.tec.sonrisas.asistencia.data.StaffRepository
import mx.tec.sonrisas.asistencia.data.WorkedDaysRepository
import mx.tec.sonrisas.asistencia.ui.components.SonrisasAvatar
import mx.tec.sonrisas.asistencia.ui.components.SonrisasOutlinedButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasPrimaryButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTopBar
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurpleDeepText
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurpleLight
import mx.tec.sonrisas.asistencia.ui.theme.InkFaint
import mx.tec.sonrisas.asistencia.ui.theme.InkPrimary
import mx.tec.sonrisas.asistencia.ui.theme.InkSoft
import mx.tec.sonrisas.asistencia.ui.theme.LineColor
import mx.tec.sonrisas.asistencia.ui.theme.RadiusLg
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.Spacing
import mx.tec.sonrisas.asistencia.ui.theme.SurfaceWhite

private data class DetailField(val label: String, val value: String)

private val PreviewProfile = StaffDetails(
    name = "Ana Martínez López",
    role = "Empleado",
    position = "Maestra titular",
    isActive = true,
    email = "ana.martinez@correo.mx",
    daycareName = "Arcoíris",
)

@Composable
fun DetailStaffScreen(
    staffId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onEdit: () -> Unit = {},
    onTransfer: () -> Unit = {},
    onDeactivate: () -> Unit = {},
    onCorrectRecord: () -> Unit = {},
) {
    var profile by remember(staffId) { mutableStateOf<StaffDetails?>(null) }
    var isLoading by remember(staffId) { mutableStateOf(staffId.isNotBlank()) }
    var errorMessage by remember(staffId) {
        mutableStateOf(if (staffId.isBlank()) "Falta el identificador del personal." else null)
    }
    var retryKey by rememberSaveable(staffId) { mutableIntStateOf(0) }
    var workedDays by remember(staffId) { mutableStateOf<List<DaycareWorkedDays>?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, staffId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && staffId.isNotBlank()) retryKey++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(staffId, retryKey) {
        if (staffId.isBlank()) {
            isLoading = false
            errorMessage = "Falta el identificador del personal."
            return@LaunchedEffect
        }

        isLoading = true
        errorMessage = null
        StaffRepository.getDetails(staffId)
            .onSuccess { profile = it }
            .onFailure { errorMessage = it.message ?: "No se pudo cargar el detalle del personal." }
        isLoading = false
        // Si falla, el detalle se muestra igual.
        WorkedDaysRepository.byDaycare(staffId).onSuccess { workedDays = it }
    }

    DetailStaffContent(
        profile = profile,
        workedDays = workedDays,
        isLoading = isLoading,
        errorMessage = errorMessage,
        showRetry = staffId.isNotBlank(),
        onRetry = { retryKey++ },
        modifier = modifier,
        onBack = onBack,
        onEdit = onEdit,
        onTransfer = onTransfer,
        onDeactivate = onDeactivate,
        onCorrectRecord = onCorrectRecord,
    )
}

@Composable
private fun DetailStaffContent(
    profile: StaffDetails?,
    workedDays: List<DaycareWorkedDays>?,
    isLoading: Boolean,
    errorMessage: String?,
    showRetry: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onTransfer: () -> Unit,
    onDeactivate: () -> Unit,
    onCorrectRecord: () -> Unit,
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
            SonrisasTopBar(title = "Detalle de personal", onBack = onBack)

            Spacer(Modifier.height(Spacing.lg))
            when {
                isLoading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(Spacing.xxl),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
                errorMessage != null -> Column {
                    Text(
                        text = errorMessage,
                        style = SonrisasTextStyle.Body,
                        color = InkSoft,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    if (showRetry) {
                        SonrisasOutlinedButton(text = "Reintentar", onClick = onRetry)
                    }
                }
                profile != null -> {
                    ProfileCard(profile = profile)

                    Spacer(Modifier.height(Spacing.xxl))
                    Text(
                        text = "Datos de su estancia",
                        style = SonrisasTextStyle.Title,
                        color = InkPrimary,
                        modifier = Modifier
                            .padding(horizontal = Spacing.xs)
                            .semantics { heading() },
                    )

                    Spacer(Modifier.height(Spacing.sm))
                    DetailFieldsCard(
                        fields = listOf(
                            DetailField("Correo", profile.email),
                            DetailField("Puesto", profile.position),
                            DetailField("Rol", profile.role),
                            DetailField("Estancia", profile.daycareName),
                            DetailField("Estado", if (profile.isActive) "Activo" else "Inactivo"),
                        ),
                    )

                    if (!workedDays.isNullOrEmpty()) {
                        Spacer(Modifier.height(Spacing.xxl))
                        Text(
                            text = "Días trabajados por estancia",
                            style = SonrisasTextStyle.Title,
                            color = InkPrimary,
                            modifier = Modifier
                                .padding(horizontal = Spacing.xs)
                                .semantics { heading() },
                        )
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            text = "Últimos 12 meses, días con entrada registrada.",
                            style = SonrisasTextStyle.Caption,
                            color = InkSoft,
                            modifier = Modifier.padding(horizontal = Spacing.xs),
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        DetailFieldsCard(
                            fields = workedDays.map {
                                DetailField(it.daycareName, if (it.days == 1) "1 día" else "${it.days} días")
                            },
                        )
                    }

                    Spacer(Modifier.height(Spacing.xxl))
                    SonrisasPrimaryButton(
                        text = "Editar turno",
                        onClick = onEdit,
                        leadingIcon = Icons.Outlined.Edit,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    SonrisasOutlinedButton(
                        text = "Trasladar",
                        onClick = onTransfer,
                        leadingIcon = Icons.Outlined.SwapHoriz,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    SonrisasOutlinedButton(
                        text = "Corregir registro",
                        onClick = onCorrectRecord,
                        leadingIcon = Icons.Outlined.EditNote,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    SonrisasOutlinedButton(
                        text = "Dar de baja",
                        onClick = onDeactivate,
                        leadingIcon = Icons.Outlined.PersonRemove,
                        destructive = true,
                    )
                    Spacer(Modifier.height(Spacing.xxl))
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(profile: StaffDetails) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(BrandPurpleLight)
            .semantics(mergeDescendants = true) {}
            .padding(Spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SonrisasAvatar(name = profile.name)
            Spacer(Modifier.width(Spacing.lg))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name,
                    style = SonrisasTextStyle.Title,
                    color = BrandPurpleDeepText,
                )
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    text = profile.position,
                    style = SonrisasTextStyle.Body,
                    color = InkSoft,
                )
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        Text(
            text = if (profile.isActive) "Personal activo" else "Personal inactivo",
            style = SonrisasTextStyle.Caption,
            color = InkSoft,
        )
    }
}

@Composable
private fun DetailFieldsCard(fields: List<DetailField>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(SurfaceWhite),
    ) {
        fields.forEachIndexed { index, field ->
            DetailFieldRow(field = field)
            if (index < fields.lastIndex) {
                HorizontalDivider(
                    color = LineColor,
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                )
            }
        }
    }
}

@Composable
private fun DetailFieldRow(field: DetailField) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
    ) {
        Text(text = field.label, style = SonrisasTextStyle.Label, color = InkFaint)
        Spacer(Modifier.height(2.dp))
        Text(text = field.value, style = SonrisasTextStyle.Body, color = InkPrimary)
    }
}

@Preview(name = "Detalle de personal (p. 14)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun DetailStaffScreenPreview() {
    SonrisasAsistenciasTheme {
        DetailStaffContent(
            profile = PreviewProfile,
            workedDays = listOf(DaycareWorkedDays("Arcoíris", 112), DaycareWorkedDays("Girasoles", 40)),
            isLoading = false,
            errorMessage = null,
            showRetry = false,
            onRetry = {},
            modifier = Modifier,
            onBack = {},
            onEdit = {},
            onTransfer = {},
            onDeactivate = {},
            onCorrectRecord = {},
        )
    }
}
