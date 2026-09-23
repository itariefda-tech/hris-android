package id.my.feira.app.hris.mobile.auth

import android.content.Context
import id.my.feira.app.hris.mobile.BuildConfig

/** One refresh gate per process, shared by activities and persistent workers. */
class MobileRuntime private constructor(context: Context) {
    val api = HttpMobileApi(BuildConfig.HRIS_BASE_URL)
    val auth = AuthRepository(api, InstallationIdentityStore(context), SecureSessionStore(context), SecureBootstrapCache(context))
    val features = SecureFeatureStore(context)
    val attendanceDelivery by lazy {
        id.my.feira.app.hris.mobile.sync.OutboxDelivery(
            id.my.feira.app.hris.mobile.sync.OutboxRepository.from(context),
            isCurrentAccount = { auth.cachedBootstrap()?.accountReference == it },
            send = { account, action, payload ->
                auth.authorized(account) { session ->
                    api.employeeRequest("POST", "/attendance/$action", payload, session.accessToken, session.deviceSessionId)
                }
            },
        )
    }
    companion object {
        @Volatile private var instance: MobileRuntime? = null
        fun from(context: Context): MobileRuntime = instance ?: synchronized(this) {
            instance ?: MobileRuntime(context.applicationContext).also { instance = it }
        }
    }
}
