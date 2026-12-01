package su.sv.books.catalog.presentation.detail.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.axet.bookreader.screens.BookmarkPosition
import com.github.axet.bookreader.screens.ReaderScreen
import com.github.terrakok.modo.stack.LocalStackNavigation
import com.github.terrakok.modo.stack.back
import com.github.terrakok.modo.stack.forward
import kotlinx.coroutines.launch
import su.sv.books.catalog.presentation.bookmarks.nav.BookmarksScreen
import su.sv.books.catalog.presentation.detail.actions.DetailBookActions
import su.sv.books.catalog.presentation.detail.effects.BookDetailOneTimeEffect
import su.sv.books.catalog.presentation.detail.model.UiBookDetailState
import su.sv.books.catalog.presentation.detail.viewmodel.BookDetailViewModel
import su.sv.books.testing.BooksTestTags
import su.sv.commonui.ui.OneTimeEffect
import su.sv.commonui.ui.components.AppToolbarWithBack
import su.sv.commonui.util.ProvideAdaptiveDimensions
import su.sv.models.ui.book.UiBook

@ExperimentalMaterial3Api
@Composable
fun BookDetailUi(
    viewModel: BookDetailViewModel = hiltViewModel(),
    uiBook: UiBook,
    modifier: Modifier
) {
    ProvideAdaptiveDimensions {
        val state = viewModel.state.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }
        val stackNavigation = LocalStackNavigation.current

        LaunchedEffect(Unit) {
            viewModel.onAction(DetailBookActions.LoadState(uiBook))
        }

        HandleEffects(
            viewModel = viewModel,
            snackbarHostState = snackbarHostState,
        )

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.statusBars,
            modifier = modifier.testTag(BooksTestTags.BookDetail.ROOT),
            topBar = {
                AppToolbarWithBack(
                    title = uiBook.title,
                    onBackClick = { stackNavigation.back() }
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                when (val value = state.value) {
                    is UiBookDetailState.Content -> {
                        BookDetailInfoUi(
                            state = value,
                            actionsHandler = viewModel,
                        )
                    }

                    UiBookDetailState.NoContent -> Unit
                }
            }
        }
    }
}

@Composable
private fun HandleEffects(
    viewModel: BookDetailViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val scope = rememberCoroutineScope()
    val stackNavigation = LocalStackNavigation.current

    val downloadState = viewModel.bookDownloadedActionHandler.get()
        .sharedStateFlow
        .collectAsStateWithLifecycle(null)
        .value

    LaunchedEffect(downloadState) {
        downloadState?.let { viewModel.onAction(DetailBookActions.OnBookStateHandle(it)) }
    }

    OneTimeEffect(viewModel.oneTimeEffect) { effect ->
        when (effect) {
            is BookDetailOneTimeEffect.OpenBook -> {
                // Открываем книгу через ReaderScreen (Modo навигация)
                val uri = effect.book.fileUri
                if (uri != null) {
                    stackNavigation.forward(
                        ReaderScreen(
                            bookUri = uri,
                            bookCoverUrl = effect.book.image,
                            bookTitle = effect.book.title,
                            bookAuthor = effect.book.author
                        )
                    )
                }
            }

            is BookDetailOneTimeEffect.OpenBookAtNote -> {
                // Открываем книгу на позиции заметки
                val uri = effect.book.fileUri
                if (uri != null) {
                    stackNavigation.forward(
                        ReaderScreen(
                            bookUri = uri,
                            bookCoverUrl = effect.book.image,
                            bookTitle = effect.book.title,
                            bookAuthor = effect.book.author,
                            bookmarkPosition = BookmarkPosition(
                                startParagraph = effect.note.startParagraph,
                                startElement = effect.note.startElement,
                                startChar = effect.note.startChar,
                                endParagraph = effect.note.endParagraph,
                                endElement = effect.note.endElement,
                                endChar = effect.note.endChar,
                            ),
                        )
                    )
                }
            }

            is BookDetailOneTimeEffect.OpenBookmarksForBook -> {
                // Открываем экран заметок с фильтром по книге
                stackNavigation.forward(
                    BookmarksScreen(
                        bookFileUri = effect.bookFileUri,
                        bookTitle = effect.bookTitle,
                    )
                )
            }

            is BookDetailOneTimeEffect.ShowErrorSnackBar -> {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = effect.text,
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }
}
