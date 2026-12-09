package com.github.axet.bookreader.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import com.github.axet.androidlibrary.widgets.ThemeUtils
import com.github.axet.bookreader.app.PluginView
import com.github.axet.bookreader.app.Reflow
import java.util.HashSet
import org.geometerplus.zlibrary.ui.android.view.ZLAndroidWidget

class SearchView(view: FBReaderView, bb: PluginView.Search.Bounds?, info: Reflow.Info?) {
    val words: ArrayList<View> = ArrayList()
    var fb: FBReaderView = view
    var padding: Int = 0
    var clip: Int = 0

    init {
        clip = if (fb.widget is ScrollWidget)
            (fb.widget as ScrollWidget).getMainAreaHeight()
        else
            (fb.widget as ZLAndroidWidget).mainAreaHeight
        padding = ThemeUtils.dp2px(fb.context, SelectionView.SELECTION_PADDING.toFloat())
        run build@{
            if (bb == null)
                return@build
            var rr = bb.rr ?: return@build
            val pv = checkNotNull(fb.pluginview) { "SearchView requires pluginview" }
            if (pv.reflow) {
                rr = pv.boundsUpdate(rr, checkNotNull(info) { "Reflow info required" })
                bb.rr = rr
            }
            val highlight = bb.highlight
            val hh: HashSet<Rect>? = if (highlight != null) {
                if (pv.reflow)
                    HashSet(pv.boundsUpdate(highlight, checkNotNull(info) { "Reflow info required" }).toList())
                else
                    HashSet(highlight.toList())
            } else null
            for (l in rr) {
                val lp = ViewGroup.MarginLayoutParams(l.width(), l.height())
                val v = WordView(fb.context)
                v.layoutParams = lp
                v.tag = l
                if (hh != null && hh.contains(l))
                    v.setBackgroundColor(SelectionView.SELECTION_ALPHA shl 24 or 0x00AA00)
                else
                    v.setBackgroundColor(SelectionView.SELECTION_ALPHA shl 24 or checkNotNull(fb.app.bookTextView.getHighlightingBackgroundColor()) { "No highlighting color" }.intValue())
                words.add(v)
                fb.addView(v)
            }
        }
    }

    fun update(x: Int, y: Int) {
        for (v in words) {
            val l = v.tag as Rect
            val lp = v.layoutParams as ViewGroup.MarginLayoutParams
            lp.leftMargin = x + l.left - padding
            lp.topMargin = y + l.top - padding
            lp.width = l.width() + 2 * padding
            lp.height = l.height() + 2 * padding
            v.requestLayout()
        }
    }

    fun hide() {
        for (v in words)
            v.visibility = View.GONE
    }

    fun show() {
        for (v in words)
            v.visibility = View.VISIBLE
    }

    fun close() {
        val old = ArrayList(words)
        // can be called during RelativeLayout onLayout
        fb.post {
            for (v in old)
                fb.removeView(v)
        }
        words.clear()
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
