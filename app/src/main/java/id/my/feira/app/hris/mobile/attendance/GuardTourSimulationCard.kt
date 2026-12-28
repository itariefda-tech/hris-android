package id.my.feira.app.hris.mobile.attendance

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.provider.Settings
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import id.my.feira.app.hris.mobile.BuildConfig
import id.my.feira.app.hris.mobile.R
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

internal data class GuardTourSimCheckpoint(
    val sequenceNo: Int,
    val shortCode: String,
    val codeLabel: String,
    val name: String,
    val subtitle: String,
    val normX: Float,
    val normY: Float,
    val lat: Double,
    val lng: Double,
    val radiusLabel: String,
    val radiusMeters: Int,
    val status: String,
    val qrKey: String,
    val nfcTag: String,
    val bssid: String,
    val battery: String,
    val selfieRequired: String,
    val checklist: List<String>,
)

internal data class GuardTourSimGuard(
    val name: String,
    val offsetFraction: Float,
    val uniformColor: Color = Color(0xFF112437),
    val accentColor: Color = Color(0xFFC7922E),
)

internal data class GuardTourSimPoint(
    val x: Float,
    val y: Float,
    val lat: Double,
    val lng: Double,
    val segmentIndex: Int,
    val headingDeg: Float = 0f,
)

internal data class GuardTourSimTheme(
    val cardBg: Color = Color.White,
    val surfaceMuted: Color = Color(0xFFF1F5F9),
    val border: Color = Color(0xFFE2E8F0),
    val ink: Color = AttendanceColors.Navy,
    val muted: Color = AttendanceColors.Muted,
    val accent: Color = AttendanceColors.Navy,
    val accentText: Color = Color.White,
    val warnText: Color = Color(0xFFB45309),
)

internal fun defaultDemoSimCheckpoints(): List<GuardTourSimCheckpoint> = listOf(
    GuardTourSimCheckpoint(
        sequenceNo = 1,
        shortCode = "CP-01",
        codeLabel = "CP-01 · GF Outdoor",
        name = "Jl. Bendungan Walahar",
        subtitle = "Perimeter Barat · Tier 0 · QR",
        normX = 0.16f,
        normY = 0.63f,
        lat = -6.21392,
        lng = 106.81724,
        radiusLabel = "15 m",
        radiusMeters = 15,
        status = "done",
        qrKey = "key_v3",
        nfcTag = "-",
        bssid = "-",
        battery = "-",
        selfieRequired = "Ya, wajib",
        checklist = listOf("Portal terkunci", "Lampu perimeter menyala"),
    ),
    GuardTourSimCheckpoint(
        sequenceNo = 2,
        shortCode = "CP-02",
        codeLabel = "CP-02 · GF Indoor",
        name = "Lobby & ATM BRI",
        subtitle = "Plaza BRI · Tier 1 · NFC / Wi-Fi",
        normX = 0.33f,
        normY = 0.46f,
        lat = -6.21355,
        lng = 106.81802,
        radiusLabel = "15 m (Indoor)",
        radiusMeters = 15,
        status = "done",
        qrKey = "key_v3",
        nfcTag = "04:8F:2A:9C:11:52:80",
        bssid = "a4:2b:8c:10:01:0a",
        battery = "-",
        selfieRequired = "Ya, wajib",
        checklist = listOf("Pintu kaca aman", "Resepsionis kosong bersih"),
    ),
    GuardTourSimCheckpoint(
        sequenceNo = 3,
        shortCode = "CP-03",
        codeLabel = "CP-03 · B1 Indoor",
        name = "Lapangan BRI & Panel B1",
        subtitle = "Utilitas · Tier 2 · BLE / DynQR",
        normX = 0.52f,
        normY = 0.57f,
        lat = -6.21378,
        lng = 106.81891,
        radiusLabel = "12 m (Indoor)",
        radiusMeters = 12,
        status = "flagged",
        qrKey = "key_v4",
        nfcTag = "04:7C:19:4E:8A:22:10",
        bssid = "a4:2b:8c:10:01:0b",
        battery = "82%",
        selfieRequired = "Ya, wajib",
        checklist = listOf("Panel bebas bau panas", "APAR tekanan hijau"),
    ),
    GuardTourSimCheckpoint(
        sequenceNo = 4,
        shortCode = "CP-04",
        codeLabel = "CP-04 · GF Indoor",
        name = "Koridor Mori Tower",
        subtitle = "Area Timur · Tier 2 · BLE / DynQR",
        normX = 0.74f,
        normY = 0.64f,
        lat = -6.21388,
        lng = 106.81996,
        radiusLabel = "10 m (Indoor)",
        radiusMeters = 10,
        status = "next",
        qrKey = "key_v4",
        nfcTag = "04:3A:9B:61:FF:04:19",
        bssid = "a4:2b:8c:10:02:1c",
        battery = "31%",
        selfieRequired = "Ya, wajib",
        checklist = listOf("Segel pintu utuh", "Suhu ruang normal"),
    ),
    GuardTourSimCheckpoint(
        sequenceNo = 5,
        shortCode = "CP-05",
        codeLabel = "CP-05 · GF Outdoor",
        name = "Jl. Bendungan Hilir Timur",
        subtitle = "Perimeter Timur · Tier 0 · QR",
        normX = 0.88f,
        normY = 0.28f,
        lat = -6.21318,
        lng = 106.82048,
        radiusLabel = "18 m",
        radiusMeters = 18,
        status = "pending",
        qrKey = "key_v3",
        nfcTag = "-",
        bssid = "-",
        battery = "-",
        selfieRequired = "Opsional",
        checklist = listOf("Rolling door rapat", "CCTV sorot aktif"),
    ),
    GuardTourSimCheckpoint(
        sequenceNo = 6,
        shortCode = "CP-06",
        codeLabel = "CP-06 · GF Outdoor",
        name = "Perimeter Utara Gg. II",
        subtitle = "Area Utara · Tier 1 · NFC / Wi-Fi",
        normX = 0.59f,
        normY = 0.26f,
        lat = -6.21304,
        lng = 106.81912,
        radiusLabel = "15 m",
        radiusMeters = 15,
        status = "pending",
        qrKey = "key_v3",
        nfcTag = "-",
        bssid = "a4:2b:8c:10:01:0a",
        battery = "-",
        selfieRequired = "Opsional",
        checklist = listOf("Jalur bebas barang", "Pintu darurat tidak diganjal"),
    ),
)

internal fun projectGuardTourCheckpoints(
    checkpoints: List<GuardTourCheckpoint>,
    siteName: String,
    routeName: String,
    scanMode: String,
    requireGps: Boolean,
    requireSelfie: Boolean,
    strictMode: Boolean,
): List<GuardTourSimCheckpoint> {
    if (checkpoints.isEmpty()) return defaultDemoSimCheckpoints()
    val validGeo = checkpoints.filter { it.latitude != null && it.longitude != null && it.latitude.isFinite() && it.longitude.isFinite() }
    val minLat = validGeo.minOfOrNull { it.latitude!! } ?: 0.0
    val maxLat = validGeo.maxOfOrNull { it.latitude!! } ?: 0.0
    val minLng = validGeo.minOfOrNull { it.longitude!! } ?: 0.0
    val maxLng = validGeo.maxOfOrNull { it.longitude!! } ?: 0.0
    val hasSpread = validGeo.size >= 2 && ((maxLat - minLat) > 0.00003 || (maxLng - minLng) > 0.00003)
    val count = checkpoints.size
    val modeUpper = scanMode.ifBlank { "qr" }.uppercase(Locale.US)
    val siteLabel = siteName.ifBlank { "Site Aktif" }
    val routeLabel = routeName.ifBlank { "Rute Patroli" }

    return checkpoints.mapIndexed { idx, cp ->
        val normX: Float
        val normY: Float
        if (hasSpread && cp.latitude != null && cp.longitude != null) {
            val nx = ((cp.longitude - minLng) / max(maxLng - minLng, 0.00005)).toFloat().coerceIn(0f, 1f)
            val ny = (1.0 - (cp.latitude - minLat) / max(maxLat - minLat, 0.00005)).toFloat().coerceIn(0f, 1f)
            normX = (0.14f + nx * 0.72f).coerceIn(0.12f, 0.88f)
            normY = (0.18f + ny * 0.64f).coerceIn(0.16f, 0.84f)
        } else if (count > 1) {
            val angle = (2.0 * PI * idx) / count + PI * 0.72
            normX = (0.5f + cos(angle).toFloat() * 0.31f).coerceIn(0.14f, 0.86f)
            normY = (0.505f + sin(angle).toFloat() * 0.29f).coerceIn(0.18f, 0.82f)
        } else {
            normX = 0.5f
            normY = 0.5f
        }
        val seq = cp.sequenceNo.coerceAtLeast(idx + 1)
        val rawStatus = cp.status.lowercase(Locale.US)
        val normStatus = when (rawStatus) {
            "done", "scanned", "completed" -> "done"
            "next", "ready" -> "next"
            "flagged", "alert" -> "flagged"
            else -> "pending"
        }
        val shortCode = "CP-${seq.toString().padStart(2, '0')}"
        val itemChecklist = cp.checklist.ifEmpty {
            listOf("Segel & akses titik aman", "Validasi GPS & bukti scan")
        }
        GuardTourSimCheckpoint(
            sequenceNo = seq,
            shortCode = shortCode,
            codeLabel = "$shortCode · $routeLabel",
            name = cp.name.ifBlank { "Checkpoint $seq" },
            subtitle = "$siteLabel · $modeUpper" + if (strictMode) " · Ketat" else "",
            normX = normX,
            normY = normY,
            lat = cp.latitude ?: -6.21355,
            lng = cp.longitude ?: 106.81891,
            radiusLabel = "${cp.radiusMeters} m",
            radiusMeters = cp.radiusMeters,
            status = normStatus,
            qrKey = if (modeUpper == "QR") "HMAC aktif" else "NFC UID",
            nfcTag = cp.markerValue.takeIf { it.isNotBlank() }?.take(22) ?: if (cp.markerReady) "Terdaftar" else "Menunggu tag",
            bssid = if (requireGps) "GPS Wajib" else "GPS Opsional",
            battery = if (cp.markerReady) "Siap scan" else "Perlu setup",
            selfieRequired = if (requireSelfie) "Ya, wajib" else "Opsional",
            checklist = itemChecklist,
        )
    }
}

internal fun interpolateGuardTourRoute(
    nodes: List<GuardTourSimCheckpoint>,
    progressPercent: Float,
    canvasWidth: Float = 1f,
    canvasHeight: Float = 1f,
): GuardTourSimPoint {
    if (nodes.isEmpty()) {
        return GuardTourSimPoint(0.5f * canvasWidth, 0.5f * canvasHeight, -6.21355, 106.81891, 0, 0f)
    }
    if (nodes.size == 1) {
        val n = nodes[0]
        return GuardTourSimPoint(n.normX * canvasWidth, n.normY * canvasHeight, n.lat, n.lng, 0, 0f)
    }
    val totalSegments = nodes.size
    val lengths = FloatArray(totalSegments)
    var totalLen = 0f
    for (i in 0 until totalSegments) {
        val a = nodes[i]
        val b = nodes[(i + 1) % totalSegments]
        val len = hypot((b.normX - a.normX) * canvasWidth, (b.normY - a.normY) * canvasHeight)
        lengths[i] = len
        totalLen += len
    }
    if (totalLen <= 0f) {
        val n = nodes[0]
        return GuardTourSimPoint(n.normX * canvasWidth, n.normY * canvasHeight, n.lat, n.lng, 0, 0f)
    }
    val normalized = (((progressPercent % 100f) + 100f) % 100f) / 100f
    var dist = normalized * totalLen
    for (i in 0 until totalSegments) {
        val segLen = lengths[i]
        if (dist <= segLen || i == totalSegments - 1) {
            val localT = if (segLen > 0f) (dist / segLen).coerceIn(0f, 1f) else 0f
            val start = nodes[i]
            val end = nodes[(i + 1) % totalSegments]
            val dx = end.normX - start.normX
            val dy = end.normY - start.normY
            val nx = start.normX + dx * localT
            val ny = start.normY + dy * localT
            val lat = start.lat + (end.lat - start.lat) * localT
            val lng = start.lng + (end.lng - start.lng) * localT
            val heading = (atan2((dy * canvasHeight).toDouble(), (dx * canvasWidth).toDouble()) * 180.0 / PI).toFloat()
            return GuardTourSimPoint(nx * canvasWidth, ny * canvasHeight, lat, lng, i, heading)
        }
        dist -= segLen
    }
    val n = nodes[0]
    return GuardTourSimPoint(n.normX * canvasWidth, n.normY * canvasHeight, n.lat, n.lng, 0, 0f)
}

internal fun buildGuardTourLeafletHtml(
    checkpoints: List<GuardTourCheckpoint>,
    siteLat: Double?,
    siteLng: Double?,
    siteName: String,
    gpsLat: Double?,
    gpsLng: Double?,
    gpsAcc: Float?,
): String {
    val validCps = checkpoints.filter { it.latitude != null && it.longitude != null && it.latitude.isFinite() && it.longitude.isFinite() }
    val centerLat = validCps.firstOrNull()?.latitude ?: gpsLat ?: siteLat ?: -6.2
    val centerLng = validCps.firstOrNull()?.longitude ?: gpsLng ?: siteLng ?: 106.816666
    fun esc(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("'", "\\'")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    val cpJs = buildString {
        val coords = mutableListOf<String>()
        validCps.forEach { cp ->
            val lat = cp.latitude!!
            val lng = cp.longitude!!
            coords += "[$lat, $lng]"
            val color = when (cp.status.lowercase(Locale.US)) {
                "done", "scanned", "completed" -> "#10B981"
                "next", "ready" -> "#2563EB"
                "flagged", "alert" -> "#EF4444"
                else -> "#64748B"
            }
            val safeName = esc(cp.name)
            append(
                """
                L.circle([$lat, $lng], {
                    radius: ${cp.radiusMeters}, color: '$color', weight: 1.8, fillColor: '$color', fillOpacity: 0.16
                }).addTo(map);
                L.circleMarker([$lat, $lng], {
                    radius: 7, color: '#FFFFFF', weight: 2, fillColor: '$color', fillOpacity: 1
                }).addTo(map).bindPopup('#${cp.sequenceNo} $safeName · Radius ${cp.radiusMeters} m');
                bounds.push([$lat, $lng]);
                """.trimIndent(),
            )
            append('\n')
        }
        if (coords.size > 1) {
            append("L.polyline([${coords.joinToString(",")}], { color: '#2563EB', weight: 3, opacity: 0.85, dashArray: '6,6' }).addTo(map);\n")
        }
    }

    val siteJs = if (siteLat != null && siteLng != null) {
        val safeSite = esc(siteName.ifBlank { "Site Patroli" })
        """
        L.circle([$siteLat, $siteLng], { radius: 40, color: '#087F79', weight: 1.5, fillColor: '#087F79', fillOpacity: 0.08 }).addTo(map);
        L.circleMarker([$siteLat, $siteLng], { radius: 5, color: '#FFFFFF', weight: 2, fillColor: '#087F79', fillOpacity: 1 }).addTo(map).bindPopup('$safeSite');
        bounds.push([$siteLat, $siteLng]);
        """.trimIndent()
    } else ""

    val gpsJs = if (gpsLat != null && gpsLng != null) {
        val acc = (gpsAcc ?: 15f).coerceIn(5f, 300f)
        """
        L.circleMarker([$gpsLat, $gpsLng], { radius: 7, color: '#FFFFFF', weight: 2.5, fillColor: '#1D4ED8', fillOpacity: 1 }).addTo(map).bindPopup('Posisi Anda (±${acc.toInt()} m)');
        L.circle([$gpsLat, $gpsLng], { radius: $acc, color: '#60A5FA', weight: 1, fillColor: '#60A5FA', fillOpacity: 0.16 }).addTo(map);
        bounds.push([$gpsLat, $gpsLng]);
        """.trimIndent()
    } else ""

    return """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.css" />
<style>
  html, body, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: #e2e8f0; }
  .fallback { color: #334155; font-family: sans-serif; font-size: 12px; display: flex; align-items: center; justify-content: center; height: 100%; text-align: center; padding: 12px; }
</style>
</head>
<body>
<div id="map"><div class="fallback">Memuat peta rute Guard Tour…</div></div>
<script>
function initGuardTourMap() {
  if (typeof L === 'undefined') {
    document.getElementById('map').innerHTML = '<div class="fallback">Peta belum tersedia. Periksa koneksi internet untuk memuat peta.</div>';
    return;
  }
  var map = L.map('map', { zoomControl: true, attributionControl: false }).setView([$centerLat, $centerLng], 17);
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19 }).addTo(map);
  var bounds = [];
  $siteJs
  $cpJs
  $gpsJs
  if (bounds.length >= 2) {
    map.fitBounds(bounds, { padding: [26, 26], maxZoom: 18 });
  } else if (bounds.length === 1) {
    map.setView(bounds[0], 17);
  }
  setTimeout(function() { map.invalidateSize(); }, 150);
  setTimeout(function() { map.invalidateSize(); }, 450);
}
function loadScript(src, onFail) {
  var s = document.createElement('script');
  s.src = src;
  s.onload = initGuardTourMap;
  s.onerror = onFail;
  document.head.appendChild(s);
}
loadScript('https://unpkg.com/leaflet@1.9.4/dist/leaflet.js', function() {
  loadScript('https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.js', function() {
    loadScript('https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.js', initGuardTourMap);
  });
});
</script>
</body>
</html>
""".trimIndent()
}

@Composable
internal fun GuardTourPatrolStage(
    checkpoints: List<GuardTourCheckpoint>,
    siteName: String,
    routeName: String,
    scanMode: String = "qr",
    requireGps: Boolean = false,
    requireSelfie: Boolean = false,
    strictMode: Boolean = false,
    siteLatitude: Double? = null,
    siteLongitude: Double? = null,
    gpsLatitude: Double? = null,
    gpsLongitude: Double? = null,
    gpsAccuracyMeters: Float? = null,
    officerNames: List<String> = emptyList(),
    theme: GuardTourSimTheme = GuardTourSimTheme(),
    testScanLabel: String = "Uji Scan di Simulator Petugas",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animatorEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }.getOrDefault(true)
    }

    var activeStageTab by remember { mutableIntStateOf(0) } // 0 = Simulasi Patroli (default open), 1 = Map Asli (secondary)
    val simulatedDone = remember(checkpoints, routeName) { mutableStateMapOf<Int, Boolean>() }

    val baseNodes = remember(checkpoints, siteName, routeName, scanMode, requireGps, requireSelfie, strictMode) {
        projectGuardTourCheckpoints(
            checkpoints = checkpoints,
            siteName = siteName,
            routeName = routeName,
            scanMode = scanMode,
            requireGps = requireGps,
            requireSelfie = requireSelfie,
            strictMode = strictMode,
        )
    }
    val nodes = remember(baseNodes, simulatedDone.toMap()) {
        baseNodes.map { node ->
            if (simulatedDone[node.sequenceNo] == true) node.copy(status = "done") else node
        }
    }

    val guards = remember(checkpoints.isEmpty(), officerNames) {
        val cleaned = officerNames.map { it.trim() }.filter { it.isNotBlank() }
        when {
            checkpoints.isEmpty() -> listOf(
                GuardTourSimGuard("Budi Santoso", 0f, Color(0xFF112437), Color(0xFFC7922E)),
                GuardTourSimGuard("Rama Pratama", 0.52f, Color(0xFF1E4D6B), Color(0xFF38BDF8)),
            )
            cleaned.size >= 2 -> listOf(
                GuardTourSimGuard(cleaned[0], 0f, Color(0xFF112437), Color(0xFFC7922E)),
                GuardTourSimGuard(cleaned[1], 0.52f, Color(0xFF1E4D6B), Color(0xFF38BDF8)),
            )
            cleaned.size == 1 -> listOf(GuardTourSimGuard(cleaned[0], 0f, Color(0xFF112437), Color(0xFFC7922E)))
            else -> listOf(GuardTourSimGuard("Petugas Patroli", 0f, Color(0xFF112437), Color(0xFFC7922E)))
        }
    }

    var progressPct by remember(checkpoints.isEmpty(), routeName) { mutableFloatStateOf(if (checkpoints.isEmpty()) 22f else 0f) }
    var walkPhase by remember(checkpoints.isEmpty(), routeName) { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(animatorEnabled) }
    var speedMultiplier by remember { mutableFloatStateOf(1f) }
    var manualSelection by remember(checkpoints, routeName) { mutableStateOf(false) }
    var selectedIdx by remember(checkpoints, routeName) {
        val initial = when {
            checkpoints.isEmpty() -> 3
            else -> baseNodes.indexOfFirst { it.status == "next" }.takeIf { it >= 0 }
                ?: baseNodes.indexOfFirst { it.status == "pending" }.takeIf { it >= 0 }
                ?: 0
        }
        mutableIntStateOf(initial.coerceIn(0, max(0, baseNodes.size - 1)))
    }
    var simFeedback by remember(checkpoints, routeName) { mutableStateOf<String?>(null) }

    var showDrone by remember { mutableStateOf(true) }
    var showSatelit by remember { mutableStateOf(true) }
    var showRadius by remember { mutableStateOf(true) }
    var showSinyal by remember { mutableStateOf(true) }
    var nightMode by remember { mutableStateOf(false) }
    var activeScenario by remember { mutableStateOf("normal") } // normal | night | sos

    val effectiveGuards = remember(guards, activeScenario) {
        if (guards.size >= 2) guards
        else guards + GuardTourSimGuard("Danru / Rekan", 0.48f, Color(0xFF1E4D6B), Color(0xFF38BDF8))
    }

    fun selectScenario(key: String) {
        activeScenario = key
        manualSelection = false
        isPlaying = true
        when (key) {
            "night" -> {
                nightMode = true
                progressPct = 42f
                walkPhase = 22f
                selectedIdx = 2.coerceAtMost(max(0, nodes.size - 1))
            }
            "sos" -> {
                nightMode = true
                progressPct = 44f
                walkPhase = 23f
                selectedIdx = 2.coerceAtMost(max(0, nodes.size - 1))
            }
            else -> {
                nightMode = false
                progressPct = 14f
                walkPhase = 7f
                selectedIdx = 1.coerceAtMost(max(0, nodes.size - 1))
            }
        }
    }

    LaunchedEffect(isPlaying, speedMultiplier, activeStageTab, nodes.size) {
        if (!isPlaying || activeStageTab != 0 || nodes.isEmpty()) return@LaunchedEffect
        var lastMs = 0L
        while (true) {
            withInfiniteAnimationFrameMillis { frameMs ->
                if (lastMs > 0L) {
                    val dt = ((frameMs - lastMs).coerceIn(0L, 100L)) / 1000f
                    progressPct = (progressPct + dt * 2.25f * speedMultiplier) % 100f
                    walkPhase += dt * 6.2f * speedMultiplier
                }
                lastMs = frameMs
            }
        }
    }

    val primaryPoint = remember(nodes, progressPct) { interpolateGuardTourRoute(nodes, progressPct) }
    LaunchedEffect(primaryPoint.segmentIndex, manualSelection, isPlaying) {
        if (!manualSelection && isPlaying && nodes.isNotEmpty()) {
            selectedIdx = (primaryPoint.segmentIndex + 1) % nodes.size
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1-Stage Segmented Tabs: Simulasi Patroli (default open) & Map Asli (secondary tab)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = theme.surfaceMuted,
            border = BorderStroke(1.dp, theme.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GuardTourStageTabButton(
                    label = "Simulasi Patroli",
                    glyph = GuardTourUiGlyph.PLAY,
                    selected = activeStageTab == 0,
                    theme = theme,
                    onClick = { activeStageTab = 0 },
                    modifier = Modifier.weight(1f),
                )
                GuardTourStageTabButton(
                    label = "Map Asli",
                    glyph = GuardTourUiGlyph.MAP,
                    selected = activeStageTab == 1,
                    theme = theme,
                    onClick = { activeStageTab = 1 },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (activeStageTab == 0) {
            val activeCp = nodes[selectedIdx.coerceIn(0, max(0, nodes.size - 1))]
            val defaultRadius = nodes.firstOrNull()?.radiusMeters ?: 15
            val subtitleText = if (checkpoints.isEmpty()) {
                "${siteName.ifBlank { "Menara Sudirman HQ" }} · GPS maks ±35m · Default r=${defaultRadius}m"
            } else {
                "${siteName.ifBlank { "Site Aktif" }} · ${routeName.ifBlank { "Rute Patroli" }} · Default r=${defaultRadius}m"
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Peta Satelit & Drone-View Patroli", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = theme.ink)
                        Text(subtitleText, fontSize = 11.5.sp, color = theme.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = RoundedCornerShape(999.dp), color = Color(0x1F10B981), border = BorderStroke(1.dp, Color(0x6610B981))) {
                        Text("Mode Demo Live", modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF047857))
                    }
                }

                // 3 Demo Scenario Buttons (tanpa angka, teks putih saat aktif)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("normal" to "Ronde Normal", "night" to "Patroli Malam", "sos" to "Emergency SOS").forEach { (key, label) ->
                        val selected = activeScenario == key
                        val isSos = key == "sos"
                        val bg = when {
                            selected && isSos -> Color(0xFFDC2626)
                            selected -> theme.accent
                            else -> theme.surfaceMuted
                        }
                        val fg = when {
                            selected -> Color.White
                            isSos -> Color(0xFFB91C1C)
                            else -> theme.muted
                        }
                        val borderCol = when {
                            selected && isSos -> Color(0xFFDC2626)
                            selected -> theme.accent
                            isSos -> Color(0x66EF4444)
                            else -> theme.border
                        }
                        Surface(
                            modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(10.dp)).clickable { selectScenario(key) },
                            shape = RoundedCornerShape(10.dp),
                            color = bg,
                            border = BorderStroke(1.dp, borderCol),
                        ) {
                            Box(Modifier.fillMaxSize().padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // Layer Chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GuardTourLayerChip("Drone", GuardTourUiGlyph.DRONE, showDrone, theme) { showDrone = !showDrone }
                    GuardTourLayerChip("Malam", GuardTourUiGlyph.MOON, nightMode, theme) { nightMode = !nightMode }
                    GuardTourLayerChip("Satelit", GuardTourUiGlyph.SATELIT, showSatelit, theme) { showSatelit = !showSatelit }
                    GuardTourLayerChip("Radius", GuardTourUiGlyph.RADIUS, showRadius, theme) { showRadius = !showRadius }
                    GuardTourLayerChip("Sinyal", GuardTourUiGlyph.SINYAL, showSinyal, theme) { showSinyal = !showSinyal }
                }

                // Drone-View Satellite Canvas Stage
                GuardTourDroneViewport(
                    nodes = nodes,
                    guards = effectiveGuards,
                    progressPct = progressPct,
                    walkPhase = walkPhase,
                    isMoving = isPlaying,
                    selectedIdx = selectedIdx,
                    primaryPoint = primaryPoint,
                    showDrone = showDrone,
                    showSatelit = showSatelit,
                    showRadius = showRadius,
                    showSinyal = showSinyal,
                    nightMode = nightMode,
                    scenario = activeScenario,
                    animatorEnabled = animatorEnabled,
                    onSelectCheckpoint = { idx ->
                        manualSelection = true
                        selectedIdx = idx
                    },
                )

                // Video Playback Controls + Scrubber
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = theme.accent,
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).clickable { isPlaying = !isPlaying },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            GuardTourVectorGlyph(
                                glyph = if (isPlaying) GuardTourUiGlyph.PAUSE else GuardTourUiGlyph.PLAY,
                                color = theme.accentText,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = theme.surfaceMuted,
                        border = BorderStroke(1.dp, theme.border),
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).clickable {
                            progressPct = 0f
                            walkPhase = 0f
                            manualSelection = false
                            simulatedDone.clear()
                            simFeedback = "Simulasi direset ke titik awal rute."
                        },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            GuardTourVectorGlyph(
                                glyph = GuardTourUiGlyph.RESET,
                                color = theme.ink,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = theme.surfaceMuted,
                        border = BorderStroke(1.dp, theme.border),
                        modifier = Modifier.height(38.dp).clip(RoundedCornerShape(10.dp)).clickable {
                            speedMultiplier = when (speedMultiplier) {
                                1f -> 1.5f
                                1.5f -> 2f
                                else -> 1f
                            }
                        },
                    ) {
                        Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            val speedLabel = if (speedMultiplier == 1.5f) "1.5×" else "${speedMultiplier.toInt()}×"
                            Text(speedLabel, color = theme.ink, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    Column(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Posisi Rute", fontSize = 10.5.sp, color = theme.muted, fontWeight = FontWeight.SemiBold)
                            Text("${progressPct.toInt()}%", fontSize = 11.sp, color = theme.ink, fontWeight = FontWeight.ExtraBold)
                        }
                        Slider(
                            value = progressPct.coerceIn(0f, 100f),
                            onValueChange = {
                                progressPct = it
                                walkPhase = (it / 100f) * 52f
                            },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = theme.accent,
                                activeTrackColor = theme.accent,
                                inactiveTrackColor = theme.border,
                            ),
                            modifier = Modifier.height(24.dp),
                        )
                    }
                }

                // Legend Row (wraps nicely for mobile)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GuardTourLegendItem("Selesai", Color(0xFF10B981), theme.muted)
                    GuardTourLegendItem("Berikutnya", Color(0xFF2563EB), theme.muted)
                    GuardTourLegendItem("Flagged", Color(0xFFEF4444), theme.muted)
                    GuardTourLegendItem("Petugas (Drone View)", Color(0xFF0F172A), theme.muted, ringColor = Color(0xFFF59E0B))
                }

                // Telemetry & Log Ticker Card
                GuardTourTelemetryCard(scenario = activeScenario, nightMode = nightMode, theme = theme)

                // Mobile-Adapted Checkpoint Inspector Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = theme.cardBg,
                    border = BorderStroke(1.dp, theme.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val (badgeBg, badgeFg, badgeLabel) = when (activeCp.status) {
                            "done" -> Triple(Color(0x1F10B981), Color(0xFF059669), "Selesai")
                            "next" -> Triple(Color(0x1F2563EB), Color(0xFF1D4ED8), "Berikutnya")
                            "flagged" -> Triple(Color(0x1FEF4444), Color(0xFFDC2626), "Flagged")
                            else -> Triple(Color(0x1F64748B), theme.muted, "Menunggu")
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(activeCp.codeLabel, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = theme.muted)
                            Surface(shape = RoundedCornerShape(999.dp), color = badgeBg) {
                                Text(badgeLabel, modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = badgeFg)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(activeCp.name, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = theme.ink)
                            Text(activeCp.subtitle, fontSize = 11.5.sp, color = theme.muted)
                        }

                        GuardTourInspectorSpecRow("Radius geofence aktif", activeCp.radiusLabel, theme)
                        GuardTourInspectorSpecRow("Versi kunci QR (HMAC)", activeCp.qrKey, theme)
                        GuardTourInspectorSpecRow("Tag NFC on-metal", activeCp.nfcTag, theme)
                        GuardTourInspectorSpecRow("BSSID Wi-Fi referensi", activeCp.bssid, theme)
                        GuardTourInspectorSpecRow("Baterai BLE Beacon", activeCp.battery, theme, valueColor = theme.warnText)
                        GuardTourInspectorSpecRow("Selfie wajib (require_selfie)", activeCp.selfieRequired, theme, showDivider = false)

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                            Text("Checklist area saat scan", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = theme.muted)
                            activeCp.checklist.forEach { item ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color.Transparent).padding(1.dp)) {
                                        Canvas(Modifier.fillMaxSize()) {
                                            drawCircle(color = Color(0xFF64748B), style = Stroke(width = 1.6.dp.toPx()))
                                        }
                                    }
                                    Text(item, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = theme.ink)
                                }
                            }
                        }

                        Button(
                            onClick = {
                                simulatedDone[activeCp.sequenceNo] = true
                                manualSelection = false
                                val nextIdx = nodes.indexOfFirst { it.sequenceNo != activeCp.sequenceNo && (simulatedDone[it.sequenceNo] != true && it.status != "done") }
                                if (nextIdx >= 0) {
                                    selectedIdx = nextIdx
                                    progressPct = ((nextIdx.toFloat() / nodes.size) * 100f).coerceIn(0f, 99f)
                                }
                                simFeedback = "Simulasi scan ${activeCp.shortCode} (${activeCp.name}) berhasil · Radius ${activeCp.radiusLabel} tervalidasi."
                            },
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.accentText),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                GuardTourVectorGlyph(GuardTourUiGlyph.PHONE, theme.accentText, Modifier.size(15.dp))
                                Text(testScanLabel, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }

                        simFeedback?.let { msg ->
                            Text(msg, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF059669))
                        }
                    }
                }
            }
        } else {
            GuardTourLiveMap(
                checkpoints = checkpoints,
                siteLatitude = siteLatitude,
                siteLongitude = siteLongitude,
                siteName = siteName,
                gpsLatitude = gpsLatitude,
                gpsLongitude = gpsLongitude,
                gpsAccuracyMeters = gpsAccuracyMeters,
                modifier = Modifier.fillMaxWidth().height(255.dp),
            )
        }
    }
}

private enum class GuardTourUiGlyph { PLAY, PAUSE, RESET, DRONE, MOON, SATELIT, RADIUS, SINYAL, MAP, PHONE }

@Composable
private fun GuardTourVectorGlyph(
    glyph: GuardTourUiGlyph,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = (w * 0.09f).coerceAtLeast(1.6f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            GuardTourUiGlyph.PLAY -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.18f)
                    lineTo(w * 0.82f, h * 0.50f)
                    lineTo(w * 0.28f, h * 0.82f)
                    close()
                }
                drawPath(p, color)
            }
            GuardTourUiGlyph.PAUSE -> {
                drawRoundRect(color, Offset(w * 0.24f, h * 0.18f), Size(w * 0.19f, h * 0.64f), CornerRadius(w * 0.05f, w * 0.05f))
                drawRoundRect(color, Offset(w * 0.57f, h * 0.18f), Size(w * 0.19f, h * 0.64f), CornerRadius(w * 0.05f, w * 0.05f))
            }
            GuardTourUiGlyph.RESET -> {
                drawArc(color, startAngle = 35f, sweepAngle = 285f, useCenter = false, topLeft = Offset(w * 0.16f, h * 0.16f), size = Size(w * 0.68f, h * 0.68f), style = stroke)
                val arrow = Path().apply {
                    moveTo(w * 0.14f, h * 0.16f)
                    lineTo(w * 0.14f, h * 0.40f)
                    lineTo(w * 0.38f, h * 0.40f)
                }
                drawPath(arrow, color, style = stroke)
            }
            GuardTourUiGlyph.DRONE -> {
                drawCircle(color, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawLine(color, Offset(w * 0.5f, h * 0.10f), Offset(w * 0.5f, h * 0.28f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.5f, h * 0.72f), Offset(w * 0.5f, h * 0.90f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.10f, h * 0.5f), Offset(w * 0.28f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.72f, h * 0.5f), Offset(w * 0.90f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            GuardTourUiGlyph.MOON -> {
                val moon = Path().apply {
                    moveTo(w * 0.66f, h * 0.18f)
                    cubicTo(w * 0.36f, h * 0.18f, w * 0.18f, h * 0.42f, w * 0.22f, h * 0.64f)
                    cubicTo(w * 0.28f, h * 0.84f, w * 0.54f, h * 0.90f, w * 0.78f, h * 0.72f)
                    cubicTo(w * 0.52f, h * 0.72f, w * 0.42f, h * 0.52f, w * 0.48f, h * 0.34f)
                    cubicTo(w * 0.52f, h * 0.25f, w * 0.58f, h * 0.20f, w * 0.66f, h * 0.18f)
                    close()
                }
                drawPath(moon, color, style = stroke)
            }
            GuardTourUiGlyph.SATELIT -> {
                val top = Path().apply {
                    moveTo(w * 0.5f, h * 0.14f); lineTo(w * 0.86f, h * 0.36f); lineTo(w * 0.5f, h * 0.56f); lineTo(w * 0.14f, h * 0.36f); close()
                }
                drawPath(top, color, style = stroke)
                val bot = Path().apply {
                    moveTo(w * 0.14f, h * 0.58f); lineTo(w * 0.5f, h * 0.78f); lineTo(w * 0.86f, h * 0.58f)
                }
                drawPath(bot, color, style = stroke)
            }
            GuardTourUiGlyph.RADIUS -> {
                drawCircle(color, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
            }
            GuardTourUiGlyph.SINYAL -> {
                drawArc(color, startAngle = -135f, sweepAngle = 90f, useCenter = false, topLeft = Offset(w * 0.14f, h * 0.24f), size = Size(w * 0.72f, h * 0.72f), style = stroke)
                drawArc(color, startAngle = -135f, sweepAngle = 90f, useCenter = false, topLeft = Offset(w * 0.30f, h * 0.42f), size = Size(w * 0.40f, h * 0.40f), style = stroke)
                drawCircle(color, radius = w * 0.07f, center = Offset(w * 0.5f, h * 0.78f))
            }
            GuardTourUiGlyph.MAP -> {
                val p = Path().apply {
                    moveTo(w * 0.14f, h * 0.26f); lineTo(w * 0.38f, h * 0.16f); lineTo(w * 0.62f, h * 0.26f); lineTo(w * 0.86f, h * 0.16f)
                    lineTo(w * 0.86f, h * 0.74f); lineTo(w * 0.62f, h * 0.84f); lineTo(w * 0.38f, h * 0.74f); lineTo(w * 0.14f, h * 0.84f); close()
                }
                drawPath(p, color, style = stroke)
                drawLine(color, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.38f, h * 0.74f), strokeWidth = sw)
                drawLine(color, Offset(w * 0.62f, h * 0.26f), Offset(w * 0.62f, h * 0.84f), strokeWidth = sw)
            }
            GuardTourUiGlyph.PHONE -> {
                drawRoundRect(color, Offset(w * 0.25f, h * 0.12f), Size(w * 0.50f, h * 0.76f), CornerRadius(w * 0.10f, w * 0.10f), style = stroke)
                drawLine(color, Offset(w * 0.42f, h * 0.74f), Offset(w * 0.58f, h * 0.74f), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun GuardTourStageTabButton(
    label: String,
    glyph: GuardTourUiGlyph,
    selected: Boolean,
    theme: GuardTourSimTheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fg = if (selected) theme.accentText else theme.muted
    Surface(
        modifier = modifier.height(38.dp).clip(RoundedCornerShape(9.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(9.dp),
        color = if (selected) theme.accent else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            GuardTourVectorGlyph(glyph = glyph, color = fg, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GuardTourLayerChip(
    label: String,
    glyph: GuardTourUiGlyph,
    active: Boolean,
    theme: GuardTourSimTheme,
    onClick: () -> Unit,
) {
    val fg = if (active) theme.ink else theme.muted
    Surface(
        modifier = Modifier.height(32.dp).clip(RoundedCornerShape(9.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(9.dp),
        color = if (active) theme.cardBg else theme.surfaceMuted,
        border = BorderStroke(1.dp, if (active) theme.accent.copy(alpha = 0.45f) else theme.border),
    ) {
        Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            GuardTourVectorGlyph(glyph = glyph, color = fg, modifier = Modifier.size(13.dp))
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = fg)
        }
    }
}

@Composable
private fun GuardTourLegendItem(
    label: String,
    color: Color,
    textColor: Color,
    ringColor: Color? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(ringColor ?: color)
                .padding(if (ringColor != null) 2.dp else 0.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = textColor)
    }
}

@Composable
private fun GuardTourInspectorSpecRow(
    label: String,
    value: String,
    theme: GuardTourSimTheme,
    valueColor: Color = theme.ink,
    showDivider: Boolean = true,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, fontSize = 11.5.sp, color = theme.muted, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(value, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = valueColor, textAlign = TextAlign.End)
        }
        if (showDivider) HorizontalDivider(color = theme.border.copy(alpha = 0.65f))
    }
}

@Composable
private fun GuardTourDroneViewport(
    nodes: List<GuardTourSimCheckpoint>,
    guards: List<GuardTourSimGuard>,
    progressPct: Float,
    walkPhase: Float,
    isMoving: Boolean,
    selectedIdx: Int,
    primaryPoint: GuardTourSimPoint,
    showDrone: Boolean,
    showSatelit: Boolean,
    showRadius: Boolean,
    showSinyal: Boolean,
    nightMode: Boolean,
    scenario: String,
    animatorEnabled: Boolean,
    onSelectCheckpoint: (Int) -> Unit,
) {
    val context = LocalContext.current
    val aerialBitmap: ImageBitmap? = remember(context) {
        runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.guard_tour_sudirman_aerial)?.asImageBitmap()
        }.getOrNull()
    }
    val textMeasurer = rememberTextMeasurer()
    val pulseTransition = rememberInfiniteTransition(label = "gtSignalPulse")
    val pulseFraction by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(2200, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "gtPulseRadius",
    )

    val zoomFactor = if (showDrone) 1.85f else 1f
    val viewFraction = 1f / zoomFactor
    val camNormX = if (showDrone) (primaryPoint.x - viewFraction / 2f).coerceIn(0f, 1f - viewFraction) else 0f
    val camNormY = if (showDrone) (primaryPoint.y - viewFraction / 2f).coerceIn(0f, 1f - viewFraction) else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF151B23)),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .pointerInput(nodes, zoomFactor, camNormX, camNormY) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val worldPxX = offset.x / zoomFactor + camNormX * w
                        val worldPxY = offset.y / zoomFactor + camNormY * h
                        val threshold = 34.dp.toPx() / zoomFactor
                        var bestIdx = -1
                        var bestDist = Float.MAX_VALUE
                        nodes.forEachIndexed { idx, cp ->
                            val d = hypot(worldPxX - cp.normX * w, worldPxY - cp.normY * h)
                            if (d < threshold && d < bestDist) {
                                bestDist = d
                                bestIdx = idx
                            }
                        }
                        if (bestIdx >= 0) onSelectCheckpoint(bestIdx)
                    }
                },
        ) {
            val w = size.width
            val h = size.height

            withTransform({
                scale(scaleX = zoomFactor, scaleY = zoomFactor, pivot = Offset.Zero)
                translate(left = -camNormX * w, top = -camNormY * h)
            }) {
                // Base tactical surface or aerial satellite map
                if (showSatelit && aerialBitmap != null) {
                    drawImage(
                        image = aerialBitmap,
                        dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1)),
                    )
                    drawRect(Color(0x240D1821))
                } else {
                    drawRect(Color(0xFFEFF4F2))
                }

                // Night Patrol dark overlay + streetlamp pools + rotating CCTV beam
                if (nightMode) {
                    drawRect(Color(0xA3030A18))
                    nodes.forEach { cp ->
                        drawCircle(Color(0x45FDE68A), radius = 34f, center = Offset(cp.normX * w, cp.normY * h))
                    }
                    val cctvNode = nodes.getOrNull(4) ?: nodes.lastOrNull()
                    if (cctvNode != null) {
                        val cCenter = Offset(cctvNode.normX * w, cctvNode.normY * h)
                        val sweepDeg = sin(pulseFraction * 2f * PI.toFloat()) * 28f
                        rotate(degrees = sweepDeg, pivot = cCenter) {
                            val cctvBeam = Path().apply {
                                moveTo(cCenter.x, cCenter.y)
                                lineTo(cCenter.x - 68f, cCenter.y - 22f)
                                lineTo(cCenter.x - 68f, cCenter.y + 22f)
                                close()
                            }
                            drawPath(cctvBeam, Color(0x3D38BDF8))
                        }
                        drawCircle(Color(0xFF38BDF8), radius = 4f, center = cCenter)
                    }
                }

                // Subtle GIS coordinate grid
                val gridStep = w / 20f
                val gridAlpha = if (showSatelit) 0.14f else 0.72f
                val gridColor = Color(0xFFC9D5D1).copy(alpha = gridAlpha)
                var gx = gridStep
                while (gx < w) {
                    drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 0.8f)
                    gx += gridStep
                }
                var gy = gridStep
                while (gy < h) {
                    drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 0.8f)
                    gy += gridStep
                }

                // Geofence Radius & Sinyal Layers
                nodes.forEachIndexed { idx, cp ->
                    val center = Offset(cp.normX * w, cp.normY * h)
                    val isSelected = idx == selectedIdx
                    val baseColor = when (cp.status) {
                        "done" -> Color(0xFF15936B)
                        "next" -> Color(0xFF2870BD)
                        "flagged" -> Color(0xFFD93F3C)
                        else -> Color(0xFF64717B)
                    }
                    val rPx = (w * (0.030f + (cp.radiusMeters.coerceIn(5, 40) * 0.0009f))).coerceIn(18f, 54f)
                    if (showRadius) {
                        drawCircle(baseColor.copy(alpha = if (isSelected) 0.28f else 0.16f), radius = rPx, center = center)
                        drawCircle(
                            color = baseColor.copy(alpha = if (isSelected) 0.95f else 0.72f),
                            radius = rPx,
                            center = center,
                            style = Stroke(width = if (isSelected) 2.2f else 1.4f),
                        )
                    }
                    if (showSinyal && (cp.status == "next" || cp.status == "flagged" || isSelected)) {
                        val rippleScale = if (animatorEnabled) (0.82f + pulseFraction * 0.65f) else 1.15f
                        val rippleAlpha = if (animatorEnabled) (0.68f * (1f - pulseFraction)) else 0.45f
                        drawCircle(
                            color = baseColor.copy(alpha = rippleAlpha),
                            radius = rPx * rippleScale,
                            center = center,
                            style = Stroke(width = 2f),
                        )
                    }
                }

                // Closed Patrol Route Polyline + Active Trail
                if (nodes.size > 1) {
                    val routePath = Path().apply {
                        nodes.forEachIndexed { i, cp ->
                            val p = Offset(cp.normX * w, cp.normY * h)
                            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                        }
                        close()
                    }
                    drawPath(
                        path = routePath,
                        color = Color(0x8C0B1722),
                        style = Stroke(width = 5.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        path = routePath,
                        color = Color.White.copy(alpha = 0.92f),
                        style = Stroke(
                            width = 2.4f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(12f, 9f),
                                phase = if (animatorEnabled) -(pulseFraction * 42f) else 0f,
                            ),
                        ),
                    )

                    val passedCount = ((progressPct / 100f) * nodes.size).toInt().coerceIn(0, nodes.size - 1)
                    val trailPath = Path().apply {
                        for (i in 0..passedCount) {
                            val p = Offset(nodes[i].normX * w, nodes[i].normY * h)
                            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                        }
                        lineTo(primaryPoint.x * w, primaryPoint.y * h)
                    }
                    drawPath(
                        path = trailPath,
                        color = Color(0xFF34D399),
                        style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                // Checkpoint Nodes + Labels
                nodes.forEachIndexed { idx, cp ->
                    val center = Offset(cp.normX * w, cp.normY * h)
                    val isSelected = idx == selectedIdx
                    val fillColor = when (cp.status) {
                        "done" -> Color(0xFF15936B)
                        "next" -> Color(0xFF2870BD)
                        "flagged" -> Color(0xFFD93F3C)
                        else -> Color(0xFF64717B)
                    }
                    val nodeR = (10.5.dp.toPx() / (if (showDrone) 1.25f else 1f))
                    if (isSelected) {
                        drawCircle(Color.White.copy(alpha = 0.95f), radius = nodeR + 3.5.dp.toPx(), center = center)
                        drawCircle(Color(0xFF112437), radius = nodeR + 3.5.dp.toPx(), center = center, style = Stroke(width = 1.8.dp.toPx()))
                    }
                    drawCircle(fillColor, radius = nodeR, center = center)
                    drawCircle(Color.White, radius = nodeR, center = center, style = Stroke(width = 1.8.dp.toPx()))

                    val numMeasure = textMeasurer.measure(
                        cp.sequenceNo.toString(),
                        style = TextStyle(color = Color.White, fontSize = if (showDrone) 8.sp else 9.5.sp, fontWeight = FontWeight.ExtraBold),
                    )
                    drawText(
                        numMeasure,
                        topLeft = Offset(center.x - numMeasure.size.width / 2f, center.y - numMeasure.size.height / 2f),
                    )

                    if (cp.status == "flagged") {
                        val badgeCenter = Offset(center.x + nodeR * 0.85f, center.y - nodeR * 0.85f)
                        drawCircle(Color(0xFFDC2626), radius = 5.5.dp.toPx(), center = badgeCenter)
                        drawCircle(Color.White, radius = 5.5.dp.toPx(), center = badgeCenter, style = Stroke(width = 1.2.dp.toPx()))
                        val bangMeasure = textMeasurer.measure("!", style = TextStyle(color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Black))
                        drawText(bangMeasure, topLeft = Offset(badgeCenter.x - bangMeasure.size.width / 2f, badgeCenter.y - bangMeasure.size.height / 2f))
                    }

                    val labelMeasure = textMeasurer.measure(
                        cp.shortCode,
                        style = TextStyle(color = if (isSelected) Color.White else Color(0xFF13202A), fontSize = if (showDrone) 7.5.sp else 8.5.sp, fontWeight = FontWeight.ExtraBold),
                    )
                    val pillW = labelMeasure.size.width + 8.dp.toPx()
                    val pillH = labelMeasure.size.height + 3.dp.toPx()
                    val pillTopLeft = Offset(center.x - pillW / 2f, center.y + nodeR + 2.5.dp.toPx())
                    drawRoundRect(
                        color = if (isSelected) Color(0xFF112437) else Color.White.copy(alpha = 0.95f),
                        topLeft = pillTopLeft,
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                    drawRoundRect(
                        color = if (isSelected) Color(0xFFC7922E) else Color(0xFFCBD6D2),
                        topLeft = pillTopLeft,
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 0.8.dp.toPx()),
                    )
                    drawText(
                        labelMeasure,
                        topLeft = Offset(pillTopLeft.x + 4.dp.toPx(), pillTopLeft.y + 1.5.dp.toPx()),
                    )
                }

                // Breadcrumb walking trail dots behind primary guard
                for (i in 0 until 7) {
                    val pos = interpolateGuardTourRoute(nodes, progressPct - (i + 1) * 1.15f, w, h)
                    val opacity = (0.72f - i * 0.095f).coerceAtLeast(0.10f)
                    val dotR = (3.4f - i * 0.24f).coerceAtLeast(1.6f)
                    drawCircle(Color(0xFFC7922E).copy(alpha = opacity), radius = dotR, center = Offset(pos.x, pos.y))
                    drawCircle(Color(0xFF112437).copy(alpha = opacity * 0.8f), radius = dotR, center = Offset(pos.x, pos.y), style = Stroke(width = 0.7f))
                }

                // Overhead Nadir Walking Guard Sprites + SOS dispatch link
                val primaryGuardPt = GuardTourSimPoint(primaryPoint.x * w, primaryPoint.y * h, primaryPoint.lat, primaryPoint.lng, primaryPoint.segmentIndex, primaryPoint.headingDeg)
                var backupGuardPt: Offset? = null
                guards.forEachIndexed { idx, guard ->
                    val pt = if (idx > 0 && scenario == "sos") {
                        val basePt = interpolateGuardTourRoute(nodes, (progressPct + guard.offsetFraction * 100f) % 100f, w, h)
                        val approach = 0.25f + 0.65f * kotlin.math.abs(sin(walkPhase * 0.14f))
                        val bx = basePt.x + (primaryGuardPt.x - basePt.x) * approach
                        val by = basePt.y + (primaryGuardPt.y - basePt.y) * approach
                        val hdg = (atan2((primaryGuardPt.y - basePt.y).toDouble(), (primaryGuardPt.x - basePt.x).toDouble()) * 180.0 / PI).toFloat()
                        GuardTourSimPoint(bx, by, primaryPoint.lat, primaryPoint.lng, 0, hdg)
                    } else {
                        interpolateGuardTourRoute(nodes, (progressPct + guard.offsetFraction * 100f) % 100f, w, h)
                    }
                    if (idx > 0) backupGuardPt = Offset(pt.x, pt.y)
                    val spriteScale = if (showDrone) {
                        if (idx == 0) 0.92f else 0.84f
                    } else {
                        if (idx == 0) 1.05f else 0.94f
                    }
                    drawTopDownGuardSprite(
                        center = Offset(pt.x, pt.y),
                        headingDeg = pt.headingDeg,
                        walkPhase = walkPhase + idx * 2.1f,
                        name = guard.name,
                        uniformColor = guard.uniformColor,
                        accentColor = guard.accentColor,
                        isMoving = isMoving,
                        nightMode = nightMode,
                        scaleFactor = spriteScale,
                        pulseFraction = if (animatorEnabled) pulseFraction else 0.35f,
                        textMeasurer = textMeasurer,
                        canvasW = w,
                    )
                }

                if (scenario == "sos") {
                    val sosCenter = Offset(primaryGuardPt.x, primaryGuardPt.y)
                    val sosScale = if (animatorEnabled) (0.75f + pulseFraction * 0.95f) else 1.2f
                    val sosAlpha = if (animatorEnabled) (0.65f * (1f - pulseFraction)) else 0.45f
                    drawCircle(Color(0xFFEF4444).copy(alpha = sosAlpha), radius = 36f * sosScale, center = sosCenter)
                    drawCircle(Color(0xFFEF4444), radius = 19f, center = sosCenter, style = Stroke(width = 2.2f))
                    backupGuardPt?.let { bPt ->
                        drawLine(
                            color = Color(0xFFEF4444),
                            start = sosCenter,
                            end = bPt,
                            strokeWidth = 2.4f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), phase = -(pulseFraction * 36f)),
                        )
                    }
                }
            }
        }

        // Top-left Coordinate + Drone Nadir Zoom Pill
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xE0112437),
            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = String.format(Locale.US, "%.5f, %.5f", primaryPoint.lat, primaryPoint.lng),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF8FAFC),
                )
                if (showDrone) {
                    Text(
                        text = "· Nadir 1.85×",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFC7922E),
                    )
                }
            }
        }

        // Top-right Mode Pill
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xE0112437),
            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
        ) {
            Text(
                text = when {
                    scenario == "sos" -> "SOS DISPATCH"
                    nightMode -> "NIGHT PATROL"
                    showSatelit -> "DRONE-VIEW"
                    else -> "TAKTIS"
                },
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (scenario == "sos") Color(0xFFFCA5A5) else Color(0xFF93C5FD),
            )
        }

        // Bottom-left Live HUD Event Pill
        val (hudMsg, hudBg, hudFg) = when {
            scenario == "sos" -> Triple("SOS AKTIF · Danru / Rekan Menuju Lokasi", Color(0xE67F1D1D), Color(0xFFFEE2E2))
            progressPct < 18f -> Triple("Gate IN · B 1234 XYZ · Tamu Gudang", Color(0xE00F172A), Color(0xFFD1FAE5))
            progressPct < 36f -> Triple("Handover OK · HT ✓ Senter ✓ Kunci ✓", Color(0xE00F172A), Color(0xFFD1FAE5))
            progressPct < 62f && nightMode -> Triple("Basement B1 · Offline -> Sync ✓", Color(0xE00F172A), Color(0xFFFEF3C7))
            nightMode -> Triple("Patroli Malam · Sorot Senter & CCTV Aktif", Color(0xE00F172A), Color(0xFFE0F2FE))
            else -> Triple("GPS Valid ±4m · QR/NFC Cocok", Color(0xE00F172A), Color(0xFFD1FAE5))
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = hudBg,
            border = BorderStroke(1.dp, if (scenario == "sos") Color(0x99EF4444) else Color(0x5510B981)),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 8.dp, end = 88.dp),
        ) {
            Text(
                text = hudMsg,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = hudFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Bottom-right Scale Pill
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xE0112437),
            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.width(26.dp).height(3.dp).clip(RoundedCornerShape(99.dp)).background(Color(0xFFC7922E)))
                Text(if (showDrone) "14 m" else "25 m", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

private fun DrawScope.drawTopDownGuardSprite(
    center: Offset,
    headingDeg: Float,
    walkPhase: Float,
    name: String,
    uniformColor: Color,
    accentColor: Color,
    isMoving: Boolean,
    nightMode: Boolean,
    scaleFactor: Float,
    pulseFraction: Float,
    textMeasurer: TextMeasurer,
    canvasW: Float,
) {
    val u = 1.dp.toPx() * scaleFactor
    val amp = if (isMoving) 1f else 0.08f
    val stride = sin(walkPhase) * 6.5f * amp * u
    val armSwing = -stride * 0.78f
    val shoulderSwayDeg = sin(walkPhase) * 4.5f * amp
    val headBob = cos(walkPhase * 2f) * 0.45f * amp * u

    // Ground radar ring directly under walking guard
    val radarScale = 0.85f + pulseFraction * 0.65f
    val radarAlpha = (0.78f * (1f - pulseFraction)).coerceIn(0f, 1f)
    drawCircle(Color.White.copy(alpha = radarAlpha), radius = 17f * u * radarScale, center = center, style = Stroke(width = 1.6f * u))
    drawCircle(Color(0xFF112437).copy(alpha = 0.22f), radius = 15.5f * u, center = center)
    drawCircle(accentColor.copy(alpha = 0.75f), radius = 15.5f * u, center = center, style = Stroke(width = 1.3f * u))

    // Overhead rotated security officer
    rotate(degrees = headingDeg, pivot = center) {
        // Forward flashlight / vision cone (+X direction)
        val coneReach = if (nightMode) 76f * u else 38f * u
        val coneSpread = if (nightMode) 24f * u else 13.5f * u
        val conePath = Path().apply {
            moveTo(center.x + 9f * u, center.y)
            lineTo(center.x + coneReach, center.y - coneSpread)
            lineTo(center.x + coneReach + 4f * u, center.y)
            lineTo(center.x + coneReach, center.y + coneSpread)
            close()
        }
        val coneColor = if (nightMode) Color(0xFFFEF08A) else accentColor
        val coneAlpha = if (nightMode) 0.42f else if (isMoving) 0.24f else 0.12f
        drawPath(conePath, coneColor.copy(alpha = coneAlpha))

        // Ground shadow
        drawOval(
            color = Color(0x5707111A),
            topLeft = Offset(center.x - 13f * u, center.y - 9f * u),
            size = Size(20f * u, 24f * u),
        )

        // Walking boots
        rotate(degrees = shoulderSwayDeg * 0.4f, pivot = center) {
            drawOval(
                color = Color(0xFF1D2730),
                topLeft = Offset(center.x + stride - 5f * u, center.y - 7.8f * u),
                size = Size(10f * u, 5.4f * u),
            )
            drawOval(
                color = Color(0xFF1D2730),
                topLeft = Offset(center.x - stride - 5f * u, center.y + 2.4f * u),
                size = Size(10f * u, 5.4f * u),
            )
        }

        // Swinging arms + shoulders + uniform torso
        rotate(degrees = shoulderSwayDeg, pivot = center) {
            // Left arm + hand
            drawRoundRect(
                color = uniformColor,
                topLeft = Offset(center.x + armSwing - 5f * u, center.y - 12f * u),
                size = Size(10f * u, 4.8f * u),
                cornerRadius = CornerRadius(2.4f * u, 2.4f * u),
            )
            drawCircle(Color(0xFFD9B08C), radius = 2.1f * u, center = Offset(center.x + armSwing + 5f * u, center.y - 9.6f * u))

            // Right arm + hand
            drawRoundRect(
                color = uniformColor,
                topLeft = Offset(center.x - armSwing - 5f * u, center.y + 7.2f * u),
                size = Size(10f * u, 4.8f * u),
                cornerRadius = CornerRadius(2.4f * u, 2.4f * u),
            )
            drawCircle(Color(0xFFD9B08C), radius = 2.1f * u, center = Offset(center.x - armSwing + 5f * u, center.y + 9.6f * u))

            // Broad shoulders / torso
            drawRoundRect(
                color = uniformColor,
                topLeft = Offset(center.x - 5.8f * u, center.y - 9.8f * u),
                size = Size(11.6f * u, 19.6f * u),
                cornerRadius = CornerRadius(5f * u, 5f * u),
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(center.x - 5.8f * u, center.y - 9.8f * u),
                size = Size(11.6f * u, 19.6f * u),
                cornerRadius = CornerRadius(5f * u, 5f * u),
                style = Stroke(width = 1.1f * u),
            )
            // High-vis shoulder stripes + mic clip
            drawRoundRect(accentColor, Offset(center.x - 1.1f * u, center.y - 8.5f * u), Size(2.4f * u, 3.6f * u), CornerRadius(0.6f * u, 0.6f * u))
            drawRoundRect(accentColor, Offset(center.x - 1.1f * u, center.y + 4.9f * u), Size(2.4f * u, 3.6f * u), CornerRadius(0.6f * u, 0.6f * u))
            drawRect(Color(0xFF0B131B), Offset(center.x + 2f * u, center.y - 7f * u), Size(2.2f * u, 2.6f * u))
        }

        // Peaked security cap + visor pointing strictly forward (+X)
        val headCenter = Offset(center.x + headBob, center.y)
        val visorPath = Path().apply {
            moveTo(headCenter.x + 2.2f * u, headCenter.y - 4.4f * u)
            lineTo(headCenter.x + 9.6f * u, headCenter.y)
            lineTo(headCenter.x + 2.2f * u, headCenter.y + 4.4f * u)
            close()
        }
        drawPath(visorPath, Color(0xFF0A141F))
        drawCircle(Color(0xFF1A2D42), radius = 5.4f * u, center = headCenter)
        drawCircle(Color.White, radius = 5.4f * u, center = headCenter, style = Stroke(width = 1.15f * u))
        drawCircle(accentColor, radius = 1.2f * u, center = Offset(headCenter.x + 2.5f * u, headCenter.y))
    }

    // Upright floating name tag above officer (never rotates)
    val labelMeasure = textMeasurer.measure(
        name.take(18),
        style = TextStyle(color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold),
    )
    val pillW = labelMeasure.size.width + 10.dp.toPx()
    val pillH = labelMeasure.size.height + 4.dp.toPx()
    val pillTL = Offset((center.x - pillW / 2f).coerceIn(4f, canvasW - pillW - 4f), (center.y - 24f * u - pillH).coerceAtLeast(4f))
    drawRoundRect(
        color = Color(0xEB112437),
        topLeft = pillTL,
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.85f),
        topLeft = pillTL,
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()),
        style = Stroke(width = 0.8.dp.toPx()),
    )
    drawText(labelMeasure, topLeft = Offset(pillTL.x + 5.dp.toPx(), pillTL.y + 2.dp.toPx()))
}

private data class GuardTourTelemetrySpec(
    val badgeLabel: String,
    val badgeBg: Color,
    val badgeFg: Color,
    val slaText: String,
    val logs: List<Pair<String, String>>,
)

@Composable
private fun GuardTourTelemetryCard(
    scenario: String,
    nightMode: Boolean,
    theme: GuardTourSimTheme,
) {
    val spec = when (scenario) {
        "sos" -> GuardTourTelemetrySpec(
            badgeLabel = "EMERGENCY SOS",
            badgeBg = Color(0x2EEF4444),
            badgeFg = Color(0xFFDC2626),
            slaText = "DISPATCH AKTIF · Respon Back-up < 1 Menit",
            logs = listOf(
                "02:14" to "SOS dipicu di CP-03 Panel B1 · GPS terkunci ±4m",
                "02:14" to "Alert terkirim ke Danru / Rekan + Room Kejadian",
                "02:15" to "Danru / Rekan bergerak cepat menuju titik SOS",
            ),
        )
        "night" -> GuardTourTelemetrySpec(
            badgeLabel = "NIGHT PATROL",
            badgeBg = Color(0x2838BDF8),
            badgeFg = Color(0xFF0369A1),
            slaText = "Shift Malam · Sorot Senter & CCTV Aktif",
            logs = listOf(
                "01:10" to "Mode Malam aktif · senter & CCTV perimeter nyala",
                "01:14" to "CP-03 Basement B1: Sinyal offline, data aman di HP",
                "01:16" to "Keluar basement · Data tersinkron ke server ✓",
            ),
        )
        else -> GuardTourTelemetrySpec(
            badgeLabel = if (nightMode) "PATROLI MALAM" else "PATROLI NORMAL",
            badgeBg = Color(0x2610B981),
            badgeFg = Color(0xFF047857),
            slaText = "SLA 98% · Anti-Fake GPS Aktif",
            logs = listOf(
                "22:00" to "Ronde dimulai dari Pos Utama",
                "22:04" to "CP-01 Valid GPS ±4m + Gate IN B 1234 XYZ",
                "22:07" to "Handover Shift OK · HT ✓ Senter ✓ Kunci ✓",
            ),
        )
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = theme.surfaceMuted,
        border = BorderStroke(1.dp, theme.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(999.dp), color = spec.badgeBg) {
                    Text(spec.badgeLabel, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = spec.badgeFg)
                }
                Text(spec.slaText, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = theme.muted)
            }
            spec.logs.forEach { (tm, msg) ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tm, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = theme.accent)
                    Text(msg, fontSize = 11.sp, color = theme.ink)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun GuardTourLiveMap(
    checkpoints: List<GuardTourCheckpoint>,
    siteLatitude: Double?,
    siteLongitude: Double?,
    siteName: String,
    gpsLatitude: Double?,
    gpsLongitude: Double?,
    gpsAccuracyMeters: Float?,
    modifier: Modifier = Modifier,
) {
    val hasAnyCoords = checkpoints.any { it.latitude != null && it.longitude != null } ||
        (siteLatitude != null && siteLongitude != null) ||
        (gpsLatitude != null && gpsLongitude != null)
    if (!hasAnyCoords) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFE2E8F0)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Menunggu koordinat checkpoint, site, atau GPS aktif…",
                color = Color(0xFF475569),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp),
            )
        }
        return
    }

    val baseOrigin = remember {
        BuildConfig.HRIS_BASE_URL.trim().ifBlank { "https://app.groupmitraindonesia.co.id" }.trimEnd('/') + "/"
    }
    val html = remember(checkpoints, siteLatitude, siteLongitude, siteName, gpsLatitude, gpsLongitude, gpsAccuracyMeters) {
        buildGuardTourLeafletHtml(
            checkpoints = checkpoints,
            siteLat = siteLatitude,
            siteLng = siteLongitude,
            siteName = siteName,
            gpsLat = gpsLatitude,
            gpsLng = gpsLongitude,
            gpsAcc = gpsAccuracyMeters,
        )
    }

    AndroidView(
        modifier = modifier.clip(RoundedCornerShape(14.dp)),
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadsImagesAutomatically = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.userAgentString = "OneHR-HRIS-Mobile/1.0 (Linux; Android)"
                webViewClient = WebViewClient()
                setBackgroundColor(android.graphics.Color.parseColor("#E2E8F0"))
                tag = html
                loadDataWithBaseURL(baseOrigin, html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL(baseOrigin, html, "text/html", "UTF-8", null)
            }
        },
    )
}
