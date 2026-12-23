package id.my.feira.app.hris.mobile.client

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import id.my.feira.app.hris.mobile.attendance.AttendanceGlyph
import id.my.feira.app.hris.mobile.attendance.AttendanceIcon
import id.my.feira.app.hris.mobile.ui.EmployeeV2Palette
import java.io.File

internal data class ClientColorPalette(
    val isDark: Boolean,
    val navy: Color,
    val deepTeal: Color,
    val teal: Color,
    val blue: Color,
    val gold: Color,
    val green: Color,
    val amber: Color,
    val red: Color,
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val border: Color,
    val ink: Color,
    val muted: Color,
    val chipBg: Color,
    val chipBorder: Color,
    val navContainer: Color,
)

internal fun clientPaletteFor(isDark: Boolean): ClientColorPalette = if (!isDark) {
    ClientColorPalette(
        isDark = false,
        navy = Color(0xFF102D51),
        deepTeal = Color(0xFF124E68),
        teal = Color(0xFF087F79),
        blue = Color(0xFF2677A0),
        gold = Color(0xFFC19945),
        green = EmployeeV2Palette.Green,
        amber = EmployeeV2Palette.Amber,
        red = EmployeeV2Palette.Red,
        background = EmployeeV2Palette.Background,
        surface = Color.White,
        surfaceAlt = Color(0xFFF8FAFC),
        border = Color(0xFFDFE8EA),
        ink = Color(0xFF102D51),
        muted = Color(0xFF6B7B8C),
        chipBg = Color(0xFFEEF3F1),
        chipBorder = Color(0xFFCBD5E1),
        navContainer = Color.White,
    )
} else {
    ClientColorPalette(
        isDark = true,
        navy = Color(0xFF102D51),
        deepTeal = Color(0xFF124E68),
        teal = Color(0xFF0D9488),
        blue = Color(0xFF38BDF8),
        gold = Color(0xFFE5B84B),
        green = Color(0xFF34D399),
        amber = Color(0xFFFBBF24),
        red = Color(0xFFF87171),
        background = Color(0xFF0B1220),
        surface = Color(0xFF131F33),
        surfaceAlt = Color(0xFF1B2B45),
        border = Color(0xFF283A57),
        ink = Color(0xFFE2E8F0),
        muted = Color(0xFF94A3B8),
        chipBg = Color(0xFF1E293B),
        chipBorder = Color(0xFF334155),
        navContainer = Color(0xFF0F172A),
    )
}

internal val LocalClientPalette = staticCompositionLocalOf { clientPaletteFor(false) }

internal object ClientPrefs {
    private const val PREF_NAME = "hris_client_prefs"
    private const val KEY_LANG = "client_language"
    private const val KEY_THEME = "client_theme"

    fun getLanguage(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANG, "id")
            ?.lowercase()
            ?.takeIf { it in setOf("id", "en") }
            ?: "id"

    fun setLanguage(context: Context, lang: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, if (lang == "en") "en" else "id")
            .apply()
    }

    fun getTheme(context: Context): String? =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME, null)
            ?.lowercase()
            ?.takeIf { it in setOf("light", "dark") }

    fun setTheme(context: Context, theme: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, if (theme == "dark") "dark" else "light")
            .apply()
    }
}

internal data class ClientStrings(
    val navHome: String,
    val navApproval: String,
    val navEmployees: String,
    val navReports: String,
    val navPatrol: String,
    val navPayroll: String,
    val navSettings: String,
    val overviewTitle: String,
    val overviewSubtitle: String,
    val todayAttendanceTitle: String,
    val todayAttendanceDetail: String,
    val recentCheckinsTitle: String,
    val viewAll: String,
    val noCheckinsToday: String,
    val quickActionsTitle: String,
    val approvalTitle: String,
    val approvalSubtitle: String,
    val employeesTitle: String,
    val reportsTitle: String,
    val reportsSubtitle: String,
    val patrolTitle: String,
    val patrolSubtitle: String,
    val payrollTitle: String,
    val payrollSubtitle: String,
    val settingsTitle: String,
    val settingsSubtitle: String,
    val appearanceCardTitle: String,
    val darkModeLabel: String,
    val languageLabel: String,
    val picPhotoLabel: String,
    val changePhotoButton: String,
    val exportCsvTitle: String,
    val downloadShareCsv: String,
)

internal fun clientStringsFor(lang: String): ClientStrings = if (lang == "en") {
    ClientStrings(
        navHome = "Home",
        navApproval = "Approval",
        navEmployees = "Staff",
        navReports = "Reports",
        navPatrol = "Patrol",
        navPayroll = "Payroll",
        navSettings = "Settings",
        overviewTitle = "Operational Summary",
        overviewSubtitle = "Live site snapshot",
        todayAttendanceTitle = "Today Attendance Rate",
        todayAttendanceDetail = "View attendance report",
        recentCheckinsTitle = "Recent Check-ins",
        viewAll = "View all",
        noCheckinsToday = "No check-ins recorded today.",
        quickActionsTitle = "Quick Actions",
        approvalTitle = "Client Approvals",
        approvalSubtitle = "Overtime & leave delegation approvals",
        employeesTitle = "Site Employees",
        reportsTitle = "Attendance Reports",
        reportsSubtitle = "Live attendance, absence breakdown & CSV export",
        patrolTitle = "Patrol Operations",
        patrolSubtitle = "Guard Tour routes, checkpoints & Patrol Ops logs",
        payrollTitle = "Project Payroll",
        payrollSubtitle = "Attendance → Timesheet → Overtime readiness",
        settingsTitle = "Client Settings",
        settingsSubtitle = "User access, security, appearance & capabilities",
        appearanceCardTitle = "PIC Profile & Appearance",
        darkModeLabel = "Dark Mode Theme",
        languageLabel = "Display Language",
        picPhotoLabel = "Client PIC Profile Photo",
        changePhotoButton = "Change Photo",
        exportCsvTitle = "Export Attendance CSV",
        downloadShareCsv = "Download & Share CSV",
    )
} else {
    ClientStrings(
        navHome = "Utama",
        navApproval = "Approval",
        navEmployees = "Pegawai",
        navReports = "Reports",
        navPatrol = "Patroli",
        navPayroll = "Payroll",
        navSettings = "Settings",
        overviewTitle = "Ringkasan Operasional",
        overviewSubtitle = "Data langsung site aktif",
        todayAttendanceTitle = "Status Kehadiran Hari Ini",
        todayAttendanceDetail = "Lihat detail kehadiran",
        recentCheckinsTitle = "Check-in Terbaru",
        viewAll = "Lihat semua",
        noCheckinsToday = "Belum ada check-in hari ini.",
        quickActionsTitle = "Aksi Cepat",
        approvalTitle = "Approval Client",
        approvalSubtitle = "Persetujuan overtime & fasilitas izin",
        employeesTitle = "Pegawai Site",
        reportsTitle = "Reports Kehadiran",
        reportsSubtitle = "Monitoring presensi live, rentang tanggal & Export CSV",
        patrolTitle = "Patroli",
        patrolSubtitle = "Guard Tour & log Patroli Ops",
        payrollTitle = "Payroll Project",
        payrollSubtitle = "Kesiapan periode Attendance → Timesheet → Overtime",
        settingsTitle = "Settings Client",
        settingsSubtitle = "Manajemen user, tampilan, foto PIC & capability site",
        appearanceCardTitle = "Profil PIC & Preferensi Tampilan",
        darkModeLabel = "Tema Mode Gelap",
        languageLabel = "Bahasa Tampilan",
        picPhotoLabel = "Foto Profil Client PIC",
        changePhotoButton = "Ganti Foto",
        exportCsvTitle = "Export Attendance CSV",
        downloadShareCsv = "Unduh & Bagikan CSV",
    )
}

internal fun shareExportedBytes(
    context: Context,
    filename: String,
    bytes: ByteArray,
    mimeType: String,
    chooserTitle: String,
) {
    val safeName = filename.replace(Regex("[^0-9A-Za-z._-]"), "_").ifBlank { "export.dat" }
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, safeName)
    file.writeBytes(bytes)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}

@Composable
internal fun ClientAttendanceRingCard(
    present: Int,
    total: Int,
    rate: Int,
    leaveIzin: Int,
    leaveSakit: Int,
    leavePending: Int,
    strings: ClientStrings,
    lang: String,
    palette: ClientColorPalette,
    onViewDetail: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                val trackColor = palette.border
                val progressColor = palette.teal
                val pct = rate.coerceIn(0, 100) / 100f
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = progressColor,
                        startAngle = -90f,
                        sweepAngle = 360f * pct,
                        useCenter = false,
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                Text("${rate.coerceIn(0, 100)}%", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.ink)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(strings.todayAttendanceTitle, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = palette.muted)
                Text(
                    if (lang == "en") "$present of $total employees present" else "$present dari $total pegawai hadir",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.ink,
                )
                Text(
                    if (lang == "en") "$leaveIzin leave · $leaveSakit sick · $leavePending pending" else "$leaveIzin izin · $leaveSakit sakit · $leavePending menunggu",
                    fontSize = 11.5.sp,
                    color = palette.muted,
                )
                Text(
                    "${strings.todayAttendanceDetail} →",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.teal,
                    modifier = Modifier.clickable(onClick = onViewDetail).padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
internal fun ClientPicAvatar(
    photo: ImageBitmap?,
    busy: Boolean,
    initials: String,
    sizeDp: Int = 50,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.18f),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f)),
        modifier = Modifier
            .size(sizeDp.dp)
            .clickable(enabled = !busy, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                busy -> CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                photo != null -> Image(
                    bitmap = photo,
                    contentDescription = "PIC Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
                else -> Text(
                    initials.ifBlank { "PC" },
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF087F79)),
                contentAlignment = Alignment.Center,
            ) {
                AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(10.dp), Color.White)
            }
        }
    }
}

@Composable
internal fun ClientPicPhotoPickerDialog(
    busy: Boolean,
    onCamera: () -> Unit,
    onPickFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Foto Profil Client PIC", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Pilih kamera untuk selfie langsung atau unggah gambar dari perangkat.",
                    fontSize = 12.5.sp,
                )
                Button(
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF087F79)),
                    onClick = onCamera,
                ) {
                    AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(16.dp), Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Kamera / Selfie")
                }
                OutlinedButton(
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onPickFile,
                ) {
                    AttendanceIcon(AttendanceGlyph.Records, Modifier.size(16.dp), Color(0xFF102D51))
                    Spacer(Modifier.width(6.dp))
                    Text("Pilih File Perangkat")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Tutup") }
        },
    )
}
