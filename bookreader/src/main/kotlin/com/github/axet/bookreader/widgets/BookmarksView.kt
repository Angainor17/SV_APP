package com.github.axet.bookreader.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import com.github.axet.bookreader.app.Bookmarks
import com.github.axet.bookreader.app.PluginView
import com.github.axet.bookreader.app.Reflow
import org.geometerplus.zlibrary.ui.android.view.ZLAndroidWidget

open class BookmarksView(view: FBReaderView, page: PluginView.Selection.Page, bms: Bookmarks?, info: Reflow.Info?) {
    val bookmarks: ArrayList<View> = ArrayList()
    var fb: FBReaderView = view
    var clip: Int = 0

    init {
        clip = if (fb.widget is ScrollWidget)
            (fb.widget as ScrollWidget).getMainAreaHeight()
        else
            (fb.widget as ZLAndroidWidget).mainAreaHeight
        run build@{
            if (bms == null)
                return@build
            val ll = bms.getBookmarks(page)
            if (ll == null)
                return@build
            val pv = checkNotNull(fb.pluginview) { "BookmarksView requires pluginview" }
            for (l in ll) {
                val s = pv.select(checkNotNull(l.start), checkNotNull(l.end))
                if (s == null)
                    return@build
                val bb = s.getBounds(page)
                s.close()
                val bbRr = checkNotNull(bb?.rr) { "Selection bounds missing" }
                val rr: Array<Rect>
                if (pv.reflow)
                    rr = pv.boundsUpdate(bbRr, checkNotNull(info) { "Reflow info required" })
                else
                    rr = bbRr
                val kk = SelectionView.lines(rr)
                for (r in kk) {
                    val lp = ViewGroup.MarginLayoutParams(r.width(), r.height())
                    val v = WordView(fb.context)
                    v.layoutParams = lp
                    v.tag = r
                    v.setOnClickListener {
                        fb.listener?.onEditBookmark(l)
                    }
                    val color = if (l.color == 0) checkNotNull(fb.app.bookTextView.getHighlightingBackgroundColor()) { "No highlighting color" }.intValue() else l.color
                    v.setBackgroundColor(SelectionView.SELECTION_ALPHA shl 24 or (color and 0xffffff))
                    addView(v)
                }
            }
        }
    }

    open fun addView(v: View) {
        bookmarks.add(v)
        fb.addView(v)
    }

    fun update(x: Int, y: Int) {
        for (v in bookmarks) {
            val l = v.tag as Rect
            val lp = v.layoutParams as ViewGroup.MarginLayoutParams
            lp.leftMargin = x + l.left
            lp.topMargin = y + l.top
            lp.width = l.width()
            lp.height = l.height()
            v.requestLayout()
        }
    }

    fun hide() {
        for (v in bookmarks)
            v.visibility = View.GONE
    }

    fun show() {
        for (v in bookmarks)
            v.visibility = View.VISIBLE
    }

    fun close() {
        val old = ArrayList(bookmarks) // can be called during RelativeLayout onLayout
        fb.post {
            for (v in old)
                fb.removeView(v)
        }
        bookmarks.clear()
    }

    inner class WordView(context: Context) : View(context) {
        override fun draw(canvas: Canvas) {
            val c = canvas.clipBounds
            c.bottom = clip - top
            canvas.clipRect(c)
            super.draw(canvas)
        }
    }
}
