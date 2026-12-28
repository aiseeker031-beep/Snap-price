package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.models.AppSettings
import com.example.models.CurrencyOption
import com.example.models.ScanMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.snapPriceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "snapprice_settings"
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val SCAN_MODE = stringPreferencesKey("scan_mode")
        val AUTO_AI = booleanPreferencesKey("auto_ai_identification")
        val SHOPPING_PROXY_URL = stringPreferencesKey("shopping_proxy_url")
    }

    val settingsFlow: Flow<AppSettings> = context.snapPriceDataStore.data.map { prefs ->
        AppSettings(
            currency = CurrencyOption.fromCode(prefs[Keys.CURRENCY_CODE]),
            scanMode = ScanMode.fromId(prefs[Keys.SCAN_MODE]),
            autoAiIdentification = prefs[Keys.AUTO_AI] ?: true,
            shoppingProxyUrl = prefs[Keys.SHOPPING_PROXY_URL].orEmpty()
        )
    }

    suspend fun setCurrency(currency: CurrencyOption) {
        context.snapPriceDataStore.edit { it[Keys.CURRENCY_CODE] = currency.code }
    }

    suspend fun setScanMode(mode: ScanMode) {
        context.snapPriceDataStore.edit { it[Keys.SCAN_MODE] = mode.id }
    }

    suspend fun setAutoAiIdentification(enabled: Boolean) {
        context.snapPriceDataStore.edit { it[Keys.AUTO_AI] = enabled }
    }

    suspend fun setShoppingProxyUrl(url: String) {
        context.snapPriceDataStore.edit { it[Keys.SHOPPING_PROXY_URL] = url.trim() }
    }
}
