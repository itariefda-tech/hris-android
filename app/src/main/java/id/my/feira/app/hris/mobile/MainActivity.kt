package id.my.feira.app.hris.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import id.my.feira.app.hris.mobile.auth.AuthPresenter
import id.my.feira.app.hris.mobile.auth.AuthRepository
import id.my.feira.app.hris.mobile.auth.AuthRoot
import id.my.feira.app.hris.mobile.auth.AuthState
import id.my.feira.app.hris.mobile.auth.HttpMobileApi
import id.my.feira.app.hris.mobile.auth.InstallationIdentityStore
import id.my.feira.app.hris.mobile.auth.SecureBootstrapCache
import id.my.feira.app.hris.mobile.auth.SecureSessionStore

class MainActivity : ComponentActivity() {
    private val state = mutableStateOf<AuthState>(AuthState.Loading)
    private lateinit var presenter: AuthPresenter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = AuthRepository(
            api = HttpMobileApi(BuildConfig.HRIS_BASE_URL),
            installationIdentityStore = InstallationIdentityStore(this),
            secureSessionStore = SecureSessionStore(this),
            bootstrapCache = SecureBootstrapCache(this),
        )
        presenter = AuthPresenter(repository, publish = { next -> runOnUiThread { state.value = next } })
        setContent {
            HrisMobileTheme {
                val current by state
                AuthRoot(current, presenter::signIn, presenter::logout)
            }
        }
        presenter.start(BuildConfig.HRIS_BASE_URL.startsWith("https://"))
    }

    override fun onDestroy() {
        presenter.close()
        super.onDestroy()
    }
}

@androidx.compose.runtime.Composable
private fun HrisMobileTheme(content: @androidx.compose.runtime.Composable () -> Unit) {
    MaterialTheme(content = content)
}

