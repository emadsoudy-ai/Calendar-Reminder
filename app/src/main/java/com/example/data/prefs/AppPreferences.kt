package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "remindflow_prefs")

enum class WhatsAppVariant(val packageName: String, val label: String) {
    STANDARD("com.whatsapp", "WhatsApp"),
    BUSINESS("com.whatsapp.w4b", "WhatsApp Business"),
}

data class UserPreferences(
    val defaultLeadMinutes: Int = 1440, // 24 hours
    val preferredCountryCode: String = "+1",
    val whatsAppVariant: WhatsAppVariant = WhatsAppVariant.STANDARD,
    val onlyGoogleCalendars: Boolean = true,
    val autoMatchContacts: Boolean = true,
    val syncRangeDays: Int = 30,
    val dynamicColorEnabled: Boolean = true,
    val selectedCalendarIds: Set<String> = emptySet(), // empty = all matching calendars
)

class AppPreferencesRepository(private val context: Context) {
    private object Keys {
        val DEFAULT_LEAD_MINUTES = intPreferencesKey("default_lead_minutes")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val WHATSAPP_VARIANT = stringPreferencesKey("whatsapp_variant")
        val ONLY_GOOGLE_CALENDARS = booleanPreferencesKey("only_google_calendars")
        val AUTO_MATCH_CONTACTS = booleanPreferencesKey("auto_match_contacts")
        val SYNC_RANGE_DAYS = intPreferencesKey("sync_range_days")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val SELECTED_CALENDARS = stringPreferencesKey("selected_calendars")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val rawVariant = prefs[Keys.WHATSAPP_VARIANT] ?: WhatsAppVariant.STANDARD.name
        val variant = runCatching { WhatsAppVariant.valueOf(rawVariant) }
            .getOrDefault(WhatsAppVariant.STANDARD)
        val rawCalendars = prefs[Keys.SELECTED_CALENDARS].orEmpty()
        val calSet = if (rawCalendars.isBlank()) emptySet() else rawCalendars.split(",").toSet()
        UserPreferences(
            defaultLeadMinutes = prefs[Keys.DEFAULT_LEAD_MINUTES] ?: 1440,
            preferredCountryCode = prefs[Keys.COUNTRY_CODE] ?: "+1",
            whatsAppVariant = variant,
            onlyGoogleCalendars = prefs[Keys.ONLY_GOOGLE_CALENDARS] ?: true,
            autoMatchContacts = prefs[Keys.AUTO_MATCH_CONTACTS] ?: true,
            syncRangeDays = prefs[Keys.SYNC_RANGE_DAYS] ?: 30,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: true,
            selectedCalendarIds = calSet,
        )
    }

    suspend fun setDefaultLeadMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_LEAD_MINUTES] = minutes }
    }

    suspend fun setCountryCode(code: String) {
        context.dataStore.edit { it[Keys.COUNTRY_CODE] = code.trim() }
    }

    suspend fun setWhatsAppVariant(variant: WhatsAppVariant) {
        context.dataStore.edit { it[Keys.WHATSAPP_VARIANT] = variant.name }
    }

    suspend fun setOnlyGoogleCalendars(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ONLY_GOOGLE_CALENDARS] = enabled }
    }

    suspend fun setAutoMatchContacts(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_MATCH_CONTACTS] = enabled }
    }

    suspend fun setSyncRangeDays(days: Int) {
        context.dataStore.edit { it[Keys.SYNC_RANGE_DAYS] = days }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun toggleCalendarSelection(calendarId: String, currentlyAllIds: Set<String>) {
        context.dataStore.edit { prefs ->
            val currentRaw = prefs[Keys.SELECTED_CALENDARS].orEmpty()
            val currentSet = if (currentRaw.isBlank()) currentlyAllIds.toMutableSet()
            else currentRaw.split(",").filter { it.isNotBlank() }.toMutableSet()

            if (currentSet.contains(calendarId)) {
                if (currentSet.size > 1) currentSet.remove(calendarId)
            } else {
                currentSet.add(calendarId)
            }
            prefs[Keys.SELECTED_CALENDARS] = if (currentSet == currentlyAllIds) "" else currentSet.joinToString(",")
        }
    }
}
