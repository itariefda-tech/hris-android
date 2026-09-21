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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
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
    var attempted by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val inviteFocus = remember { FocusRequester() }
    val identifierFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val password2Focus = remember { FocusRequester() }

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
        attempted = true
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
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Title Header
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    SingleLineAuthText(
                                        text = "PENDAFTARAN PEGAWAI",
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
                                        text = "Pendaftaran mandiri akun mobile karyawan",
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurfaceVariant),
                                    )
                                }

                                if (errorMessage != null) {
                                    StatusNotice(errorMessage!!, error = true)
                                }

                                // Company Code
                                LoginField(
                                    value = companyCode,
                                    onChange = { companyCode = it.uppercase().take(20); errorMessage = null },
                                    label = "Kode Perusahaan",
                                    placeholder = "Contoh: GMI",
                                    icon = R.drawable.auth_person,
                                    enabled = !submitting,
                                    error = attempted && companyCode.isBlank(),
                                    keyboard = KeyboardOptions(imeAction = ImeAction.Next),
                                    actions = KeyboardActions(onNext = { inviteFocus.requestFocus() }),
                                )

                                // Invite Code
                                LoginField(
                                    value = inviteCode,
                                    onChange = { inviteCode = it.uppercase().take(50); errorMessage = null },
                                    label = "Kode Undangan",
                                    placeholder = "Kode HR atau SUDAHBYADMIN",
                                    icon = R.drawable.auth_lock,
                                    enabled = !submitting,
                                    error = attempted && inviteCode.isBlank(),
                                    modifier = Modifier.focusRequester(inviteFocus),
                                    keyboard = KeyboardOptions(imeAction = ImeAction.Next),
                                    actions = KeyboardActions(onNext = { identifierFocus.requestFocus() }),
                                )

                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Icon(painterResource(R.drawable.auth_lock), null, Modifier.size(13.dp), tint = Color(0xFFCEA94A))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Gunakan kode 'SUDAHBYADMIN' jika data Anda sudah diinput HR.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = palette.onSurfaceVariant),
                                    )
                                }

                                // Login Method Switcher
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = if (dark) .08f else .8f))
                                        .selectableGroup()
                                ) {
                                    LoginMethod("Email", R.drawable.auth_email, !usePhone, !submitting, Modifier.weight(1f)) {
                                        usePhone = false; errorMessage = null
                                    }
                                    LoginMethod("No. Telp", R.drawable.auth_phone, usePhone, !submitting, Modifier.weight(1f)) {
                                        usePhone = true; errorMessage = null
                                    }
                                }

                                // Identifier Field
                                LoginField(
                                    value = identifier,
                                    onChange = { identifier = it.take(254); errorMessage = null },
                                    label = if (usePhone) "Nomor telepon" else "Email",
                                    placeholder = if (usePhone) "08xx-xxxx-xxxx" else "nama@perusahaan.co.id",
                                    icon = if (usePhone) R.drawable.auth_phone else R.drawable.auth_email,
                                    enabled = !submitting,
                                    error = attempted && identifier.isBlank(),
                                    modifier = Modifier.focusRequester(identifierFocus),
                                    keyboard = KeyboardOptions(
                                        keyboardType = if (usePhone) KeyboardType.Phone else KeyboardType.Email,
                                        imeAction = ImeAction.Next,
                                    ),
                                    actions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                                )

                                // Password Field
                                LoginField(
                                    value = password,
                                    onChange = { password = it.take(1024); errorMessage = null },
                                    label = "Kata sandi",
                                    placeholder = "Min. 6 karakter",
                                    icon = R.drawable.auth_lock,
                                    enabled = !submitting,
                                    error = attempted && password.length < 6,
                                    modifier = Modifier.focusRequester(passwordFocus),
                                    transformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                                    actions = KeyboardActions(onNext = { password2Focus.requestFocus() }),
                                    trailing = {
                                        IconButton(onClick = { passwordVisible = !passwordVisible }, enabled = !submitting) {
                                            Icon(
                                                painterResource(if (passwordVisible) R.drawable.auth_eye_off else R.drawable.auth_eye),
                                                contentDescription = if (passwordVisible) "Sembunyikan kata sandi" else "Lihat kata sandi",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    },
                                )

                                // Confirm Password Field
                                LoginField(
                                    value = password2,
                                    onChange = { password2 = it.take(1024); errorMessage = null },
                                    label = "Konfirmasi kata sandi",
                                    placeholder = "Ulangi kata sandi",
                                    icon = R.drawable.auth_lock,
                                    enabled = !submitting,
                                    error = attempted && password != password2,
                                    modifier = Modifier.focusRequester(password2Focus),
                                    transformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                    actions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                )

                                Spacer(Modifier.height(2.dp))

                                // BIOMETRIC SELFIE VIEWFINDER
                                BiometricPhotoFrame(
                                    bitmap = photoBitmap,
                                    isComplete = false,
                                    title = "Foto Selfie Wajah Referensi",
                                    subtitle = "Foto referensi akun untuk pencocokan profil",
                                    dark = dark,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { takeSelfie() },
                                        enabled = !submitting,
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
                                        enabled = !submitting,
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

                                Spacer(Modifier.height(6.dp))

                                // Submit Button
                                GradientLoginButton(
                                    busy = submitting,
                                    enabled = !submitting,
                                    dark = dark,
                                    label = if (submitting) "Mendaftarkan akun…" else "Daftar Akun Sekarang",
                                    onClick = { submit() },
                                )

                                // Divider
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    HorizontalDivider(Modifier.weight(1f), color = palette.outlineVariant)
                                    Text("atau", Modifier.padding(horizontal = 14.dp),
                                        style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
                                    HorizontalDivider(Modifier.weight(1f), color = palette.outlineVariant)
                                }

                                // Back to Login Button
                                OutlinedButton(
                                    onClick = onBackToLogin,
                                    enabled = !submitting,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, palette.outlineVariant),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White.copy(alpha = if (dark) .06f else .82f),
                                        contentColor = palette.onSurface,
                                    ),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    Icon(painterResource(R.drawable.auth_person), null, Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text("Sudah punya akun? Masuk", fontWeight = FontWeight.Bold)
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

@Composable
internal fun BiometricPhotoFrame(
    bitmap: Bitmap?,
    isComplete: Boolean,
    title: String = "Foto Referensi Profil",
    subtitle: String = "Ambil selfie wajah jelas dan terang",
    dark: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isComplete || bitmap != null) Color(0xFFDCFCE7) else Color(0xFFFEF3C7),
                border = BorderStroke(1.dp, if (isComplete || bitmap != null) Color(0xFF86EFAC) else Color(0xFFFDE68A)),
            ) {
                Text(
                    text = if (isComplete) "✓ Tersimpan" else if (bitmap != null) "✓ Siap Disimpan" else "Wajib",
                    color = if (isComplete || bitmap != null) Color(0xFF166534) else Color(0xFF92400E),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Viewfinder Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (dark) Color(0xFF091422) else Color(0xFF0F172A),
            border = BorderStroke(
                1.5.dp,
                Brush.linearGradient(
                    if (isComplete || bitmap != null) listOf(AuthColors.Green, AuthColors.Blue)
                    else listOf(AuthColors.Gold.copy(alpha = .7f), AuthColors.Green.copy(alpha = .5f))
                )
            ),
            modifier = Modifier.fillMaxWidth().height(180.dp),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Pratinjau Foto Selfie",
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    // Silhouette & Camera Target Guide
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = .08f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.auth_person),
                                contentDescription = null,
                                tint = if (isComplete) Color(0xFF86EFAC) else Color(0xFF94A3B8),
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (isComplete) "Foto referensi telah tersimpan di sistem" else "Posisikan wajah Anda tegak & jelas",
                            color = Color(0xFFE2E8F0),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Gunakan penerangan yang cukup",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp,
                        )
                    }
                }

                // Four Corner Brackets (Viewfinder marks)
                Canvas(Modifier.fillMaxSize()) {
                    val cornerLength = 22.dp.toPx()
                    val strokeW = 2.5.dp.toPx()
                    val p = 14.dp.toPx()
                    val strokeColor = if (isComplete || bitmap != null) Color(0xFF86EFAC) else Color(0xFFD4AF37)

                    // Top-Left
                    drawLine(strokeColor, Offset(p, p), Offset(p + cornerLength, p), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(p, p), Offset(p, p + cornerLength), strokeW, StrokeCap.Round)

                    // Top-Right
                    drawLine(strokeColor, Offset(size.width - p, p), Offset(size.width - p - cornerLength, p), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(size.width - p, p), Offset(size.width - p, p + cornerLength), strokeW, StrokeCap.Round)

                    // Bottom-Left
                    drawLine(strokeColor, Offset(p, size.height - p), Offset(p + cornerLength, size.height - p), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(p, size.height - p), Offset(p, size.height - p - cornerLength), strokeW, StrokeCap.Round)

                    // Bottom-Right
                    drawLine(strokeColor, Offset(size.width - p, size.height - p), Offset(size.width - p - cornerLength, size.height - p), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(size.width - p, size.height - p), Offset(size.width - p, size.height - p - cornerLength), strokeW, StrokeCap.Round)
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
