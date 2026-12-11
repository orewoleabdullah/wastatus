package com.abdullah.wastatus.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.abdullah.wastatus.data.model.WhatsAppAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wa_status_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SELECTED_ACCOUNT = stringPreferencesKey("selected_account")
        val WHATSAPP_URI = stringPreferencesKey("whatsapp_tree_uri")
        val BUSINESS_URI = stringPreferencesKey("business_tree_uri")
    }

    val selectedAccountFlow: Flow<WhatsAppAccount> = context.dataStore.data.map { prefs ->
        val accountName = prefs[Keys.SELECTED_ACCOUNT]
        WhatsAppAccount.fromName(accountName)
    }

    suspend fun setSelectedAccount(account: WhatsAppAccount) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_ACCOUNT] = account.name
        }
    }

    fun getTreeUriFlow(account: WhatsAppAccount): Flow<String?> {
        val key = when (account) {
            WhatsAppAccount.WHATSAPP -> Keys.WHATSAPP_URI
            WhatsAppAccount.BUSINESS -> Keys.BUSINESS_URI
        }
        return context.dataStore.data.map { prefs -> prefs[key] }
    }

    suspend fun saveTreeUri(account: WhatsAppAccount, uriString: String) {
        val key = when (account) {
            WhatsAppAccount.WHATSAPP -> Keys.WHATSAPP_URI
            WhatsAppAccount.BUSINESS -> Keys.BUSINESS_URI
        }
        context.dataStore.edit { prefs ->
            prefs[key] = uriString
        }
    }

    suspend fun clearTreeUri(account: WhatsAppAccount) {
        val key = when (account) {
            WhatsAppAccount.WHATSAPP -> Keys.WHATSAPP_URI
            WhatsAppAccount.BUSINESS -> Keys.BUSINESS_URI
        }
        context.dataStore.edit { prefs ->
            prefs.remove(key)
        }
    }
}
