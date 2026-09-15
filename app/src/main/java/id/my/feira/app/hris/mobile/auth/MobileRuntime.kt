package id.my.feira.app.hris.mobile.auth

import android.content.Context
import id.my.feira.app.hris.mobile.BuildConfig

/** One refresh gate per process, shared by activities and persistent workers. */
class MobileRuntime private constructor(context: Context) {
    val api = HttpMobileApi(BuildConfig.HRIS_BASE_URL)
    val auth = AuthRepository(api, InstallationIdentityStore(context), SecureSessionStore(context), SecureBootstrapCache(context))
    val features = SecureFeatureStore(context)
    companion object {
        @Volatile private var instance: MobileRuntime? = null
        fun from(context: Context): MobileRuntime = instance ?: synchronized(this) {
            instance ?: MobileRuntime(context.applicationContext).also { instance = it }
        }
    }
}
