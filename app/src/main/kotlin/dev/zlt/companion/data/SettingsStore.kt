package dev.zlt.companion.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.zlt.companion.net.HostValidation
import dev.zlt.companion.net.RouterCredentials
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * What the user has told the app about their router.
 *
 * There is no config file and no hardcoded address: [DEFAULT_HOST] is only the
 * value the field starts out holding, and it is editable like any other.
 */
data class RouterSettings(
    val host: String = DEFAULT_HOST,
    val username: String = DEFAULT_USERNAME,
    val password: String = "",
    val pollSeconds: Int = DEFAULT_POLL_SECONDS,
    val demoMode: Boolean = false,
    val carrierAppName: String = DEFAULT_CARRIER_NAME,
    val carrierPackageName: String = DEFAULT_CARRIER_PACKAGE,
    val autoMatchCarrierApp: Boolean = true,
    val fallbackRouterAppName: String = DEFAULT_ROUTER_APP_NAME,
    val fallbackRouterPackageName: String = DEFAULT_ROUTER_APP_PACKAGE,
    val lowBatteryAlertEnabled: Boolean = true,
    val lowBatteryThreshold: Int = DEFAULT_LOW_BATTERY_THRESHOLD,
) {
    /**
     * Both an address we will talk to and a password to talk with — or demo
     * mode, which needs neither because it never leaves the process.
     */
    val isConfigured: Boolean
        get() = demoMode || (HostValidation.isValid(host) && password.isNotEmpty())

    fun credentials(): RouterCredentials =
        RouterCredentials(host = host, username = username, password = password)

    companion object {
        /** The usual gateway for this hardware. A starting point, not a constraint. */
        const val DEFAULT_HOST = "192.168.0.1"
        const val DEFAULT_USERNAME = "admin"
        const val DEFAULT_PASSWORD = "godisevil666"
        const val DEFAULT_POLL_SECONDS = 5
        const val DEFAULT_CARRIER_NAME = "Skitto"
        const val DEFAULT_CARRIER_PACKAGE = "com.skitto"
        const val DEFAULT_ROUTER_APP_NAME = "TP-Link Tether"
        const val DEFAULT_ROUTER_APP_PACKAGE = "com.tplink.tether"
        const val DEFAULT_LOW_BATTERY_THRESHOLD = 20

        val POLL_CHOICES = listOf(3, 5, 10, 30)
        val LOW_BATTERY_THRESHOLD_CHOICES = listOf(10, 15, 20, 25, 30)
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "router")

class SettingsStore(context: Context) {

    private val store = context.applicationContext.dataStore

    val settings: Flow<RouterSettings> = store.data.map { prefs ->
        val savedPass = SecretCipher.open(prefs[KEY_PASSWORD].orEmpty())
        RouterSettings(
            host = prefs[KEY_HOST] ?: RouterSettings.DEFAULT_HOST,
            username = prefs[KEY_USERNAME] ?: RouterSettings.DEFAULT_USERNAME,
            // Stored sealed; an unrecoverable value reads back empty, which
            // falls back to the default device password.
            password = if (savedPass.isNotEmpty()) savedPass else RouterSettings.DEFAULT_PASSWORD,
            pollSeconds = prefs[KEY_POLL_SECONDS] ?: RouterSettings.DEFAULT_POLL_SECONDS,
            demoMode = prefs[KEY_DEMO_MODE] ?: false,
            carrierAppName = prefs[KEY_CARRIER_APP_NAME] ?: RouterSettings.DEFAULT_CARRIER_NAME,
            carrierPackageName = prefs[KEY_CARRIER_PACKAGE_NAME] ?: RouterSettings.DEFAULT_CARRIER_PACKAGE,
            autoMatchCarrierApp = prefs[KEY_AUTO_MATCH_CARRIER] ?: true,
            fallbackRouterAppName = prefs[KEY_FALLBACK_ROUTER_APP_NAME] ?: RouterSettings.DEFAULT_ROUTER_APP_NAME,
            fallbackRouterPackageName = prefs[KEY_FALLBACK_ROUTER_PACKAGE_NAME] ?: RouterSettings.DEFAULT_ROUTER_APP_PACKAGE,
            lowBatteryAlertEnabled = prefs[KEY_LOW_BATTERY_ALERT_ENABLED] ?: true,
            lowBatteryThreshold = (prefs[KEY_LOW_BATTERY_THRESHOLD] ?: RouterSettings.DEFAULT_LOW_BATTERY_THRESHOLD)
                .coerceIn(5, 50),
        )
    }

    suspend fun current(): RouterSettings = settings.first()

    suspend fun save(host: String, username: String, password: String) {
        val cleanHost = HostValidation.normalize(host)
        val cleanUsername = username.trim().ifEmpty { RouterSettings.DEFAULT_USERNAME }
        store.edit { prefs ->
            prefs[KEY_HOST] = cleanHost
            prefs[KEY_USERNAME] = cleanUsername
            prefs[KEY_PASSWORD] = SecretCipher.seal(password)
        }
    }

    suspend fun setCarrierApp(name: String, packageName: String, autoMatch: Boolean = false) {
        store.edit { prefs ->
            prefs[KEY_CARRIER_APP_NAME] = name.trim().ifEmpty { RouterSettings.DEFAULT_CARRIER_NAME }
            prefs[KEY_CARRIER_PACKAGE_NAME] = packageName.trim().ifEmpty { RouterSettings.DEFAULT_CARRIER_PACKAGE }
            prefs[KEY_AUTO_MATCH_CARRIER] = autoMatch
        }
    }

    suspend fun setFallbackRouterApp(name: String, packageName: String) {
        store.edit { prefs ->
            prefs[KEY_FALLBACK_ROUTER_APP_NAME] = name.trim().ifEmpty { RouterSettings.DEFAULT_ROUTER_APP_NAME }
            prefs[KEY_FALLBACK_ROUTER_PACKAGE_NAME] = packageName.trim().ifEmpty { RouterSettings.DEFAULT_ROUTER_APP_PACKAGE }
        }
    }

    suspend fun setPollSeconds(seconds: Int) {
        store.edit { prefs -> prefs[KEY_POLL_SECONDS] = seconds }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        store.edit { prefs -> prefs[KEY_DEMO_MODE] = enabled }
    }

    suspend fun setLowBatteryAlert(enabled: Boolean, threshold: Int) {
        val clamped = threshold.coerceIn(5, 50)
        store.edit { prefs ->
            prefs[KEY_LOW_BATTERY_ALERT_ENABLED] = enabled
            prefs[KEY_LOW_BATTERY_THRESHOLD] = clamped
            if (!enabled) {
                prefs[KEY_LOW_BATTERY_NOTIFIED] = false
            }
        }
    }

    suspend fun isLowBatteryNotified(): Boolean =
        store.data.first()[KEY_LOW_BATTERY_NOTIFIED] ?: false

    suspend fun setLowBatteryNotified(notified: Boolean) {
        store.edit { prefs -> prefs[KEY_LOW_BATTERY_NOTIFIED] = notified }
    }

    private companion object {
        val KEY_HOST = stringPreferencesKey("host")
        val KEY_USERNAME = stringPreferencesKey("username")
        val KEY_PASSWORD = stringPreferencesKey("password_sealed")
        val KEY_POLL_SECONDS = intPreferencesKey("poll_seconds")
        val KEY_DEMO_MODE = booleanPreferencesKey("demo_mode")
        val KEY_CARRIER_APP_NAME = stringPreferencesKey("carrier_app_name")
        val KEY_CARRIER_PACKAGE_NAME = stringPreferencesKey("carrier_package_name")
        val KEY_AUTO_MATCH_CARRIER = booleanPreferencesKey("auto_match_carrier")
        val KEY_FALLBACK_ROUTER_APP_NAME = stringPreferencesKey("fallback_router_app_name")
        val KEY_FALLBACK_ROUTER_PACKAGE_NAME = stringPreferencesKey("fallback_router_package_name")
        val KEY_LOW_BATTERY_ALERT_ENABLED = booleanPreferencesKey("low_battery_alert_enabled")
        val KEY_LOW_BATTERY_THRESHOLD = intPreferencesKey("low_battery_threshold")
        val KEY_LOW_BATTERY_NOTIFIED = booleanPreferencesKey("low_battery_notified")
    }
}
