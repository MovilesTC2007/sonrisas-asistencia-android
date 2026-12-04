package mx.tec.sonrisas.asistencia.ui.screens.responsableScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mx.tec.sonrisas.asistencia.data.StaffDirectoryEntry
import mx.tec.sonrisas.asistencia.data.StaffRepository
import mx.tec.sonrisas.asistencia.ui.components.SonrisasAddButton
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasSearchField
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTextLink
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTopBar
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.InkFaint
import mx.tec.sonrisas.asistencia.ui.theme.InkPrimary
import mx.tec.sonrisas.asistencia.ui.theme.InkSoft
import mx.tec.sonrisas.asistencia.ui.theme.LineColor
import mx.tec.sonrisas.asistencia.ui.theme.RadiusLg
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.Spacing
import mx.tec.sonrisas.asistencia.ui.theme.SurfaceWhite
@Composable
fun StaffScreen(
    modifier: Modifier = Modifier,
    onStaffClick: (staffId: String) -> Unit = {},
    onGenerateInviteCode: () -> Unit = {},
    onAddStaff: () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var retryKey by rememberSaveable { mutableIntStateOf(0) }
    var staff by remember { mutableStateOf<List<StaffDirectoryEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(retryKey) {
        isLoading = true
        errorMessage = null
        StaffRepository.getDirectory()
            .onSuccess { staff = it }
            .onFailure { errorMessage = it.message ?: "No se pudo cargar el personal." }
        isLoading = false
    }

    val filteredStaff = staff.filter {
        it.name.contains(query, ignoreCase = true) ||
            it.position.contains(query, ignoreCase = true)
    }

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
            SonrisasTopBar(title = "Nueva Persona")

            Spacer(Modifier.height(Spacing.lg))
            SonrisasSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Buscar nombre o área",
            )

            Spacer(Modifier.height(Spacing.lg))
            when {
                isLoading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(Spacing.xxl),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
                errorMessage != null -> Column {
                    SonrisasNoticeBanner(
                        icon = Icons.Outlined.ErrorOutline,
                        message = errorMessage.orEmpty(),
                    )
                    SonrisasTextLink(text = "Reintentar", onClick = { retryKey++ })
                }
                filteredStaff.isEmpty() -> Text(
                    text = if (staff.isEmpty()) "No hay personal registrado." else "No hay coincidencias.",
                    style = SonrisasTextStyle.Body,
                    color = InkSoft,
                    modifier = Modifier.padding(Spacing.lg),
                )
                else -> StaffDirectoryCard(staff = filteredStaff, onStaffClick = onStaffClick)
            }
            Spacer(Modifier.height(Spacing.lg))
        }

        StaffActionsRow(
            onGenerateInviteCode = onGenerateInviteCode,
            onAddStaff = onAddStaff,
            modifier = Modifier.padding(
                start = Spacing.xl,
                end = Spacing.xl,
                top = Spacing.sm,
                bottom = Spacing.lg,
            ),
        )
    }
}

@Composable
private fun StaffDirectoryCard(staff: List<StaffDirectoryEntry>, onStaffClick: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(SurfaceWhite),
    ) {
        staff.forEachIndexed { index, entry ->
            StaffDirectoryRow(entry = entry, onClick = { onStaffClick(entry.userId) })
            if (index < staff.lastIndex) {
                HorizontalDivider(
                    color = LineColor,
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                )
            }
        }
    }
}

@Composable
private fun StaffDirectoryRow(entry: StaffDirectoryEntry, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = Spacing.lg, end = Spacing.sm, top = Spacing.md, bottom = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = SonrisasTextStyle.Body.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.position,
                style = SonrisasTextStyle.Caption,
                color = InkSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(Spacing.sm))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = InkFaint,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
private fun StaffActionsRow(
    onGenerateInviteCode: () -> Unit,
    onAddStaff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SonrisasTextLink(
            text = "Generar código de invitación",
            onClick = onGenerateInviteCode,
        )
        Spacer(Modifier.weight(1f))
        SonrisasAddButton(contentDescription = "Agregar personal", onClick = onAddStaff)
    }
}

@Preview(name = "Personal (p. 13)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun StaffScreenPreview() {
    SonrisasAsistenciasTheme {
        StaffScreen()
    }
}
