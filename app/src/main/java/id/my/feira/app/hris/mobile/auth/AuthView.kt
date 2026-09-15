package id.my.feira.app.hris.mobile.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import id.my.feira.app.hris.mobile.BuildConfig

@Composable
fun AuthRoot(state: AuthState, onLogin: (String, String) -> Unit, onLogout: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        Text("HRIS Mobile")
        Text("Versi ${BuildConfig.VERSION_NAME} · ${BuildConfig.BUILD_TYPE}", modifier = Modifier.padding(top = 8.dp))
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
    OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
    OutlinedTextField(
        password,
        { password = it },
        label = { Text("Kata sandi") },
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    )
    Button(onClick = { onLogin(email, password) }, modifier = Modifier.padding(top = 16.dp)) { Text("Masuk") }
}
