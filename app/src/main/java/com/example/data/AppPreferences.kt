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
    )

    fun save(updated: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME, updated.themeMode.name)
            .putString(KEY_TERM, updated.defaultExecutionTerm.trim())
            .putString(KEY_WARRANTY, updated.defaultWarranty.trim())
            .putString(KEY_VALIDITY, updated.quoteValidityDays.filter { it.isDigit() }.ifBlank { "15" })
            .putString(KEY_COMPLETION_MSG, updated.completionMessage.trim())
            .putString(KEY_PUBLIC_URL, updated.publicQuoteBaseUrl.trim())
            .apply()
        _settings.value = updated
    }

    companion object {
        private const val PREFS_NAME = "autonomo_pro_prefs"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_TERM = "default_term"
        private const val KEY_WARRANTY = "default_warranty"
        private const val KEY_VALIDITY = "quote_validity_days"
        private const val KEY_COMPLETION_MSG = "completion_message"
        private const val KEY_PUBLIC_URL = "public_quote_base_url"
    }
}
