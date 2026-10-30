package id.my.feira.app.hris.mobile.auth

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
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
    onSubmitPhoto: (String, ByteArray, (Boolean, String?) -> Unit) -> Unit,
    onSubmitPassword: (String, String, (Boolean, String?) -> Unit) -> Unit,
    onLogout: () -> Unit,
    dark: Boolean = false,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoComplete by remember(pending.photoComplete) { mutableStateOf(pending.photoComplete) }

    var newPassword by rememberSaveable { mutableStateOf("") }
    var newPassword2 by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var photoUploading by remember { mutableStateOf(false) }
    var passwordSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val newPasswordFocus = remember { FocusRequester() }
    val newPassword2Focus = remember { FocusRequester() }

    fun createFrontCameraIntent(): Intent {
        return Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra("android.intent.extras.CAMERA_FACING", android.hardware.Camera.CameraInfo.CAMERA_FACING_FRONT)
            putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
            putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            putExtra("camerafacing", "front")
            putExtra("previous_mode", "front")
        }
    }

    // Camera launcher (forces front/selfie camera)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val bitmap = (result.data?.extras?.get("data") as? Bitmap)
                ?: (result.data?.data?.let { uri ->
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                        }
                    } catch (_: Exception) { null }
                })
            if (bitmap != null) {
                photoBitmap = bitmap
                val stream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
                photoBytes = stream.toByteArray()
                errorMessage = null
                successMessage = "Foto selfie berhasil diambil. Ketuk 'Simpan Foto' untuk mengunggah."
            } else if (photoBytes == null) {
                errorMessage = "Kamera tidak menghasilkan foto. Coba lagi."
            }
        } else if (photoBytes == null) {
            errorMessage = "Pengambilan foto selfie dibatalkan. Coba lagi."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            errorMessage = null
            try {
                cameraLauncher.launch(createFrontCameraIntent())
            } catch (e: Exception) {
                errorMessage = "Gagal membuka kamera selfie: ${e.message}"
            }
        } else {
            errorMessage = "Izin kamera diperlukan untuk mengambil foto selfie."
        }
    }

    fun takeSelfie() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            errorMessage = null
            try {
                cameraLauncher.launch(createFrontCameraIntent())
            } catch (e: Exception) {
                errorMessage = "Gagal membuka kamera selfie: ${e.message}"
            }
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
                successMessage = "Foto berhasil dipilih. Ketuk 'Simpan Foto' untuk mengunggah."
            } else {
                errorMessage = "Gagal memuat foto dari galeri."
            }
        }
    }

    fun submitPhoto() {
        if (photoUploading || passwordSubmitting) return
        val bytes = photoBytes ?: return
        photoUploading = true
        errorMessage = null
        successMessage = null
        onSubmitPhoto(pending.currentPassword, bytes) { success, err ->
            photoUploading = false
            if (success) {
                photoComplete = true
                photoBytes = null
                successMessage = "Foto referensi tersimpan! Silakan lanjutkan ke Langkah 2 (Ganti Kata Sandi)."
            } else {
                errorMessage = err ?: "Gagal mengunggah foto."
            }
        }
    }

    fun submitPassword() {
        if (photoUploading || passwordSubmitting) return
        focusManager.clearFocus()
        if (newPassword.length < 8) {
            errorMessage = "Kata sandi baru minimal 8 karakter."
            return
        }
        if (newPassword != newPassword2) {
            errorMessage = "Konfirmasi kata sandi baru tidak sama."
            return
        }

        val bytes = photoBytes
        if (!photoComplete && bytes == null) {
            errorMessage = "Harap ambil foto selfie referensi pada Langkah 1 terlebih dahulu."
            return
        }

        if (bytes != null) {
            photoUploading = true
            errorMessage = null
            successMessage = "Mengunggah foto selfie referensi…"
            onSubmitPhoto(pending.currentPassword, bytes) { success, err ->
                photoUploading = false
                if (success) {
                    photoComplete = true
                    photoBytes = null
                    successMessage = "Foto tersimpan. Mengaktifkan akun…"
                    passwordSubmitting = true
                    onSubmitPassword(newPassword, newPassword2) { passSuccess, passErr ->
                        passwordSubmitting = false
                        if (!passSuccess) {
                            errorMessage = passErr ?: "Gagal memperbarui kata sandi."
                            successMessage = null
                        }
                    }
                } else {
                    errorMessage = err ?: "Gagal mengunggah foto selfie referensi."
                    successMessage = null
                }
            }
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
            else listOf(AuthColors.LightBackground, AuthColors.LightBackgroundEnd),
        )

        Box(Modifier.fillMaxSize().background(background)) {
            AuthBackdrop(Modifier.matchParentSize(), dark)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 440.dp).fillMaxWidth()) {
                    CompanyIdentity()
                    Spacer(Modifier.height(16.dp))

                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = if (dark) Color(0xFF112438).copy(alpha = .88f)
                        else lerp(Color(0xFFFFF1D6), Color.White, .15f).copy(alpha = .84f),
                        border = BorderStroke(1.dp, if (dark) Color.White.copy(alpha = .2f) else Color(0xFFE5CB91).copy(alpha = .65f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.authFormPattern(dark)) {
                            Column(
                                Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Title Header
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    SingleLineAuthText(
                                        text = "AKTIVASI AKUN PEGAWAI",
                                        style = TextStyle(
                                            brush = Brush.linearGradient(listOf(Color(0xFF345D7E), Color(0xFF56AA79))),
                                            fontSize = 24.sp,
                                            lineHeight = 30.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        ),
                                        modifier = Modifier.semantics { heading() },
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Box(
                                        Modifier
                                            .width(42.dp)
                                            .height(2.dp)
                                            .background(Brush.horizontalGradient(listOf(AuthColors.Gold, AuthColors.Green, AuthColors.Blue)))
                                    )
                                    SingleLineAuthText(
                                        text = "${pending.name} · ${pending.email}",
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurfaceVariant),
                                    )
                                }

                                // Interactive 2-Step Progress Bar
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = if (dark) .06f else .7f))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    // Step 1
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(if (photoComplete) AuthColors.Green else AuthColors.Gold),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = if (photoComplete) "✓" else "1",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Foto Selfie",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (!photoComplete) FontWeight.Bold else FontWeight.Medium,
                                                color = if (!photoComplete) palette.onSurface else palette.onSurfaceVariant,
                                            ),
                                        )
                                    }

                                    // Line
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(2.dp)
                                            .padding(horizontal = 8.dp)
                                            .background(
                                                if (photoComplete) AuthColors.Green
                                                else palette.outlineVariant
                                            )
                                    )

                                    // Step 2
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(AuthColors.Blue),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "2",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Ganti Sandi",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = palette.onSurface,
                                            ),
                                        )
                                    }
                                }

                                if (errorMessage != null) {
                                    StatusNotice(errorMessage!!, error = true)
                                }

                                if (successMessage != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFDCFCE7),
                                        border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = successMessage!!,
                                            color = Color(0xFF166534),
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                }

                                // STEP 1: FOTO REFERENSI PROFIL
                                BiometricPhotoFrame(
                                    bitmap = photoBitmap,
                                    isComplete = photoComplete,
                                    title = "Langkah 1: Foto Selfie Referensi",
                                    subtitle = if (photoComplete) "Foto tersimpan di database" else "Ambil selfie wajah jelas dan cukup cahaya",
                                    dark = dark,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { takeSelfie() },
                                        enabled = !photoUploading,
                                        modifier = Modifier.weight(1.1f).heightIn(min = 46.dp),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, Color(0xFFCEA94A)),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.White.copy(alpha = if (dark) .08f else .85f),
                                            contentColor = palette.onSurface,
                                        ),
                                    ) {
                                        Text("📷 Ambil Selfie", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }

                                    OutlinedButton(
                                        onClick = { galleryLauncher.launch("image/*") },
                                        enabled = !photoUploading,
                                        modifier = Modifier.weight(0.9f).heightIn(min = 46.dp),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, palette.outlineVariant),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.White.copy(alpha = if (dark) .06f else .75f),
                                            contentColor = palette.onSurfaceVariant,
                                        ),
                                    ) {
                                        Text("Galeri", fontWeight = FontWeight.Normal, fontSize = 13.sp)
                                    }
                                }

                                if (photoBytes != null) {
                                    GradientLoginButton(
                                        busy = photoUploading,
                                        enabled = !photoUploading,
                                        dark = dark,
                                        label = if (photoUploading) "Mengunggah foto…" else "Simpan Foto Referensi",
                                        trailingIcon = null,
                                        onClick = { submitPhoto() },
                                    )
                                }

                                HorizontalDivider(color = palette.outlineVariant.copy(alpha = .5f))

                                // STEP 2: GANTI KATA SANDI BARU
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(
                                            text = "Langkah 2: Ganti Kata Sandi",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = palette.onSurface,
                                        )
                                        Text(
                                            text = if (photoComplete) "Foto referensi tersimpan · Buat kata sandi baru (min. 8 karakter)" else "Buat kata sandi pribadi baru Anda (min. 8 karakter)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.onSurfaceVariant,
                                        )
                                    }
                                }

                                // Password fields
                                LoginField(
                                    value = newPassword,
                                    onChange = { newPassword = it; errorMessage = null },
                                    label = "Kata sandi baru (min. 8 karakter)",
                                    placeholder = "Kata sandi pribadi baru",
                                    icon = R.drawable.auth_lock,
                                    enabled = !passwordSubmitting && !photoUploading,
                                    error = false,
                                    modifier = Modifier.focusRequester(newPasswordFocus),
                                    transformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                                    actions = KeyboardActions(onNext = { newPassword2Focus.requestFocus() }),
                                    trailing = {
                                        IconButton(onClick = { passwordVisible = !passwordVisible }, enabled = !passwordSubmitting && !photoUploading) {
                                            Icon(
                                                painterResource(if (passwordVisible) R.drawable.auth_eye_off else R.drawable.auth_eye),
                                                contentDescription = if (passwordVisible) "Sembunyikan" else "Lihat",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    },
                                )

                                LoginField(
                                    value = newPassword2,
                                    onChange = { newPassword2 = it; errorMessage = null },
                                    label = "Konfirmasi kata sandi baru",
                                    placeholder = "Ulangi kata sandi baru",
                                    icon = R.drawable.auth_lock,
                                    enabled = !passwordSubmitting && !photoUploading,
                                    error = false,
                                    modifier = Modifier.focusRequester(newPassword2Focus),
                                    transformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                    actions = KeyboardActions(onDone = { submitPassword() }),
                                )

                                Spacer(Modifier.height(4.dp))

                                // Submit Password Button
                                GradientLoginButton(
                                    busy = passwordSubmitting || photoUploading,
                                    enabled = !passwordSubmitting && !photoUploading && newPassword.isNotBlank() && newPassword2.isNotBlank(),
                                    dark = dark,
                                    label = when {
                                        photoUploading -> "Mengunggah foto selfie…"
                                        passwordSubmitting -> "Mengaktifkan akun…"
                                        else -> "Selesaikan Aktivasi & Masuk"
                                    },
                                    onClick = { submitPassword() },
                                )

                                Spacer(Modifier.height(4.dp))

                                // Logout Button
                                OutlinedButton(
                                    onClick = onLogout,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, palette.outlineVariant),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White.copy(alpha = if (dark) .06f else .82f),
                                        contentColor = palette.onSurface,
                                    ),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    Text("Keluar dari Akun", fontWeight = FontWeight.SemiBold)
                                }

                                Row(
                                    Modifier.fillMaxWidth().padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(painterResource(R.drawable.auth_lock), null, Modifier.size(13.dp), tint = palette.onSurfaceVariant)
                                    Spacer(Modifier.width(6.dp))
                                    SingleLineAuthText(
                                        "Take the right solution for your business with GROUP MITRA INDONESIA",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 14.sp, lineHeight = 17.sp, color = palette.onSurfaceVariant
                                        ),
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                    }

                    Column(Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp)) {
                        Box(Modifier.width(32.dp).height(1.dp).background(AuthColors.Gold))
                        SingleLineAuthText(
                            "Together We Build a Brighter Tomorrow",
                            modifier = Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = palette.onSurfaceVariant, fontStyle = FontStyle.Italic
                            )
                        )
                    }
                }
            }
        }
    }
}
