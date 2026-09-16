package id.my.feira.app.hris.mobile.auth

import androidx.compose.runtime.Composable

/** Existing email adapter. Additional auth actions are wired in a separate phase. */
@Composable
fun AuthRoot(state: AuthState, onLogin: (String, String) -> Unit, onLogout: () -> Unit) {
    HrisLoginScreen(state = state, onEmailLogin = onLogin, onLogout = onLogout)
}
