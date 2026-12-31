package com.hskflashcard.ui.lesson

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hskflashcard.ui.components.LoadingState
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.layout.AdaptiveContentContainer
import com.hskflashcard.ui.quiz.QuizGenerator
import com.hskflashcard.ui.theme.extendedColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonDetailScreen(
    uiState: LessonDetailUiState,
    onBackClick: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenGrammar: () -> Unit,
    onOpenExercises: () -> Unit,
    onOpenQuiz: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.lessonNumber > 0) "Bài ${uiState.lessonNumber}" else "Chi tiết bài học",
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                LoadingState(modifier = Modifier.padding(innerPadding))
            }

            uiState.isNotFound -> {
                AdaptiveContentContainer(modifier = Modifier.fillMaxSize()) {
                    MessageState(
                        title = "Không tìm thấy bài học",
                        subtitle = "Bài học bạn chọn không tồn tại trong dữ liệu khóa học.",
                        actionLabel = "Quay lại trang chủ",
                        onAction = onBackClick,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }

            uiState.errorMessage != null -> {
                AdaptiveContentContainer(modifier = Modifier.fillMaxSize()) {
                    MessageState(
                        title = "Không thể tải bài học",
                        subtitle = uiState.errorMessage,
                        actionLabel = "Quay lại",
                        onAction = onBackClick,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }

            else -> {
                AdaptiveContentContainer(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = innerPadding.calculateTopPadding() + 12.dp,
                                bottom = innerPadding.calculateBottomPadding() + 24.dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                    LessonHeroCard(uiState = uiState)

                    Text(
                        text = "Lộ trình 4 bước",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                    )

                    ActivityStepCard(
                        stepLabel = "Bước 1",
                        title = "Từ vựng",
                        subtitle = "${uiState.vocabProgress.completed}/${uiState.vocabProgress.total} từ đã thuộc",
                        description = "Học bằng thẻ Flashcard 3D kèm phát âm chuẩn và chậm.",
                        icon = Icons.Rounded.Style,
                        progress = uiState.vocabProgress,
                        onClick = onOpenFlashcards,
                    )

                    ActivityStepCard(
                        stepLabel = "Bước 2",
                        title = "Ngữ pháp",
                        subtitle = "${uiState.grammarProgress.completed}/${uiState.grammarProgress.total} điểm đã hiểu",
                        description = "Nắm công thức, lưu ý, đối chiếu câu sai/đúng và ví dụ.",
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        progress = uiState.grammarProgress,
                        onClick = onOpenGrammar,
                    )

                    ActivityStepCard(
                        stepLabel = "Bước 3",
                        title = "Ghép câu",
                        subtitle = "${uiState.exerciseProgress.completed}/${uiState.exerciseProgress.total} câu đã hoàn thành",
                        description = "Sắp xếp các mảnh từ thành câu tiếng Trung hoàn chỉnh.",
                        icon = Icons.Rounded.Extension,
                        progress = uiState.exerciseProgress,
                        onClick = onOpenExercises,
                    )

                    val quizBest = uiState.bestQuizScore
                    val quizTotal = uiState.quizMaxQuestions
                    val quizProgress = StepProgress(
                        completed = quizBest ?: 0,
                        total = quizTotal,
                    )
                    ActivityStepCard(
                        stepLabel = "Bước 4",
                        title = "Luyện nghe & Trắc nghiệm",
                        subtitle = when {
                            uiState.vocabProgress.total < QuizGenerator.MIN_WORDS_FOR_QUIZ ->
                                "Cần ít nhất 4 từ vựng"
                            quizBest != null ->
                                "Kỷ lục cao nhất: $quizBest/$quizTotal"
                            else ->
                                "Sẵn sàng kiểm tra ($quizTotal câu)"
                        },
                        description = "3 chế độ: Nghe → Việt, Hán → Việt và Việt → Hán.",
                        icon = Icons.Rounded.Headphones,
                        progress = quizProgress,
                        onClick = onOpenQuiz,
                        isEnabled = uiState.vocabProgress.total >= QuizGenerator.MIN_WORDS_FOR_QUIZ,
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonHeroCard(uiState: LessonDetailUiState) {
    val animatedProgress by animateFloatAsState(
        targetValue = uiState.overallProgressFraction,
        label = "lesson_detail_progress",
    )
    val percent = (uiState.overallProgressFraction * 100f).roundToInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "BÀI ${uiState.lessonNumber}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$percent% hoàn thành",
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            Text(
                text = uiState.titleHanzi,
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(
                text = uiState.titlePinyin,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = uiState.titleVi,
                style = MaterialTheme.typography.bodyMedium,
            )

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun ActivityStepCard(
    stepLabel: String,
    title: String,
    subtitle: String,
    description: String,
    icon: ImageVector,
    progress: StepProgress,
    onClick: () -> Unit,
    isEnabled: Boolean = progress.total > 0,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.progressFraction,
        label = "step_progress_$stepLabel",
    )
    val extendedColors = MaterialTheme.extendedColors

    ElevatedCard(
        onClick = onClick,
        enabled = isEnabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (progress.isCompleted) {
                        extendedColors.successContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (progress.isCompleted) {
                        extendedColors.onSuccessContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (progress.isCompleted) Icons.Rounded.CheckCircle else icon,
                        contentDescription = null,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$stepLabel · $title",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (progress.isCompleted) {
                            extendedColors.success
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Bắt đầu $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (progress.isCompleted) extendedColors.success else MaterialTheme.colorScheme.primary,
                strokeCap = StrokeCap.Round,
            )
        }
    }
}
