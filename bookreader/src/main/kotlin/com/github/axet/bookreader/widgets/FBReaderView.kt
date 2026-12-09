package com.github.axet.bookreader.widgets

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.PowerManager
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.github.axet.androidlibrary.preferences.AboutPreferenceCompat
import com.github.axet.androidlibrary.widgets.ThemeUtils
import com.github.axet.bookreader.R
import com.github.axet.bookreader.app.Bookmark
import com.github.axet.bookreader.app.FBook
import com.github.axet.bookreader.app.PDFPlugin
import com.github.axet.bookreader.app.Plugin
import com.github.axet.bookreader.app.PluginView
import com.github.axet.bookreader.app.ReaderPreferences
import com.github.axet.bookreader.app.RecentInfo
import com.github.axet.bookreader.app.Storage
import java.util.ArrayList
import java.util.Collections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.geometerplus.android.fbreader.libraryService.BookCollectionShadow
import org.geometerplus.fbreader.bookmodel.BookModel
import org.geometerplus.fbreader.bookmodel.FBHyperlinkType
import org.geometerplus.fbreader.bookmodel.TOCTree
import org.geometerplus.fbreader.fbreader.ActionCode
import org.geometerplus.fbreader.fbreader.FBAction
import org.geometerplus.fbreader.fbreader.FBView
import org.geometerplus.fbreader.fbreader.options.ColorProfile
import org.geometerplus.fbreader.fbreader.options.FooterOptions
import org.geometerplus.fbreader.fbreader.options.ImageOptions
import org.geometerplus.fbreader.fbreader.options.MiscOptions
import org.geometerplus.zlibrary.core.application.ZLApplication
import org.geometerplus.zlibrary.core.application.ZLApplicationWindow
import org.geometerplus.zlibrary.core.library.ZLibrary
import org.geometerplus.zlibrary.core.view.ZLPaintContext
import org.geometerplus.zlibrary.core.view.ZLViewEnums
import org.geometerplus.zlibrary.core.view.ZLViewWidget
import org.geometerplus.zlibrary.text.hyphenation.ZLTextHyphenator
import org.geometerplus.zlibrary.text.view.ZLTextControlElement
import org.geometerplus.zlibrary.text.view.ZLTextElement
import org.geometerplus.zlibrary.text.view.ZLTextElementArea
import org.geometerplus.zlibrary.text.view.ZLTextFixedPosition
import org.geometerplus.zlibrary.text.view.ZLTextHighlighting
import org.geometerplus.zlibrary.text.view.ZLTextHyperlink
import org.geometerplus.zlibrary.text.view.ZLTextHyperlinkRegionSoul
import org.geometerplus.zlibrary.text.view.ZLTextImageElement
import org.geometerplus.zlibrary.text.view.ZLTextParagraphCursor
import org.geometerplus.zlibrary.text.view.ZLTextPosition
import org.geometerplus.zlibrary.text.view.ZLTextRegion
import org.geometerplus.zlibrary.text.view.ZLTextView
import org.geometerplus.zlibrary.text.view.ZLTextViewBase
import org.geometerplus.zlibrary.text.view.ZLTextWordCursor
import org.geometerplus.zlibrary.ui.android.view.ZLAndroidPaintContext
import org.geometerplus.zlibrary.ui.android.view.ZLAndroidWidget
import su.sv.managers.OnBookPagerManager
import timber.log.Timber

open class FBReaderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr, defStyleRes) {

    lateinit var app: FBReaderApp
    lateinit var config: ConfigShadow
    var widget: ZLViewWidget? = null
        set(v) {
            if (selection != null)
                selectionClose()
            overlaysClose()
            var pos: ZLTextPosition? = null
            val old = field
            if (old != null) {
                pos = position
                resetZoom()
                scaleX = 1.0f
                scaleY = 1.0f
                translationX = 0f
                translationY = 0f
                removeView(old as View)
            }
            field = v
            if (v != null) {
                val lp = RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                addView(v as View, 0, lp)
            }
            if (pos != null) {
                gotoPosition(pos)
            }
        }
    var battery: Int = 0
    var book: FBook? = null
    var pluginview: PluginView? = null
    var listener: Listener? = null
    var title: String? = null
    var w: Window? = null
    var footer: FBFooterView? = null
    var selection: SelectionView? = null
    var scrollDelayed: ZLTextPosition? = null
    var scrollCentered: Boolean = false
    var drawer: DrawerLayout? = null
    var search: PluginView.Search? = null
    var searchPagePending: Int = 0
    internal var isFullscreenMode = false
    private var searchCurrentIndex = 0
    private var searchTotalCount = 0

    private fun requireWidget(): ZLViewWidget = checkNotNull(widget) { "Widget is not set" }

    private fun requirePluginView(): PluginView = checkNotNull(pluginview) { "Plugin view is not loaded" }

    private fun requireInfo(): RecentInfo = checkNotNull(book?.info) { "Book info is not loaded" }

    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var searchJob: Job? = null

    init {
        create()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!scope.isActive) scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope.cancel()
    }

    companion object {
        val ACTION_MENU: String = FBReaderView::class.java.canonicalName + ".ACTION_MENU"

        const val SEARCH_DEBOUNCE_MS = 250L
        const val PAGE_OVERLAP_PERCENTS = 5
        const val PAGE_PAPER_COLOR = Color.WHITE

        fun findUnion(areas: List<ZLTextElementArea>, bm: Bookmark): Rect? {
            val start = bm.start ?: return null
            val end = bm.end ?: return null
            var union: Rect? = null
            for (a in areas) {
                if (start.compareTo(a) <= 0 && end.compareTo(a) >= 0) {
                    if (union == null)
                        union = Rect(a.XStart, a.YStart, a.XEnd, a.YEnd)
                    else
                        union.union(a.XStart, a.YStart, a.XEnd, a.YEnd)
                }
            }
            return union
        }
    }

    fun create() {
        config = ConfigShadow()
        app = FBReaderApp(context)

        app.setWindow(FBApplicationWindow())
        app.initWindow()

        configInit()

        app.bookTextView = CustomView(app)
        app.setView(app.bookTextView)

        setWidget(Widgets.PAGING)
    }

    fun configColorProfile() {
        config.setValue(app.viewOptions.colorProfileName, ColorProfile.DAY)
        val p = ColorProfile.get(ColorProfile.DAY)
        config.setValue(p.backgroundOption, 0xF5E5CC)
        config.setValue(p.wallpaperOption, "")
    }

    fun configWidget(shared: SharedPreferences) {
        val mode = shared.getString(ReaderPreferences.PREFERENCE_VIEW_MODE, "")
        setWidget(if (mode == Widgets.CONTINUOUS.toString()) Widgets.CONTINUOUS else Widgets.PAGING)
    }

    open fun configInit() {
        val shared = android.preference.PreferenceManager.getDefaultSharedPreferences(context)
        configColorProfile()

        val d = shared.getInt(ReaderPreferences.PREFERENCE_FONTSIZE_FBREADER, app.viewOptions.textStyleCollection.baseStyle.fontSizeOption.getValue())
        config.setValue(app.viewOptions.textStyleCollection.baseStyle.fontSizeOption, d)

        val defaultFont = app.viewOptions.textStyleCollection.baseStyle.fontFamilyOption.getValue()
        val f = shared.getString(ReaderPreferences.PREFERENCE_FONTFAMILY_FBREADER, defaultFont) ?: defaultFont
        config.setValue(app.viewOptions.textStyleCollection.baseStyle.fontFamilyOption, f)

        val ignoreCSSFonts = shared.getBoolean(ReaderPreferences.PREFERENCE_IGNORE_EMBEDDED_FONTS, false)
        config.setValue(app.viewOptions.textStyleCollection.baseStyle.useCssFontFamilyOption, !ignoreCSSFonts)

        config.setValue(app.miscOptions.allowScreenBrightnessAdjustment, false)
        config.setValue(app.viewOptions.scrollbarType, 0) // FBView.SCROLLBAR_SHOW_AS_FOOTER
        config.setValue(app.viewOptions.footerOptions.showProgress, FooterOptions.ProgressDisplayType.asPages)

        config.setValue(app.imageOptions.tapAction, ImageOptions.TapActionEnum.openImageView)
        config.setValue(app.imageOptions.fitToScreen, ZLTextViewBase.ImageFitting.covers)

        config.setValue(app.miscOptions.wordTappingAction, MiscOptions.WordTappingActionEnum.startSelecting)

        // Two column view setting
        val twoColumnValue = shared.getString(ReaderPreferences.PREFERENCE_TWO_COLUMN_VIEW, "auto")
        val twoColumnEnabled: Boolean
        if (twoColumnValue == "true") {
            twoColumnEnabled = true
        } else if (twoColumnValue == "false") {
            twoColumnEnabled = false
        } else {
            // auto - use default FBReader logic (based on screen size)
            twoColumnEnabled = app.viewOptions.twoColumnView.getValue()
        }
        config.setValue(app.viewOptions.twoColumnView, twoColumnEnabled)
    }

    fun setWidget(w: Widgets) {
        when (w) {
            Widgets.CONTINUOUS -> widget = ScrollWidget(this)
            Widgets.PAGING -> widget = PagerWidget(this)
        }
    }

    fun getWidgetType(): Widgets {
        if (widget is ScrollWidget) {
            return Widgets.CONTINUOUS
        } else if (widget is PagerWidget) {
            return Widgets.PAGING
        }
        return Widgets.PAGING
    }

    fun loadBook(fbook: FBook) {
        try {
            (widget as? View)?.visibility = View.VISIBLE
            book = fbook
            val info = fbook.info ?: RecentInfo().also { fbook.info = it }
            val fbBook = checkNotNull(fbook.book) { "FBook has no book" }
            val plugin = Storage.getPlugin(app.SystemInfo as Storage.Info, fbook)
            if (plugin is Plugin) {
                pluginview = plugin.create(fbook)
                val model = BookModel.createModel(fbBook, plugin)
                app.bookTextView.model = model.textModel
                app.model = model
                gotoPluginPosition(info.position)
            } else {
                val model = BookModel.createModel(fbBook, plugin)
                ZLTextHyphenator.Instance().load(fbBook.getLanguage())
                app.bookTextView.model = model.textModel
                app.model = model
                info.position?.let { app.bookTextView.gotoPosition(it) }
                info.scale?.let { config.setValue(app.imageOptions.fitToScreen, it) }
                info.fontsize?.let { config.setValue(app.viewOptions.textStyleCollection.baseStyle.fontSizeOption, it) }
                bookmarksUpdate()
            }
            requireWidget().repaint()
        } catch (e: RuntimeException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException("Unable to load book ${fbook.book?.getPath()}", e)
        }
    }

    fun closeBook() {
        // Скрываем виджет, чтобы последние кадры отрисовки не обращались к уже закрытому pluginview
        (widget as? View)?.visibility = View.GONE
        pluginview?.close()
        pluginview = null
        (app.model?.textModel as? PDFPlugin.PDFTextModel)?.close()
        app.bookTextView.model = null
        app.model = null
        book = null
    }

    val position: ZLTextPosition
        get() {
        val pv = pluginview
        if (pv != null) {
            if (widget is ScrollWidget) {
                val first = (widget as ScrollWidget).findFirstPage()
                if (first != -1) {
                    val h = (widget as ScrollWidget).findViewHolderForAdapterPosition(first)
                    val p = checkNotNull(h) { "No view holder for first page" }.itemView as ScrollWidget.ScrollAdapter.PageView
                    val c = (widget as ScrollWidget).adapter.pages[first]
                    val info = pv.getPageInfo(p.width, p.height, c)
                    val pInfo = p.info
                    if (pInfo != null) { // reflow can be true but reflower == null
                        val rr = ArrayList(pInfo.dst.keys)
                        Collections.sort(rr, SelectionView.UL())
                        val top = -p.top
                        for (r in rr) {
                            if (r.top > top || (r.top < top && r.bottom > top)) {
                                val screen = r.top - top // offset from top screen to top element
                                val ratio = pInfo.bm.width() / p.width.toFloat()
                                var offset = (pInfo.dst.getValue(r).top / ratio - screen).toInt() // recommended page offset
                                offset = (offset * checkNotNull(info) { "No page info" }.ratio).toInt()
                                return ZLTextFixedPosition(checkNotNull(pv.current) { "No current page" }.pageNumber, offset, 0)
                            }
                        }
                    } else {
                        var top = -p.top
                        if (top < 0)
                            top = 0
                        val offset = (top * checkNotNull(info) { "No page info" }.ratio).toInt()
                        return ZLTextFixedPosition(checkNotNull(pv.current) { "No current page" }.pageNumber, offset, 0)
                    }
                }
            }
            return pv.getPosition()
        } else {
            if (widget is ScrollWidget) {
                val first = (widget as ScrollWidget).findFirstPage()
                if (first != -1) {
                    val c = (widget as ScrollWidget).adapter.pages[first]
                    val h = (widget as ScrollWidget).findViewHolderForAdapterPosition(first)
                    val p = checkNotNull(h) { "No view holder for first page" }.itemView as ScrollWidget.ScrollAdapter.PageView
                    val text = p.text
                    if (text != null) { // happens when view invalidate / recycled before calling getPosition()
                        val top = -p.top
                        for (a in text.areas()) {
                            if (a.YStart > top || (a.YStart < top && a.YEnd > top)) {
                                val textModel = checkNotNull(app.model?.textModel) { "Book model is not loaded" }
                                val paragraphCursor = ZLTextParagraphCursor(textModel, a.paragraphIndex)
                                val wordCursor = ZLTextWordCursor(paragraphCursor)
                                wordCursor.moveTo(a)
                                var last: ZLTextFixedPosition
                                var e: ZLTextElement
                                do {
                                    last = ZLTextFixedPosition(wordCursor)
                                    wordCursor.previousWord()
                                    e = wordCursor.element
                                } while (e is ZLTextControlElement && wordCursor.compareTo(checkNotNull(c.start)) >= 0)
                                return last
                            }
                        }
                    }
                }
            }
            return ZLTextFixedPosition(app.bookTextView.startCursor)
        }
    }

    fun setWindow(w: Window) {
        this.w = w
    }

    fun setActivity(a: Activity, onBookPagerManager: OnBookPagerManager) {
        registerActions(a, onBookPagerManager)
    }

    fun scrollNextPage() {
        val preferences = app.pageTurningOptions
        requireWidget().startAnimatedScrolling(
            ZLViewEnums.PageIndex.next,
            if (preferences.horizontal.getValue()) ZLViewEnums.Direction.rightToLeft else ZLViewEnums.Direction.up,
            preferences.animationSpeed.getValue()
        )
    }

    fun scrollPrevPage() {
        val preferences = app.pageTurningOptions
        requireWidget().startAnimatedScrolling(
            ZLViewEnums.PageIndex.previous,
            if (preferences.horizontal.getValue()) ZLViewEnums.Direction.rightToLeft else ZLViewEnums.Direction.up,
            preferences.animationSpeed.getValue()
        )
    }

    fun attachDrawer(drawer: DrawerLayout) {
        this.drawer = drawer
    }

    fun showHyperlink(hyperlink: ZLTextHyperlink) {
        val model = checkNotNull(app.model) { "Book model is not loaded" }
        val label = model.getLabel(checkNotNull(hyperlink.Id) { "Hyperlink without id" })
        showHyperlink(checkNotNull(label) { "Label not found for ${hyperlink.Id}" })
    }

    fun showHyperlink(label: BookModel.Label) {
        val context = context

        val ll = LinearLayout(context)
        ll.orientation = LinearLayout.VERTICAL

        val f = WallpaperLayout(context)
        val c = ImageButton(context)
        c.setImageResource(com.github.axet.androidlibrary.R.drawable.ic_close_black_24dp)
        c.setColorFilter(ThemeUtils.getThemeColor(context, com.github.axet.androidlibrary.R.attr.colorAccent))
        f.addView(c, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.RIGHT or Gravity.TOP))

        val r = object : FBReaderView(context) {
            override fun configInit() {
                super.configInit()
                config.setValue(app.viewOptions.scrollbarType, 0)
                config.setValue(app.miscOptions.wordTappingAction, MiscOptions.WordTappingActionEnum.doNothing)
                config.setValue(app.imageOptions.tapAction, ImageOptions.TapActionEnum.doNothing)
            }
        }

        r.app.addAction(ActionCode.PROCESS_HYPERLINK, object : FBAction(r.app) {
            override fun run(vararg params: Any?) {
                if (r.pluginview != null) {
                    val l = params[0] as BookModel.Label
                    r.app.bookTextView.gotoPosition(l.paragraphIndex, 0, 0)
                    r.resetNewPosition()
                    return
                }
                val region = r.app.bookTextView.outlinedRegion
                if (region == null) {
                    return
                }
                val soul = region.soul
                if (soul is ZLTextHyperlinkRegionSoul) {
                    r.app.bookTextView.hideOutline()
                    r.widget?.repaint()
                    val hyperlink = soul.Hyperlink
                    when (hyperlink.Type) {
                        FBHyperlinkType.EXTERNAL ->
                            AboutPreferenceCompat.openUrlDialog(context, hyperlink.Id)
                        FBHyperlinkType.INTERNAL, FBHyperlinkType.FOOTNOTE -> {
                            val model = checkNotNull(r.app.model) { "Book model is not loaded" }
                            val label = model.getLabel(checkNotNull(hyperlink.Id) { "Hyperlink without id" })
                            r.app.bookTextView.gotoPosition(checkNotNull(label) { "Label not found for ${hyperlink.Id}" }.paragraphIndex, 0, 0)
                            r.resetNewPosition()
                        }
                        else -> {}
                    }
                }
            }
        })

        val shared = android.preference.PreferenceManager.getDefaultSharedPreferences(context)
        r.configWidget(shared)

        val rlp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

        ll.addView(f, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        ll.addView(r, rlp)

        val builder = AlertDialog.Builder(context)
        builder.setView(ll)
        builder.setOnDismissListener {
            r.closeBook()
            listener?.onDismissDialog()
        }
        if (label.modelId == null) {
            builder.setNeutralButton(R.string.sv_keep_reading_position) { _, _ -> gotoPosition(r.position) }
        }
        builder.setPositiveButton(com.github.axet.androidlibrary.R.string.close) { _, _ ->
        }
        val dialog = builder.create()
        dialog.setOnShowListener {
            checkNotNull(dialog.window) { "Dialog has no window" }.setLayout(width, height) // fixed size after creation
            r.loadBook(checkNotNull(book) { "No book loaded" })
            if (label.modelId == null) {
                r.app.bookTextView.gotoPosition(label.paragraphIndex, 0, 0)
                r.app.setView(r.app.bookTextView)
            } else {
                val rModel = checkNotNull(r.app.model) { "Book model is not loaded" }
                val model = rModel.getFootnoteModel(checkNotNull(label.modelId) { "Label without model id" })
                r.app.bookTextView.model = model
                r.app.setView(r.app.bookTextView)
                r.app.bookTextView.gotoPosition(label.paragraphIndex, 0, 0)
            }
        }
        c.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    fun gotoPluginPosition(p: ZLTextPosition?) {
        if (p == null)
            return
        var pos = p
        if (widget is ScrollWidget) {
            if (pos.elementIndex != 0 || scrollCentered) {
                scrollDelayed = pos
                pos = ZLTextFixedPosition(pos.paragraphIndex, 0, 0)
            }
        }
        requirePluginView().gotoPosition(pos)
    }

    fun gotoPosition(p: TOCTree.Reference) {
        if (p.Model != null)
            app.bookTextView.model = p.Model
        gotoPosition(ZLTextFixedPosition(p.ParagraphIndex, 0, 0))
    }

    fun gotoPosition(p: ZLTextPosition) {
        scrollCentered = false
        if (pluginview != null)
            gotoPluginPosition(p)
        else
            app.bookTextView.gotoPosition(p)
        resetNewPosition()
    }

    fun gotoPositionCentered(p: ZLTextPosition) {
        scrollCentered = true
        if (pluginview != null)
            gotoPluginPosition(p)
        else
            app.bookTextView.gotoPosition(p)
        resetNewPosition()
    }

    fun resetNewPosition() {
        if (widget is ScrollWidget) {
            (widget as ScrollWidget).adapter.reset()
        } else {
            val wd = requireWidget()
            wd.reset()
            wd.repaint()
        }
    }

    fun reset() {
        if (widget is ScrollWidget) {
            (widget as ScrollWidget).updatePosition()
            (widget as ScrollWidget).adapter.reset()
            if (pluginview != null)
                (widget as ScrollWidget).updateOverlays()
        } else {
            val wd = requireWidget()
            wd.reset()
            wd.repaint()
        }
    }

    fun updateTheme() {
        pluginview?.updateTheme()
        if (widget is ScrollWidget) {
            (widget as ScrollWidget).requestLayout() // repaint views
            requireWidget().reset()
        } else {
            val wd = requireWidget()
            wd.reset()
            wd.repaint()
        }
    }

    fun resetCaches() {
        app.clearTextCaches()
        reset()
    }

    fun invalidateFooter() {
        val f = footer
        if (f == null) {
            if (widget is ScrollWidget)
                (widget as ScrollWidget).invalidate()
            else
                requireWidget().repaint()
        } else {
            f.invalidate()
        }
    }

    fun clearReflowPage() {
        val pv = requirePluginView()
        checkNotNull(pv.current) { "No current page" }.pageOffset = 0
        pv.reflower?.index = 0
    }

    fun selectionOpen(s: PluginView.Selection) {
        if (selection != null) {
            selectionCloseInternal()
        }

        val callbacks = object : SelectionCallbacks {
            override fun onDragStart(handle: HandleType) {
                drawer?.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
                app.runAction(ActionCode.SELECTION_HIDE_PANEL)
            }

            override fun onDragEnd(handle: HandleType) {
                drawer?.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED)
                app.runAction(ActionCode.SELECTION_SHOW_PANEL)
            }

            override fun onBoundsChanged(startBounds: Rect, endBounds: Rect) {
            }
        }

        val sv = SelectionView(context, app.bookTextView as CustomView, s, callbacks)
        selection = sv
        addView(sv)
        if (widget is ScrollWidget) {
            (widget as ScrollWidget).updateOverlays()
            sv.setClipHeight((widget as ScrollWidget).getMainAreaHeight())
        } else {
            sv.setClipHeight((widget as ZLAndroidWidget).mainAreaHeight)
        }
        app.runAction(ActionCode.SELECTION_SHOW_PANEL)
    }

    private fun selectionCloseInternal() {
        if (widget is ScrollWidget)
            (widget as ScrollWidget).selectionClose()
        if (widget is PagerWidget)
            (widget as PagerWidget).selectionClose()
        val sel = selection
        if (sel != null) {
            sel.close()
            removeView(sel)
            selection = null
        }
    }

    fun selectionClose() {
        selectionCloseInternal()
        app.runAction(ActionCode.SELECTION_HIDE_PANEL)
    }

    internal fun updateSelectionAfterFullscreenChange() {
        val sel = selection
        val wd = widget
        if (sel == null || wd == null)
            return

        if (wd is ScrollWidget) {
            sel.setClipHeight(wd.getMainAreaHeight())
        } else if (wd is PagerWidget) {
            sel.setClipHeight(wd.mainAreaHeight)
        }

        if (wd is PagerWidget) {
            wd.updateOverlays()
        }

        if (sel.childCount > 0) {
            try {
                sel.update()
            } catch (e: Exception) {
                Timber.e(e, "updateSelectionAfterFullscreenChange: error updating selection")
            }
        }
    }

    fun linksClose() {
        if (widget is ScrollWidget)
            (widget as ScrollWidget).linksClose()
        if (widget is PagerWidget)
            (widget as PagerWidget).linksClose()
    }

    fun bookmarksClose() {
        if (widget is ScrollWidget)
            (widget as ScrollWidget).bookmarksClose()
        if (widget is PagerWidget)
            (widget as PagerWidget).bookmarksClose()
    }

    fun bookmarksUpdate() {
        if (pluginview == null) {
            app.bookTextView.removeHighlightings(ZLBookmark::class.java)
            val hi = ArrayList<ZLTextHighlighting>()
            requireInfo().bookmarks?.let { bookmarks ->
                for (b in bookmarks) {
                    val h = ZLBookmark(app.bookTextView, b)
                    hi.add(h)
                }
            }
            app.bookTextView.addHighlightings(hi)
        }
        if (widget is ScrollWidget) {
            if (pluginview == null) {
                for (h in (widget as ScrollWidget).adapter.holders) {
                    h.page.recycle()
                    h.page.invalidate()
                }
            } else {
                (widget as ScrollWidget).bookmarksUpdate()
            }
        }
        if (widget is PagerWidget)
            (widget as PagerWidget).updateOverlaysReset()
    }

    fun searchClose() {
        app.hideActivePopup()
        searchJob?.cancel()
        if (widget is ScrollWidget)
            (widget as ScrollWidget).searchClose()
        if (widget is PagerWidget)
            (widget as PagerWidget).searchClose()
        search?.close()
        search = null
        searchPagePending = -1
        searchCurrentIndex = 0
        searchTotalCount = 0
    }

    fun performSearch(pattern: String, callback: SearchCallback) {
        if (pattern.isEmpty()) {
            callback.onResult(0, 0)
            return
        }

        app.hideActivePopup()
        config.setValue(app.miscOptions.textSearchPattern, pattern)

        val pv = pluginview
        if (pv != null) {
            searchJob?.cancel()
            searchClose()
            val startPage = position.paragraphIndex
            searchJob = scope.launch {
                delay(SEARCH_DEBOUNCE_MS) // пока пользователь печатает, предыдущий запрос отменяется
                // Поиск проходит по всем страницам документа — на главном потоке это подвешивает UI
                val found = withContext(Dispatchers.Default) {
                    pv.search(pattern)?.also {
                        it.setPage(startPage)
                        it.getCount()
                    }
                }
                // null — в документе нет текстового слоя (скан): искать нечего
                if (found == null) {
                    callback.onResult(0, 0)
                    return@launch
                }
                if (pluginview !== pv) {
                    found.close()
                    return@launch
                }
                search = found
                val count = found.getCount()
                searchCurrentIndex = if (count > 0) Math.max(found.getIndex(), 0) else 0
                if (count > 0) {
                    if (widget is ScrollWidget)
                        (widget as ScrollWidget).updateOverlays()
                    if (widget is PagerWidget)
                        (widget as PagerWidget).updateOverlaysReset()
                }
                callback.onResult(count, searchCurrentIndex)
            }
        } else {
            val count = app.bookTextView.search(pattern, true, false, false, false)
            searchTotalCount = count
            searchCurrentIndex = if (count > 0) Math.max(app.bookTextView.searchMarkIndex, 0) else 0
            if (count > 0 && widget is ScrollWidget) {
                post { reset() }
            }
            callback.onResult(count, searchCurrentIndex)
        }
    }

    fun performSearchNext(callback: SearchCallback) {
        hideKeyboard()
        val s = search
        if (s != null) {
            val count = s.getCount()
            val page = s.next()
            if (page != -1 && searchCurrentIndex < count - 1) {
                searchCurrentIndex++
                post {
                    if (widget is ScrollWidget) {
                        (widget as ScrollWidget).searchPage(page)
                    } else if (widget is PagerWidget) {
                        (widget as PagerWidget).searchPage(page)
                        (widget as PagerWidget).updateOverlaysReset()
                    }
                }
            }
            callback.onResult(count, searchCurrentIndex)
        } else {
            app.bookTextView.findNext()
            searchCurrentIndex = Math.max(app.bookTextView.searchMarkIndex, 0)
            callback.onResult(searchTotalCount, searchCurrentIndex)
        }
    }

    fun performSearchPrevious(callback: SearchCallback) {
        hideKeyboard()
        val s = search
        if (s != null) {
            val count = s.getCount()
            val page = s.prev()
            if (page != -1 && searchCurrentIndex > 0) {
                searchCurrentIndex--
                post {
                    if (widget is ScrollWidget) {
                        (widget as ScrollWidget).searchPage(page)
                    } else if (widget is PagerWidget) {
                        (widget as PagerWidget).searchPage(page)
                        (widget as PagerWidget).updateOverlaysReset()
                    }
                }
            }
            callback.onResult(count, searchCurrentIndex)
        } else {
            app.bookTextView.findPrevious()
            searchCurrentIndex = Math.max(app.bookTextView.searchMarkIndex, 0)
            callback.onResult(searchTotalCount, searchCurrentIndex)
        }
    }

    private fun hideKeyboard() {
        if (context is Activity) {
            val activity = context as Activity
            val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(windowToken, 0)
        }
    }

    fun overlaysClose() {
        selectionClose()
        linksClose()
        bookmarksClose()
        searchClose()
    }

    fun isZoom(): Boolean {
        if (widget is ScrollWidget)
            return (widget as ScrollWidget).gesturesListener.zoomHandler.isInZoom
        if (widget is PagerWidget)
            return (widget as PagerWidget).getZoomHandler().isInZoom
        return false
    }

    fun resetZoom() {
        if (widget is ScrollWidget)
            (widget as ScrollWidget).gesturesListener.zoomHandler.resetZoom()
        if (widget is PagerWidget)
            (widget as PagerWidget).getZoomHandler().resetZoom()
    }

    fun getZoomScale(): Float {
        if (widget is ScrollWidget)
            return (widget as ScrollWidget).gesturesListener.zoomHandler.currentZoom
        if (widget is PagerWidget)
            return (widget as PagerWidget).getZoomHandler().currentZoom
        return 1.0f
    }

    fun getZoomTouchAdapter(): ZoomTouchAdapter {
        return ZoomTouchAdapter(this)
    }

    fun showControls() {
        val areas = ActiveAreasView(context)
        val w = width
        if (w == 0)
            return // activity closed
        areas.create(app, w)
        showControls(areas)
    }

    fun showControls(areas: View) {
        (areas.tag as? Job)?.cancel()
        addView(areas)
        areas.tag = scope.launch {
            delay(3000)
            hideControls(areas)
        }
    }

    fun hideControls(areas: View) {
        (areas.tag as? Job)?.cancel()
        areas.tag = null
        val v = ValueAnimator.ofFloat(1f, 0f)
        v.addUpdateListener { animation -> ViewCompat.setAlpha(areas, animation.animatedValue as Float) }
        v.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                removeView(areas)
            }
        })
        v.duration = 500
        v.start()
    }

    fun exitFullscreen() {
        val win = w
        if (win != null && isFullscreenMode) {
            val controller = WindowInsetsControllerCompat(win, win.decorView)
            controller.show(WindowInsetsCompat.Type.systemBars())
            isFullscreenMode = false
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val scrollDelayed = position
        reset()
        gotoPosition(scrollDelayed)
    }

    val isReflow: Boolean
        get() = requirePluginView().reflow

    fun setReflow(b: Boolean) {
        requirePluginView().reflow = b
        val scrollDelayed = position
        reset()
        gotoPosition(scrollDelayed)
    }

    fun canChangeFont(): Boolean {
        return pluginview?.reflow ?: true
    }

    fun getFontsizeFB(): Int {
        val dpiValue = requireInfo().fontsize ?: app.viewOptions.textStyleCollection.baseStyle.fontSizeOption.getValue()
        return dpiValue * 160 / ZLibrary.Instance().getDisplayDPI()
    }

    fun setFontsizeFB(p: Int) {
        val dpiScaled = p * ZLibrary.Instance().getDisplayDPI() / 160
        requireInfo().fontsize = dpiScaled
        config.setValue(app.viewOptions.textStyleCollection.baseStyle.fontSizeOption, dpiScaled)
        val scrollDelayed = position
        resetCaches()
        gotoPosition(scrollDelayed)
    }

    fun getIgnoreCssFonts(): Boolean {
        return !app.viewOptions.textStyleCollection.baseStyle.useCssFontFamilyOption.getValue()
    }

    fun setIgnoreCssFonts(b: Boolean) {
        config.setValue(app.viewOptions.textStyleCollection.baseStyle.useCssFontFamilyOption, !b)
        val scrollDelayed = position
        resetCaches()
        gotoPosition(scrollDelayed)
    }

    fun setFontFB(f: String) {
        config.setValue(app.viewOptions.textStyleCollection.baseStyle.fontFamilyOption, f)
        val scrollDelayed = position
        resetCaches()
        gotoPosition(scrollDelayed)
    }

    fun getFontsizeReflow(): Float? {
        return requireInfo().fontsize?.let { it / 100f }
    }

    fun setFontsizeReflow(p: Float) {
        requireInfo().fontsize = (p * 100f).toInt()
        requirePluginView().reflower?.k2?.setFontSize(p)
        val scrollDelayed = position
        reset()
        gotoPosition(scrollDelayed)
    }

    fun onScrollingFinished(pageIndex: ZLViewEnums.PageIndex) {
        // В постраничном режиме зум относится к одной странице — на новой он только мешает
        if (widget is PagerWidget && isZoom())
            post { resetZoom() }
        listener?.onScrollingFinished(pageIndex)
    }

    enum class Widgets { PAGING, CONTINUOUS }

    fun interface SearchCallback {
        fun onResult(count: Int, currentIndex: Int)
    }

    interface Listener {
        fun onScrollingFinished(index: ZLViewEnums.PageIndex?)

        fun onSearchClose()

        fun onBookmarksUpdate()

        fun onDismissDialog()

        fun onEditBookmark(bookmark: Bookmark)

        fun onFullscreenToggle(isFullscreen: Boolean)

        fun onNavigationRequest()

        fun onSelectionShow(startY: Int, endY: Int)

        fun onSelectionHide()

        fun onZoomChange(scale: Float, pivotX: Float, pivotY: Float)

        fun onZoomEnd()
    }

    inner class CustomView(reader: FBReaderApp) : FBView(reader) {
        fun createContext(c: Canvas): ZLAndroidPaintContext {
            return ZLAndroidPaintContext(
                checkNotNull(app.SystemInfo) { "SystemInfo is not initialized" },
                c,
                ZLAndroidPaintContext.Geometry(
                    this@FBReaderView.width,
                    this@FBReaderView.height,
                    this@FBReaderView.width,
                    this@FBReaderView.height,
                    0,
                    0
                ),
                this@FBReaderView.verticalScrollbarWidth
            )
        }

        val footer: FBView.Footer?
            get() {
                val type = FBView.SCROLLBAR_SHOW_AS_FOOTER
                if (type == FBView.SCROLLBAR_SHOW_AS_FOOTER)
                    return FooterNew()
                if (type == FBView.SCROLLBAR_SHOW_AS_FOOTER_OLD_STYLE)
                    return FooterOld()
                return null
            }

        fun setContext(): ZLAndroidPaintContext {
            val context = createContext(Canvas())
            setContext(context)
            return context
        }

        override fun getAnimationType(): ZLViewEnums.Animation {
            val pm = this@FBReaderView.context.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (pm.isPowerSaveMode)
                return ZLViewEnums.Animation.none
            else
                return super.getAnimationType()
        }

        fun setScalingType(imageElement: ZLTextImageElement, s: ZLPaintContext.ScalingType) {
            requireInfo().scales[imageElement.Id] = s
        }

        override fun getScalingType(imageElement: ZLTextImageElement): ZLPaintContext.ScalingType {
            val s = requireInfo().scales[imageElement.Id]
            if (s != null)
                return s
            return super.getScalingType(imageElement)
        }

        override fun hideOutline() {
            super.hideOutline()
            if (widget is ScrollWidget) {
                (widget as ScrollWidget).adapter.processInvalidate()
                (widget as ScrollWidget).adapter.processClear()
            }
        }

        override fun findRegion(x: Int, y: Int, maxDistance: Int, filter: ZLTextRegion.Filter): ZLTextRegion? {
            return super.findRegion(x, y, maxDistance, filter)
        }

        override fun onFingerSingleTap(x: Int, y: Int) {
            val highlighting = findHighlighting(x, y, maxSelectionDistance())
            if (highlighting is ZLBookmark) {
                app.runAction(ActionCode.SELECTION_BOOKMARK, highlighting.b)
                return
            }
            // Тап вне области выделения — сбрасываем выделение перед обработкой жеста.
            // Учитываем оба случая: нативное выделение (FB2/EPUB, selection) и plugin (PDF/DJVU, SelectionView).
            if (this@FBReaderView.selection != null || !selection.isEmpty()) {
                app.runAction(ActionCode.SELECTION_CLEAR)
            }
            super.onFingerSingleTap(x, y)
        }

        override fun onFingerSingleTapLastResort(x: Int, y: Int) {
            if (widget is ScrollWidget)
                onFingerSingleTapLastResort(checkNotNull((widget as ScrollWidget).gesturesListener.e) { "No touch event" })
            else
                super.onFingerSingleTapLastResort(x, y)
        }

        fun onFingerSingleTapLastResort(e: MotionEvent) {
            setContext()
            super.onFingerSingleTapLastResort(e.x.toInt(), e.y.toInt())
        }

        override fun twoColumnView(): Boolean {
            if (widget is ScrollWidget)
                return false
            return super.twoColumnView()
        }

        override fun canScroll(index: ZLViewEnums.PageIndex): Boolean {
            val pv = pluginview
            return if (pv != null) pv.canScroll(index) else super.canScroll(index)
        }

        @Synchronized
        override fun onScrollingFinished(pageIndex: ZLViewEnums.PageIndex) {
            val pv = pluginview
            if (pv != null) {
                if (pv.onScrollingFinished(pageIndex))
                    requireWidget().reset()
            } else {
                super.onScrollingFinished(pageIndex)
            }
            this@FBReaderView.onScrollingFinished(pageIndex)
            if (widget is ZLAndroidWidget)
                (widget as PagerWidget).updateOverlays()
        }

        @Synchronized
        override fun pagePosition(): ZLTextView.PagePosition {
            val pv = pluginview
            return if (pv != null) pv.pagePosition() else super.pagePosition()
        }

        override fun gotoHome() {
            val pv = pluginview
            if (pv != null)
                pv.gotoPosition(ZLTextFixedPosition(0, 0, 0))
            else
                super.gotoHome()
            resetNewPosition()
        }

        @Synchronized
        override fun gotoPage(page: Int) {
            val pv = pluginview
            if (pv != null)
                pv.gotoPosition(ZLTextFixedPosition(page - 1, 0, 0))
            else
                super.gotoPage(page)
            resetNewPosition()
        }

        @Synchronized
        override fun paint(context: ZLPaintContext, pageIndex: ZLViewEnums.PageIndex) {
            super.paint(context, pageIndex)
        }

        override val selectionStartY: Int
            get() {
                val sel = this@FBReaderView.selection
                return sel?.getSelectionStartY() ?: super.selectionStartY
            }

        override val selectionEndY: Int
            get() {
                val sel = this@FBReaderView.selection
                return sel?.getSelectionEndY() ?: super.selectionEndY
            }

        inner class FooterNew : FBView.FooterNewStyle() {
            override fun buildInfoString(pagePosition: ZLTextView.PagePosition, separator: String?): String = ""
        }

        inner class FooterOld : FBView.FooterOldStyle() {
            override fun buildInfoString(pagePosition: ZLTextView.PagePosition, separator: String?): String = ""
        }
    }

    inner class FBApplicationWindow : ZLApplicationWindow {
        override fun setWindowTitle(title: String) {
            this@FBReaderView.title = title
        }

        override fun showErrorMessage(resourceKey: String) {
        }

        override fun showErrorMessage(resourceKey: String, parameter: String) {
        }

        override fun createExecutor(key: String): ZLApplication.SynchronousExecutor? = null

        override fun processException(e: Exception) {
        }

        override fun refresh() {
            if (widget is PagerWidget)
                (widget as PagerWidget).updateOverlays()
        }

        override fun getViewWidget(): ZLViewWidget? = widget

        override fun close() {
        }

        override fun getBatteryLevel(): Int = battery
    }

    inner class FBReaderApp(context: Context) : org.geometerplus.fbreader.fbreader.FBReaderApp(Storage.Info(context), BookCollectionShadow()) {
        override val currentTOCElement: TOCTree?
            get() {
                val m = model ?: return null
                val pv = pluginview
                return if (pv != null) pv.getCurrentTOCElement(m.tocTree) else super.currentTOCElement
            }
    }

}
