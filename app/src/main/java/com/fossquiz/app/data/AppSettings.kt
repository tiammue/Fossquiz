package com.fossquiz.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    ;

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class StudyScopeMode(val id: String) {
    /** Includes every unit in curriculum order up to and including [DailyStudyScope.studiedUpToSetId]. */
    UP_TO_UNIT("up_to_unit"),

    /** Includes only explicitly toggled unit IDs in [DailyStudyScope.selectedSetIds]. */
    CUSTOM_UNITS("custom_units"),
    ;

    companion object {
        fun fromId(id: String?): StudyScopeMode =
            entries.firstOrNull { it.id == id } ?: UP_TO_UNIT
    }
}

data class DailyStudyScope(
    val mode: StudyScopeMode = StudyScopeMode.UP_TO_UNIT,
    /** When null in UP_TO_UNIT mode, all available units are included. */
    val studiedUpToSetId: String? = null,
    val selectedSetIds: Set<String> = emptySet(),
    val includeStarterDeck: Boolean = true,
    val updatedAt: Long = 0L,
)

class AppSettings(appContext: Context) {
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        ThemeMode.fromId(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.id)),
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dailyStudyScope = MutableStateFlow(loadDailyStudyScope())
    val dailyStudyScope: StateFlow<DailyStudyScope> = _dailyStudyScope.asStateFlow()

    @Volatile
    var onScopeChanged: (() -> Unit)? = null

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.id).apply()
        _themeMode.value = mode
    }

    fun setStudiedUpToUnit(setId: String?) {
        updateDailyStudyScope {
            it.copy(
                mode = StudyScopeMode.UP_TO_UNIT,
                studiedUpToSetId = setId?.takeIf { id -> id.isNotBlank() },
            )
        }
    }

    fun setStudyScopeMode(mode: StudyScopeMode, seedCustomIds: Set<String>? = null) {
        updateDailyStudyScope { current ->
            val nextCustom = if (mode == StudyScopeMode.CUSTOM_UNITS && current.selectedSetIds.isEmpty() && seedCustomIds != null) {
                seedCustomIds
            } else {
                current.selectedSetIds
            }
            current.copy(mode = mode, selectedSetIds = nextCustom)
        }
    }

    fun toggleCustomUnit(setId: String, currentEffectiveIds: Set<String>) {
        updateDailyStudyScope { current ->
            val base = if (current.mode == StudyScopeMode.CUSTOM_UNITS) current.selectedSetIds else currentEffectiveIds
            val next = if (setId in base) base - setId else base + setId
            current.copy(
                mode = StudyScopeMode.CUSTOM_UNITS,
                selectedSetIds = next,
            )
        }
    }

    fun setIncludeStarterDeck(include: Boolean) {
        updateDailyStudyScope { it.copy(includeStarterDeck = include) }
    }

    fun applySyncedDailyStudyScope(remote: DailyStudyScope) {
        val current = _dailyStudyScope.value
        if (remote.updatedAt <= current.updatedAt) return
        prefs.edit()
            .putString(KEY_SCOPE_MODE, remote.mode.id)
            .putString(KEY_STUDIED_UP_TO_SET_ID, remote.studiedUpToSetId.orEmpty())
            .putStringSet(KEY_CUSTOM_UNIT_IDS, remote.selectedSetIds)
            .putBoolean(KEY_INCLUDE_STARTER_DECK, remote.includeStarterDeck)
            .putLong(KEY_SCOPE_UPDATED_AT, remote.updatedAt)
            .apply()
        _dailyStudyScope.value = remote
    }

    private fun updateDailyStudyScope(transform: (DailyStudyScope) -> DailyStudyScope) {
        val updated = transform(_dailyStudyScope.value).copy(updatedAt = System.currentTimeMillis())
        prefs.edit()
            .putString(KEY_SCOPE_MODE, updated.mode.id)
            .putString(KEY_STUDIED_UP_TO_SET_ID, updated.studiedUpToSetId.orEmpty())
            .putStringSet(KEY_CUSTOM_UNIT_IDS, updated.selectedSetIds)
            .putBoolean(KEY_INCLUDE_STARTER_DECK, updated.includeStarterDeck)
            .putLong(KEY_SCOPE_UPDATED_AT, updated.updatedAt)
            .apply()
        _dailyStudyScope.value = updated
        onScopeChanged?.invoke()
    }

    private fun loadDailyStudyScope(): DailyStudyScope {
        val mode = StudyScopeMode.fromId(prefs.getString(KEY_SCOPE_MODE, StudyScopeMode.UP_TO_UNIT.id))
        val upTo = prefs.getString(KEY_STUDIED_UP_TO_SET_ID, null)?.takeIf { it.isNotBlank() }
        val customIds = prefs.getStringSet(KEY_CUSTOM_UNIT_IDS, emptySet()).orEmpty().toSet()
        val includeStarter = prefs.getBoolean(KEY_INCLUDE_STARTER_DECK, true)
        val updatedAt = prefs.getLong(KEY_SCOPE_UPDATED_AT, 0L)
        return DailyStudyScope(
            mode = mode,
            studiedUpToSetId = upTo,
            selectedSetIds = customIds,
            includeStarterDeck = includeStarter,
            updatedAt = updatedAt,
        )
    }

    companion object {
        private const val PREFS_NAME = "fossquiz_app_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_SCOPE_MODE = "daily_scope_mode"
        private const val KEY_STUDIED_UP_TO_SET_ID = "daily_studied_up_to_set_id"
        private const val KEY_CUSTOM_UNIT_IDS = "daily_custom_unit_ids"
        private const val KEY_INCLUDE_STARTER_DECK = "daily_include_starter_deck"
        private const val KEY_SCOPE_UPDATED_AT = "daily_scope_updated_at"
    }
}
