package com.fossquiz.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object StudyMistakesManager {
    private const val PREFS_NAME = "fossquiz_study_mistakes"

    fun recordRun(context: Context, setId: String, missedCardIds: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("runs_$setId", "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            val newRun = JSONObject().apply {
                put("timestamp", System.currentTimeMillis())
                put("missedCardIds", JSONArray(missedCardIds))
            }

            // Prepend new run and keep last 10
            val updated = JSONArray()
            updated.put(newRun)
            for (i in 0 until minOf(arr.length(), 9)) {
                updated.put(arr.getJSONObject(i))
            }

            prefs.edit().putString("runs_$setId", updated.toString()).apply()
        } catch (_: Exception) {
            val updated = JSONArray().apply {
                put(JSONObject().apply {
                    put("timestamp", System.currentTimeMillis())
                    put("missedCardIds", JSONArray(missedCardIds))
                })
            }
            prefs.edit().putString("runs_$setId", updated.toString()).apply()
        }
    }

    fun computeMistakesFromHistory(
        runs: List<Set<String>>,
        runCount: Int = 2,
        validCardIds: Set<String> = emptySet(),
    ): Set<String> {
        val limit = minOf(runs.size, runCount)
        val result = mutableSetOf<String>()
        for (i in 0 until limit) {
            for (id in runs[i]) {
                if (validCardIds.isEmpty() || id in validCardIds) {
                    result.add(id)
                }
            }
        }
        return result
    }

    fun getMistakesInLastRuns(
        context: Context,
        setId: String,
        runCount: Int = 2,
        validCardIds: Set<String> = emptySet(),
    ): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("runs_$setId", "[]") ?: "[]"
        val runs = mutableListOf<Set<String>>()

        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val runObj = arr.getJSONObject(i)
                val cardArr = runObj.optJSONArray("missedCardIds")
                val runMistakes = mutableSetOf<String>()
                if (cardArr != null) {
                    for (j in 0 until cardArr.length()) {
                        runMistakes.add(cardArr.getString(j))
                    }
                }
                runs.add(runMistakes)
            }
        } catch (_: Exception) {
        }

        val resultSet = computeMistakesFromHistory(runs, runCount, validCardIds).toMutableSet()

        // Also include cards currently marked wrong in the active in-progress session if any
        if (validCardIds.isNotEmpty()) {
            try {
                val inProgress = FlashcardProgressManager.loadProgress(context, setId, validCardIds.toList())
                if (inProgress != null && inProgress.incorrectIds.isNotEmpty()) {
                    for (id in inProgress.incorrectIds) {
                        if (id in validCardIds) {
                            resultSet.add(id)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        return resultSet
    }

    fun clearSet(context: Context, setId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("runs_$setId").apply()
    }
}
