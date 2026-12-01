package com.hzedu.recruit.data

import android.content.Context
import com.hzedu.recruit.BuildConfig

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var reminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDER, true)
        set(value) = prefs.edit().putBoolean(KEY_REMINDER, value).apply()

    var hour: Int
        get() = prefs.getInt(KEY_HOUR, 8)
        set(value) = prefs.edit().putInt(KEY_HOUR, value).apply()

    var minute: Int
        get() = prefs.getInt(KEY_MINUTE, 0)
        set(value) = prefs.edit().putInt(KEY_MINUTE, value).apply()

    var onlyWhenNew: Boolean
        get() = prefs.getBoolean(KEY_ONLY_NEW, false)
        set(value) = prefs.edit().putBoolean(KEY_ONLY_NEW, value).apply()

    var districts: Set<String>
        get() = prefs.getStringSet(KEY_DISTRICTS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_DISTRICTS, HashSet(value)).apply()

    var subjects: Set<String>
        get() = prefs.getStringSet(KEY_SUBJECTS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_SUBJECTS, HashSet(value)).apply()

    var lastDigestAt: Long
        get() = prefs.getLong(KEY_DIGEST_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_DIGEST_AT, value).apply()

    var lastSyncAt: Long
        get() = prefs.getLong(KEY_SYNC_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_SYNC_AT, value).apply()

    var homeAddress: String
        get() = prefs.getString(KEY_HOME, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_HOME, value).apply()

    fun homeGeo(): Geo? {
        val lat = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
        val lng = prefs.getString(KEY_LNG, null)?.toDoubleOrNull() ?: return null
        return Geo(lat, lng)
    }

    fun saveHome(address: String, geo: Geo) {
        prefs.edit()
            .putString(KEY_HOME, address)
            .putString(KEY_LAT, geo.lat.toString())
            .putString(KEY_LNG, geo.lng.toString())
            .apply()
    }

    fun clearHome() {
        prefs.edit().remove(KEY_HOME).remove(KEY_LAT).remove(KEY_LNG).apply()
    }

    var llmEnabled: Boolean
        get() = if (prefs.contains(KEY_LLM)) {
            prefs.getBoolean(KEY_LLM, false)
        } else {
            BuildConfig.LLM_API_KEY.isNotBlank()
        }
        set(value) = prefs.edit().putBoolean(KEY_LLM, value).apply()

    var llmApiKey: String
        get() = if (prefs.contains(KEY_LLM_KEY)) {
            prefs.getString(KEY_LLM_KEY, "").orEmpty()
        } else {
            BuildConfig.LLM_API_KEY
        }
        set(value) = prefs.edit().putString(KEY_LLM_KEY, value.trim()).apply()

    var llmModel: String
        get() = prefs.getString(KEY_LLM_MODEL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_LLM_MODEL, value.trim()).apply()

    var llmBaseUrl: String
        get() = prefs.getString(KEY_LLM_URL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_LLM_URL, value.trim()).apply()

    var searchHistory: List<String>
        get() = prefs.getString(KEY_SEARCH, "").orEmpty().split('\n').filter { it.isNotBlank() }
        set(value) = prefs.edit().putString(KEY_SEARCH, value.take(12).joinToString("\n")).apply()

    fun rememberSearch(term: String) {
        val clean = term.trim()
        if (clean.isEmpty()) return
        searchHistory = listOf(clean) + searchHistory.filterNot { it == clean }
    }

    fun forgetSearch(term: String) {
        searchHistory = searchHistory.filterNot { it == term }
    }

    fun clearSearchHistory() {
        prefs.edit().remove(KEY_SEARCH).apply()
    }

    var favoriteUrls: List<String>
        get() = prefs.getString(KEY_FAVORITES, "").orEmpty()
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
        set(value) {
            val clean = value.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            prefs.edit().putString(KEY_FAVORITES, clean.joinToString("\n")).apply()
        }

    fun llmConfig(): LlmConfig = LlmConfig(
        enabled = llmEnabled && llmApiKey.isNotBlank(),
        apiKey = llmApiKey,
        model = llmModel.ifBlank { LlmConfig.DEFAULT_MODEL },
        baseUrl = llmBaseUrl.ifBlank { LlmConfig.DEFAULT_BASE_URL },
    )

    private companion object {
        const val FILE = "hz_teacher"
        const val KEY_REMINDER = "reminder"
        const val KEY_HOUR = "hour"
        const val KEY_MINUTE = "minute"
        const val KEY_ONLY_NEW = "only_new"
        const val KEY_DISTRICTS = "districts"
        const val KEY_SUBJECTS = "subjects"
        const val KEY_DIGEST_AT = "digest_at"
        const val KEY_SYNC_AT = "sync_at"
        const val KEY_HOME = "home_address"
        const val KEY_LAT = "home_lat"
        const val KEY_LNG = "home_lng"
        const val KEY_LLM = "llm_enabled"
        const val KEY_LLM_KEY = "llm_api_key"
        const val KEY_LLM_MODEL = "llm_model"
        const val KEY_LLM_URL = "llm_base_url"
        const val KEY_SEARCH = "search_history"
        const val KEY_FAVORITES = "favorite_urls"
    }
}
