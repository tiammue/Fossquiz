package com.fossquiz.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class FlashcardProgress(
    val setId: String,
    val index: Int,
    val order: List<String>,
    val flipped: Boolean,
    val correctIds: Set<String>,
    val incorrectIds: Set<String>,
    val updatedAt: Long = System.currentTimeMillis(),
)

object FlashcardProgressManager {
    private const val PREFS_NAME = "fossquiz_flashcard_progress"

    fun saveProgress(context: Context, progress: FlashcardProgress) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = JSONObject().apply {
            put("setId", progress.setId)
            put("index", progress.index)
            put("order", JSONArray(progress.order))
            put("flipped", progress.flipped)
            put("correctIds", JSONArray(progress.correctIds))
            put("incorrectIds", JSONArray(progress.incorrectIds))
            put("updatedAt", progress.updatedAt)
        }
        prefs.edit().putString("progress_${progress.setId}", json.toString()).apply()
    }

    fun loadProgress(context: Context, setId: String, availableCardIds: List<String>): FlashcardProgress? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("progress_$setId", null) ?: return null
        return try {
            val json = JSONObject(raw)
            val orderArr = json.getJSONArray("order")
            val order = (0 until orderArr.length()).map { orderArr.getString(it) }

            // Validate that cards in saved order still exist
            val availableSet = availableCardIds.toSet()
            if (order.isEmpty() || !order.any { it in availableSet }) {
                clearProgress(context, setId)
                return null
            }

            val correctArr = json.getJSONArray("correctIds")
            val correctIds = (0 until correctArr.length()).map { correctArr.getString(it) }.toSet()

            val incorrectArr = json.getJSONArray("incorrectIds")
            val incorrectIds = (0 until incorrectArr.length()).map { incorrectArr.getString(it) }.toSet()

            val index = json.getInt("index").coerceIn(0, (order.size - 1).coerceAtLeast(0))
            val flipped = json.optBoolean("flipped", false)
            val updatedAt = json.optLong("updatedAt", System.currentTimeMillis())

            FlashcardProgress(
                setId = setId,
                index = index,
                order = order,
                flipped = flipped,
                correctIds = correctIds,
                incorrectIds = incorrectIds,
                updatedAt = updatedAt,
            )
        } catch (_: Exception) {
            clearProgress(context, setId)
            null
        }
    }

    fun clearProgress(context: Context, setId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("progress_$setId").apply()
    }
}
