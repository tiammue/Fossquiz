package com.fossquiz.app.basics

import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.ImportedSet
import com.fossquiz.app.data.VocabCard

object BasicsRepository {

    fun topicsFor(from: BasicsLanguage, to: BasicsLanguage): List<BasicsTopic> {
        val safeTo = if (to == from) BasicsLanguage.entries.first { it != from } else to
        return BasicsVocabCatalog.topicsFor(from, safeTo) + GrammarCatalog.topicsFor(from, safeTo)
    }

    fun basicsTopics(from: BasicsLanguage, to: BasicsLanguage): List<BasicsTopic> =
        topicsFor(from, to).filter { it.section == BasicsSection.BASICS }

    fun grammarTopics(from: BasicsLanguage, to: BasicsLanguage): List<BasicsTopic> =
        topicsFor(from, to).filter { it.section == BasicsSection.GRAMMAR }

    fun topicById(topicId: String, from: BasicsLanguage, to: BasicsLanguage): BasicsTopic? {
        return topicsFor(from, to).firstOrNull { it.id == topicId }
    }

    fun cardsFor(
        topicId: String,
        from: BasicsLanguage,
        to: BasicsLanguage,
        subGroupId: String? = null,
    ): List<CardEntity> {
        val topic = topicById(topicId, from, to) ?: return emptyList()
        val setKey = "basics:$topicId:${from.code}:${to.code}"
        return topic.cardsForSubGroup(subGroupId).mapIndexed { index, item ->
            CardEntity(
                id = item.id,
                setId = setKey,
                languageA = item.languageA,
                languageB = item.languageB,
                notes = item.notes,
                position = index,
                starred = false,
            )
        }
    }

    fun toImportedSet(
        topic: BasicsTopic,
        from: BasicsLanguage,
        to: BasicsLanguage,
        subGroupId: String? = null,
    ): ImportedSet {
        val subLabel = subGroupId?.let { id -> topic.subGroups.firstOrNull { it.id == id }?.label }
        val title = buildString {
            append(topic.title)
            if (subLabel != null) append(" · $subLabel")
            append(" (${from.shortBadge} → ${to.shortBadge})")
        }
        val items = topic.cardsForSubGroup(subGroupId)
        return ImportedSet(
            title = title,
            description = topic.subtitle,
            languageAName = from.displayName,
            languageBName = to.displayName,
            cards = items.map { VocabCard(it.languageA, it.languageB, it.notes) },
        )
    }
}
