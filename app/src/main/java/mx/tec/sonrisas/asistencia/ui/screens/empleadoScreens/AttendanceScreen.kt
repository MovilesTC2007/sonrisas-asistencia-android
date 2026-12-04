package mx.tec.sonrisas.asistencia.ui.screens.empleadoScreens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mx.tec.sonrisas.asistencia.ui.components.AttendanceStatus
import mx.tec.sonrisas.asistencia.ui.components.SonrisasListCard
import mx.tec.sonrisas.asistencia.ui.components.SonrisasNoticeBanner
import mx.tec.sonrisas.asistencia.ui.components.SonrisasTopBar
import mx.tec.sonrisas.asistencia.ui.theme.AccentGreen
import mx.tec.sonrisas.asistencia.ui.theme.BgCream
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurple
import mx.tec.sonrisas.asistencia.ui.theme.BrandPurpleLight
import mx.tec.sonrisas.asistencia.ui.theme.InkPrimary
import mx.tec.sonrisas.asistencia.ui.theme.InkSoft
import mx.tec.sonrisas.asistencia.ui.theme.RadiusLg
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasAsistenciasTheme
import mx.tec.sonrisas.asistencia.ui.theme.SonrisasTextStyle
import mx.tec.sonrisas.asistencia.ui.theme.Spacing
import mx.tec.sonrisas.asistencia.ui.theme.SurfaceLilac
import mx.tec.sonrisas.asistencia.ui.theme.SurfaceWhite

enum class ShiftStatus { NotClockedIn, OnShift, Finished, NoShiftToday }

data class AttendanceRecord(
    val title: String,
    val detail: String,
    val status: AttendanceStatus,
)

@Composable
fun AttendanceScreen(
    userName: String,
    shiftSchedule: String,
    shiftRole: String,
    shiftStatus: ShiftStatus,
    recentRecords: List<AttendanceRecord>,
    modifier: Modifier = Modifier,
    isOnline: Boolean = true,
    pendingRecordsCount: Int = 0,
    // null = aun no registra entrada hoy; true = su entrada quedo en revision por ubicacion.
    todayLocationReview: Boolean? = null,
    isBusy: Boolean = false,
    onClockActionClick: () -> Unit = {},
) {
    val visibleRecords = recentRecords.take(5)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgCream)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xl),
    ) {
        Spacer(Modifier.height(Spacing.md))
        SonrisasTopBar(title = "Hola, $userName")
        Spacer(Modifier.height(Spacing.lg))

        if (!isOnline) {
            OfflineBanner(pendingRecordsCount = pendingRecordsCount)
            Spacer(Modifier.height(Spacing.md))
        }

        TodayShiftCard(schedule = shiftSchedule, role = shiftRole)
        Spacer(Modifier.height(Spacing.xxl))
        ClockActionButton(
            shiftStatus = shiftStatus,
            isBusy = isBusy,
            onClick = onClockActionClick,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(Spacing.md))
        if (todayLocationReview == true) {
            OutOfRangeNote()
        } else {
            val verified = todayLocationReview == false
            LocationHint(
                text = if (verified) "Entrada registrada" else "Tu ubicación solo se usa al registrar",
                verified = verified,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        Spacer(Modifier.height(Spacing.xxl))
        Text(
            text = "Últimos 5 registros",
            style = SonrisasTextStyle.Title,
            color = InkPrimary,
        )
        Spacer(Modifier.height(Spacing.md))
        if (visibleRecords.isEmpty()) {
            Text(
                text = "Aún no tienes registros recientes.",
                style = SonrisasTextStyle.Body,
                color = InkSoft,
            )
        } else {
            SonrisasListCard(items = visibleRecords) { record ->
                RecordRow(record = record)
            }
        }
        Spacer(Modifier.height(Spacing.xxl))
    }
}

@Composable
private fun OfflineBanner(
    pendingRecordsCount: Int,
    modifier: Modifier = Modifier,
) {
    val message = when (pendingRecordsCount) {
        0 -> "Sin conexión · Tus registros se enviarán al reconectar"
        1 -> "Sin conexión · 1 registro se enviará al reconectar"
        else -> "Sin conexión · $pendingRecordsCount registros se enviarán al reconectar"
    }
    SonrisasNoticeBanner(
        icon = Icons.Outlined.WifiOff,
        message = message,
        modifier = modifier,
    )
}

@Composable
private fun LocationHint(text: String, verified: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(
            imageVector = if (verified) Icons.Outlined.CheckCircle else Icons.Outlined.LocationOn,
            contentDescription = null,
            tint = if (verified) AccentGreen else InkSoft,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = text,
            style = SonrisasTextStyle.Body.copy(fontWeight = FontWeight.SemiBold),
            color = InkSoft,
        )
    }
}

// La entrada se guardo, pero fuera del radio o sin ubicacion verificable.
@Composable
private fun OutOfRangeNote(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(BrandPurpleLight)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = BrandPurple,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = "No pudimos confirmar que estuvieras en la estancia al registrar. Tu responsable la revisará.",
            style = SonrisasTextStyle.Body,
            color = InkPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TodayShiftCard(
    schedule: String,
    role: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RadiusLg)
            .background(SurfaceLilac)
            .padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "TU TURNO DE HOY",
                style = SonrisasTextStyle.Label,
                color = BrandPurple,
            )
            Spacer(Modifier.height(Spacing.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = BrandPurple,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    text = schedule,
                    style = SonrisasTextStyle.Title,
                    color = InkPrimary,
                )
            }
        }
        Text(
            text = role,
            style = SonrisasTextStyle.Caption,
            color = InkSoft,
            modifier = Modifier.weight(0.8f),
        )
    }
}

@Composable
private fun ClockActionButton(
    shiftStatus: ShiftStatus,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (icon, label) = when (shiftStatus) {
        ShiftStatus.NotClockedIn -> Icons.AutoMirrored.Filled.Login to "Registrar entrada"
        ShiftStatus.OnShift -> Icons.AutoMirrored.Filled.Logout to "Registrar salida"
        ShiftStatus.Finished -> Icons.Outlined.CheckCircle to "Jornada registrada"
        ShiftStatus.NoShiftToday -> Icons.Outlined.EventBusy to "Sin turno hoy"
    }
    val actionable = shiftStatus == ShiftStatus.NotClockedIn || shiftStatus == ShiftStatus.OnShift
    val text = if (isBusy) "Registrando…" else label

    Surface(
        onClick = onClick,
        enabled = actionable && !isBusy,
        shape = CircleShape,
        color = if (actionable) BrandPurple else BrandPurpleLight,
        contentColor = if (actionable) SurfaceWhite else BrandPurple,
        modifier = modifier
            .size(150.dp)
            .shadow(
                elevation = 24.dp,
                shape = CircleShape,
                ambientColor = BrandPurple.copy(alpha = 0.35f),
                spotColor = BrandPurple.copy(alpha = 0.45f),
            ),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = text,
                style = SonrisasTextStyle.Button,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RecordRow(
    record: AttendanceRecord,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = record.title,
                style = SonrisasTextStyle.Body.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = record.detail,
                style = SonrisasTextStyle.Caption,
                color = InkSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(Spacing.sm))
        Icon(
            imageVector = record.status.icon,
            contentDescription = record.status.label,
            tint = record.status.accent,
            modifier = Modifier.size(20.dp),
        )
    }
}

private val sampleClockInRecords = listOf(
    AttendanceRecord("Mié 7 oct", "7:58 – 16:02", AttendanceStatus.OnTime),
    AttendanceRecord("Mar 6 oct", "8:08 – 16:01", AttendanceStatus.MinorDelay),
    AttendanceRecord("Lun 5 oct", "7:55 – 16:00", AttendanceStatus.OnTime),
    AttendanceRecord("Vie 2 oct", "Sin registro", AttendanceStatus.Absent),
    AttendanceRecord("Jue 1 oct", "7:57 – 16:00", AttendanceStatus.OnTime),
)

private val sampleClockOutRecords = listOf(
    AttendanceRecord("Hoy · 8 oct", "Entrada 7:55 · En turno", AttendanceStatus.OnTime),
    AttendanceRecord("Mié 7 oct", "7:58 – 16:02", AttendanceStatus.OnTime),
    AttendanceRecord("Mar 6 oct", "8:08 – 16:01", AttendanceStatus.MinorDelay),
    AttendanceRecord("Lun 5 oct", "7:56 – 16:00", AttendanceStatus.OnTime),
    AttendanceRecord("Vie 2 oct", "Sin registro", AttendanceStatus.Absent),
)

@Preview(showBackground = true)
@Composable
private fun ClockInPreview() {
    SonrisasAsistenciasTheme {
        AttendanceScreen(
            userName = "Fernando",
            shiftSchedule = "8:00 – 16:00",
            shiftRole = "Maestra · Lactantes",
            shiftStatus = ShiftStatus.NotClockedIn,
            recentRecords = sampleClockInRecords,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ClockOutPreview() {
    SonrisasAsistenciasTheme {
        AttendanceScreen(
            userName = "Fernando",
            shiftSchedule = "8:00 – 16:00",
            shiftRole = "Maestra · Lactantes",
            shiftStatus = ShiftStatus.OnShift,
            recentRecords = sampleClockOutRecords,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun OfflinePreview() {
    SonrisasAsistenciasTheme {
        AttendanceScreen(
            userName = "Fernando",
            shiftSchedule = "8:00 – 16:00",
            shiftRole = "Maestra · Lactantes",
            shiftStatus = ShiftStatus.NotClockedIn,
            recentRecords = sampleClockInRecords,
            isOnline = false,
            pendingRecordsCount = 3,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun OutOfRangePreview() {
    SonrisasAsistenciasTheme {
        AttendanceScreen(
            userName = "Fernando",
            shiftSchedule = "8:00 – 16:00",
            shiftRole = "Maestra · Lactantes",
            shiftStatus = ShiftStatus.NotClockedIn,
            recentRecords = sampleClockInRecords,
            todayLocationReview = true,
        )
    }
}
