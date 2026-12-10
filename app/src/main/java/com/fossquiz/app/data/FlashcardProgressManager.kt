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
    val isReversed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

object FlashcardProgressManager {
    private const val PREFS_NAME = "fossquiz_flashcard_progress"
    private const val KEY_LAST_STUDIED_SET = "last_studied_set_id"

    fun setLastStudiedSetId(context: Context, setId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LAST_STUDIED_SET, setId).apply()
    }

    fun getLastStudiedSetId(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_STUDIED_SET, null)
    }

    fun clearLastStudiedIfMatches(context: Context, setId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_STUDIED_SET, null) == setId) {
            prefs.edit().remove(KEY_LAST_STUDIED_SET).apply()
        }
    }

    fun saveProgress(
        context: Context,
        progress: FlashcardProgress,
        updateLastStudied: Boolean = true,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = JSONObject().apply {
            put("setId", progress.setId)
            put("index", progress.index)
            put("order", JSONArray(progress.order))
            put("flipped", progress.flipped)
            put("correctIds", JSONArray(progress.correctIds))
            put("incorrectIds", JSONArray(progress.incorrectIds))
            put("isReversed", progress.isReversed)
            put("updatedAt", progress.updatedAt)
        }
        prefs.edit().apply {
            putString("progress_${progress.setId}", json.toString())
            if (updateLastStudied) {
                putString(KEY_LAST_STUDIED_SET, progress.setId)
            }
            apply()
        }
    }

    fun loadProgress(context: Context, setId: String, availableCardIds: List<String>): FlashcardProgress? {
        if (availableCardIds.isEmpty()) return null
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("progress_$setId", null) ?: return null
        return try {
            val json = JSONObject(raw)
            val orderArr = json.getJSONArray("order")
            val rawOrder = (0 until orderArr.length()).map { orderArr.getString(it) }

            // Filter saved order & scores to cards that still exist in this session
            val availableSet = availableCardIds.toSet()
            val filteredOrder = rawOrder.filter { it in availableSet }.distinct()
            if (filteredOrder.isEmpty()) {
                clearProgress(context, setId)
                null
            } else {
                // Append any newly added cards so they aren't silently dropped
                val missingNew = availableCardIds.filter { it !in filteredOrder }
                val finalOrder = filteredOrder + missingNew

                val correctArr = json.optJSONArray("correctIds")
                val correctIds = if (correctArr != null) {
                    (0 until correctArr.length()).map { correctArr.getString(it) }
                        .filter { it in availableSet }
                        .toSet()
                } else {
                    emptySet()
                }

                val incorrectArr = json.optJSONArray("incorrectIds")
                val incorrectIds = if (incorrectArr != null) {
                    (0 until incorrectArr.length()).map { incorrectArr.getString(it) }
                        .filter { it in availableSet }
                        .toSet()
                } else {
                    emptySet()
                }

                val index = json.getInt("index").coerceIn(0, (finalOrder.size - 1).coerceAtLeast(0))
                val flipped = json.optBoolean("flipped", false)
                val isReversed = json.optBoolean("isReversed", false)
                val updatedAt = json.optLong("updatedAt", System.currentTimeMillis())

                FlashcardProgress(
                    setId = setId,
                    index = index,
                    order = finalOrder,
                    flipped = flipped,
                    correctIds = correctIds,
                    incorrectIds = incorrectIds,
                    isReversed = isReversed,
                    updatedAt = updatedAt,
                )
            }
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
