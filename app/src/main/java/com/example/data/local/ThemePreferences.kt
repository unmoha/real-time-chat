package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.connectlyPrefs by preferencesDataStore(name = "connectly_prefs")

class ThemePreferences(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color")
    private val autoDownloadMediaKey = booleanPreferencesKey("auto_download_media")
    private val messageNotificationsKey = booleanPreferencesKey("message_notifications")
    private val callNotificationsKey = booleanPreferencesKey("call_notifications")
    private val enterToSendKey = booleanPreferencesKey("enter_to_send")

    val themeMode: Flow<ThemeMode> = context.connectlyPrefs.data.map { prefs ->
        val raw = prefs[themeModeKey]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    val dynamicColor: Flow<Boolean> = context.connectlyPrefs.data.map { it[dynamicColorKey] ?: false }
    val autoDownloadMedia: Flow<Boolean> = context.connectlyPrefs.data.map { it[autoDownloadMediaKey] ?: true }
    val messageNotifications: Flow<Boolean> = context.connectlyPrefs.data.map { it[messageNotificationsKey] ?: true }
    val callNotifications: Flow<Boolean> = context.connectlyPrefs.data.map { it[callNotificationsKey] ?: true }
    val enterToSend: Flow<Boolean> = context.connectlyPrefs.data.map { it[enterToSendKey] ?: false }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.connectlyPrefs.edit { it[themeModeKey] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.connectlyPrefs.edit { it[dynamicColorKey] = enabled }
    }

    suspend fun setAutoDownloadMedia(enabled: Boolean) {
        context.connectlyPrefs.edit { it[autoDownloadMediaKey] = enabled }
    }

    suspend fun setMessageNotifications(enabled: Boolean) {
        context.connectlyPrefs.edit { it[messageNotificationsKey] = enabled }
    }

    suspend fun setCallNotifications(enabled: Boolean) {
        context.connectlyPrefs.edit { it[callNotificationsKey] = enabled }
    }

    suspend fun setEnterToSend(enabled: Boolean) {
        context.connectlyPrefs.edit { it[enterToSendKey] = enabled }
    }
}
