package id.my.feira.app.hris.mobile.auth

/**
 * Serializes refreshes after concurrent authentication failures. A caller that waited for
 * another refresh receives the newer in-memory credential instead of rotating again.
 */
class RefreshGate<T>(private val accessTokenOf: (T) -> String) {
    private val lock = Any()

    fun refreshIfUnchanged(observedAccessToken: String, current: () -> T, refresh: () -> T): T = synchronized(lock) {
        val latest = current()
        if (accessTokenOf(latest) != observedAccessToken) latest else refresh()
    }
}
