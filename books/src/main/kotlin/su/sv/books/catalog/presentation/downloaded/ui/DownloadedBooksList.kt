package su.sv.books.catalog.presentation.downloaded.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import su.sv.books.R
import su.sv.books.catalog.presentation.downloaded.model.UiDownloadedBook
import su.sv.books.testing.BooksTestTags
import su.sv.commonui.theme.LocalDeviceFormFactor
import kotlin.math.roundToInt

/**
 * Адаптивный список скачанных книг.
 *
 * - Compact: список со swipe-to-delete
 * - Medium/Expanded: grid с долгим нажатием для удаления
 */
@Composable
fun DownloadedBooksList(
    books: List<UiDownloadedBook>,
    onReadClick: (UiDownloadedBook) -> Unit,
    onBookClick: (UiDownloadedBook) -> Unit,
    onDeleteRequest: (UiDownloadedBook) -> Unit,
    modifier: Modifier = Modifier,
    showSwipeHint: Boolean = false,
    onSwipeHintShown: () -> Unit = {},
    resetKey: Any? = null,
    deletingBookId: String? = null,
) {
    val formFactor = LocalDeviceFormFactor.current

    if (formFactor.shouldUseNavigationRail()) {
        // Планшеты: grid layout с долгим нажатием для удаления
        DownloadedBooksGrid(
            books = books,
            onReadClick = onReadClick,
            onBookClick = onBookClick,
            onDeleteRequest = onDeleteRequest,
            modifier = modifier,
        )
    } else {
        // Телефоны: список со swipe-to-delete
        DownloadedBooksListCompact(
            books = books,
            onReadClick = onReadClick,
            onBookClick = onBookClick,
            onDeleteRequest = onDeleteRequest,
            showSwipeHint = showSwipeHint,
            onSwipeHintShown = onSwipeHintShown,
            resetKey = resetKey,
            deletingBookId = deletingBookId,
            modifier = modifier,
        )
    }
}

/**
 * Grid layout для планшетов
 */
@Composable
private fun DownloadedBooksGrid(
    books: List<UiDownloadedBook>,
    onReadClick: (UiDownloadedBook) -> Unit,
    onBookClick: (UiDownloadedBook) -> Unit,
    onDeleteRequest: (UiDownloadedBook) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyStaggeredGridState()

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(minSize = 280.dp),
        modifier = modifier.fillMaxSize(),
        state = gridState,
        contentPadding = PaddingValues(8.dp),
        verticalItemSpacing = 8.dp,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = books,
            key = { it.id }
        ) { book ->
            DownloadedBookGridItem(
                book = book,
                onReadClick = { onReadClick(book) },
                onBookClick = { onBookClick(book) },
                onDeleteRequest = { onDeleteRequest(book) },
            )
        }
    }
}

/**
 * Карточка книги для grid layout (планшеты)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadedBookGridItem(
    book: UiDownloadedBook,
    onReadClick: () -> Unit,
    onBookClick: () -> Unit,
    onDeleteRequest: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth()
    ) {
        DownloadedBookItem(
            book = book,
            onReadClick = onReadClick,
            onBookClick = onBookClick,
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onBookClick,
                    onLongClick = onDeleteRequest,
                )
        )

        // Кнопка удаления в углу карточки для планшетов
        IconButton(
            onClick = onDeleteRequest,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .testTag(BooksTestTags.DownloadedBooks.DELETE_BUTTON),
        ) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = stringResource(R.string.books_downloaded_delete_content_description),
                tint = androidx.compose.material3.MaterialTheme.colorScheme.error
            )
        }
    }
}

/**
 * Список со swipe-to-delete для телефонов (Compact)
 */
@Composable
private fun DownloadedBooksListCompact(
    books: List<UiDownloadedBook>,
    onReadClick: (UiDownloadedBook) -> Unit,
    onBookClick: (UiDownloadedBook) -> Unit,
    onDeleteRequest: (UiDownloadedBook) -> Unit,
    showSwipeHint: Boolean,
    onSwipeHintShown: () -> Unit,
    resetKey: Any?,
    deletingBookId: String?,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    var hintAnimationPlayed by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = books,
            key = { it.id }
        ) { book ->
            val isFirstItem = books.indexOf(book) == 0
            val shouldShowHint = showSwipeHint && isFirstItem && !hintAnimationPlayed

            SwipeableBookItem(
                book = book,
                onReadClick = { onReadClick(book) },
                onBookClick = { onBookClick(book) },
                onDeleteRequest = { onDeleteRequest(book) },
                showHint = shouldShowHint,
                onHintShown = {
                    hintAnimationPlayed = true
                    onSwipeHintShown()
                },
                resetKey = resetKey,
                isDeleting = deletingBookId == book.id,
            )
        }
    }
}

/**
 * Элемент книги с поддержкой свайпа (для телефонов)
 */
@Composable
private fun SwipeableBookItem(
    book: UiDownloadedBook,
    onReadClick: () -> Unit,
    onBookClick: () -> Unit,
    onDeleteRequest: () -> Unit,
    showHint: Boolean,
    onHintShown: () -> Unit,
    resetKey: Any?,
    isDeleting: Boolean,
) {
    val windowInfo = LocalWindowInfo.current

    // Максимальное смещение - 30% от ширины экрана
    val maxSwipeDistance = windowInfo.containerSize.width * 0.3f

    // Порог срабатывания - 25% от ширины (должен быть меньше максимального)
    val triggerDistance = windowInfo.containerSize.width * 0.25f

    // Состояние свайпа - сбрасывается при изменении resetKey или book.id
    var offsetX by remember(book.id, resetKey) { mutableFloatStateOf(0f) }
    var isDismissed by remember(book.id, resetKey) { mutableStateOf(false) }

    // Анимация подсказки для первого элемента
    if (showHint) {
        LaunchedEffect(Unit) {
            delay(300.milliseconds)
            // Показываем небольшое смещение влево дважды
            repeat(2) {
                offsetX = -triggerDistance * 0.8f
                delay(400.milliseconds)
                offsetX = 0f
                delay(200.milliseconds)
            }
            onHintShown()
        }
    }

    // Анимация возвращения или dismissal
    // Если isDeleting = true, держим свайп открытым
    val animatedOffsetX by animateFloatAsState(
        targetValue = when {
            isDeleting -> -maxSwipeDistance  // Держим открытым пока диалог виден
            isDismissed -> -maxSwipeDistance
            else -> offsetX
        },
        animationSpec = SpringSpec(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "swipe_animation"
    )

    // Обработка dismissal - вызываем onDeleteRequest после анимации
    LaunchedEffect(isDismissed) {
        if (isDismissed) {
            delay(200.milliseconds) // Небольшая задержка для анимации
            onDeleteRequest()
            // Сбрасываем флаг dismissal - свайп останется открытым если isDeleting=true
            isDismissed = false
        }
    }

    // Сброс свайпа когда диалог закрылся (isDeleting = false)
    LaunchedEffect(isDeleting) {
        if (!isDeleting && offsetX < 0) {
            offsetX = 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 8.dp)
    ) {
        // Фон удаления (красный на всю ширину и высоту карточки)
        DeleteSwipeBackground(
            modifier = Modifier.matchParentSize()
        )

        // Карточка книги со смещением
        Box(
            modifier = Modifier
                .offset { IntOffset(animatedOffsetX.roundToInt(), 0) }
                .fillMaxWidth()
                .pointerInput(book.id, resetKey, maxSwipeDistance, triggerDistance) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (offsetX < -triggerDistance) {
                                // Достгли порога - триггерим удаление
                                isDismissed = true
                            } else {
                                // Не достигли порога - возвращаем обратно
                                offsetX = 0f
                            }
                        },
                        onDragCancel = {
                            // При отмене возвращаем на место
                            offsetX = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            // Ограничиваем свайп: только влево и не дальше maxSwipeDistance
                            val newOffset = offsetX + dragAmount
                            offsetX = newOffset.coerceIn(-maxSwipeDistance, 0f)
                        }
                    )
                }
        ) {
            DownloadedBookItem(
                book = book,
                onReadClick = onReadClick,
                onBookClick = onBookClick,
            )
        }
    }
}