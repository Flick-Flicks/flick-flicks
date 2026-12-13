package app.flickflicks.data

import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.firebase.messaging.FirebaseMessaging
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

internal class PushRegistration(
    private val services: FirebaseServices,
    private val preferences: SharedPreferences,
    private val isEmulator: Boolean,
) {
    private val changes = Mutex()
    private val currentEnabled = MutableStateFlow(false)
    val enabled = currentEnabled.asStateFlow()

    fun onSessionChanged(uid: String?) {
        currentEnabled.value = uid != null && isEnabled(uid)
    }

    suspend fun setEnabled(enabled: Boolean) = changes.withLock {
        val uid = checkNotNull(services.auth.currentUser).uid
        if (enabled) register(uid, deviceToken()) else unregister(uid)
        preferences.edit { putBoolean(enabledKey(uid), enabled) }
        enableTokenRefresh(enabled)
        onSessionChanged(services.auth.currentUser?.uid)
    }

    suspend fun sync(token: String?) = changes.withLock {
        val uid = services.auth.currentUser?.uid ?: return@withLock
        if (isEnabled(uid)) {
            register(uid, token ?: deviceToken())
            enableTokenRefresh(true)
        }
    }

    suspend fun beforeSignOut() = changes.withLock {
        services.auth.currentUser?.uid?.let { unregister(it) }
        enableTokenRefresh(false)
        services.auth.signOut()
    }

    fun forget(uid: String) {
        preferences.edit {
            remove(enabledKey(uid))
            remove(tokenKey(uid))
        }
        enableTokenRefresh(false)
        onSessionChanged(services.auth.currentUser?.uid)
    }

    private suspend fun register(uid: String, token: String) {
        val previousToken = preferences.getString(tokenKey(uid), null)
        if (previousToken != null && previousToken != token) unregister(uid)
        if (services.auth.currentUser?.uid != uid) return
        services.call("setPushDevice", mapOf("token" to token, "enabled" to true))
        preferences.edit { putString(tokenKey(uid), token) }
    }

    private suspend fun unregister(uid: String) {
        val token = preferences.getString(tokenKey(uid), null) ?: return
        services.call("setPushDevice", mapOf("token" to token, "enabled" to false))
        preferences.edit { remove(tokenKey(uid)) }
    }

    private suspend fun deviceToken(): String {
        if (!isEmulator) return FirebaseMessaging.getInstance().token.await()
        val stored = preferences.getString("emulatorToken", null)
        return stored ?: "emulated-device-${UUID.randomUUID()}".also {
            preferences.edit { putString("emulatorToken", it) }
        }
    }

    private fun enableTokenRefresh(enabled: Boolean) {
        if (!isEmulator) FirebaseMessaging.getInstance().isAutoInitEnabled = enabled
    }

    private fun isEnabled(uid: String): Boolean = preferences.getBoolean(enabledKey(uid), false)
    private fun enabledKey(uid: String): String = "enabled:$uid"
    private fun tokenKey(uid: String): String = "token:$uid"
}
