package id.my.feira.app.hris.mobile.auth

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
fun HrisRegistrationScreen(
    onSubmit: (SignupRequest, (Boolean, String?) -> Unit) -> Unit,
    onBackToLogin: () -> Unit,
    dark: Boolean = false,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var companyCode by remember { mutableStateOf("GMI") }
    var inviteCode by remember { mutableStateOf("") }
    var usePhone by remember { mutableStateOf(false) }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var password2 by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }

    var submitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            photoBitmap = bitmap
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            photoBytes = stream.toByteArray()
            errorMessage = null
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
            } else {
                errorMessage = "Gagal memuat foto dari galeri."
            }
        }
    }

    fun submit() {
        focusManager.clearFocus()
        val selfie = photoBytes
        when {
            companyCode.isBlank() -> { errorMessage = "Kode perusahaan wajib diisi."; return }
            inviteCode.isBlank() -> { errorMessage = "Kode undangan wajib diisi."; return }
            identifier.isBlank() -> { errorMessage = if (usePhone) "Nomor telepon wajib diisi." else "Email wajib diisi."; return }
            password.length < 6 -> { errorMessage = "Kata sandi minimal 6 karakter."; return }
            password != password2 -> { errorMessage = "Konfirmasi kata sandi tidak sama."; return }
            selfie == null -> { errorMessage = "Foto selfie wajib diambil untuk pendaftaran."; return }
        }

        val request = SignupRequest(
            companyCode = companyCode.trim(),
            inviteCode = inviteCode.trim(),
            identifier = identifier.trim(),
            loginType = if (usePhone) "phone" else "email",
            password = password,
            password2 = password2,
            selfieBytes = selfie,
        )

        submitting = true
        errorMessage = null
        onSubmit(request) { success, err ->
            submitting = false
            if (!success) {
                errorMessage = err ?: "Pendaftaran akun gagal. Periksa data kembali."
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
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "DAFTAR AKUN BARU",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 24.sp,
                                color = palette.onSurface,
                            ),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Pendaftaran mandiri untuk karyawan HRIS",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.height(18.dp))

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

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            // Company Code & Invite Code
                            OutlinedTextField(
                                value = companyCode,
                                onValueChange = { companyCode = it.uppercase() },
                                label = { Text("Kode Perusahaan") },
                                placeholder = { Text("Contoh: GMI") },
                                singleLine = true,
                                enabled = !submitting,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            )

                            Spacer(Modifier.height(10.dp))

                            OutlinedTextField(
                                value = inviteCode,
                                onValueChange = { inviteCode = it.uppercase() },
                                label = { Text("Kode Undangan") },
                                placeholder = { Text("Kode dari HR atau SUDAHBYADMIN") },
                                singleLine = true,
                                enabled = !submitting,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            )

                            Text(
                                text = "Gunakan kode 'SUDAHBYADMIN' jika data Anda sudah diinput oleh Admin HR.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                            )

                            // Login type switcher
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = if (dark) .08f else .8f)),
                            ) {
                                Button(
                                    onClick = { usePhone = false },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (!usePhone) AuthColors.Blue else Color.Transparent,
                                        contentColor = if (!usePhone) Color.White else palette.onSurfaceVariant,
                                    ),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Email")
                                }
                                Button(
                                    onClick = { usePhone = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (usePhone) AuthColors.Blue else Color.Transparent,
                                        contentColor = if (usePhone) Color.White else palette.onSurfaceVariant,
                                    ),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("No. Telp")
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            OutlinedTextField(
                                value = identifier,
                                onValueChange = { identifier = it },
                                label = { Text(if (usePhone) "Nomor Telepon" else "Alamat Email") },
                                placeholder = { Text(if (usePhone) "08xxxxxxxxxx" else "nama@perusahaan.co.id") },
                                singleLine = true,
                                enabled = !submitting,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = if (usePhone) KeyboardType.Phone else KeyboardType.Email,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            )

                            Spacer(Modifier.height(10.dp))

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Kata Sandi (min 6 karakter)") },
                                singleLine = true,
                                enabled = !submitting,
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
                                value = password2,
                                onValueChange = { password2 = it },
                                label = { Text("Ulangi Kata Sandi") },
                                singleLine = true,
                                enabled = !submitting,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            )

                            Spacer(Modifier.height(14.dp))

                            // Selfie photo frame
                            Text("Foto Selfie Referensi:", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Spacer(Modifier.height(6.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF0F172A)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val currentBitmap = photoBitmap
                                if (currentBitmap != null) {
                                    Image(
                                        bitmap = currentBitmap.asImageBitmap(),
                                        contentDescription = "Foto Selfie",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            painter = painterResource(R.drawable.auth_person),
                                            contentDescription = null,
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(42.dp),
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text("Ambil selfie untuk referensi profil", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { takeSelfie() },
                                    enabled = !submitting,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("📷 Ambil Selfie")
                                }
                                OutlinedButton(
                                    onClick = { galleryLauncher.launch("image/*") },
                                    enabled = !submitting,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("Pilih Foto")
                                }
                            }

                            Spacer(Modifier.height(18.dp))

                            Button(
                                onClick = { submit() },
                                enabled = !submitting,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF166534)),
                            ) {
                                if (submitting) {
                                    CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Mendaftarkan akun…")
                                } else {
                                    Text("Daftar Sekarang", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = onBackToLogin,
                        enabled = !submitting,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Sudah punya akun? Masuk")
                    }
                }
            }
        }
    }
}

internal fun decodeSampledBitmap(context: Context, uri: Uri, reqWidth: Int, reqHeight: Int): Bitmap? {
    return runCatching {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
        var inSampleSize = 1
        val height = options.outHeight
        val width = options.outWidth
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }.getOrNull()
}
