package id.my.feira.app.hris.mobile.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
import id.my.feira.app.hris.mobile.R

@Composable
fun HrisPasswordRecoveryScreen(
    onRequestReset: (String, String, String, (Boolean, String?) -> Unit) -> Unit,
    onSubmitNewPassword: (String, String, String, (Boolean, String?) -> Unit) -> Unit,
    onBackToLogin: () -> Unit,
    dark: Boolean = false,
) {
    val focusManager = LocalFocusManager.current
    var hasRequestedToken by remember { mutableStateOf(false) }

    var usePhone by remember { mutableStateOf(false) }
    var identifier by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("email_link") } // email_link or whatsapp_otp

    var token by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var newPassword2 by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var submitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val tokenFocus = remember { FocusRequester() }
    val newPasswordFocus = remember { FocusRequester() }
    val newPassword2Focus = remember { FocusRequester() }

    fun sendRequest() {
        focusManager.clearFocus()
        if (identifier.isBlank()) {
            errorMessage = if (usePhone) "Nomor WhatsApp wajib diisi." else "Email wajib diisi."
            return
        }
        submitting = true
        errorMessage = null
        successMessage = null
        val selectedMethod = if (usePhone) "whatsapp_otp" else method
        onRequestReset(identifier.trim(), if (usePhone) "phone" else "email", selectedMethod) { success, msg ->
            submitting = false
            if (success) {
                hasRequestedToken = true
                successMessage = msg ?: "Instruksi pemulihan telah dikirim. Masukkan kode/token di bawah ini."
            } else {
                errorMessage = msg ?: "Gagal mengirim instruksi pemulihan kata sandi."
            }
        }
    }

    fun submitReset() {
        focusManager.clearFocus()
        if (token.isBlank()) {
            errorMessage = "Kode token / OTP wajib diisi."
            return
        }
        if (newPassword.length < 6) {
            errorMessage = "Kata sandi baru minimal 6 karakter."
            return
        }
        if (newPassword != newPassword2) {
            errorMessage = "Konfirmasi kata sandi baru tidak sama."
            return
        }
        submitting = true
        errorMessage = null
        successMessage = null
        onSubmitNewPassword(token.trim(), newPassword, newPassword2) { success, msg ->
            submitting = false
            if (success) {
                successMessage = msg ?: "Kata sandi berhasil diperbarui! Silakan kembali untuk masuk."
            } else {
                errorMessage = msg ?: "Gagal memperbarui kata sandi. Periksa kembali token."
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
                                        text = "LUPA KATA SANDI",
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
                                        text = "Pulihkan akses akun karyawan Anda",
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurfaceVariant),
                                    )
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

                                if (!hasRequestedToken) {
                                    // STEP 1: Request Recovery Token
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = if (dark) .08f else .8f))
                                            .selectableGroup()
                                    ) {
                                        LoginMethod("Email", R.drawable.auth_email, !usePhone, !submitting, Modifier.weight(1f)) {
                                            usePhone = false; method = "email_link"; errorMessage = null
                                        }
                                        LoginMethod("WhatsApp", R.drawable.auth_phone, usePhone, !submitting, Modifier.weight(1f)) {
                                            usePhone = true; method = "whatsapp_otp"; errorMessage = null
                                        }
                                    }

                                    LoginField(
                                        value = identifier,
                                        onChange = { identifier = it.take(254); errorMessage = null },
                                        label = if (usePhone) "Nomor WhatsApp Terdaftar" else "Alamat Email Terdaftar",
                                        placeholder = if (usePhone) "08xx-xxxx-xxxx" else "nama@perusahaan.co.id",
                                        icon = if (usePhone) R.drawable.auth_phone else R.drawable.auth_email,
                                        enabled = !submitting,
                                        error = false,
                                        keyboard = KeyboardOptions(
                                            keyboardType = if (usePhone) KeyboardType.Phone else KeyboardType.Email,
                                            imeAction = ImeAction.Done,
                                        ),
                                        actions = KeyboardActions(onDone = { sendRequest() }),
                                    )

                                    GradientLoginButton(
                                        busy = submitting,
                                        enabled = !submitting && identifier.isNotBlank(),
                                        dark = dark,
                                        label = if (submitting) "Mengirim instruksi…" else "Kirim Instruksi Pemulihan",
                                        onClick = { sendRequest() },
                                    )

                                    TextButton(
                                        onClick = { hasRequestedToken = true; errorMessage = null },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF087DBA)),
                                    ) {
                                        Text("Sudah punya token / OTP reset? Masukkan di sini", fontSize = 13.sp)
                                    }
                                } else {
                                    // STEP 2: Input Token & New Password
                                    LoginField(
                                        value = token,
                                        onChange = { token = it.trim(); errorMessage = null },
                                        label = "Kode Token / OTP",
                                        placeholder = "Masukkan kode token reset",
                                        icon = R.drawable.auth_lock,
                                        enabled = !submitting,
                                        error = false,
                                        modifier = Modifier.focusRequester(tokenFocus),
                                        keyboard = KeyboardOptions(imeAction = ImeAction.Next),
                                        actions = KeyboardActions(onNext = { newPasswordFocus.requestFocus() }),
                                    )

                                    LoginField(
                                        value = newPassword,
                                        onChange = { newPassword = it.take(1024); errorMessage = null },
                                        label = "Kata Sandi Baru (min. 6 karakter)",
                                        placeholder = "Kata sandi baru",
                                        icon = R.drawable.auth_lock,
                                        enabled = !submitting,
                                        error = false,
                                        modifier = Modifier.focusRequester(newPasswordFocus),
                                        transformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                                        actions = KeyboardActions(onNext = { newPassword2Focus.requestFocus() }),
                                        trailing = {
                                            IconButton(onClick = { passwordVisible = !passwordVisible }, enabled = !submitting) {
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
                                        onChange = { newPassword2 = it.take(1024); errorMessage = null },
                                        label = "Ulangi Kata Sandi Baru",
                                        placeholder = "Konfirmasi kata sandi baru",
                                        icon = R.drawable.auth_lock,
                                        enabled = !submitting,
                                        error = false,
                                        modifier = Modifier.focusRequester(newPassword2Focus),
                                        transformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                        actions = KeyboardActions(onDone = { submitReset() }),
                                    )

                                    GradientLoginButton(
                                        busy = submitting,
                                        enabled = !submitting && token.isNotBlank() && newPassword.isNotBlank(),
                                        dark = dark,
                                        label = if (submitting) "Memperbarui sandi…" else "Simpan Kata Sandi Baru",
                                        onClick = { submitReset() },
                                    )

                                    TextButton(
                                        onClick = { hasRequestedToken = false; errorMessage = null },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF087DBA)),
                                    ) {
                                        Text("Kirim ulang kode pemulihan", fontSize = 13.sp)
                                    }
                                }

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

                                // Back to Login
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
                                    Text("Kembali ke Halaman Masuk", fontWeight = FontWeight.Bold)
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
