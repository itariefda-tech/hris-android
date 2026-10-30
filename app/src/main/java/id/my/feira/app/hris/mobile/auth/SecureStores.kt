package id.my.feira.app.hris.mobile.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONException
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEYSTORE_NAME = "AndroidKeyStore"
private const val KEY_ALIAS = "hris_mobile_a3_session_key"
private const val TRANSFORMATION = "AES/GCM/NoPadding"

interface InstallationIdentity {
    fun id(): String
}

interface SessionCredentialStore {
    fun save(pair: MobileTokenPair)
    fun load(): MobileTokenPair?
    fun clear()
}

interface BootstrapCache {
    fun save(snapshot: BootstrapSnapshot)
    fun load(): BootstrapSnapshot?
    fun clear()
}

/** Non-secret per-install identifier. Reinstall creates a fresh identifier naturally. */
class InstallationIdentityStore(context: Context) : InstallationIdentity {
    private val preferences = context.getSharedPreferences("hris_mobile_install", Context.MODE_PRIVATE)

    override fun id(): String = preferences.getString("installation_id", null)
        ?: UUID.randomUUID().toString().also { value -> preferences.edit().putString("installation_id", value).apply() }
}

internal class KeystoreCipher {
    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_NAME).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_NAME).apply {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
        }.generateKey()
    }

    fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + "." + Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    fun decrypt(value: String): String? = runCatching {
        val segments = value.split('.', limit = 2)
        require(segments.size == 2)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(128, Base64.decode(segments[0], Base64.NO_WRAP)),
            )
        }
        String(cipher.doFinal(Base64.decode(segments[1], Base64.NO_WRAP)), StandardCharsets.UTF_8)
    }.getOrNull()
}

/** Account-scoped private feature data; the same encrypted boundary as bootstrap. */
class SecureFeatureStore(context: Context) {
    private val preferences = context.getSharedPreferences("hris_mobile_features", Context.MODE_PRIVATE)
    private val cipher = KeystoreCipher()
    fun save(account: String, key: String, value: String) {
        check(preferences.edit().putString("$account:$key", cipher.encrypt(value)).commit())
    }
    fun load(account: String, key: String): String? {
        val storageKey = "$account:$key"
        val encoded = preferences.getString(storageKey, null) ?: return null
        return cipher.decrypt(encoded) ?: run {
            preferences.edit().remove(storageKey).commit()
            null
        }
    }
    fun remove(account: String, key: String) { preferences.edit().remove("$account:$key").commit() }
    fun clearAccount(account: String) {
        val prefix = "$account:"
        val editor = preferences.edit()
        preferences.all.keys.filter { it.startsWith(prefix) }.forEach(editor::remove)
        check(editor.commit())
    }
}

class SecureSessionStore(context: Context) : SessionCredentialStore {
    private val preferences = context.getSharedPreferences("hris_mobile_secure_session", Context.MODE_PRIVATE)
    private val cipher = KeystoreCipher()

    override fun save(pair: MobileTokenPair) {
        val encoded = JSONObject().apply {
            put("refresh_token", pair.refreshToken)
            put("device_session_id", pair.deviceSessionId)
            put("refresh_idle_expires_at", pair.refreshIdleExpiresAt)
            put("refresh_absolute_expires_at", pair.refreshAbsoluteExpiresAt)
        }.toString()
        check(preferences.edit().putString("credential", cipher.encrypt(encoded)).commit())
    }

    override fun load(): MobileTokenPair? {
        val encoded = preferences.getString("credential", null) ?: return null
        val json = cipher.decrypt(encoded)?.let { raw -> runCatching { JSONObject(raw) }.getOrNull() } ?: return clearAndNull()
        val refresh = json.optString("refresh_token")
        val session = json.optString("device_session_id")
        if (!refresh.startsWith("mr_") || !session.startsWith("ms_")) return clearAndNull()
        return MobileTokenPair(
            accessToken = "",
            refreshToken = refresh,
            accessExpiresAt = "",
            refreshIdleExpiresAt = json.optString("refresh_idle_expires_at"),
            refreshAbsoluteExpiresAt = json.optString("refresh_absolute_expires_at"),
            deviceSessionId = session,
        )
    }

    override fun clear() { preferences.edit().clear().apply() }

    private fun clearAndNull(): MobileTokenPair? {
        clear()
        return null
    }
}

class SecureBootstrapCache(context: Context) : BootstrapCache {
    private val preferences = context.getSharedPreferences("hris_mobile_bootstrap", Context.MODE_PRIVATE)
    private val cipher = KeystoreCipher()

    override fun save(snapshot: BootstrapSnapshot) {
        preferences.edit().putString("snapshot", cipher.encrypt(snapshot.rawJson)).apply()
    }

    override fun load(): BootstrapSnapshot? {
        val encoded = preferences.getString("snapshot", null) ?: return null
        val snapshot = cipher.decrypt(encoded)?.let(BootstrapSnapshotParser::fromJson)
        if (snapshot == null) clear()
        return snapshot
    }

    override fun clear() { preferences.edit().clear().apply() }
}

object BootstrapSnapshotParser {
    fun fromJson(rawJson: String): BootstrapSnapshot? = try {
        val json = JSONObject(rawJson)
        val identity = json.optJSONObject("identity") ?: JSONObject()
        val rolesArray = identity.optJSONArray("roles")
        val roles = buildList {
            if (rolesArray != null) {
                for (index in 0 until rolesArray.length()) {
                    val role = rolesArray.getString(index).trim()
                    if (role.isNotEmpty()) add(role)
                }
            }
        }
        val authorization = json.optJSONObject("authorization") ?: JSONObject()
        val capabilitiesObject = authorization.optJSONObject("capabilities") ?: JSONObject()
        val capabilities = linkedMapOf<String, CapabilityState>()
        val capabilityIterator = capabilitiesObject.keys()
        while (capabilityIterator.hasNext()) {
            val key = capabilityIterator.next()
            val node = capabilitiesObject.optJSONObject(key) ?: continue
            val reason = node.optString("reason", "").takeIf { it.isNotBlank() }
            capabilities[key] = CapabilityState(
                enabled = node.optBoolean("enabled", false),
                reason = reason,
                version = node.optInt("version", 1),
            )
        }
        BootstrapSnapshot(
            displayName = identity.optString("display_name", "Pengguna HRIS"),
            accountReference = identity.optString("user_id", ""),
            roles = roles,
            compatibilityStatus = json.optJSONObject("compatibility")?.optString("status", "UNKNOWN") ?: "UNKNOWN",
            compatibilityMessage = json.optJSONObject("compatibility")?.optString("message", "") ?: "",
            capabilities = capabilities,
            rawJson = rawJson,
            jobTitle = identity.optString("job_title", "").ifBlank { json.optJSONObject("assignment")?.optString("job_title", "") ?: "" },
        )
    } catch (_: JSONException) {
        null
    }
}
