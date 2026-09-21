package id.my.feira.app.hris.mobile.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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

    fun sendRequest() {
        focusManager.clearFocus()
        if (identifier.isBlank()) {
            errorMessage = if (usePhone) "Nomor telepon wajib diisi." else "Email wajib diisi."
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
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "LUPA KATA SANDI",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 24.sp,
                                color = palette.onSurface,
                            ),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Pulihkan akses akun karyawan Anda",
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

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            if (!hasRequestedToken) {
                                // Step 1: Request recovery
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = if (dark) .08f else .8f)),
                                ) {
                                    Button(
                                        onClick = { usePhone = false; method = "email_link" },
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
                                        onClick = { usePhone = true; method = "whatsapp_otp" },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (usePhone) AuthColors.Blue else Color.Transparent,
                                            contentColor = if (usePhone) Color.White else palette.onSurfaceVariant,
                                        ),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("WhatsApp")
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = identifier,
                                    onValueChange = { identifier = it },
                                    label = { Text(if (usePhone) "Nomor WhatsApp Terdaftar" else "Alamat Email Terdaftar") },
                                    placeholder = { Text(if (usePhone) "08xxxxxxxxxx" else "nama@perusahaan.co.id") },
                                    singleLine = true,
                                    enabled = !submitting,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (usePhone) KeyboardType.Phone else KeyboardType.Email,
                                        imeAction = ImeAction.Done,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                )

                                Spacer(Modifier.height(16.dp))

                                Button(
                                    onClick = { sendRequest() },
                                    enabled = !submitting && identifier.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AuthColors.Blue),
                                ) {
                                    if (submitting) {
                                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Mengirim instruksi…")
                                    } else {
                                        Text("Kirim Instruksi Pemulihan", fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                TextButton(
                                    onClick = { hasRequestedToken = true },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Sudah punya token reset? Masukkan di sini")
                                }
                            } else {
                                // Step 2: Enter token & new password
                                OutlinedTextField(
                                    value = token,
                                    onValueChange = { token = it },
                                    label = { Text("Kode Token / OTP") },
                                    placeholder = { Text("Masukkan token dari email/WA") },
                                    singleLine = true,
                                    enabled = !submitting,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                )

                                Spacer(Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = newPassword,
                                    onValueChange = { newPassword = it },
                                    label = { Text("Kata Sandi Baru (min 6 karakter)") },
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
                                    value = newPassword2,
                                    onValueChange = { newPassword2 = it },
                                    label = { Text("Ulangi Kata Sandi Baru") },
                                    singleLine = true,
                                    enabled = !submitting,
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                )

                                Spacer(Modifier.height(16.dp))

                                Button(
                                    onClick = { submitReset() },
                                    enabled = !submitting && token.isNotBlank() && newPassword.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF166534)),
                                ) {
                                    if (submitting) {
                                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Memperbarui kata sandi…")
                                    } else {
                                        Text("Simpan Kata Sandi Baru", fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                TextButton(
                                    onClick = { hasRequestedToken = false },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Kirim ulang kode pemulihan")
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
                        Text("Kembali ke Halaman Masuk")
                    }
                }
            }
        }
    }
}
