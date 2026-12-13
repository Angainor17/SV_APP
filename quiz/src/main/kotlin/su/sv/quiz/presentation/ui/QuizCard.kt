package su.sv.quiz.presentation.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import su.sv.commonui.theme.LocalAppDimensions
import su.sv.quiz.R
import su.sv.quiz.domain.model.Quiz
import su.sv.quiz.domain.model.QuizProgress
import su.sv.quiz.domain.model.QuizResult
import su.sv.quiz.testing.QuizTestTags

/**
 * Карточка квиза в списках (корневой экран, экран темы).
 *
 * Метки статуса (взаимоисключающие по приоритету):
 * 1. [progress] с ≥1 ответом → «В процессе · X / Y» (активное прохождение приоритетнее);
 * 2. иначе [bestResult] → «🏆 %» (ранее полностью пройден).
 *
 * @param quiz квиз
 * @param isNew показывать ли бейдж «Новое»
 * @param progress незавершённое прохождение (опционально)
 * @param bestResult лучший результат (опционально)
 * @param onClick обработчик клика
 */
@Composable
fun QuizCard(
    quiz: Quiz,
    isNew: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: QuizProgress? = null,
    bestResult: QuizResult? = null,
) {
    val dimensions = LocalAppDimensions.current

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag(QuizTestTags.quizCard(quiz.id)),
    ) {
        Column(modifier = Modifier.padding(dimensions.cardPaddingInner)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = quiz.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (isNew) {
                    NewBadge()
                }
            }
            Spacer(modifier = Modifier.height(dimensions.itemSpacingSmall))
            Text(
                text = pluralStringResource(
                    R.plurals.quiz_question_count,
                    quiz.questions.size,
                    quiz.questions.size,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val inProgress = progress != null && progress.answers.isNotEmpty()
            if (inProgress) {
                Spacer(modifier = Modifier.height(dimensions.itemSpacingSmall))
                ProgressBadge(
                    answered = progress.answers.size,
                    total = progress.totalQuestions.coerceAtLeast(quiz.questions.size),
                )
            } else if (bestResult != null) {
                Spacer(modifier = Modifier.height(dimensions.itemSpacingSmall))
                CompletedBadge(percentage = bestResult.percentage)
            }
        }
    }
}

/**
 * Бейдж «Новое» для недавно созданных квизов.
 */
@Composable
private fun NewBadge() {
    val dimensions = LocalAppDimensions.current

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            text = stringResource(R.string.quiz_new_badge),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(
                horizontal = dimensions.itemSpacingSmall,
                vertical = dimensions.itemSpacingSmall,
            ),
        )
    }
}

/**
 * Бейдж «В процессе · X / Y» для начатого, но не завершённого квиза.
 */
@Composable
private fun ProgressBadge(answered: Int, total: Int) {
    val dimensions = LocalAppDimensions.current

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            text = stringResource(R.string.quiz_in_progress_badge, answered, total),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(
                horizontal = dimensions.itemSpacingSmall,
                vertical = dimensions.itemSpacingSmall,
            ),
        )
    }
}

/**
 * Бейдж «🏆 %» для ранее полностью пройденного квиза (лучший результат).
 */
@Composable
private fun CompletedBadge(percentage: Int) {
    val dimensions = LocalAppDimensions.current

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Text(
            text = stringResource(R.string.quiz_completed_badge, percentage),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(
                horizontal = dimensions.itemSpacingSmall,
                vertical = dimensions.itemSpacingSmall,
            ),
        )
    }
}
