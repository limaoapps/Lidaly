package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Escuro");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: LIGHT
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val defaultExecutionTerm: String = "2 dias úteis",
    val defaultWarranty: String = "90 dias",
    val quoteValidityDays: String = "15",
    val completionMessage: String = "Seu serviço foi concluído com sucesso. Obrigado pela confiança.",
    val publicQuoteBaseUrl: String = "https://gen-lang-client-0704550382.web.app/orcamento.html",
    val deletePassword: String = AppPreferences.DEFAULT_DELETE_PASSWORD,
    val whatsappShowMaterialPrices: Boolean = true,
    val whatsappShowTravelFee: Boolean = true,
    val whatsappShowLaborValue: Boolean = true,
    val hideMonetaryValues: Boolean = false,
    val lastOpenOsId: String? = null,
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val readNotificationIds: Set<String> = emptySet(),
    val autoDriveBackupEnabled: Boolean = true,
    val lastDriveBackupAtMillis: Long = 0L,
    val lastDriveBackupSizeBytes: Long = 0L,
    val lastDriveBackupFilesCount: Int = 0,
    val lastDriveBackupEmail: String = "",
    val lastCloudCleanupAtMillis: Long = 0L,
    val dismissedRestorePrompt: Boolean = false,
)

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings = AppSettings(
        themeMode = ThemeMode.fromRaw(prefs.getString(KEY_THEME, ThemeMode.LIGHT.name)),
        defaultExecutionTerm = prefs.getString(KEY_TERM, "2 dias úteis") ?: "2 dias úteis",
        defaultWarranty = prefs.getString(KEY_WARRANTY, "90 dias") ?: "90 dias",
        quoteValidityDays = prefs.getString(KEY_VALIDITY, "15") ?: "15",
        completionMessage = prefs.getString(
            KEY_COMPLETION_MSG,
            "Seu serviço foi concluído com sucesso. Obrigado pela confiança.",
        ) ?: "Seu serviço foi concluído com sucesso. Obrigado pela confiança.",
        publicQuoteBaseUrl = prefs.getString(
            KEY_PUBLIC_URL,
            "https://gen-lang-client-0704550382.web.app/orcamento.html",
        ) ?: "https://gen-lang-client-0704550382.web.app/orcamento.html",
        deletePassword = prefs.getString(KEY_DELETE_PASSWORD, DEFAULT_DELETE_PASSWORD)
            ?.takeIf { it.length == 4 && it.all(Char::isDigit) }
            ?: DEFAULT_DELETE_PASSWORD,
        whatsappShowMaterialPrices = prefs.getBoolean(KEY_WA_SHOW_MAT_PRICES, true),
        whatsappShowTravelFee = prefs.getBoolean(KEY_WA_SHOW_TRAVEL_FEE, true),
        whatsappShowLaborValue = prefs.getBoolean(KEY_WA_SHOW_LABOR_VALUE, true),
        hideMonetaryValues = prefs.getBoolean(KEY_HIDE_MONETARY_VALUES, false),
        lastOpenOsId = prefs.getString(KEY_LAST_OPEN_OS_ID, null)?.takeIf { it.isNotBlank() },
        appLockEnabled = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false),
        appLockPinHash = prefs.getString(KEY_APP_LOCK_PIN_HASH, "") ?: "",
        readNotificationIds = prefs.getStringSet(KEY_READ_NOTIFICATION_IDS, emptySet())?.toSet().orEmpty(),
        autoDriveBackupEnabled = prefs.getBoolean(KEY_AUTO_DRIVE_BACKUP, true),
        lastDriveBackupAtMillis = prefs.getLong(KEY_LAST_DRIVE_BACKUP_AT, 0L),
        lastDriveBackupSizeBytes = prefs.getLong(KEY_LAST_DRIVE_BACKUP_SIZE, 0L),
        lastDriveBackupFilesCount = prefs.getInt(KEY_LAST_DRIVE_BACKUP_FILES, 0),
        lastDriveBackupEmail = prefs.getString(KEY_LAST_DRIVE_BACKUP_EMAIL, "") ?: "",
        lastCloudCleanupAtMillis = prefs.getLong(KEY_LAST_CLOUD_CLEANUP_AT, 0L),
        dismissedRestorePrompt = prefs.getBoolean(KEY_DISMISSED_RESTORE_PROMPT, false),
    )

    fun save(updated: AppSettings) {
        val safePassword = updated.deletePassword
            .takeIf { it.length == 4 && it.all(Char::isDigit) }
            ?: DEFAULT_DELETE_PASSWORD
        val safePinHash = updated.appLockPinHash.trim()
        val safeLockEnabled = updated.appLockEnabled && safePinHash.isNotBlank()
        val normalized = updated.copy(
            deletePassword = safePassword,
            appLockPinHash = safePinHash,
            appLockEnabled = safeLockEnabled,
        )
        prefs.edit()
            .putString(KEY_THEME, normalized.themeMode.name)
            .putString(KEY_TERM, normalized.defaultExecutionTerm.trim())
            .putString(KEY_WARRANTY, normalized.defaultWarranty.trim())
            .putString(KEY_VALIDITY, normalized.quoteValidityDays.filter { it.isDigit() }.ifBlank { "15" })
            .putString(KEY_COMPLETION_MSG, normalized.completionMessage.trim())
            .putString(KEY_PUBLIC_URL, normalized.publicQuoteBaseUrl.trim())
            .putString(KEY_DELETE_PASSWORD, safePassword)
            .putBoolean(KEY_WA_SHOW_MAT_PRICES, normalized.whatsappShowMaterialPrices)
            .putBoolean(KEY_WA_SHOW_TRAVEL_FEE, normalized.whatsappShowTravelFee)
            .putBoolean(KEY_WA_SHOW_LABOR_VALUE, normalized.whatsappShowLaborValue)
            .putBoolean(KEY_HIDE_MONETARY_VALUES, normalized.hideMonetaryValues)
            .putString(KEY_LAST_OPEN_OS_ID, normalized.lastOpenOsId)
            .putBoolean(KEY_APP_LOCK_ENABLED, normalized.appLockEnabled)
            .putString(KEY_APP_LOCK_PIN_HASH, normalized.appLockPinHash)
            .putStringSet(KEY_READ_NOTIFICATION_IDS, HashSet(normalized.readNotificationIds))
            .putBoolean(KEY_AUTO_DRIVE_BACKUP, normalized.autoDriveBackupEnabled)
            .putLong(KEY_LAST_DRIVE_BACKUP_AT, normalized.lastDriveBackupAtMillis)
            .putLong(KEY_LAST_DRIVE_BACKUP_SIZE, normalized.lastDriveBackupSizeBytes)
            .putInt(KEY_LAST_DRIVE_BACKUP_FILES, normalized.lastDriveBackupFilesCount)
            .putString(KEY_LAST_DRIVE_BACKUP_EMAIL, normalized.lastDriveBackupEmail)
            .putLong(KEY_LAST_CLOUD_CLEANUP_AT, normalized.lastCloudCleanupAtMillis)
            .putBoolean(KEY_DISMISSED_RESTORE_PROMPT, normalized.dismissedRestorePrompt)
            .apply()
        _settings.value = normalized
    }

    fun setAppLockPin(pin: String, enabled: Boolean = true) {
        val hash = hashAppLockPin(pin)
        save(_settings.value.copy(appLockPinHash = hash, appLockEnabled = enabled && hash.isNotBlank()))
    }

    fun setAppLockEnabled(enabled: Boolean) {
        save(_settings.value.copy(appLockEnabled = enabled))
    }

    fun setLastOpenOsId(osId: String?) {
        val clean = osId?.takeIf { it.isNotBlank() }
        if (_settings.value.lastOpenOsId == clean) return
        prefs.edit().putString(KEY_LAST_OPEN_OS_ID, clean).apply()
        _settings.value = _settings.value.copy(lastOpenOsId = clean)
    }

    fun toggleHideMonetaryValues() {
        val next = !_settings.value.hideMonetaryValues
        prefs.edit().putBoolean(KEY_HIDE_MONETARY_VALUES, next).apply()
        _settings.value = _settings.value.copy(hideMonetaryValues = next)
    }

    fun markNotificationRead(id: String) {
        if (id.isBlank() || id in _settings.value.readNotificationIds) return
        val next = (_settings.value.readNotificationIds + id).toList().takeLast(300).toSet()
        prefs.edit().putStringSet(KEY_READ_NOTIFICATION_IDS, HashSet(next)).apply()
        _settings.value = _settings.value.copy(readNotificationIds = next)
    }

    fun markAllNotificationsRead(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val next = (_settings.value.readNotificationIds + ids).toList().takeLast(300).toSet()
        prefs.edit().putStringSet(KEY_READ_NOTIFICATION_IDS, HashSet(next)).apply()
        _settings.value = _settings.value.copy(readNotificationIds = next)
    }

    fun setAutoDriveBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_DRIVE_BACKUP, enabled).apply()
        _settings.value = _settings.value.copy(autoDriveBackupEnabled = enabled)
    }

    fun recordDriveBackupSuccess(
        timestampMillis: Long,
        sizeBytes: Long,
        filesCount: Int,
        email: String,
    ) {
        prefs.edit()
            .putLong(KEY_LAST_DRIVE_BACKUP_AT, timestampMillis)
            .putLong(KEY_LAST_DRIVE_BACKUP_SIZE, sizeBytes)
            .putInt(KEY_LAST_DRIVE_BACKUP_FILES, filesCount)
            .putString(KEY_LAST_DRIVE_BACKUP_EMAIL, email)
            .putBoolean(KEY_DISMISSED_RESTORE_PROMPT, true)
            .apply()
        _settings.value = _settings.value.copy(
            lastDriveBackupAtMillis = timestampMillis,
            lastDriveBackupSizeBytes = sizeBytes,
            lastDriveBackupFilesCount = filesCount,
            lastDriveBackupEmail = email,
            dismissedRestorePrompt = true,
        )
    }

    fun recordCloudCleanup(timestampMillis: Long) {
        prefs.edit().putLong(KEY_LAST_CLOUD_CLEANUP_AT, timestampMillis).apply()
        _settings.value = _settings.value.copy(lastCloudCleanupAtMillis = timestampMillis)
    }

    fun setDismissedRestorePrompt(dismissed: Boolean) {
        prefs.edit().putBoolean(KEY_DISMISSED_RESTORE_PROMPT, dismissed).apply()
        _settings.value = _settings.value.copy(dismissedRestorePrompt = dismissed)
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        _settings.value = AppSettings()
    }

    companion object {
        const val DEFAULT_DELETE_PASSWORD = "1234"
        private const val PREFS_NAME = "autonomo_pro_prefs"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_TERM = "default_term"
        private const val KEY_WARRANTY = "default_warranty"
        private const val KEY_VALIDITY = "quote_validity_days"
        private const val KEY_COMPLETION_MSG = "completion_message"
        private const val KEY_PUBLIC_URL = "public_quote_base_url"
        private const val KEY_DELETE_PASSWORD = "delete_password"
        private const val KEY_WA_SHOW_MAT_PRICES = "wa_show_material_prices"
        private const val KEY_WA_SHOW_TRAVEL_FEE = "wa_show_travel_fee"
        private const val KEY_WA_SHOW_LABOR_VALUE = "wa_show_labor_value"
        private const val KEY_HIDE_MONETARY_VALUES = "hide_monetary_values"
        private const val KEY_LAST_OPEN_OS_ID = "last_open_os_id"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_APP_LOCK_PIN_HASH = "app_lock_pin_hash"
        private const val KEY_READ_NOTIFICATION_IDS = "read_notification_ids"
        private const val KEY_AUTO_DRIVE_BACKUP = "auto_drive_backup_enabled"
        private const val KEY_LAST_DRIVE_BACKUP_AT = "last_drive_backup_at_millis"
        private const val KEY_LAST_DRIVE_BACKUP_SIZE = "last_drive_backup_size_bytes"
        private const val KEY_LAST_DRIVE_BACKUP_FILES = "last_drive_backup_files_count"
        private const val KEY_LAST_DRIVE_BACKUP_EMAIL = "last_drive_backup_email"
        private const val KEY_LAST_CLOUD_CLEANUP_AT = "last_cloud_cleanup_at_millis"
        private const val KEY_DISMISSED_RESTORE_PROMPT = "dismissed_restore_prompt"

        fun hashAppLockPin(pin: String): String {
            val clean = pin.trim()
            if (clean.length != 4 || !clean.all(Char::isDigit)) return ""
            return com.example.util.BrazilUtils.sha256Hex("app_lock:$clean")
        }
    }
}
