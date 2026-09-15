package id.my.feira.app.hris.mobile.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.my.feira.app.hris.mobile.BuildConfig

@Composable
fun AuthRoot(state: AuthState, onLogin: (String, String) -> Unit, onLogout: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        Text("HRIS Mobile", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        Text("Employee Workspace", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
        Text("Versi ${BuildConfig.VERSION_NAME} · ${BuildConfig.BUILD_TYPE}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        when (state) {
            AuthState.Loading -> Text("Memeriksa sesi aman…", modifier = Modifier.padding(top = 24.dp))
            AuthState.SignedOut -> LoginForm(onLogin)
            is AuthState.ConfigRequired -> Text(state.message, modifier = Modifier.padding(top = 24.dp))
            is AuthState.SignInFailed -> {
                Text(state.message, modifier = Modifier.padding(top = 24.dp))
                LoginForm(onLogin)
            }
            is AuthState.UpdateRequired -> Text(state.message, modifier = Modifier.padding(top = 24.dp))
            is AuthState.Ready -> {
                Text("Halo, ${state.bootstrap.displayName}", modifier = Modifier.padding(top = 24.dp))
                Text("Peran: ${state.bootstrap.roles.joinToString().ifBlank { "Tidak tersedia" }}")
                Text("Kompatibilitas: ${state.bootstrap.compatibilityStatus}")
                val leaveState = state.bootstrap.capabilities["leave"]
                val notificationsState = state.bootstrap.capabilities["notifications"]
                if (leaveState != null) {
                    Text("Izin: ${if (leaveState.enabled) "diizinkan" else "ditutup (${leaveState.reason ?: "tidak tersedia"})"}")
                }
                if (notificationsState != null) {
                    Text("Notifikasi: ${if (notificationsState.enabled) "diizinkan" else "ditutup (${notificationsState.reason ?: "tidak tersedia"})"}")
                }
                if (state.stale) Text("Menampilkan cache aman; pembaruan sedang diperiksa.")
                Button(onClick = onLogout, modifier = Modifier.padding(top = 24.dp)) { Text("Keluar") }
            }
        }
    }
}

@Composable
private fun LoginForm(onLogin: (String, String) -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Column(Modifier.padding(20.dp)) {
            Text("Masuk ke akun", style = MaterialTheme.typography.titleLarge)
            Text("Gunakan akun HRIS yang sudah diaktifkan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(email, { email = it.take(254) }, label = { Text("Email") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
            OutlinedTextField(password, { password = it.take(1024) }, label = { Text("Kata sandi") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            Button(onClick = { onLogin(email.trim(), password) }, enabled = email.isNotBlank() && password.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 16.dp)) {
                Text("Masuk", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
