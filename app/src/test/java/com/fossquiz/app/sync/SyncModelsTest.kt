package com.fossquiz.app.sync

import com.fossquiz.app.data.CardEntity
import com.fossquiz.app.data.DailyStudyScope
import com.fossquiz.app.data.StudyScopeMode
import com.fossquiz.app.data.StudySetEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncModelsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `normalizeServerUrl adds scheme and strips trailing slash`() {
        assertEquals("http://192.168.1.10:3000", SyncSettingsManager.normalizeServerUrl("192.168.1.10:3000/"))
        assertEquals("https://quiz.example.com", SyncSettingsManager.normalizeServerUrl(" https://quiz.example.com/// "))
        assertEquals("", SyncSettingsManager.normalizeServerUrl("   "))
    }

    @Test
    fun `mergeBestMatch preserves fastest positive record`() {
        assertEquals(11200L, SyncManager.mergeBestMatch(15000L, 11200L))
        assertEquals(11200L, SyncManager.mergeBestMatch(11200L, 15000L))
        assertEquals(14500L, SyncManager.mergeBestMatch(0L, 14500L))
        assertEquals(14500L, SyncManager.mergeBestMatch(14500L, 0L))
        assertEquals(0L, SyncManager.mergeBestMatch(0L, 0L))
    }

    @Test
    fun `sync request and response round-trip matches server wire format`() {
        val set = StudySetEntity(
            id = "set-1",
            title = "Unit 1",
            description = "Basics",
            languageAName = "German",
            languageBName = "Spanish",
            createdAt = 1000L,
            updatedAt = 2000L,
            bestMatchMillis = 12300L,
        )
        val card = CardEntity(
            id = "card-1",
            setId = "set-1",
            languageA = "das Haus",
            languageB = "la casa",
            notes = "f.",
            position = 0,
            starred = true,
            updatedAt = 2000L,
        )
        val scope = DailyStudyScope(
            mode = StudyScopeMode.UP_TO_UNIT,
            studiedUpToSetId = "set-1",
            selectedSetIds = setOf("set-1"),
            includeStarterDeck = true,
            updatedAt = 2500L,
        )

        val req = SyncRequestDto(
            clientId = "android-test",
            deviceName = "Google Pixel 8",
            lastSyncAt = 0L,
            changes = SyncChangesDto(
                sets = listOf(StudySetDto.fromEntity(set)),
                cards = listOf(CardDto.fromEntity(card)),
                dailyStudyScope = DailyStudyScopeDto.fromDomain(scope),
                tombstones = listOf(TombstoneDto("card", "old-card", 1900L)),
            ),
        )

        val encoded = json.encodeToString(req)
        assertTrue(encoded.contains("\"clientId\":\"android-test\""))
        assertTrue(encoded.contains("\"deviceName\":\"Google Pixel 8\""))
        assertTrue(encoded.contains("\"studiedUpToSetId\":\"set-1\""))

        val decoded = json.decodeFromString<SyncRequestDto>(encoded)
        assertEquals("set-1", decoded.changes.sets.single().id)
        assertEquals("Google Pixel 8", decoded.deviceName)
        assertEquals(true, decoded.changes.cards.single().starred)
        assertEquals(StudyScopeMode.UP_TO_UNIT, decoded.changes.dailyStudyScope?.toDomain()?.mode)
        assertEquals("old-card", decoded.changes.tombstones.single().entityId)
    }

    @Test
    fun `SyncPairingUri parses valid fossquiz pair deep link and rejects invalid inputs`() {
        val link = "fossquiz://pair?url=https%3A%2F%2Fquiz.example.com%2F&token=fq_abc123"
        val parsed = SyncPairingUri.parse(link)
        assertEquals("https://quiz.example.com" to "fq_abc123", parsed)

        assertEquals(null, SyncPairingUri.parse("https://quiz.example.com"))
        assertEquals(null, SyncPairingUri.parse("fossquiz://pair?url=https://a.com"))
        assertEquals(null, SyncPairingUri.parse(""))
    }
}
