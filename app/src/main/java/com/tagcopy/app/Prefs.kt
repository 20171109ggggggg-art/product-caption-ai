package com.tagcopy.app

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "tagcopy_prefs")

/**
 * 所有 API Key 只存在使用者手機本地的 DataStore 裡，
 * 不會上傳到任何我們自己的伺服器（因為根本沒有伺服器，直接前端呼叫各家官方 API）。
 */
class Prefs(private val context: Context) {

    private fun keyFor(provider: AiProvider) = stringPreferencesKey("apikey_${provider.id}")
    private val selectedProviderKey = stringPreferencesKey("selected_provider")
    private val selectedStyleKey = stringPreferencesKey("selected_style")

    fun apiKeyFlow(provider: AiProvider): Flow<String> =
        context.dataStore.data.map { it[keyFor(provider)] ?: "" }

    suspend fun getApiKey(provider: AiProvider): String =
        context.dataStore.data.first()[keyFor(provider)] ?: ""

    suspend fun setApiKey(provider: AiProvider, value: String) {
        context.dataStore.edit { it[keyFor(provider)] = value }
    }

    val selectedProviderFlow: Flow<AiProvider> =
        context.dataStore.data.map { AiProvider.fromId(it[selectedProviderKey] ?: AiProvider.ANTHROPIC.id) }

    suspend fun setSelectedProvider(provider: AiProvider) {
        context.dataStore.edit { it[selectedProviderKey] = provider.id }
    }

    val selectedStyleFlow: Flow<CaptionStyle> =
        context.dataStore.data.map { CaptionStyle.fromLabel(it[selectedStyleKey] ?: CaptionStyle.SEED.label) }

    suspend fun setSelectedStyle(style: CaptionStyle) {
        context.dataStore.edit { it[selectedStyleKey] = style.label }
    }
}
