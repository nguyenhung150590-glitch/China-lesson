package com.hskflashcard.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.hskflashcard.HskFlashcardApplication
import com.hskflashcard.MainActivity
import com.hskflashcard.R
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseLevelCatalog
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.repository.CourseRepository
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FlashcardWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == ACTION_FLIP || action == ACTION_MARK_GOOD || action == ACTION_NEXT) {
            val extraVocabId = intent.getStringExtra(EXTRA_VOCAB_ID)
            handleAsync(context) { appContext ->
                processAction(
                    context = appContext,
                    action = action,
                    extraVocabId = extraVocabId,
                    explicitWidgetIds = null,
                )
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val idsCopy = appWidgetIds.copyOf()
        handleAsync(context) { appContext ->
            processAction(
                context = appContext,
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE,
                extraVocabId = null,
                explicitWidgetIds = idsCopy,
            )
        }
    }

    private fun handleAsync(
        context: Context,
        block: suspend (Context) -> Unit,
    ) {
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                actionMutex.withLock {
                    block(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun processAction(
        context: Context,
        action: String,
        extraVocabId: String?,
        explicitWidgetIds: IntArray?,
    ) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val component = ComponentName(context, FlashcardWidgetProvider::class.java)
        val widgetIds = explicitWidgetIds?.takeIf { it.isNotEmpty() }
            ?: manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return

        // Always reuse the singleton CourseRepository from HskFlashcardApplication.container
        // to avoid creating a second DataStore instance for the same preferences file.
        val repository = (context as? HskFlashcardApplication)?.container?.courseRepository
        if (repository == null) {
            renderEmptyWidget(context, manager, widgetIds)
            return
        }

        val todayEpochDay = LocalDate.now().toEpochDay()
        val coursesByLevelId = loadAvailableCoursesByLevelId(repository)
        val selectedLevelId = repository.selectedLevelId.first()
        val previousPrefs = FlashcardWidgetUpdater.readState(context)

        val displayState = when (action) {
            ACTION_FLIP -> {
                val progress = repository.progress.first()
                FlashcardWidgetLogic.applyFlip(
                    coursesByLevelId = coursesByLevelId,
                    selectedLevelId = selectedLevelId,
                    progress = progress,
                    todayEpochDay = todayEpochDay,
                    prefsState = previousPrefs,
                )
            }

            ACTION_NEXT -> {
                val progress = repository.progress.first()
                FlashcardWidgetLogic.applyNext(
                    coursesByLevelId = coursesByLevelId,
                    selectedLevelId = selectedLevelId,
                    progress = progress,
                    todayEpochDay = todayEpochDay,
                    prefsState = previousPrefs,
                )
            }

            ACTION_MARK_GOOD -> {
                val currentProgress = repository.progress.first()
                val currentDisplay = FlashcardWidgetLogic.resolveDisplayState(
                    coursesByLevelId = coursesByLevelId,
                    selectedLevelId = selectedLevelId,
                    progress = currentProgress,
                    todayEpochDay = todayEpochDay,
                    prefsState = previousPrefs,
                )
                val targetVocabId = extraVocabId?.takeIf { it.isNotBlank() } ?: currentDisplay.word?.id
                if (!targetVocabId.isNullOrBlank()) {
                    repository.recordSrsReview(targetVocabId, SrsRating.GOOD)
                    val updatedProgress = repository.progress.first()
                    FlashcardWidgetLogic.applyAfterMarkGood(
                        markedVocabId = targetVocabId,
                        coursesByLevelId = coursesByLevelId,
                        selectedLevelId = selectedLevelId,
                        updatedProgress = updatedProgress,
                        todayEpochDay = todayEpochDay,
                        previousPrefsState = previousPrefs,
                    )
                } else {
                    currentDisplay
                }
            }

            else -> {
                val progress = repository.progress.first()
                FlashcardWidgetLogic.resolveDisplayState(
                    coursesByLevelId = coursesByLevelId,
                    selectedLevelId = selectedLevelId,
                    progress = progress,
                    todayEpochDay = todayEpochDay,
                    prefsState = previousPrefs,
                )
            }
        }

        if (displayState.persistedState != previousPrefs) {
            FlashcardWidgetUpdater.writeState(context, displayState.persistedState)
        }

        val views = buildRemoteViews(context, displayState)
        widgetIds.forEach { widgetId ->
            manager.updateAppWidget(widgetId, views)
        }
    }

    private suspend fun loadAvailableCoursesByLevelId(
        repository: CourseRepository,
    ): Map<String, CourseData> {
        val result = mutableMapOf<String, CourseData>()
        CourseLevelCatalog.supportedLevels.forEach { level ->
            repository.getCourse(level.id)?.let { course ->
                result[level.id] = course
            }
        }
        return result
    }

    private fun renderEmptyWidget(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
    ) {
        val emptyState = WidgetCardDisplayState(
            word = null,
            isFlipped = false,
            sourceKind = WidgetDeckKind.EMPTY,
            sourceLabel = "",
            streakDays = 0,
            cardIndex = 0,
            totalInDeck = 0,
            persistedState = WidgetUiPrefsState(),
        )
        val views = buildRemoteViews(context, emptyState)
        widgetIds.forEach { widgetId ->
            manager.updateAppWidget(widgetId, views)
        }
    }

    private fun buildRemoteViews(
        context: Context,
        state: WidgetCardDisplayState,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_flashcard)

        // Header opens MainActivity.
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_header, openAppPendingIntent)
        views.setTextViewText(R.id.widget_streak_text, "\uD83D\uDD25 ${state.streakDays} ngày")

        val word = state.word
        if (word == null) {
            views.setViewVisibility(R.id.widget_source_badge, View.GONE)
            views.setViewVisibility(R.id.widget_front_container, View.GONE)
            views.setViewVisibility(R.id.widget_back_container, View.GONE)
            views.setViewVisibility(R.id.widget_empty_container, View.VISIBLE)
            views.setViewVisibility(R.id.widget_actions_row, View.GONE)
            views.setOnClickPendingIntent(R.id.widget_card_body, openAppPendingIntent)
            return views
        }

        views.setViewVisibility(R.id.widget_source_badge, View.VISIBLE)
        views.setTextViewText(R.id.widget_source_badge, state.sourceLabel)
        views.setViewVisibility(R.id.widget_empty_container, View.GONE)
        views.setViewVisibility(R.id.widget_actions_row, View.VISIBLE)

        if (state.isFlipped) {
            views.setViewVisibility(R.id.widget_front_container, View.GONE)
            views.setViewVisibility(R.id.widget_back_container, View.VISIBLE)
            views.setTextViewText(R.id.widget_back_hanzi_pinyin, "${word.hanzi} · ${word.pinyin}")
            if (!word.hanViet.isNullOrBlank()) {
                views.setViewVisibility(R.id.widget_back_hanviet, View.VISIBLE)
                views.setTextViewText(R.id.widget_back_hanviet, "Hán Việt: ${word.hanViet}")
            } else {
                views.setViewVisibility(R.id.widget_back_hanviet, View.GONE)
            }
            views.setTextViewText(R.id.widget_back_meaning, word.meaningVi)
        } else {
            views.setViewVisibility(R.id.widget_front_container, View.VISIBLE)
            views.setViewVisibility(R.id.widget_back_container, View.GONE)
            views.setTextViewText(R.id.widget_front_hanzi, word.hanzi)
        }

        val flipPendingIntent = createActionPendingIntent(
            context = context,
            action = ACTION_FLIP,
            requestCode = REQUEST_CODE_FLIP,
            vocabId = word.id,
        )
        val markGoodPendingIntent = createActionPendingIntent(
            context = context,
            action = ACTION_MARK_GOOD,
            requestCode = REQUEST_CODE_MARK_GOOD,
            vocabId = word.id,
        )
        val nextPendingIntent = createActionPendingIntent(
            context = context,
            action = ACTION_NEXT,
            requestCode = REQUEST_CODE_NEXT,
            vocabId = word.id,
        )

        views.setOnClickPendingIntent(R.id.widget_card_body, flipPendingIntent)
        views.setOnClickPendingIntent(R.id.widget_btn_flip, flipPendingIntent)
        views.setOnClickPendingIntent(R.id.widget_btn_good, markGoodPendingIntent)
        views.setOnClickPendingIntent(R.id.widget_btn_next, nextPendingIntent)

        return views
    }

    private fun createActionPendingIntent(
        context: Context,
        action: String,
        requestCode: Int,
        vocabId: String,
    ): PendingIntent {
        val intent = Intent(context, FlashcardWidgetProvider::class.java).apply {
            this.action = action
            putExtra(EXTRA_VOCAB_ID, vocabId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_FLIP = "com.hskflashcard.widget.ACTION_FLIP"
        const val ACTION_MARK_GOOD = "com.hskflashcard.widget.ACTION_MARK_GOOD"
        const val ACTION_NEXT = "com.hskflashcard.widget.ACTION_NEXT"
        const val EXTRA_VOCAB_ID = "extra_vocab_id"

        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_FLIP = 101
        private const val REQUEST_CODE_MARK_GOOD = 102
        private const val REQUEST_CODE_NEXT = 103

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val actionMutex = Mutex()
    }
}
