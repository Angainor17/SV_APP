package com.github.axet.bookreader.widgets

import android.animation.TimeAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.core.view.GestureDetectorCompat
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.axet.androidlibrary.widgets.ThemeUtils
import com.github.axet.androidlibrary.widgets.TopAlwaysSmoothScroller
import com.github.axet.bookreader.app.Bookmark
import com.github.axet.bookreader.app.Plugin
import com.github.axet.bookreader.app.PluginView
import com.github.axet.bookreader.app.Reflow
import java.util.ArrayList
import java.util.HashSet
import java.util.Locale
import java.util.TreeMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.geometerplus.fbreader.fbreader.options.PageTurningOptions
import org.geometerplus.zlibrary.core.view.ZLViewEnums
import org.geometerplus.zlibrary.core.view.ZLViewWidget
import org.geometerplus.zlibrary.text.view.ZLTextElementAreaVector
import org.geometerplus.zlibrary.text.view.ZLTextFixedPosition
import org.geometerplus.zlibrary.text.view.ZLTextPosition
import org.geometerplus.zlibrary.text.view.ZLTextRegion
import org.geometerplus.zlibrary.ui.android.view.ZLAndroidPaintContext

class ScrollWidget(view: FBReaderView) : RecyclerView(view.context), ZLViewWidget {

    internal val fb: FBReaderView = view

    /** Существует только для PDF/DjVu/CBZ; обращение из текстового режима — ошибка инварианта. */
    private val pluginView: PluginView
        get() = checkNotNull(fb.pluginview) {
            "pluginview is null: operation requires a plugin book (PDF/DjVu/CBZ)"
        }

    /** Активный reflower; доступен только в reflow-режиме. */
    private val pluginReflower: Reflow
        get() = checkNotNull(pluginView.reflower) {
            "reflower is null: operation requires active reflow"
        }

    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var lm: LinearLayoutManager

    val adapter: ScrollAdapter

    internal val gesturesListener: ScrollGestures

    init {
        adapter = ScrollAdapter()
        gesturesListener = ScrollGestures(this)

        lm = object : LinearLayoutManager(fb.context) {
            var idley: Int = 0
            var idleJob: Job? = null

            fun runIdle() {
                if (idley >= 0) {
                    val page = findLastPage()
                    val next = page + 1
                    if (next < adapter.pages.size) {
                        val h = findViewHolderForAdapterPosition(next)
                        h?.itemView?.draw(Canvas())
                    }
                } else {
                    val page = findFirstPage()
                    val prev = page - 1
                    if (prev >= 0) {
                        val h = findViewHolderForAdapterPosition(prev)
                        h?.itemView?.draw(Canvas())
                    }
                }
            }

            override fun scrollVerticallyBy(dy: Int, recycler: RecyclerView.Recycler, state: RecyclerView.State): Int {
                val off = super.scrollVerticallyBy(dy, recycler, state)
                if (fb.pluginview != null)
                    updateOverlays()
                idley = dy
                idleJob?.cancel()
                return off
            }

            override fun smoothScrollToPosition(recyclerView: RecyclerView, state: RecyclerView.State, position: Int) {
                val pm = fb.context.getSystemService(Context.POWER_SERVICE) as PowerManager
                if (pm.isPowerSaveMode) {
                    scrollToPositionWithOffset(position, 0)
                    idley = position - findFirstPage()
                    onScrollStateChanged(RecyclerView.SCROLL_STATE_IDLE)
                } else {
                    val smoothScroller = TopAlwaysSmoothScroller(recyclerView.context)
                    smoothScroller.targetPosition = position
                    startSmoothScroll(smoothScroller)
                }
            }

            override fun onScrollStateChanged(state: Int) {
                super.onScrollStateChanged(state)
                idleJob?.cancel()
                idleJob = scope.launch {
                    delay(1000)
                    runIdle()
                }
            }

            override fun onLayoutCompleted(state: RecyclerView.State) {
                super.onLayoutCompleted(state)
                if (fb.pluginview != null)
                    updateOverlays()
            }

            override fun getExtraLayoutSpace(state: RecyclerView.State): Int {
                return getMainAreaHeight()
            }

            override fun onDetachedFromWindow(view: RecyclerView, recycler: RecyclerView.Recycler) {
                super.onDetachedFromWindow(view, recycler)
                idleJob?.cancel()
            }
        }

        layoutManager = lm
        (this as RecyclerView).adapter = adapter

        val dividerItemDecoration = DividerItemDecoration(fb.context, DividerItemDecoration.VERTICAL)
        addItemDecoration(dividerItemDecoration)

        setPadding(0, 0, 0, height - getMainAreaHeight()) // footer height

        itemAnimator = null

        fb.config.setValue(fb.app.pageTurningOptions.fingerScrolling, PageTurningOptions.FingerScrollingType.byFlick)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!scope.isActive) scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope.cancel()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (gesturesListener.onTouchEvent(e))
            return true
        return super.onTouchEvent(e)
    }

    fun findView(e: MotionEvent): ScrollAdapter.PageView? {
        return findView(e.x, e.y)
    }

    fun findView(x: Float, y: Float): ScrollAdapter.PageView? {
        for (i in 0 until lm.childCount) {
            val view = lm.getChildAt(i) as? ScrollAdapter.PageView ?: continue
            if (view.left < view.right && view.top < view.bottom && x >= view.left && x < view.right && y >= view.top && y < view.bottom)
                return view
        }
        return null
    }

    fun findRegionView(soul: ZLTextRegion.Soul): ScrollAdapter.PageView? {
        for (h in adapter.holders) {
            val view = h.page
            if (view.text?.getRegion(soul) != null)
                return view
        }
        return null
    }

    fun findViewPage(c: ScrollAdapter.PageCursor): ScrollAdapter.PageView? {
        for (h in adapter.holders) {
            val pos = h.adapterPosition
            val p = adapter.pages[pos]
            if (p.equals(c))
                return h.page
        }
        return null
    }

    fun findUnion(bm: Bookmark): Rect? {
        var union: Rect? = null
        for (i in 0 until lm.childCount) {
            val view = lm.getChildAt(i) as ScrollAdapter.PageView
            val text = view.text
            if (text != null) {
                val r = FBReaderView.findUnion(text.areas(), bm)
                if (r != null) {
                    r.offset(view.left, view.top)
                    if (union == null)
                        union = r
                    else
                        union.union(r)
                }
            }
        }
        return union
    }

    override fun reset() {
        postInvalidate()
    }

    override fun repaint() {
    }

    fun getViewPercent(view: View): Int {
        var h = 0
        val b = getMainAreaHeight()
        if (view.bottom > 0)
            h = view.bottom // visible height
        if (b < view.bottom)
            h -= view.bottom - b
        if (view.top > 0)
            h -= view.top
        return h * 100 / view.height
    }

    fun findFirstPage(): Int {
        val hp15 = TreeMap<Int, View>()
        val hp100 = TreeMap<Int, View>()
        val hp0 = TreeMap<Int, View>()
        for (i in 0 until lm.childCount) {
            val view = lm.getChildAt(i) ?: continue
            val hp = getViewPercent(view)
            if (hp > 15) // add only views atleast 15% visible
                hp15[view.top] = view
            if (hp == 100)
                hp100[view.top] = view
            if (hp > 0)
                hp0[view.top] = view
        }
        var v: View? = null
        for (key in hp100.keys) {
            v = hp15[key]
            break
        }
        if (v == null) {
            for (key in hp15.keys) {
                v = hp15[key]
                break
            }
        }
        if (v == null) {
            for (key in hp15.keys) {
                v = hp0[key]
                break
            }
        }
        if (v != null)
            return (v as? ScrollAdapter.PageView)?.holder?.adapterPosition ?: -1
        return -1
    }

    fun findLastPage(): Int {
        val hp0 = TreeMap<Int, View>()
        for (i in 0 until lm.childCount) {
            val v = lm.getChildAt(i) ?: continue
            val hp = getViewPercent(v)
            if (hp > 0)
                hp0[v.top] = v
        }
        if (hp0.isEmpty())
            return -1
        val v = hp0.lastEntry().value as? ScrollAdapter.PageView ?: return -1
        return v.holder?.adapterPosition ?: -1
    }

    override fun startManualScrolling(x: Int, y: Int, direction: ZLViewEnums.Direction) {
    }

    override fun scrollManuallyTo(x: Int, y: Int) {
    }

    override fun startAnimatedScrolling(pageIndex: ZLViewEnums.PageIndex, x: Int, y: Int, direction: ZLViewEnums.Direction, speed: Int) {
        startAnimatedScrolling(pageIndex, direction, speed)
    }

    override fun startAnimatedScrolling(pageIndex: ZLViewEnums.PageIndex, direction: ZLViewEnums.Direction, speed: Int) {
        var pos = findFirstPage()
        if (pos == -1)
            return
        when (pageIndex) {
            ZLViewEnums.PageIndex.next -> pos++
            ZLViewEnums.PageIndex.previous -> pos--
            else -> {}
        }
        if (pos < 0 || pos >= adapter.pages.size)
            return
        smoothScrollToPosition(pos)
    }

    override fun startAnimatedScrolling(x: Int, y: Int, speed: Int) {
    }

    override fun getScreenBrightness(): Int {
        return gesturesListener.brightness.getScreenBrightness()
    }

    override fun setScreenBrightness(percent: Int) {
        gesturesListener.brightness.setScreenBrightness(percent)
        postInvalidate()
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
    }

    override fun draw(c: Canvas) {
        if (adapter.size.w != width || adapter.size.h != height) { // reset for textbook and reflow mode only
            adapter.reset()
        }
        super.draw(c)
        updatePosition()
        drawFooter(c)
        fb.invalidateFooter()
    }

    fun updatePosition() { // position can vary depend on which page drawn, restore it after every draw
        val first = findFirstPage()
        if (first == -1)
            return

        val c = adapter.pages[first]

        val pos: ZLTextPosition = c.start ?: c.end ?: return
        val pluginview = fb.pluginview
        val delayed = fb.scrollDelayed

        if (pluginview != null && pluginview.reflow) {
            val start = c.start
            if (start == null) {
                val end = c.end ?: return
                var p = end.paragraphIndex
                val i = end.elementIndex - 1
                if (i < 0)
                    p = p - 1
                pluginview.current.pageNumber = p
            } else {
                pluginview.current.pageNumber = start.paragraphIndex
            }
            fb.clearReflowPage() // reset reflow page, since we treat pageOffset differently for reflower/full page view
        } else {
            adapter.open(c)
            if (delayed != null) {
                if (pluginview != null) {
                    val info = pluginview.getPageInfo(width, height, c) ?: return
                    for (p in adapter.pages) {
                        val pStart = p.start
                        if (pStart != null && pStart.paragraphIndex == delayed.paragraphIndex) {
                            var offset: Int
                            if (delayed is ZLTextIndexPosition) {
                                val s = pluginview.select(delayed, delayed.end)
                                val page = pluginview.selectPage(delayed, null, info.w, info.h)
                                val bounds = s?.getBounds(page)
                                s?.close()
                                val rects = bounds?.rr ?: return
                                if (rects.isEmpty())
                                    return
                                val union = SelectionView.union(rects.toList())
                                offset = union.top
                                // Центрирование позиции на экране
                                if (fb.scrollCentered) {
                                    offset = offset - getMainAreaHeight() / 2 + union.height() / 2
                                }
                            } else if (delayed.elementIndex != 0) {
                                offset = (delayed.elementIndex / info.ratio).toInt()
                                // Центрирование позиции на экране
                                if (fb.scrollCentered) {
                                    offset = offset - getMainAreaHeight() / 2
                                }
                            } else {
                                // elementIndex = 0 - просто центрируем страницу
                                offset = if (fb.scrollCentered) -getMainAreaHeight() / 2 else 0
                            }
                            scrollBy(0, offset)
                            adapter.oldTurn = pos
                            fb.scrollDelayed = null
                            fb.scrollCentered = false
                            break
                        }
                    }
                } else {
                    fb.gotoPosition(delayed)
                    adapter.oldTurn = pos
                    fb.scrollDelayed = null
                    fb.scrollCentered = false
                }
            }
        }
        if (!pos.equals(adapter.oldTurn) && scrollState == RecyclerView.SCROLL_STATE_IDLE) {
            fb.onScrollingFinished(ZLViewEnums.PageIndex.current)
            adapter.oldTurn = pos
        }
    }

    fun drawFooter(c: Canvas) {
        if (fb.app.model != null) {
            val footer = fb.app.bookTextView.footerArea
            if (footer == null)
                return
            val context = ZLAndroidPaintContext(
                fb.app.SystemInfo ?: return,
                c,
                ZLAndroidPaintContext.Geometry(
                    width,
                    height,
                    width,
                    footer.height,
                    0,
                    getMainAreaHeight()
                ),
                0
            )
            val voffset = height - footer.height
            c.save()
            c.translate(0f, voffset.toFloat())
            footer.paint(context)
            c.restore()
        }
    }

    fun getMainAreaHeight(): Int {
        val footer = fb.app.bookTextView.footerArea
        return if (footer != null) height - footer.height else height
    }

    fun onReflowerDone() {
        if (fb.search != null) {
            if (fb.searchPagePending != -1) {
                val p = fb.searchPagePending
                fb.post { searchPage(p) }
                fb.searchPagePending = -1
            }
        }
        if (fb.selection != null) {
            fb.post { updateOverlays() }
        }
        val pluginview = fb.pluginview
        val delayed = fb.scrollDelayed
        if (delayed != null && pluginview != null) {
            val reflower = pluginview.reflower
            if (reflower == null) {
                lm.onScrollStateChanged(RecyclerView.SCROLL_STATE_IDLE)
                return
            }
            adapter.loadPages(reflower)
            for (i in adapter.pages.indices) {
                val c = adapter.pages[i]
                val pinfo = pluginview.getPageInfo(width, height, c) ?: continue
                val cStart = c.start
                if (cStart != null && cStart.paragraphIndex == delayed.paragraphIndex) {
                    val info = Reflow.Info(reflower, cStart.elementIndex)
                    val ratio = info.bm.width() / width.toDouble()
                    val ss = ArrayList<Rect>(info.src.keys)
                    ss.sortWith(SelectionView.UL())
                    var offset: Int
                    if (delayed is ZLTextIndexPosition) {
                        val s = pluginview.select(delayed, delayed.end)
                        val page = pluginview.selectPage(delayed, info, pinfo.w, pinfo.h)
                        val bounds = s?.getBounds(page)
                        s?.close()
                        val rects = bounds?.rr ?: continue
                        if (rects.isEmpty())
                            continue
                        val union = SelectionView.union(rects.toList())
                        offset = union.top
                    } else {
                        offset = (delayed.elementIndex / pinfo.ratio * ratio).toInt()
                    }
                    for (s in ss) {
                        if (s.top > offset || s.bottom >= offset) {
                            scrollToPosition(i)
                            val screen = ((s.top - offset) / ratio).toInt()
                            val off = (info.src[s]?.top ?: continue) - screen
                            if (off > 0)
                                scrollBy(0, off)
                            fb.post { updateOverlays() }
                            adapter.oldTurn = ZLTextFixedPosition(cStart)
                            fb.scrollDelayed = null
                            return
                        }
                    }
                }
            }
        }
        lm.onScrollStateChanged(RecyclerView.SCROLL_STATE_IDLE)
    }

    fun overlayRemove(view: ScrollAdapter.PageView) {
        selectionRemove(view)
        linksRemove(view)
        searchRemove(view)
    }

    fun overlaysClose() {
        for (h in adapter.holders)
            overlayRemove(h.page)
    }

    fun updateOverlays() {
        for (h in adapter.holders)
            overlayUpdate(h.page)
    }

    fun overlayUpdate(view: ScrollAdapter.PageView) {
        if (fb.selection != null)
            selectionUpdate(view)
        linksUpdate(view)
        bookmarksUpdate(view)
        if (fb.search != null)  // Call searchUpdate if search is active (not just if view.search exists)
            searchUpdate(view)
    }

    fun linksClose() {
        for (h in adapter.holders)
            linksRemove(h.page)
    }

    fun linksRemove(view: ScrollAdapter.PageView) {
        val links = view.links ?: return
        links.close()
        view.links = null
    }

    fun linksUpdate(view: ScrollAdapter.PageView) {
        val pos = (view.holder?.adapterPosition ?: -1)
        if (pos == -1) {
            linksRemove(view)
        } else {
            val c = adapter.pages[pos]

            val page: PluginView.Selection.Page?

            val start = c.start
            val end = c.end
            if (start == null || end == null)
                page = null
            else
                page = pluginView.selectPage(start, view.info, view.width, view.height)

            if (page != null && (!pluginView.reflow || view.info != null) && view.parent != null) { // cached views has no parrent
                if (view.links == null)
                    view.links = LinksView(fb, pluginView.getLinks(page), view.info)
                var x = view.left
                val y = view.top
                if (view.info != null)
                    x += (view.info?.margin?.left ?: 0)
                view.links?.update(x, y)
            } else {
                linksRemove(view)
            }
        }
    }

    fun bookmarksClose() {
        for (h in adapter.holders)
            bookmarksRemove(h.page)
    }

    fun bookmarksRemove(view: ScrollAdapter.PageView) {
        val bookmarks = view.bookmarks ?: return
        bookmarks.close()
        view.bookmarks = null
    }

    fun bookmarksUpdate(view: ScrollAdapter.PageView) {
        val pos = (view.holder?.adapterPosition ?: -1)
        if (pos == -1) {
            bookmarksRemove(view)
        } else {
            val c = adapter.pages[pos]

            val page: PluginView.Selection.Page?

            val start = c.start
            val end = c.end
            if (start == null || end == null)
                page = null
            else
                page = pluginView.selectPage(start, view.info, view.width, view.height)

            if (page != null && (!pluginView.reflow || view.info != null) && view.parent != null) { // cached views has no parrent
                if (view.bookmarks == null)
                    view.bookmarks = BookmarksView(fb, page, fb.book?.info?.bookmarks, view.info)
                var x = view.left
                val y = view.top
                if (view.info != null)
                    x += (view.info?.margin?.left ?: 0)
                view.bookmarks?.update(x, y)
            } else {
                bookmarksRemove(view)
            }
        }
    }

    fun bookmarksUpdate() {
        for (h in adapter.holders) {
            bookmarksRemove(h.page)
            bookmarksUpdate(h.page)
        }
    }

    fun searchPage(page: Int) {
        if (pluginView.reflow) {
            if (pluginView.reflower != null && pluginReflower.page == page) {
                for (i in 0 until pluginReflower.count()) {
                    val info = Reflow.Info(pluginReflower, i)
                    val pos = ZLTextFixedPosition(page, i, 0)
                    val p = pluginView.selectPage(pos, info, pluginReflower.w, pluginReflower.h)
                    val bb = fb.search?.getBounds(p)
                    val rr = bb?.rr
                    if (bb != null && rr != null) {
                        bb.rr = pluginView.boundsUpdate(rr, info)
                        val highlight = bb.highlight
                        if (highlight != null) {
                            val hh = HashSet(listOf(*pluginView.boundsUpdate(highlight, info)))
                            for (r in bb.rr.orEmpty()) {
                                if (hh.contains(r)) {
                                    adapter.loadPages(pluginReflower)
                                    val pp = adapter.findPos(pos)
                                    if (pp != -1) {
                                        smoothScrollToPosition(pp)
                                        searchClose() // remove all SearchView
                                        updateOverlays()
                                        return
                                    }
                                }
                            }
                        }
                    }
                }
                searchClose() // remove all SearchView
                updateOverlays()
                return // reflow missing for symbol (treated as image)
            }
            fb.searchPagePending = page
            pluginView.gotoPosition(ZLTextFixedPosition(page, 0, 0))
            fb.resetNewPosition()
        } else {
            for (holder in adapter.holders) {
                val pos = holder.adapterPosition
                if (pos != -1) {
                    val c = adapter.pages[pos]
                    val start = c.start
                    if (start != null && start.paragraphIndex == page) {
                        val p = pluginView.selectPage(start, holder.page.info, holder.page.width, holder.page.height)
                        val bb = fb.search?.getBounds(p)
                        val rr = bb?.rr
                        if (bb != null && rr != null) {
                            val highlight = bb.highlight
                            if (highlight != null) {
                                val hh = HashSet(listOf(*highlight))
                                for (r in rr) {
                                    if (hh.contains(r)) {
                                        val h = getMainAreaHeight()
                                        val bottom = top + h
                                        var y = r.top + holder.page.top
                                        if (y > bottom) {
                                            val dy = y - bottom
                                            val pages = dy / height + 1
                                            smoothScrollBy(0, pages * h)
                                        } else {
                                            y = r.bottom + holder.page.top
                                            if (y > bottom) {
                                                val dy = y - bottom
                                                smoothScrollBy(0, dy)
                                            }
                                        }
                                        y = r.bottom + holder.page.top
                                        if (y < top) {
                                            val dy = y - top
                                            val pages = dy / height - 1
                                            smoothScrollBy(0, pages * h)
                                        } else {
                                            y = r.top + holder.page.top
                                            if (y < top) {
                                                val dy = y - top
                                                smoothScrollBy(0, dy)
                                            }
                                        }
                                        searchClose()
                                        updateOverlays()
                                        return
                                    }
                                }
                            }
                            return
                        }
                    }
                }
            }
            val pp = ZLTextFixedPosition(page, 0, 0)
            fb.gotoPluginPosition(pp)
            fb.resetNewPosition()
        }
    }

    fun searchClose() {
        for (h in adapter.holders) {
            searchRemove(h.page)
        }
    }

    fun searchRemove(view: ScrollAdapter.PageView) {
        val search = view.search ?: return
        search.close()
        view.search = null
    }

    fun searchUpdate(view: ScrollAdapter.PageView) {
        val pos = (view.holder?.adapterPosition ?: -1)
        if (pos == -1) {
            searchRemove(view)
        } else {
            val c = adapter.pages[pos]

            val page: PluginView.Selection.Page?

            val start = c.start
            val end = c.end
            if (start == null || end == null) {
                page = null
            } else {
                page = pluginView.selectPage(start, view.info, view.width, view.height)
            }

            if (page != null && (!pluginView.reflow || view.info != null) && view.parent != null) { // cached views has no parrent
                if (view.search == null)
                    view.search = SearchView(fb, fb.search?.getBounds(page), view.info)
                var x = view.left
                val y = view.top
                if (view.info != null)
                    x += (view.info?.margin?.left ?: 0)
                view.search?.update(x, y)
            } else {
                searchRemove(view)
            }
        }
    }

    fun selectionClose() {
        for (h in adapter.holders)
            selectionRemove(h.page)
    }

    fun selectionRemove(view: ScrollAdapter.PageView) {
        val selection = view.selection
        if (selection != null) {
            fb.selection?.remove(selection)
            view.selection = null
        }
    }

    fun selectionUpdate(view: ScrollAdapter.PageView) {
        val pos = (view.holder?.adapterPosition ?: -1)
        if (pos == -1) {
            selectionRemove(view)
            return
        }
        val c = adapter.pages[pos]

        val start = c.start
        val end = c.end
        val page = if (start == null || end == null) {
            null
        } else {
            pluginView.selectPage(start, view.info, view.width, view.height)
        }
        val selectionManager = fb.selection
        if (page == null || selectionManager == null) {
            selectionRemove(view)
            return
        }

        var selected = selectionManager.selection.isSelected(page.page)

        val first: Rect?
        val last: Rect?
        val info = view.info
        if (pluginView.reflow && selected && info != null) {
            val bounds = selectionManager.selection.getBoundsAll(page)
            val ii = ArrayList<Rect>()
            for (b in bounds.orEmpty()) {
                for (s in info.src.keys) {
                    val i = Rect(b)
                    if (i.intersect(s) && (i.height() * 100 / s.height() > SelectionView.ARTIFACT_PERCENTS || b.height() > 0 && i.height() * 100 / b.height() > SelectionView.ARTIFACT_PERCENTS))
                        ii.add(i)
                }
            }
            ii.sortWith(SelectionView.LinesUL(ii))

            var a = false
            var f: Rect? = null
            var i = 0
            while (!a && i < ii.size) {
                f = ii[i]
                val rect = f ?: break
                do {
                    a = selectionManager.selection.isValid(page, PluginView.Selection.Point(rect.left, rect.centerY()))
                } while (!a && ++rect.left < rect.right)
                i++
            }
            first = f

            var b = false
            var l: Rect? = null
            i = ii.size - 1
            while (!b && i >= 0) {
                l = ii[i]
                val rect = l ?: break
                do {
                    b = selectionManager.selection.isValid(page, PluginView.Selection.Point(rect.right, rect.centerY()))
                } while (!b && --rect.right > rect.left)
                i--
            }
            last = l

            val firstRect = first
            val lastRect = last
            val r = if (firstRect != null && lastRect != null) {
                selectionManager.selection.inBetween(
                    page,
                    PluginView.Selection.Point(firstRect.left, firstRect.centerY()),
                    PluginView.Selection.Point(lastRect.right, lastRect.centerY()),
                )
            } else {
                null
            }

            selected = r != null && r
        } else {
            if (pluginView.reflow)
                selected = false
            first = null
            last = null
        }

        if (selected) {
            var selection = view.selection
            if (selection == null) {
                val setter = object : PluginView.Selection.Setter {
                    override fun setStart(x: Int, y: Int) {
                        var pos = NO_POSITION
                        val v = findView(x.toFloat(), y.toFloat())
                        if (v != null) {
                            pos = v.holder?.adapterPosition ?: -1
                            if (pos != -1) {
                                val cc = adapter.pages[pos]
                                val ccStart = cc.start
                                if (ccStart != null) {
                                    val xx = x - v.left
                                    val yy = y - v.top
                                    val selectedPage = pluginView.selectPage(ccStart, v.info, v.width, v.height)
                                    val point = pluginView.selectPoint(v.info, xx, yy)
                                    if (point != null)
                                        selectionManager.selection.setStart(selectedPage, point)
                                }
                            }
                        }
                        selectionUpdate(view)
                        if (pos != -1 && pos != (view.holder?.adapterPosition ?: -1) && v != null)
                            selectionUpdate(v)
                    }

                    override fun setEnd(x: Int, y: Int) {
                        var pos = NO_POSITION
                        val v = findView(x.toFloat(), y.toFloat())
                        if (v != null) {
                            pos = v.holder?.adapterPosition ?: -1
                            if (pos != -1) {
                                val cc = adapter.pages[pos]
                                val ccStart = cc.start
                                if (ccStart != null) {
                                    val xx = x - v.left
                                    val yy = y - v.top
                                    val selectedPage = pluginView.selectPage(ccStart, v.info, v.width, v.height)
                                    val point = pluginView.selectPoint(v.info, xx, yy)
                                    if (point != null)
                                        selectionManager.selection.setEnd(selectedPage, point)
                                }
                            }
                        }
                        selectionUpdate(view)
                        if (pos != -1 && pos != (view.holder?.adapterPosition ?: -1) && v != null)
                            selectionUpdate(v)
                    }

                    override fun getBounds(): PluginView.Selection.Bounds? {
                        val bounds = selectionManager.selection.getBounds(page) ?: return null
                        if (pluginView.reflow) {
                            val rr = bounds.rr
                            if (info != null && rr != null)
                                bounds.rr = pluginView.boundsUpdate(rr, info)

                            val firstRect = first
                            val lastRect = last
                            val a = firstRect?.let {
                                selectionManager.selection.isAbove(page, PluginView.Selection.Point(it.left, it.centerY()))
                            }
                            val b = lastRect?.let {
                                selectionManager.selection.isBelow(page, PluginView.Selection.Point(it.right, it.centerY()))
                            }

                            bounds.start = a != null && !a
                            bounds.end = b != null && !b
                        }
                        return bounds
                    }
                }
                selection = SelectionView.PageView(context, fb.app.bookTextView as FBReaderView.CustomView, setter)
                view.selection = selection
                selectionManager.add(selection)
            }
            var x = view.left
            val y = view.top
            info?.let { x += it.margin.left }
            selectionManager.update(selection, x, y)
        } else {
            selectionRemove(view)
        }
    }

    inner class ScrollAdapter : RecyclerView.Adapter<ScrollAdapter.PageHolder>() {
        val pages = ArrayList<PageCursor>() // adapter items
        var reflowJob: Job? = null
        val size = Plugin.Box() // ScrollView size, after reset
        val invalidates = HashSet<PageHolder>() // pending invalidates
        val holders = ArrayList<PageHolder>() // keep all active holders, including Recycler.mCachedViews
        var oldTurn: ZLTextPosition? = null // last page shown

        fun open(c: PageCursor) {
            val start = c.start
            if (start == null) {
                if (fb.pluginview != null) {
                    pluginView.gotoPosition(c.end)
                    pluginView.onScrollingFinished(ZLViewEnums.PageIndex.previous)
                    pluginView.current.pageOffset = 0 // widget instanceof ScrollView
                    c.update(getCurrent())
                } else {
                    fb.app.bookTextView.gotoPosition(c.end)
                    fb.app.bookTextView.onScrollingFinished(ZLViewEnums.PageIndex.previous)
                    c.update(getCurrent())
                }
            } else {
                if (fb.pluginview != null)
                    pluginView.gotoPosition(start)
                else {
                    val cc = getCurrent()
                    if (!cc.equals(c)) {
                        fb.app.bookTextView.gotoPosition(start, c.end)
                    }
                }
            }
        }

        fun findPage(c: PageCursor): Int {
            val start = c.start
            val end = c.end
            if (start != null && end != null) {
                for (i in pages.indices) {
                    val k = pages[i]
                    if (c.equals(k))
                        return i
                }
            } else if (start == null && end != null) {
                return findPage(end)
            } else if (start != null) {
                return findPage(start)
            }
            return -1
        }

        fun findPage(p: ZLTextPosition): Int {
            for (i in pages.indices) {
                val c = pages[i]
                val start = c.start
                val end = c.end
                if (start != null && end != null) {
                    if (start.compareTo(p) <= 0 && end.compareTo(p) > 0)
                        return i
                } else if (start == null && end != null) {
                    if (end.compareTo(p) > 0)
                        return i
                } else if (start != null) {
                    if (start.compareTo(p) <= 0)
                        return i
                }
            }
            return -1
        }

        fun findPos(p: ZLTextPosition): Int {
            for (i in pages.indices) {
                val start = pages[i].start
                if (start != null && start.samePositionAs(p))
                    return i
            }
            return -1
        }

        fun loadPages(reflow: Reflow) {
            if (pages.size == 0) {
                val last = reflow.count() - 1
                for (i in 0..last) {
                    val pos = ZLTextFixedPosition(reflow.page, i, 0)
                    val end: ZLTextPosition?
                    if (i == last)
                        end = null
                    else
                        end = ZLTextFixedPosition(reflow.page, i + 1, 0)
                    pages.add(PageCursor(pos, end))
                    notifyItemInserted(i)
                }
            }
            val prev = ZLTextFixedPosition(reflow.page - 1, 0, 0)
            val start = ZLTextFixedPosition(reflow.page, 0, 0)
            val next = ZLTextFixedPosition(reflow.page + 1, 0, 0)
            var i = 0
            while (i < pages.size) {
                var c = pages[i]
                val cStart = c.start
                val startTest = cStart != null && cStart.samePositionAs(start)
                val prevTest = cStart != null && c.end != null && cStart.paragraphIndex == prev.paragraphIndex && i == (pages.size - 1)
                if (startTest || prevTest) { // update/add next reflow.count pages
                    val last = reflow.count() - 1
                    var k = 0
                    while (k <= last) {
                        if (i >= pages.size) {
                            c = PageCursor(null, null)
                            pages.add(c)
                            notifyItemInserted(i)
                        } else {
                            c = pages[i]
                        }
                        val pos = ZLTextFixedPosition(reflow.page, k, 0)
                        val pos2: ZLTextPosition?
                        if (k == last)
                            pos2 = null
                        else
                            pos2 = ZLTextFixedPosition(reflow.page, k + 1, 0)
                        c.update(PageCursor(pos, pos2))
                        k++
                        i++
                    }
                    return
                }
                val nextStart = c.start
                if (nextStart != null && nextStart.samePositionAs(next)) { // update/add prev reflow.count pages
                    i--
                    val last = reflow.count() - 1
                    var k = last
                    while (k >= 0) {
                        if (i < 0) {
                            c = PageCursor(null, null)
                            pages.add(0, c)
                            notifyItemInserted(i)
                        } else {
                            c = pages[i]
                        }
                        val pos = ZLTextFixedPosition(reflow.page, k, 0)
                        val pos2: ZLTextPosition?
                        if (k == last)
                            pos2 = ZLTextFixedPosition(start)
                        else
                            pos2 = ZLTextFixedPosition(reflow.page, k + 1, 0)
                        c.update(PageCursor(pos, pos2))
                        k--
                        i--
                    }
                    return
                }
                i++
            }
            throw IllegalStateException("Unable to build reflow pages for the book")
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageHolder {
            return PageHolder(PageView(parent))
        }

        override fun onBindViewHolder(holder: PageHolder, position: Int) {
            holder.page.holder = holder
            holders.add(holder)
        }

        override fun onViewRecycled(holder: PageHolder) {
            super.onViewRecycled(holder)
            holder.page.recycle()
            holder.page.holder = null
            holders.remove(holder)
        }

        override fun getItemCount(): Int {
            return pages.size
        }

        fun reset() { // read current position
            size.w = width
            size.h = height
            if (fb.pluginview != null) {
                if (pluginView.reflower != null)
                    pluginReflower.reset()
            }
            recycledViewPool.clear()
            pages.clear()
            if (fb.app.model != null) {
                fb.app.bookTextView.preparePage((fb.app.bookTextView as FBReaderView.CustomView).createContext(Canvas()), ZLViewEnums.PageIndex.current)
                val c = getCurrent()
                pages.add(c)
                oldTurn = c.start
            }
            postInvalidate()
            notifyDataSetChanged()
        }

        fun getCurrent(): PageCursor {
            if (fb.pluginview != null) {
                if (pluginView.reflow) {
                    if (pluginView.reflower != null) {
                        val s = ZLTextFixedPosition(pluginReflower.page, pluginReflower.index, 0)
                        val e: ZLTextFixedPosition?
                        val index = s.elementIndex + 1
                        if (pluginReflower.count() == -1)
                            e = null
                        else if (index >= pluginReflower.count()) // current points to next page +1
                            e = ZLTextFixedPosition(pluginReflower.page + 1, 0, 0)
                        else
                            e = ZLTextFixedPosition(s.paragraphIndex, index, 0)
                        return PageCursor(s, e)
                    } else {
                        return PageCursor(ZLTextFixedPosition(pluginView.current.pageNumber, 0, 0), null)
                    }
                } else {
                    return PageCursor(pluginView.getPosition(), pluginView.getNextPosition())
                }
            } else {
                return PageCursor(fb.app.bookTextView.startCursor, fb.app.bookTextView.endCursor)
            }
        }

        fun update() {
            if (fb.app.model == null)
                return
            val c = getCurrent()
            var page = 0
            while (page < pages.size) {
                val p = pages[page]
                if (p.equals(c)) {
                    p.update(c)
                    break
                }
                page++
            }
            if (page == pages.size) { // not found == 0
                pages.add(c)
                notifyItemInserted(page)
            }
            if (fb.app.bookTextView.canScroll(ZLViewEnums.PageIndex.previous)) {
                if (page == 0) {
                    pages.add(page, PageCursor(null, c.start))
                    notifyItemInserted(page)
                    page++ // 'c' page moved to + 1
                }
            }
            if (fb.app.bookTextView.canScroll(ZLViewEnums.PageIndex.next)) {
                if (page == pages.size - 1) {
                    page++
                    pages.add(page, PageCursor(c.end, null))
                    notifyItemInserted(page)
                }
            }
        }

        fun processInvalidate() {
            for (h in invalidates) {
                h.page.recycle()
                h.page.invalidate()
            }
        }

        fun processClear() {
            invalidates.clear()
        }

        /**
         * @Воронин Отображает текст на странице
         */
        inner class PageView(parent: ViewGroup) : View(parent.context) {
            var holder: PageHolder? = null
            var time: TimeAnimator? = null
            lateinit var progress: FrameLayout
            lateinit var progressBar: ProgressBar
            lateinit var progressText: TextView
            var bm: Bitmap? = null // cache bitmap
            var cache: PageCursor? = null // cache cursor

            var text: ZLTextElementAreaVector? = null
            var info: Reflow.Info? = null
            var selection: SelectionView.PageView? = null
            var links: LinksView? = null
            var bookmarks: BookmarksView? = null
            var search: SearchView? = null

            init {
                progress = FrameLayout(context)

                progressBar = object : ProgressBar(context) {
                    val mainHandler = Handler(Looper.getMainLooper())

                    override fun draw(canvas: Canvas) {
                        super.draw(canvas)
                        onAttachedToWindow() // startAnimation
                    }

                    override fun getVisibility(): Int {
                        return View.VISIBLE
                    }

                    override fun getWindowVisibility(): Int {
                        return View.VISIBLE
                    }

                    override fun scheduleDrawable(@NonNull who: Drawable, @NonNull what: Runnable, atTime: Long) {
                        if (time != null)
                            mainHandler.postAtTime(what, atTime)
                        else
                            onDetachedFromWindow() // stopAnimation
                    }
                }
                progressBar.isIndeterminate = true
                progress.addView(progressBar, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

                progressText = TextView(context)
                progressText.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                progress.addView(progressText, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
            }

            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val w = getDefaultSize(suggestedMinimumWidth, widthMeasureSpec)
                var h = getMainAreaHeight()
                if (fb.pluginview != null) {
                    if (!pluginView.reflow) {
                        val c = current()
                        if (c != null)
                            h = Math.ceil(pluginView.getPageHeight(w, c)).toInt()
                    }
                }
                setMeasuredDimension(w, h)
            }

            fun current(): PageCursor? {
                val page = holder?.adapterPosition ?: -1
                if (page == -1)
                    return null
                return pages[page]
            }

            override fun onDraw(draw: Canvas) {
                val c = current()
                if (c == null) {
                    invalidate()
                    return
                }
                if (isCached(c)) {
                    drawCache(draw)
                    return
                }
                if (fb.pluginview != null) {
                    if (pluginView.reflow) {
                        var page: Int
                        var index: Int
                        val start = c.start
                        if (start == null) {
                            val end = c.end ?: return
                            var p = end.paragraphIndex
                            var i = end.elementIndex
                            i = i - 1
                            if (i < 0)
                                p = p - 1
                            else
                                c.start = ZLTextFixedPosition(p, i, 0)
                            page = p
                            index = i
                        } else {
                            page = start.paragraphIndex
                            index = start.elementIndex
                        }
                        val w = width
                        val h = height
                        if (reflowJob == null) {
                            if (pluginView.reflower != null) {
                                if (pluginReflower.page != page || pluginReflower.count() == -1 || pluginReflower.w != w || pluginReflower.h != h) {
                                    pluginReflower.close()
                                    pluginView.reflower = null
                                }
                            }
                        }
                        if (pluginView.reflower == null) {
                            if (reflowJob == null) {
                                val pluginview = fb.pluginview ?: return
                                val customView = fb.app.bookTextView as FBReaderView.CustomView
                                val bookInfo = fb.book?.info ?: return
                                val needsStartFix = index < 0
                                reflowJob = scope.launch(Dispatchers.Default) {
                                    val reflower = Reflow(context, w, h, page, customView, bookInfo)
                                    // Страница не отрендерилась: остаёмся на индикаторе загрузки без бесконечных повторов
                                    val bm = pluginview.render(reflower.w, reflower.h, page) ?: return@launch
                                    reflower.load(bm)
                                    if (reflower.count() > 0)
                                        bm.recycle()
                                    var i = index
                                    if (i < 0)
                                        i = reflower.emptyCount() + i
                                    reflower.index = i
                                    withContext(Dispatchers.Main.immediate) {
                                        if (needsStartFix)
                                            c.start = ZLTextFixedPosition(page, i, 0)
                                        pluginview.reflower = reflower
                                        reflowJob = null
                                    }
                                }
                            }
                        }
                        if (reflowJob != null) {
                            if (time == null) {
                                val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                                if (pm.isPowerSaveMode) {
                                    scope.launch {
                                        delay(1000)
                                        invalidate()
                                    }
                                } else {
                                    val animator = TimeAnimator()
                                    time = animator
                                    animator.start()
                                    animator.setTimeListener(object : TimeAnimator.TimeListener {
                                        override fun onTimeUpdate(animation: TimeAnimator, totalTime: Long, deltaTime: Long) {
                                            invalidate()
                                        }
                                    })
                                }
                            }
                            drawProgress(draw, page, index)
                            return
                        }
                        time?.cancel()
                        time = null
                        val canvas = getCanvas(c)
                        pluginView.current.pageNumber = page
                        val pageStart = c.start ?: return
                        pluginReflower.index = pageStart.elementIndex
                        if (pluginReflower.count() > 0) {
                            val bm = pluginReflower.render(pageStart.elementIndex) ?: return
                            val src = Rect(0, 0, bm.width, bm.height)
                            val dst = Rect(fb.app.bookTextView.getLeftMargin(), 0, fb.app.bookTextView.getLeftMargin() + pluginReflower.rw, pluginReflower.h)
                            canvas.drawColor(Color.WHITE) // cache color always white
                            canvas.drawBitmap(bm, src, dst, null) // cache paint always clean
                            info = Reflow.Info(pluginReflower, pageStart.elementIndex)
                        } else { // empty source page?
                            pluginView.drawWallpaper(canvas)
                            pluginReflower.bm?.let { pluginView.drawPage(canvas, w, h, it) }
                        }
                        update()
                        drawCache(draw)
                        onReflowerDone()
                        return
                    }
                    open(c)
                    val bookInfo = fb.book?.info ?: return
                    pluginView.drawOnCanvas(context, draw, width, height, ZLViewEnums.PageIndex.current, fb.app.bookTextView as FBReaderView.CustomView, bookInfo)
                    update()
                } else {
                    open(c)
                    val context = ZLAndroidPaintContext(
                        fb.app.SystemInfo ?: return,
                        draw,
                        ZLAndroidPaintContext.Geometry(
                            width,
                            height,
                            width,
                            height,
                            0,
                            0
                        ),
                        verticalScrollbarWidth
                    )
                    fb.app.bookTextView.paint(context, ZLViewEnums.PageIndex.current)
                    text = fb.app.bookTextView.currentPage.textElementMap
                    fb.app.bookTextView.currentPage.textElementMap = ZLTextElementAreaVector()
                    update()
                }
            }

            fun drawProgress(canvas: Canvas, page: Int, index: Int) {
                canvas.drawColor(Color.GRAY)
                canvas.save()
                canvas.translate((width / 2 - progressBar.measuredWidth / 2).toFloat(), (height / 2 - progressBar.measuredHeight / 2).toFloat())

                val t = "${page + 1}.${if (index == -1) "*" else index}"
                progressText.text = t

                val dp60 = ThemeUtils.dp2px(context, 60f)
                progress.measure(View.MeasureSpec.makeMeasureSpec(dp60, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(dp60, View.MeasureSpec.EXACTLY))
                progress.layout(0, 0, dp60, dp60)
                progress.draw(canvas)

                canvas.restore()
            }

            fun recycle() {
                bm?.recycle()
                bm = null
                info = null
                text = null
                links?.close()
                links = null
                bookmarks?.close()
                bookmarks = null
                search?.close()
                search = null
                selection = null
                time?.cancel()
                time = null
            }

            fun isCached(c: PageCursor): Boolean {
                if (cache == null || cache != c) // should be same 'cache' memory ref
                    return false
                return bm != null
            }

            fun drawCache(draw: Canvas) {
                val bitmap = bm ?: return
                val src = Rect(0, 0, bitmap.width, bitmap.height)
                val dst = Rect(0, 0, width, height)
                draw.drawBitmap(bitmap, src, dst, pluginView.paint)
            }

            fun getCanvas(c: PageCursor): Canvas {
                if (bm != null)
                    recycle()
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
                bm = bitmap
                cache = c
                return Canvas(bitmap)
            }
        }

        inner class PageHolder(val page: PageView) : RecyclerView.ViewHolder(page)

        inner class PageCursor {
            var start: ZLTextPosition? = null
            var end: ZLTextPosition? = null

            constructor(s: ZLTextPosition?, e: ZLTextPosition?) {
                if (s != null)
                    start = ZLTextFixedPosition(s)
                if (e != null)
                    end = ZLTextFixedPosition(e)
            }

            fun equals(p1: ZLTextPosition, p2: ZLTextPosition): Boolean {
                return p1.charIndex == p2.charIndex && p1.elementIndex == p2.elementIndex && p1.paragraphIndex == p2.paragraphIndex
            }

            override fun equals(other: Any?): Boolean {
                val p = other as PageCursor
                val ownStart = start
                val otherStart = p.start
                if (ownStart != null && otherStart != null) {
                    if (equals(ownStart, otherStart))
                        return true
                }
                val ownEnd = end
                val otherEnd = p.end
                if (ownEnd != null && otherEnd != null) {
                    return equals(ownEnd, otherEnd)
                }
                return false
            }

            fun update(c: PageCursor) {
                if (c.start != null)
                    start = c.start
                if (c.end != null)
                    end = c.end
            }

            override fun toString(): String {
                var str = ""
                val format = "[%d,%d,%d]"
                val ownStart = start
                val ownEnd = end
                if (ownStart == null)
                    str += "- "
                else
                    str += String.format(Locale.ROOT, format, ownStart.paragraphIndex, ownStart.elementIndex, ownStart.charIndex)
                if (ownEnd == null)
                    str += " -"
                else {
                    if (ownStart != null)
                        str += " - "
                    str += String.format(Locale.ROOT, format, ownEnd.paragraphIndex, ownEnd.elementIndex, ownEnd.charIndex)
                }
                return str
            }
        }
    }
}
