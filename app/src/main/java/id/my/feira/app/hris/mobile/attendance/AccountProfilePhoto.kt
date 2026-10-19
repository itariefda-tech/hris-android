package id.my.feira.app.hris.mobile.attendance

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Account-scoped, memory-only photo; leaving this composition drops the loaded image. */
@Composable
internal fun AccountProfilePhoto(accountReference: String, displayName: String) {
    val context = LocalContext.current
    val runtime = remember(context) { MobileRuntime.from(context.applicationContext) }
    val coroutineScope = rememberCoroutineScope()
    var photo by remember(accountReference) { mutableStateOf<ImageBitmap?>(null) }
    var busy by remember(accountReference) { mutableStateOf(true) }
    var failed by remember(accountReference) { mutableStateOf(false) }
    var reload by remember(accountReference) { mutableIntStateOf(0) }
    var showConfirmDialog by remember { mutableStateOf(false) }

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
                            if (bounds.outWidth !in 1..1024 || bounds.outHeight !in 1..1024) null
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

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            coroutineScope.launch {
                busy = true
                val result = withContext(Dispatchers.IO) {
                    val stream = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
                    val photoBytes = stream.toByteArray()
                    runtime.auth.authorized(accountReference) { session ->
                        runtime.api.updateProfilePhoto(session.accessToken, session.deviceSessionId, photoBytes)
                    }
                }
                when (result) {
                    is MobileResult.Success -> {
                        val bytes = result.value
                        val newImage = bytes?.let { b ->
                            BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
                        } ?: bitmap.asImageBitmap()
                        photo = newImage
                        failed = false
                        Toast.makeText(context, "Foto profil berhasil diperbarui.", Toast.LENGTH_SHORT).show()
                    }
                    is MobileResult.Failure -> {
                        Toast.makeText(context, result.error.message.takeIf { !it.isNullOrBlank() } ?: "Gagal memperbarui foto profil.", Toast.LENGTH_LONG).show()
                    }
                }
                busy = false
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraLauncher.launch(null)
        } else {
            Toast.makeText(context, "Izin kamera diperlukan untuk mengambil foto profil.", Toast.LENGTH_SHORT).show()
        }
    }

    fun takePhoto() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            cameraLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = {
                Text("Ganti Foto Profil", fontWeight = FontWeight.Bold)
            },
            text = {
                Text("Apakah ingin ganti Foto Profile?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmDialog = false
                        takePhoto()
                    }
                ) {
                    Text("Ya", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showConfirmDialog = false
                        if (failed) reload++
                    }
                ) {
                    Text("Tidak")
                }
            }
        )
    }

    Surface(
        onClick = { showConfirmDialog = true },
        enabled = !busy,
        modifier = Modifier
            .size(84.dp, 76.dp)
            .semantics {
                contentDescription = if (busy) "Memuat foto profil" else "Foto profil $displayName. Ketuk untuk mengganti foto"
            },
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = .12f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            val image = photo
            when {
                busy -> CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                image != null -> {
                    Image(
                        image,
                        "Foto profil $displayName",
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(18.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(11.dp), Color.White)
                    }
                }
                else -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AttendanceIcon(AttendanceGlyph.Person, Modifier.size(28.dp), Color(0xFFCFDFE9))
                        Text(
                            if (failed) "Gagal memuat\nKetuk ganti" else "Belum ada\nfoto profil",
                            color = Color(0xFFCFDFE9),
                            fontSize = 8.5.sp,
                            lineHeight = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(16.dp)
                            .background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(10.dp), Color.White)
                    }
                }
            }
        }
    }
}
