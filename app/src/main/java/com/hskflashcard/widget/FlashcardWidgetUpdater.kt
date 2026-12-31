package com.hskflashcard.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Persists lightweight UI-only state for the Flashcard AppWidget in dedicated SharedPreferences
 * (isolated from BackupPayload and CourseProgress) and triggers explicit widget refreshes.
 */
object FlashcardWidgetUpdater {
    private const val PREFS_NAME = "widget_flashcard_prefs"
    private const val KEY_CURRENT_VOCAB_ID = "current_vocab_id"
    private const val KEY_IS_FLIPPED = "is_flipped"
    private const val KEY_ROTATION_OFFSET = "rotation_offset"

    fun readState(context: Context): WidgetUiPrefsState {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetUiPrefsState(
            currentVocabId = prefs.getString(KEY_CURRENT_VOCAB_ID, null)?.takeIf { it.isNotBlank() },
            isFlipped = prefs.getBoolean(KEY_IS_FLIPPED, false),
            rotationOffset = prefs.getInt(KEY_ROTATION_OFFSET, 0),
        )
    }

    fun writeState(context: Context, state: WidgetUiPrefsState) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (state.currentVocabId.isNullOrBlank()) {
                remove(KEY_CURRENT_VOCAB_ID)
            } else {
                putString(KEY_CURRENT_VOCAB_ID, state.currentVocabId)
            }
            putBoolean(KEY_IS_FLIPPED, state.isFlipped)
            putInt(KEY_ROTATION_OFFSET, state.rotationOffset)
            apply()
        }
    }

    fun requestUpdate(context: Context) {
        try {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext) ?: return
            val component = ComponentName(appContext, FlashcardWidgetProvider::class.java)
            val widgetIds = manager.getAppWidgetIds(component)
            if (widgetIds.isEmpty()) return

            val intent = Intent(appContext, FlashcardWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, widgetIds)
            }
            appContext.sendBroadcast(intent)
        } catch (_: Exception) {
            // Avoid crashing app mutations if widget host is unavailable.
        }
    }
}
