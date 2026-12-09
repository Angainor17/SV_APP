package com.github.axet.bookreader.screens.viewmodel

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import com.github.axet.bookreader.R
import com.github.axet.bookreader.app.Book
import com.github.axet.bookreader.app.BookReaderInitializer
import com.github.axet.bookreader.app.Bookmark
import com.github.axet.bookreader.app.FBook
import com.github.axet.bookreader.app.ReaderPreferences
import com.github.axet.bookreader.app.RecentInfo
import com.github.axet.bookreader.app.Storage
import com.github.axet.bookreader.widgets.FBReaderView
import com.github.axet.bookreader.widgets.ZLTextIndexPosition
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.lang.ref.WeakReference
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.geometerplus.fbreader.fbreader.ActionCode
import org.geometerplus.zlibrary.text.view.ZLTextPosition
import su.sv.commonarchitecture.managers.ResourcesRepository
import su.sv.managers.OnBookPagerManager
import timber.log.Timber

/**
 * ViewModel для экрана чтения книги.
 *
 * Использует делегаты для разделения ответственности:
 * - [ReaderSelectionDelegate] — выделение текста
 * - [ReaderBookmarksDelegate] — закладки
 * - [ReaderSearchDelegate] — поиск
 * - [ReaderDisplayDelegate] — режимы отображения
 */
@HiltViewModel
class ReaderViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val resourcesRepository: ResourcesRepository,
    private val onBookPagerManager: OnBookPagerManager,
) : ViewModel() {

    private val _state = MutableStateFlow<ReaderState>(ReaderState.Loading)
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    init {
        // FBReader инициализируется при первом открытии книги, а не в Application.onCreate:
        // старт приложения для чтения новостей/Wiki не платит за TTF и ядро читалки.
        BookReaderInitializer.init(context)
    }

    private var storage: Storage = Storage(context)
    private var currentBook: Book? = null
    private var currentFBook: FBook? = null

    /** Слабая ссылка на FBReaderView — ViewModel не должен удерживать View. */
    private var fbReaderViewRef: WeakReference<FBReaderView>? = null

    /** Ссылка на FBReaderView (управляется из Compose), хранится слабо. */
    var fbReaderView: FBReaderView?
        get() = fbReaderViewRef?.get()
        set(value) {
            fbReaderViewRef = value?.let(::WeakReference)
        }

    /** Сохранённая позиция для восстановления при пересоздании FBReaderView */
    private var savedPosition: ZLTextPosition? = null

    /** Настройки */
    val shared: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

    /** Видимость кнопок тулбара (реактивно подтягивается из SharedPreferences). */
    private val _toolbarVisibility = MutableStateFlow(readToolbarVisibility())
    val toolbarVisibility: StateFlow<ToolbarVisibility> = _toolbarVisibility.asStateFlow()

    private val toolbarPrefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            ReaderPreferences.PREFERENCE_TOOLBAR_SEARCH,
            ReaderPreferences.PREFERENCE_TOOLBAR_TOC,
            ReaderPreferences.PREFERENCE_TOOLBAR_BOOKMARKS,
            ReaderPreferences.PREFERENCE_TOOLBAR_FONT,
            ReaderPreferences.PREFERENCE_TOOLBAR_PAGE_INDICATOR ->
                _toolbarVisibility.value = readToolbarVisibility()
        }
    }

    // ==================== Делегаты ====================

    private val selectionDelegate = ReaderSelectionDelegate(
        getState = { _state.value as? ReaderState.Content },
        updateState = { _state.value = it },
        getFBReaderView = { fbReaderView },
    )

    private val bookmarksDelegate = ReaderBookmarksDelegate(
        getState = { _state.value as? ReaderState.Content },
        updateState = { _state.value = it },
        getFBReaderView = { fbReaderView },
        getCurrentBook = { currentBook },
        getStorage = { storage },
        onSavePosition = { savePosition() },
    )

    val searchDelegate = ReaderSearchDelegate(
        getState = { _state.value as? ReaderState.Content },
        updateState = { _state.value = it },
        getFBReaderView = { fbReaderView },
    )

    private val displayDelegate = ReaderDisplayDelegate(
        getState = { _state.value as? ReaderState.Content },
        updateState = { _state.value = it },
        getFBReaderView = { fbReaderView },
        sharedPreferences = shared,
        onHideSelectionPanel = { selectionDelegate.hidePanel() },
    )

    init {
        shared.registerOnSharedPreferenceChangeListener(toolbarPrefsListener)
    }

    // ==================== Публичный API ====================

    fun getOnBookPagerManager(): OnBookPagerManager = onBookPagerManager

    fun getFBook(): FBook? = currentFBook
    fun getCurrentBook(): Book? = currentBook

    fun getSavedPosition(): ZLTextPosition? = savedPosition

    fun clearSavedPosition() {
        savedPosition = null
    }

    fun updateCanChangeFont() {
        val canChange = fbReaderView?.canChangeFont() ?: true
        val currentState = _state.value as? ReaderState.Content ?: return
        if (currentState.canChangeFont != canChange) {
            _state.value = currentState.copy(canChangeFont = canChange)
        }
    }

    // ==================== Actions ====================

    fun onAction(action: ReaderActions) {
        when (action) {
            // Загрузка книги
            is ReaderActions.LoadBook -> loadBook(
                action.uri,
                action.position,
                action.bookCoverUrl,
                action.bookTitle,
                action.bookAuthor
            )

            // Сохранение позиции
            ReaderActions.SavePosition -> savePosition()

            // Навигация
            ReaderActions.NavigateBack -> { /* Обрабатывается на уровне Screen */
            }

            ReaderActions.NavigateToSettings -> { /* Обрабатывается на уровне Screen */
            }

            is ReaderActions.GoToPosition -> goToPosition(action.position)
            is ReaderActions.GoToBookmark -> goToBookmark(action.bookmark)

            // Отображение — делегировано
            ReaderActions.ToggleFullscreen -> displayDelegate.toggleFullscreen()
            ReaderActions.ToggleViewMode -> displayDelegate.toggleViewMode()
            ReaderActions.ToggleReflow -> displayDelegate.toggleReflow()
            ReaderActions.MarkControlsHintShown -> displayDelegate.markControlsHintShown()
            is ReaderActions.SetFullscreen -> displayDelegate.setFullscreen(action.isFullscreen)

            // Диалоги
            ReaderActions.ToggleToc -> toggleToc()
            ReaderActions.ToggleBookmarks -> toggleBookmarks()
            ReaderActions.ToggleFontSettings -> toggleFontSettings()
            ReaderActions.ToggleNavigation -> toggleNavigation()
            is ReaderActions.GoToPage -> goToPage(action.page)
            ReaderActions.HideDialogs -> hideDialogs()

            // Выделение — делегировано
            is ReaderActions.ShowSelection -> selectionDelegate.show(action.startY, action.endY)
            ReaderActions.HideSelection -> {
                fbReaderView?.app?.runAction(ActionCode.SELECTION_CLEAR)
            }

            ReaderActions.SelectionCopy -> selectionDelegate.copy()
            ReaderActions.SelectionShare -> selectionDelegate.share()
            ReaderActions.SelectionBookmark -> selectionDelegate.bookmark()
            ReaderActions.SelectionQuestion -> selectionDelegate.question()
            ReaderActions.SelectionAlert -> selectionDelegate.alert()

            // Закладки — делегировано
            is ReaderActions.EditBookmark -> bookmarksDelegate.edit(action.bookmark)
            is ReaderActions.SaveBookmarkEdit -> bookmarksDelegate.saveEdit(
                action.bookmark,
                action.name,
                action.color
            )

            is ReaderActions.AddBookmark -> bookmarksDelegate.add(action.bookmark)
            is ReaderActions.DeleteBookmark -> bookmarksDelegate.delete(action.bookmark)

            // Шрифты
            is ReaderActions.SetFontSize -> setFontSize(action.size)
            is ReaderActions.SetReflowFontSize -> setReflowFontSize(action.size)
            is ReaderActions.SetFontFamily -> setFontFamily(action.family)
            is ReaderActions.SetIgnoreEmbeddedFonts -> setIgnoreEmbeddedFonts(action.ignore)

            // Поиск — делегирован
            is ReaderActions.Search -> searchDelegate.search(action.query)
            ReaderActions.SearchNext -> searchDelegate.next()
            ReaderActions.SearchPrevious -> searchDelegate.previous()
            ReaderActions.SearchClose -> searchDelegate.close()

            // Zoom
            is ReaderActions.ZoomUpdate -> zoomUpdate(action.scale, action.pivotX, action.pivotY)
            ReaderActions.ZoomReset -> zoomReset()
        }
    }

    // ==================== Загрузка книги ====================

    private fun loadBook(
        uri: Uri,
        position: ZLTextPosition?,
        bookCoverUrl: String?,
        bookTitle: String?,
        bookAuthor: String?
    ) {
        Timber.tag("voronin").d("=== loadBook START ===")
        Timber.tag("voronin").d("uri=$uri, position=$position")

        viewModelScope.launch {
            _state.value = ReaderState.Loading
            if (position != null) savedPosition = position

            try {
                val result = withContext(Dispatchers.IO) {
                    openBook(uri, bookCoverUrl, bookTitle, bookAuthor)
                }
                when (result) {
                    is LoadResult.Failure -> _state.value = ReaderState.Error(result.message)
                    is LoadResult.Opened -> {
                        currentBook = result.book
                        currentFBook = result.fbook
                        _state.value = ReaderState.Content(
                            book = result.book,
                            positionText = "",
                            isFullscreen = false,
                            viewMode = displayDelegate.getViewModeFromPrefs(),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag("voronin").e(e, "=== loadBook FAILED ===")
                val errorMessage = when {
                    e.message?.contains("EACCES") == true -> resourcesRepository.getString(R.string.sv_error_file_access)
                    e.message?.contains("ENOENT") == true || e.message?.contains("No such file") == true ->
                        resourcesRepository.getString(R.string.sv_error_file_not_found)

                    else -> e.message ?: resourcesRepository.getString(R.string.sv_error_open_book)
                }
                _state.value = ReaderState.Error(errorMessage)
            }
        }
    }

    private sealed interface LoadResult {
        class Opened(val book: Book, val fbook: FBook) : LoadResult
        class Failure(val message: String) : LoadResult
    }

    /** Блокирующее открытие книги (чтение файла, парсинг, обложка) — вызывать только вне Main. */
    private fun openBook(
        uri: Uri,
        bookCoverUrl: String?,
        bookTitle: String?,
        bookAuthor: String?,
    ): LoadResult {
        val probe = try {
            context.contentResolver.openInputStream(uri)
        } catch (e: SecurityException) {
            Timber.tag("voronin").e(e, "Security exception accessing file: $uri")
            return LoadResult.Failure(resourcesRepository.getString(R.string.sv_error_file_access))
        } catch (e: Exception) {
            Timber.tag("voronin").e(e, "Error accessing file: $uri")
            null
        } ?: return LoadResult.Failure(resourcesRepository.getString(R.string.sv_error_file_not_found))
        probe.close()

        val book = storage.load(uri)
        if (bookCoverUrl != null) book.info?.coverUrl = bookCoverUrl
        if (bookTitle != null) book.info?.title = bookTitle
        if (bookAuthor != null) book.info?.authors = bookAuthor

        val fbook = storage.read(book)
        ensureCoverCreated(book, fbook)
        return LoadResult.Opened(book, fbook)
    }

    /** Фабрика FBReaderView не смогла открыть книгу — показываем экран ошибки вместо пустого экрана. */
    fun onBookRenderFailed(e: Exception) {
        _state.value = ReaderState.Error(e.message ?: resourcesRepository.getString(R.string.sv_error_open_book))
    }

    private fun ensureCoverCreated(book: Book?, fbook: FBook?) {
        if (book == null || fbook == null) return
        try {
            var needSave = false
            if (book.info?.coverUrl == null) {
                val coverFile = Storage.coverFile(context, book)
                if (coverFile != null && !coverFile.exists()) {
                    storage.createCover(fbook, coverFile)
                }
                if (coverFile?.exists() == true) {
                    book.info?.coverUrl = coverFile.absolutePath
                    needSave = true
                }
            }
            if (book.info?.bookFileUri == null && book.url != null) {
                book.info?.bookFileUri = book.url.toString()
                needSave = true
            }
            if (needSave) storage.save(book)
        } catch (e: Exception) {
            Timber.e(e, "Failed to create cover or save bookFileUri")
        }
    }

    // ==================== Сохранение позиции ====================

    private val saveLock = Any()

    /** Синхронное сохранение — для ухода с экрана, где важно успеть до закрытия книги. */
    fun savePosition() {
        val (book, save) = snapshotPosition() ?: return
        persistPosition(book, save)
    }

    /** Снимок берётся на главном потоке, файловый ввод-вывод уходит в IO — перелистывание не подвисает на записи. */
    fun savePositionAsync() {
        val (book, save) = snapshotPosition() ?: return
        viewModelScope.launch(Dispatchers.IO) { persistPosition(book, save) }
    }

    private fun snapshotPosition(): Pair<Book, RecentInfo>? {
        val book = currentBook ?: return null
        val fb = fbReaderView ?: return null
        val fbBook = fb.book ?: return null
        return try {
            // fb.position всегда возвращает ZLTextFixedPosition (для плагинов — страницу), а не
            // ZLTextIndexPosition: каст к подклассу давал null, и позиция не восстанавливалась
            // при пересоздании экрана (fold/unfold, смена конфигурации).
            savedPosition = fb.position
            val save = RecentInfo(fbBook.info!!)
            save.position = fb.position
            // fbBook.info создаётся до ensureCoverCreated и не знает о метаданных, добавленных позже.
            book.info?.let { cur ->
                if (save.coverUrl == null) save.coverUrl = cur.coverUrl
                if (save.bookFileUri == null) save.bookFileUri = cur.bookFileUri
                if (save.title == null) save.title = cur.title
                if (save.authors == null) save.authors = cur.authors
            }
            book to save
        } catch (e: Exception) {
            Timber.e(e, "Failed to snapshot position")
            null
        }
    }

    private fun persistPosition(book: Book, save: RecentInfo) = synchronized(saveLock) {
        try {
            val uri = storage.recentUri(book)
            if (Storage.exists(context, uri)) {
                val info = try {
                    RecentInfo(context, uri)
                } catch (e: RuntimeException) {
                    Timber.w(e, "Unable to load JSON, quarantining")
                    storage.quarantine(uri)
                    null
                }
                if (info != null) {
                    save.merge(info.fontsizes, info.last)
                    if (storage.sameContent(save, info)) return@synchronized
                    if (book.info!!.last != info.last) {
                        storage.move(uri, storage.storagePath)
                    }
                }
            }

            book.info = save
            storage.save(book)
            Timber.d("Position saved: ${save.position}")
        } catch (e: Exception) {
            Timber.e(e, "Failed to save position")
        }
    }

    // ==================== Навигация ====================

    private fun goToPosition(position: ZLTextPosition) {
        fbReaderView?.gotoPosition(position)
    }

    private fun goToBookmark(bookmark: Bookmark) {
        val start = bookmark.start ?: return
        val end = bookmark.end ?: return
        fbReaderView?.gotoPosition(ZLTextIndexPosition(start, end))
    }

    // ==================== Диалоги ====================

    private fun toggleToc() {
        val s = _state.value as? ReaderState.Content ?: return
        _state.value = s.copy(showToc = !s.showToc, showBookmarks = false, showFontSettings = false)
    }

    private fun toggleBookmarks() {
        val s = _state.value as? ReaderState.Content ?: return
        _state.value = s.copy(
            showToc = false,
            showBookmarks = !s.showBookmarks,
            showFontSettings = false,
            showNavigation = false
        )
    }

    private fun toggleNavigation() {
        val s = _state.value as? ReaderState.Content ?: return
        _state.value = s.copy(
            showToc = false,
            showBookmarks = false,
            showFontSettings = false,
            showNavigation = !s.showNavigation
        )
    }

    private fun toggleFontSettings() {
        val s = _state.value as? ReaderState.Content ?: return
        _state.value = s.copy(
            showToc = false,
            showBookmarks = false,
            showFontSettings = !s.showFontSettings,
            showNavigation = false
        )
    }

    fun hideDialogs() {
        val s = _state.value as? ReaderState.Content ?: return
        _state.value = s.copy(
            showToc = false, showBookmarks = false, showFontSettings = false,
            showBookmarkEdit = false, showNavigation = false, editingBookmark = null
        )
    }

    private fun goToPage(page: Int) {
        fbReaderView?.let { view ->
            val textView = view.app?.textView ?: return
            if (page == 1) textView.gotoHome() else textView.gotoPage(page)
            view.app?.getViewWidget()?.reset()
            view.app?.getViewWidget()?.repaint()
        }
    }

    // ==================== Выделение (прокси к делегату) ====================

    fun hideSelection() = selectionDelegate.hide()

    /**
     * Полностью снять выделение без debounce (панель + нативное выделение в FBReaderView).
     * Используется при навигации (TOC, закладки и т.п.), чтобы выделение не «висело»
     * на старом месте после перехода к новой позиции.
     */
    fun clearSelection() = selectionDelegate.hidePanel()

    // ==================== Закладки (прокси к делегату) ====================

    fun syncBookmarksFromFBook() = bookmarksDelegate.syncFromFBook()
    fun migrateBookmarksContextAsync() {
        val bookmarks = currentBook?.info?.bookmarks ?: return
        val hasUnmigrated = bookmarks.any { it.sentenceBefore == null && it.sentenceAfter == null }
        if (!hasUnmigrated) return
        bookmarksDelegate.migrateContext()
    }

    // ==================== Шрифты ====================

    private fun setFontSize(size: Int) {
        shared.edit { putInt(ReaderPreferences.PREFERENCE_FONTSIZE_FBREADER, size) }
        fbReaderView?.setFontsizeFB(size)
    }

    private fun setReflowFontSize(size: Float) {
        shared.edit { putFloat(ReaderPreferences.PREFERENCE_FONTSIZE_REFLOW, size) }
        fbReaderView?.setFontsizeReflow(size)
    }

    private fun setFontFamily(family: String) {
        shared.edit { putString(ReaderPreferences.PREFERENCE_FONTFAMILY_FBREADER, family) }
        fbReaderView?.setFontFB(family)
    }

    private fun setIgnoreEmbeddedFonts(ignore: Boolean) {
        shared.edit { putBoolean(ReaderPreferences.PREFERENCE_IGNORE_EMBEDDED_FONTS, ignore) }
        fbReaderView?.setIgnoreCssFonts(ignore)
    }

    // ==================== Zoom ====================

    private fun zoomUpdate(scale: Float, pivotX: Float, pivotY: Float) {
        val s = _state.value as? ReaderState.Content ?: return
        // Pinch шлёт обновление на каждом кадре; перекомпоновка экрана нужна только при смене isInZoom
        if (s.isInZoom == (scale > 1.0f))
            return
        _state.value = s.copy(
            zoomScale = scale,
            zoomPivotX = pivotX,
            zoomPivotY = pivotY,
            isInZoom = scale > 1.0f
        )
    }

    private fun zoomReset() {
        val s = _state.value as? ReaderState.Content ?: return
        fbReaderView?.resetZoom()
        _state.value = s.copy(zoomScale = 1.0f, zoomPivotX = 0f, zoomPivotY = 0f, isInZoom = false)
    }

    private fun readToolbarVisibility(): ToolbarVisibility = ToolbarVisibility(
        search = shared.getBoolean(ReaderPreferences.PREFERENCE_TOOLBAR_SEARCH, true),
        toc = shared.getBoolean(ReaderPreferences.PREFERENCE_TOOLBAR_TOC, true),
        bookmarks = shared.getBoolean(ReaderPreferences.PREFERENCE_TOOLBAR_BOOKMARKS, true),
        font = shared.getBoolean(ReaderPreferences.PREFERENCE_TOOLBAR_FONT, true),
        pageIndicator = shared.getBoolean(ReaderPreferences.PREFERENCE_TOOLBAR_PAGE_INDICATOR, true),
    )

    // ==================== Жизненный цикл ====================

    fun closeBook() {
        savePosition()
        fbReaderView?.closeBook()
        currentFBook?.close()
        currentFBook = null
        currentBook = null
    }

    override fun onCleared() {
        shared.unregisterOnSharedPreferenceChangeListener(toolbarPrefsListener)
        super.onCleared()
        closeBook()
    }
}
