package id.my.feira.app.hris.mobile.auth

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import id.my.feira.app.hris.mobile.R
import java.io.ByteArrayOutputStream

@Composable
fun HrisOnboardingGateScreen(
    pending: OnboardingPendingData,
    onSubmitPhoto: (ByteArray, (Boolean, String?) -> Unit) -> Unit,
    onSubmitPassword: (String, String, (Boolean, String?) -> Unit) -> Unit,
    onLogout: () -> Unit,
    dark: Boolean = false,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoComplete by remember(pending.photoComplete) { mutableStateOf(pending.photoComplete) }

    var currentPassword by remember { mutableStateOf(pending.currentPassword) }
    var newPassword by remember { mutableStateOf("") }
    var newPassword2 by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var photoUploading by remember { mutableStateOf(false) }
    var passwordSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    // Camera launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            photoBitmap = bitmap
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            photoBytes = stream.toByteArray()
            errorMessage = null
            successMessage = "Foto berhasil diambil. Ketuk 'Simpan Foto' untuk melanjutkan."
        } else if (photoBytes == null) {
            errorMessage = "Kamera tidak menghasilkan foto atau dibatalkan. Coba lagi."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            errorMessage = null
            cameraLauncher.launch(null)
        } else {
            errorMessage = "Izin kamera diperlukan untuk mengambil foto selfie."
        }
    }

    fun takeSelfie() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            errorMessage = null
            cameraLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Gallery launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val bitmap = decodeSampledBitmap(context, uri, 800, 800)
            if (bitmap != null) {
                photoBitmap = bitmap
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                photoBytes = out.toByteArray()
                errorMessage = null
                successMessage = "Foto berhasil dipilih. Ketuk 'Simpan Foto' untuk melanjutkan."
            } else {
                errorMessage = "Gagal memuat foto dari galeri."
            }
        }
    }

    fun submitPhoto() {
        val bytes = photoBytes ?: return
        photoUploading = true
        errorMessage = null
        successMessage = null
        onSubmitPhoto(bytes) { success, err ->
            photoUploading = false
            if (success) {
                photoComplete = true
                successMessage = "Foto referensi berhasil disimpan. Lanjutkan ke langkah ganti kata sandi."
            } else {
                errorMessage = err ?: "Gagal mengunggah foto."
            }
        }
    }

    fun submitPassword() {
        focusManager.clearFocus()
        if (!photoComplete) {
            errorMessage = "Selesaikan penyimpanan foto referensi terlebih dahulu."
            return
        }
        if (newPassword.length < 8) {
            errorMessage = "Kata sandi baru minimal 8 karakter."
            return
        }
        if (newPassword != newPassword2) {
            errorMessage = "Konfirmasi kata sandi baru tidak sama."
            return
        }
        if (newPassword == currentPassword) {
            errorMessage = "Kata sandi baru harus berbeda dari kata sandi sementara."
            return
        }
        passwordSubmitting = true
        errorMessage = null
        onSubmitPassword(newPassword, newPassword2) { success, err ->
            passwordSubmitting = false
            if (!success) {
                errorMessage = err ?: "Gagal memperbarui kata sandi."
            }
        }
    }

    HrisAuthTheme(dark) {
        val palette = MaterialTheme.colorScheme
        val background = Brush.linearGradient(
            if (dark) listOf(AuthColors.DarkBackground, AuthColors.DarkBackgroundEnd)
            else listOf(AuthColors.LightBackground, AuthColors.LightBackgroundEnd)
        )

        Box(Modifier.fillMaxSize().background(background)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Aktivasi Akun Pegawai",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                ),
                                color = palette.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${pending.name} · ${pending.email}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    if (errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.errorContainer,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        ) {
                            Text(
                                text = errorMessage!!,
                                color = palette.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (successMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFDCFCE7),
                            border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        ) {
                            Text(
                                text = successMessage!!,
                                color = Color(0xFF166534),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    // STEP 1: FOTO REFERENSI
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (photoComplete) Color(0xFF166534) else AuthColors.Gold),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (photoComplete) "✓" else "1",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = "Foto Referensi Profil",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                    Text(
                                        text = if (photoComplete) "Foto referensi tersimpan" else "Ambil selfie wajah yang jelas",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.onSurfaceVariant,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (photoComplete) Color(0xFFDCFCE7) else Color(0xFFFEF3C7),
                                ) {
                                    Text(
                                        text = if (photoComplete) "Tersimpan" else "Wajib",
                                        color = if (photoComplete) Color(0xFF166534) else Color(0xFF92400E),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            // Photo preview frame
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF0F172A)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val currentBitmap = photoBitmap
                                if (currentBitmap != null) {
                                    Image(
                                        bitmap = currentBitmap.asImageBitmap(),
                                        contentDescription = "Pratinjau Foto Selfie",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            painter = painterResource(R.drawable.auth_person),
                                            contentDescription = null,
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(48.dp),
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (photoComplete) "Foto referensi sudah ada di sistem.\nBisa diambil ulang jika perlu." else "Belum ada foto yang diambil.",
                                            color = Color(0xFFCBD5E1),
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { takeSelfie() },
                                    enabled = !photoUploading,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("📷 Selfie")
                                }
                                OutlinedButton(
                                    onClick = { galleryLauncher.launch("image/*") },
                                    enabled = !photoUploading,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("Pilih Foto")
                                }
                                if (photoBytes != null) {
                                    Button(
                                        onClick = { submitPhoto() },
                                        enabled = !photoUploading,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF166534)),
                                    ) {
                                        if (photoUploading) {
                                            CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                        } else {
                                            Text("Simpan Foto")
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Foto ini disimpan sebagai referensi profil karyawan dan bukan verifikasi biometrik langsung.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // STEP 2: GANTI KATA SANDI BARU
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (photoComplete) AuthColors.Blue else Color(0xFF94A3B8)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "2",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = "Ganti Kata Sandi",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                    Text(
                                        text = if (photoComplete) "Buat kata sandi pribadi baru" else "Menunggu foto selesai",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.onSurfaceVariant,
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            OutlinedTextField(
                                value = currentPassword,
                                onValueChange = { currentPassword = it },
                                label = { Text("Kata sandi sementara") },
                                enabled = photoComplete && !passwordSubmitting,
                                singleLine = true,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            )

                            Spacer(Modifier.height(10.dp))

                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = { newPassword = it },
                                label = { Text("Kata sandi baru (min 8 karakter)") },
                                enabled = photoComplete && !passwordSubmitting,
                                singleLine = true,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            painterResource(if (passwordVisible) R.drawable.auth_eye_off else R.drawable.auth_eye),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            )

                            Spacer(Modifier.height(10.dp))

                            OutlinedTextField(
                                value = newPassword2,
                                onValueChange = { newPassword2 = it },
                                label = { Text("Ulangi kata sandi baru") },
                                enabled = photoComplete && !passwordSubmitting,
                                singleLine = true,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submitPassword() }),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            )

                            Spacer(Modifier.height(16.dp))

                            Button(
                                onClick = { submitPassword() },
                                enabled = photoComplete && !passwordSubmitting && newPassword.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF166534)),
                            ) {
                                if (passwordSubmitting) {
                                    CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Mengaktifkan akun…")
                                } else {
                                    Text("Selesaikan Aktivasi & Masuk", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    OutlinedButton(
                        onClick = onLogout,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Keluar")
                    }
                }
            }
        }
    }
}
