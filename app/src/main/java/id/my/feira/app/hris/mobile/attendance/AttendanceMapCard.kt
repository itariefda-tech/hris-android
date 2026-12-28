package id.my.feira.app.hris.mobile.attendance

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.my.feira.app.hris.mobile.BuildConfig
import java.util.Locale
import kotlin.math.ceil

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun AttendanceLeafletMap(
    gpsLatitude: Double?,
    gpsLongitude: Double?,
    gpsAccuracyMeters: Float?,
    siteLatitude: Double?,
    siteLongitude: Double?,
    siteName: String?,
    radiusMeters: Double?,
    withinRadius: Boolean,
    isVisitMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val baseOrigin = remember {
        BuildConfig.HRIS_BASE_URL.trim().ifBlank { "https://app.groupmitraindonesia.co.id" }.trimEnd('/') + "/"
    }
    val html = remember(
        gpsLatitude,
        gpsLongitude,
        gpsAccuracyMeters,
        siteLatitude,
        siteLongitude,
        siteName,
        radiusMeters,
        withinRadius,
        isVisitMode,
    ) {
        buildLeafletHtml(
            gpsLat = gpsLatitude,
            gpsLng = gpsLongitude,
            gpsAcc = gpsAccuracyMeters,
            siteLat = siteLatitude,
            siteLng = siteLongitude,
            siteName = siteName ?: "Lokasi Site",
            radiusMeters = radiusMeters ?: 100.0,
            withinRadius = withinRadius,
            isVisitMode = isVisitMode,
        )
    }

    if (gpsLatitude == null && siteLatitude == null) {
        Box(
            modifier = modifier
                .background(Color(0xFFE2E8F0), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Menunggu koordinat GPS atau lokasi site…",
                color = Color(0xFF475569),
                fontSize = 12.sp,
            )
        }
        return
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

@Composable
internal fun AttendanceMapPanel(
    today: AttendanceTodayContext?,
    gpsLatitude: Double?,
    gpsLongitude: Double?,
    gpsAccuracyMeters: Float?,
    radiusDistanceMeters: Float?,
    gpsBusy: Boolean,
    onRefreshGps: () -> Unit,
    onExpandModal: (() -> Unit)? = null,
    mapHeight: Dp = 205.dp,
    modifier: Modifier = Modifier,
) {
    val site = today?.site
    val radius = site?.radiusMeters
    val isVisit = today?.isVisitMode == true
    val withinRadius = isVisit || (radiusDistanceMeters != null && radius != null && radiusDistanceMeters <= radius)
    val badgeColor = when {
        isVisit -> Color(0xFF0284C7)
        gpsLatitude == null || gpsLongitude == null -> Color(0xFF64748B)
        withinRadius -> Color(0xFF16A34A)
        else -> Color(0xFFDC2626)
    }
    val statusText = when {
        isVisit -> "Mode Kunjungan Klien"
        gpsLatitude == null || gpsLongitude == null -> "GPS Belum Tersedia"
        withinRadius -> "Dalam Radius"
        else -> "Di Luar Radius"
    }
    val distanceSummary = when {
        isVisit && gpsLatitude != null && gpsLongitude != null ->
            String.format(Locale.US, "%.5f, %.5f (±%dm)", gpsLatitude, gpsLongitude, gpsAccuracyMeters?.toInt() ?: 0)
        radiusDistanceMeters != null && radius != null ->
            "Jarak ${ceil(radiusDistanceMeters.toDouble()).toInt()} m · Batas ${radius.toInt()} m"
        radius != null -> "Batas geofence ${radius.toInt()} m"
        else -> site?.name ?: "Lokasi Site"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = site?.name ?: "Lokasi Kerja",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = AttendanceColors.Navy,
                    )
                    Text(
                        text = distanceSummary,
                        fontSize = 11.sp,
                        color = AttendanceColors.Muted,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = statusText,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            AttendanceLeafletMap(
                gpsLatitude = gpsLatitude,
                gpsLongitude = gpsLongitude,
                gpsAccuracyMeters = gpsAccuracyMeters,
                siteLatitude = site?.lat,
                siteLongitude = site?.lng,
                siteName = site?.name,
                radiusMeters = radius,
                withinRadius = withinRadius,
                isVisitMode = isVisit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mapHeight),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onRefreshGps,
                    enabled = !gpsBusy,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AttendanceColors.Navy),
                ) {
                    Text(if (gpsBusy) "Mencari GPS…" else "Perbarui GPS", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                if (onExpandModal != null) {
                    OutlinedButton(
                        onClick = onExpandModal,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AttendanceColors.Blue),
                    ) {
                        Text("Perbesar Peta", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AttendanceMapModal(
    today: AttendanceTodayContext?,
    gpsLatitude: Double?,
    gpsLongitude: Double?,
    gpsAccuracyMeters: Float?,
    radiusDistanceMeters: Float?,
    gpsBusy: Boolean,
    onRefreshGps: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            shadowElevation = 12.dp,
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AttendanceIcon(AttendanceGlyph.Gps, Modifier.size(20.dp), AttendanceColors.Blue)
                        Text("Peta Lokasi Presensi", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = AttendanceColors.Navy)
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.size(30.dp).clickable { onDismiss() },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("✕", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                        }
                    }
                }

                AttendanceMapPanel(
                    today = today,
                    gpsLatitude = gpsLatitude,
                    gpsLongitude = gpsLongitude,
                    gpsAccuracyMeters = gpsAccuracyMeters,
                    radiusDistanceMeters = radiusDistanceMeters,
                    gpsBusy = gpsBusy,
                    onRefreshGps = onRefreshGps,
                    onExpandModal = null,
                    mapHeight = 340.dp,
                )
            }
        }
    }
}

private fun buildLeafletHtml(
    gpsLat: Double?,
    gpsLng: Double?,
    gpsAcc: Float?,
    siteLat: Double?,
    siteLng: Double?,
    siteName: String,
    radiusMeters: Double,
    withinRadius: Boolean,
    isVisitMode: Boolean,
): String {
    val centerLat = gpsLat ?: siteLat ?: -6.2
    val centerLng = gpsLng ?: siteLng ?: 106.816666
    val safeSiteName = siteName.replace("'", "\\'").replace("<", "&lt;").replace(">", "&gt;")
    val fenceColor = if (withinRadius) "#10B981" else "#EF4444"
    val gpsJs = if (gpsLat != null && gpsLng != null) {
        val acc = (gpsAcc ?: 15f).coerceIn(5f, 300f)
        """
        L.circleMarker([$gpsLat, $gpsLng], {
            radius: 7, color: '#FFFFFF', weight: 2.5, fillColor: '#2563EB', fillOpacity: 1
        }).addTo(map).bindPopup('Posisi Anda');
        L.circle([$gpsLat, $gpsLng], {
            radius: $acc, color: '#3B82F6', weight: 1, fillColor: '#3B82F6', fillOpacity: 0.14
        }).addTo(map);
        bounds.push([$gpsLat, $gpsLng]);
        """.trimIndent()
    } else ""
    val siteJs = if (!isVisitMode && siteLat != null && siteLng != null) {
        """
        L.circle([$siteLat, $siteLng], {
            radius: $radiusMeters, color: '$fenceColor', weight: 2, fillColor: '$fenceColor', fillOpacity: 0.16
        }).addTo(map);
        L.circleMarker([$siteLat, $siteLng], {
            radius: 6, color: '#FFFFFF', weight: 2, fillColor: '$fenceColor', fillOpacity: 1
        }).addTo(map).bindPopup('$safeSiteName');
        bounds.push([$siteLat, $siteLng]);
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
<div id="map"><div class="fallback">Memuat peta lokasi…</div></div>
<script>
function initAttendanceMap() {
  if (typeof L === 'undefined') {
    document.getElementById('map').innerHTML = '<div class="fallback">Gagal memuat peta. Koordinat: $centerLat, $centerLng</div>';
    return;
  }
  var map = L.map('map', { zoomControl: true, attributionControl: false }).setView([$centerLat, $centerLng], 17);
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19 }).addTo(map);
  var bounds = [];
  $siteJs
  $gpsJs
  if (bounds.length >= 2) {
    map.fitBounds(bounds, { padding: [28, 28], maxZoom: 18 });
  } else if (bounds.length === 1) {
    map.setView(bounds[0], 17);
  }
  setTimeout(function() { map.invalidateSize(); }, 150);
  setTimeout(function() { map.invalidateSize(); }, 450);
}
function loadScript(src, onFail) {
  var s = document.createElement('script');
  s.src = src;
  s.onload = initAttendanceMap;
  s.onerror = onFail;
  document.head.appendChild(s);
}
loadScript('https://unpkg.com/leaflet@1.9.4/dist/leaflet.js', function() {
  loadScript('https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.js', function() {
    loadScript('https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.js', initAttendanceMap);
  });
});
</script>
</body>
</html>
""".trimIndent()
}
