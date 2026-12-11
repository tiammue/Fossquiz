package com.fossquiz.app.basics

import android.content.Context

enum class BasicsLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val shortBadge: String,
) {
    GERMAN("de", "German", "Deutsch", "DE"),
    SPANISH("es", "Spanish", "Español", "ES"),
    ENGLISH("en", "English", "English", "EN"),
    FRENCH("fr", "French", "Français", "FR"),
    ITALIAN("it", "Italian", "Italiano", "IT"),
    PORTUGUESE("pt", "Portuguese", "Português", "PT"),
    ;

    companion object {
        fun fromCode(code: String?): BasicsLanguage {
            if (code.isNullOrBlank()) return SPANISH
            return entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: SPANISH
        }
    }
}

enum class BasicsSection {
    BASICS,
    GRAMMAR,
}

enum class BasicsIcon {
    PALETTE,
    NUMBERS,
    PERSON,
    CALENDAR,
    HELP,
    SCHEDULE,
    SPELLCHECK,
    ARTICLE,
    LINK,
    COMPARE,
}

data class BasicsSubGroup(
    val id: String,
    val label: String,
)

data class GrammarRule(
    val title: String,
    val summary: String,
    val examples: List<Pair<String, String>> = emptyList(),
    val tableHeader: List<String> = emptyList(),
    val tableRows: List<List<String>> = emptyList(),
)

data class BasicsCardItem(
    val id: String,
    val languageA: String,
    val languageB: String,
    val notes: String = "",
    val subGroupId: String? = null,
    val colorHex: Long? = null,
)

data class BasicsTopic(
    val id: String,
    val section: BasicsSection,
    val title: String,
    val subtitle: String,
    val icon: BasicsIcon,
    val subGroups: List<BasicsSubGroup> = emptyList(),
    val rules: List<GrammarRule> = emptyList(),
    val cards: List<BasicsCardItem>,
) {
    fun cardsForSubGroup(subGroupId: String?): List<BasicsCardItem> {
        if (subGroupId.isNullOrBlank()) return cards
        val filtered = cards.filter { it.subGroupId == subGroupId }
        return filtered.ifEmpty { cards }
    }
}

object BasicsPairPrefs {
    private const val PREFS_NAME = "fossquiz_basics"
    private const val KEY_FROM = "from_lang"
    private const val KEY_TO = "to_lang"

    fun loadPair(context: Context): Pair<BasicsLanguage, BasicsLanguage> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val from = BasicsLanguage.fromCode(prefs.getString(KEY_FROM, BasicsLanguage.GERMAN.code))
        val rawTo = BasicsLanguage.fromCode(prefs.getString(KEY_TO, BasicsLanguage.SPANISH.code))
        val to = if (rawTo == from) {
            BasicsLanguage.entries.first { it != from }
        } else {
            rawTo
        }
        return from to to
    }

    fun savePair(context: Context, from: BasicsLanguage, to: BasicsLanguage) {
        val safeTo = if (to == from) BasicsLanguage.entries.first { it != from } else to
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FROM, from.code)
            .putString(KEY_TO, safeTo.code)
            .apply()
    }
}
