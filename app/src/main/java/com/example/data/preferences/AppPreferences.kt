package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "so_thu_chi_prefs")

class AppPreferences(private val context: Context) {
    companion object {
        private val KEY_HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        private val KEY_DAILY_SAFE_LIMIT = longPreferencesKey("daily_safe_limit")
        private val KEY_DAILY_BUDGET_REMAINING = longPreferencesKey("daily_budget_remaining")
        private val KEY_HAS_MONTHLY_BUDGET = booleanPreferencesKey("has_monthly_budget")
        private val KEY_LAST_AI_INSIGHT = stringPreferencesKey("last_ai_insight")
        private val KEY_DRIVE_LAST_SYNC_AT = longPreferencesKey("drive_last_sync_at")
        private val KEY_DRIVE_LAST_BACKUP_SIZE = longPreferencesKey("drive_last_backup_size")
        private val KEY_AUTO_DRIVE_SYNC = booleanPreferencesKey("auto_drive_sync")
        private val KEY_LOCAL_LAST_MODIFIED_AT = longPreferencesKey("local_last_modified_at")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")

        private const val WIDGET_PREFS = "widget_snapshot_prefs"
        private const val WIDGET_DAILY_LIMIT = "widget_daily_limit"
        private const val WIDGET_MONTH_SPENT = "widget_month_spent"
        private const val WIDGET_HAS_BUDGET = "widget_has_budget"

        private const val AUTH_PREFS = "auth_ui_prefs"
        private const val KEY_SIGN_IN_SKIPPED = "sign_in_skipped"
        private const val KEY_THEME_MODE_CACHE = "theme_mode_cache"
    }

    val hideBalances: Flow<Boolean> = context.dataStore.data.map { it[KEY_HIDE_BALANCES] ?: false }
    val lastAiInsight: Flow<String> = context.dataStore.data.map { it[KEY_LAST_AI_INSIGHT] ?: "" }
    val driveLastSyncAt: Flow<Long> = context.dataStore.data.map { it[KEY_DRIVE_LAST_SYNC_AT] ?: 0L }
    val driveLastBackupSize: Flow<Long> = context.dataStore.data.map { it[KEY_DRIVE_LAST_BACKUP_SIZE] ?: 0L }
    val autoDriveSync: Flow<Boolean> = context.dataStore.data.map { it[KEY_AUTO_DRIVE_SYNC] ?: false }
    val localLastModifiedAt: Flow<Long> = context.dataStore.data.map { it[KEY_LOCAL_LAST_MODIFIED_AT] ?: 0L }
    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        AppThemeMode.fromKey(prefs[KEY_THEME_MODE] ?: getCachedThemeMode().storageKey)
    }

    suspend fun setHideBalances(hide: Boolean) {
        context.dataStore.edit { it[KEY_HIDE_BALANCES] = hide }
    }

    suspend fun setLastAiInsight(insight: String) {
        context.dataStore.edit { it[KEY_LAST_AI_INSIGHT] = insight }
    }

    suspend fun setDriveBackupMeta(timestampMillis: Long, sizeBytes: Long) {
        context.dataStore.edit {
            it[KEY_DRIVE_LAST_SYNC_AT] = timestampMillis
            it[KEY_DRIVE_LAST_BACKUP_SIZE] = sizeBytes
        }
    }

    suspend fun setAutoDriveSync(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_DRIVE_SYNC] = enabled }
    }

    suspend fun markLocalModified(timestampMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { it[KEY_LOCAL_LAST_MODIFIED_AT] = timestampMillis }
    }

    fun getCachedThemeMode(): AppThemeMode {
        val key = context.getSharedPreferences(AUTH_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_THEME_MODE_CACHE, AppThemeMode.SYSTEM.storageKey)
        return AppThemeMode.fromKey(key)
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.getSharedPreferences(AUTH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE_CACHE, mode.storageKey)
            .apply()
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.storageKey }
    }

    fun isSignInSkipped(): Boolean {
        return context.getSharedPreferences(AUTH_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SIGN_IN_SKIPPED, false)
    }

    fun setSignInSkipped(skipped: Boolean) {
        context.getSharedPreferences(AUTH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SIGN_IN_SKIPPED, skipped)
            .apply()
    }

    fun saveWidgetSnapshot(dailyLimit: Long, monthSpent: Long, hasBudget: Boolean) {
        context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(WIDGET_DAILY_LIMIT, dailyLimit)
            .putLong(WIDGET_MONTH_SPENT, monthSpent)
            .putBoolean(WIDGET_HAS_BUDGET, hasBudget)
            .apply()
    }

    fun readWidgetSnapshot(): Triple<Long, Long, Boolean> {
        val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        return Triple(
            prefs.getLong(WIDGET_DAILY_LIMIT, 0L),
            prefs.getLong(WIDGET_MONTH_SPENT, 0L),
            prefs.getBoolean(WIDGET_HAS_BUDGET, false)
        )
    }
}
