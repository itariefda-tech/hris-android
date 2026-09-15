package id.my.feira.app.hris.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import id.my.feira.app.hris.mobile.attendance.AttendancePresenter
import id.my.feira.app.hris.mobile.attendance.AttendanceReceipt
import id.my.feira.app.hris.mobile.attendance.AttendanceScreen
import id.my.feira.app.hris.mobile.attendance.AttendanceTodayContext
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
    private val attendanceToday = mutableStateOf<AttendanceTodayContext?>(null)
    private val attendanceLoading = mutableStateOf(false)
    private val attendanceError = mutableStateOf<String?>(null)
    private val attendanceReceipt = mutableStateOf<AttendanceReceipt?>(null)

    private lateinit var presenter: AuthPresenter
    private lateinit var attendancePresenter: AttendancePresenter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sessionStore = SecureSessionStore(this)
        val api = HttpMobileApi(BuildConfig.HRIS_BASE_URL)
        val repository = AuthRepository(
            api = api,
            installationIdentityStore = InstallationIdentityStore(this),
            secureSessionStore = sessionStore,
            bootstrapCache = SecureBootstrapCache(this),
        )

        attendancePresenter = AttendancePresenter(
            api = api,
            authRepository = repository,
            onStateChanged = { today, loading, error, receipt ->
                runOnUiThread {
                    attendanceToday.value = today
                    attendanceLoading.value = loading
                    attendanceError.value = error
                    attendanceReceipt.value = receipt
                }
            },
        )

        presenter = AuthPresenter(
            repository = repository,
            publish = { next ->
                runOnUiThread {
                    state.value = next
                    if (next is AuthState.Ready) {
                        attendancePresenter.loadToday()
                    }
                }
            },
        )

        setContent {
            HrisMobileTheme {
                val current by state
                val today by attendanceToday
                val loading by attendanceLoading
                val error by attendanceError
                val receipt by attendanceReceipt

                if (current is AuthState.Ready) {
                    AttendanceScreen(
                        todayContext = today,
                        loading = loading,
                        errorMessage = error,
                        latestReceipt = receipt,
                        onRefresh = attendancePresenter::loadToday,
                        onSubmitAttendance = { action, lat, lon, selfie, method, qrData ->
                            attendancePresenter.submit(action, lat, lon, selfie, method, qrData)
                        },
                        onLogout = presenter::logout,
                    )
                } else {
                    AuthRoot(current, presenter::signIn, presenter::logout)
                }
            }
        }
        val hasUsableBaseUrl = BuildConfig.HRIS_BASE_URL.startsWith("http://") || BuildConfig.HRIS_BASE_URL.startsWith("https://")
        presenter.start(hasUsableBaseUrl)
    }

    override fun onDestroy() {
        presenter.close()
        attendancePresenter.close()
        super.onDestroy()
    }
}

@androidx.compose.runtime.Composable
private fun HrisMobileTheme(content: @androidx.compose.runtime.Composable () -> Unit) {
    MaterialTheme(content = content)
}

