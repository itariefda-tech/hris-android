package id.my.feira.app.hris.mobile.attendance

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Account-scoped, memory-only photo; leaving this composition drops the loaded image. */
@Composable
internal fun AccountProfilePhoto(accountReference: String, displayName: String) {
    val context = LocalContext.current.applicationContext
    val runtime = remember(context) { MobileRuntime.from(context) }
    var photo by remember(accountReference) { mutableStateOf<ImageBitmap?>(null) }
    var busy by remember(accountReference) { mutableStateOf(true) }
    var failed by remember(accountReference) { mutableStateOf(false) }
    var reload by remember(accountReference) { mutableIntStateOf(0) }
    LaunchedEffect(accountReference, reload) {
        busy = true
        failed = false
        photo = null
        val result = withContext(Dispatchers.IO) {
            runtime.auth.authorized(accountReference) {
                runtime.api.getProfilePhoto(it.accessToken, it.deviceSessionId)
            }.let { response ->
                when (response) {
                    is MobileResult.Failure -> null to true
                    is MobileResult.Success -> {
                        val bytes = response.value
                        val bitmap = bytes?.let {
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(it, 0, it.size, bounds)
                            if (bounds.outWidth !in 1..256 || bounds.outHeight !in 1..256) null
                            else BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap()
                        }
                        bitmap to (bytes != null && bitmap == null)
                    }
                }
            }
        }
        photo = result.first
        failed = result.second
        busy = false
    }
    Surface(onClick = { reload++ }, enabled = !busy, modifier = Modifier.size(84.dp, 76.dp)
        .semantics { contentDescription = if (busy) "Memuat foto profil" else "Foto profil $displayName. Ketuk untuk memuat ulang" },
        shape = RoundedCornerShape(12.dp), color = Color.White.copy(alpha = .12f)) {
        Box(contentAlignment = Alignment.Center) {
            val image = photo
            when {
                busy -> CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                image != null -> Image(image, "Foto profil $displayName", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AttendanceIcon(AttendanceGlyph.Person, Modifier.size(30.dp), Color(0xFFCFDFE9))
                    Text(if (failed) "Gagal memuat\nKetuk ulang" else "Belum ada\nfoto profil",
                        color = Color(0xFFCFDFE9), fontSize = 9.sp, lineHeight = 12.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
