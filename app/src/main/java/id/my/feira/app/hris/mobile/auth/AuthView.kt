package id.my.feira.app.hris.mobile.auth

import androidx.compose.runtime.Composable

@Composable
fun AuthRoot(
    state: AuthState,
    presenter: AuthPresenter,
) {
    when (state) {
        is AuthState.OnboardingGate -> {
            HrisOnboardingGateScreen(
                pending = state.pending,
                onSubmitPhoto = { bytes, onDone ->
                    presenter.submitOnboardingPhoto(state.pending, bytes, onDone)
                },
                onSubmitPassword = { p1, p2, onDone ->
                    presenter.submitOnboardingPassword(state.pending, p1, p2, onDone)
                },
                onLogout = presenter::logout,
            )
        }
        is AuthState.SelfRegister -> {
            HrisRegistrationScreen(
                onSubmit = { req, onDone ->
                    presenter.submitSelfRegister(req, onDone)
                },
                onBackToLogin = presenter::backToLogin,
            )
        }
        is AuthState.PasswordRecovery -> {
            HrisPasswordRecoveryScreen(
                onRequestReset = { id, type, method, onDone ->
                    presenter.submitForgotPassword(id, type, method, onDone)
                },
                onSubmitNewPassword = { token, p1, p2, onDone ->
                    presenter.submitResetPassword(token, p1, p2, onDone)
                },
                onBackToLogin = presenter::backToLogin,
            )
        }
        else -> {
            HrisLoginScreen(
                state = state,
                onEmailLogin = presenter::signIn,
                onLogout = presenter::logout,
                onEmployeeRegistration = presenter::showSelfRegister,
                onPasswordRecovery = presenter::showPasswordRecovery,
            )
        }
    }
}

/** Backward-compatible overload */
@Composable
fun AuthRoot(state: AuthState, onLogin: (String, String) -> Unit, onLogout: () -> Unit) {
    HrisLoginScreen(
        state = state,
        onEmailLogin = onLogin,
        onLogout = onLogout,
    )
}
