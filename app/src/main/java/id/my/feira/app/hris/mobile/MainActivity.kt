package id.my.feira.app.hris.mobile

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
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
        // Visual UAT needs screenshots. Keep capture blocked in release builds where
        // profile, document and payroll surfaces may contain sensitive information.
        if (!BuildConfig.DEBUG) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        val runtime = id.my.feira.app.hris.mobile.auth.MobileRuntime.from(applicationContext)
        val api = runtime.api
        val repository = runtime.auth

        attendancePresenter = AttendancePresenter(
            api = api,
            context = applicationContext,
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
                        if (next.bootstrap.capabilities["attendance"]?.enabled == true) {
                            attendancePresenter.loadToday()
                        }
                        if (next.bootstrap.capabilities["attendance"]?.enabled == true && next.bootstrap.accountReference.startsWith("usr_")) {
                            id.my.feira.app.hris.mobile.sync.OutboxWorkScheduler(applicationContext).enqueue(next.bootstrap.accountReference)
                        }
                    } else {
                        attendanceToday.value = null
                        attendanceReceipt.value = null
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
                    val snapshot = (current as AuthState.Ready).bootstrap
                    androidx.compose.runtime.LaunchedEffect(snapshot.accountReference, snapshot.capabilities["attendance"]?.enabled) {
                        if (snapshot.capabilities["attendance"]?.enabled != true) return@LaunchedEffect
                        var lastCompleted = ""
                        while (true) {
                            val next = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                id.my.feira.app.hris.mobile.sync.OutboxRepository.from(applicationContext).recent(snapshot.accountReference)
                                    .filter { it.state.isTerminal }.joinToString { "${it.clientEventId}:${it.state}" }
                            }
                            if (next != lastCompleted && !attendancePresenter.submissionInProgress) {
                                lastCompleted = next
                                attendancePresenter.loadToday()
                            }
                            kotlinx.coroutines.delay(3000)
                        }
                    }
                    androidx.compose.runtime.key(snapshot.accountReference) {
                    val logout = {
                        val isWorking = today?.dutyStatus == id.my.feira.app.hris.mobile.attendance.DutyStatus.ON_DUTY ||
                            (today?.checkinTime != null && today?.checkoutTime == null)
                        if (!isWorking) {
                            runtime.features.clearAccount(snapshot.accountReference)
                            presenter.logout()
                        }
                    }
                    val isClientRole = snapshot.roles.any {
                        it in setOf("client_admin", "client_assistant", "client_supervisor", "client_operational")
                    }
                    if (isClientRole) {
                        id.my.feira.app.hris.mobile.client.ClientDashboardScreen(snapshot, logout)
                    } else if (snapshot.capabilities["supervisor_approvals"]?.enabled == true && snapshot.roles.contains("supervisor")) {
                        id.my.feira.app.hris.mobile.supervisor.SupervisorWorkspace(snapshot, logout)
                    } else {
                    id.my.feira.app.hris.mobile.employee.EmployeeWorkspace(snapshot) { sections, leaveRequestEnabled, leaveDisabledReason, bulkRegularizationEnabled, allowedLeaveTypes, openSection ->
                        val canGuardTourSetup = snapshot.capabilities["patrol.guard_tour_setup"]?.enabled
                            ?: snapshot.capabilities["patrol_guard_tour_setup"]?.enabled
                            ?: (snapshot.capabilities["patrol.guard_tour"]?.enabled == true || snapshot.capabilities["patrol_guard_tour"]?.enabled == true)
                        val commChatEnabled = snapshot.capabilities["communication.chat"]?.enabled == true
                        val commAnnouncementEnabled = snapshot.capabilities["communication.announcement"]?.enabled == true
                        val commIncidentEnabled = snapshot.capabilities["communication.incident"]?.enabled == true
                        val qrCapabilityEnabled = snapshot.capabilities["attendance.qr"]?.enabled != false
                        AttendanceScreen(
                        displayName = snapshot.displayName,
                        accountReference = snapshot.accountReference,
                        jobTitle = snapshot.jobTitle,
                        todayContext = today,
                        loading = loading,
                        errorMessage = error,
                        latestReceipt = receipt,
                        onRefresh = attendancePresenter::loadToday,
                        onSubmitAttendance = { action, lat, lon, selfie, method, qrData, accuracy, capturedAt, visitCtx, emergencyDuty ->
                            attendancePresenter.submit(action, lat, lon, selfie, method, qrData, accuracy, capturedAt, visitCtx, emergencyDuty)
                        },
                        onSubmitBreak = { action, lat, lon, selfie, method, qrData, accuracy, capturedAt ->
                            attendancePresenter.submitBreak(action, lat, lon, selfie, method, qrData, accuracy, capturedAt)
                        },
                        onLogout = logout,
                        availableSections = sections,
                        leaveRequestEnabled = leaveRequestEnabled,
                        leaveDisabledReason = leaveDisabledReason,
                        bulkRegularizationEnabled = bulkRegularizationEnabled,
                        allowedLeaveTypes = allowedLeaveTypes,
                        canGuardTourSetup = canGuardTourSetup,
                        commChatEnabled = commChatEnabled,
                        commAnnouncementEnabled = commAnnouncementEnabled,
                        commIncidentEnabled = commIncidentEnabled,
                        qrCapabilityEnabled = qrCapabilityEnabled,
                        onOpenSection = openSection,
                    ) }
                    }
                    }
                } else {
                    AuthRoot(current, presenter)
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
    id.my.feira.app.hris.mobile.ui.HrisEmployeeV2Theme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = androidx.compose.material3.MaterialTheme.colorScheme.background,
            content = content,
        )
    }
}
