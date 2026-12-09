package com.github.axet.bookreader.widgets

import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import com.github.axet.androidlibrary.preferences.AboutPreferenceCompat
import com.github.axet.bookreader.app.PluginView
import com.github.axet.bookreader.app.Reflow
import org.geometerplus.fbreader.bookmodel.BookModel
import org.geometerplus.fbreader.fbreader.ActionCode

class LinksView(view: FBReaderView, ll: Array<PluginView.Link>?, info: Reflow.Info?) {
    val links: ArrayList<View> = ArrayList()
    var fb: FBReaderView = view

    init {
        run build@{
            if (ll == null)
                return@build
            val pv = checkNotNull(fb.pluginview) { "LinksView requires pluginview" }
            for (l in ll) {
                val rect = checkNotNull(l.rect) { "Link without rect" }
                val rr: Array<Rect>
                if (pv.reflow) {
                    rr = pv.boundsUpdate(arrayOf(rect), checkNotNull(info) { "Reflow info required" })
                    if (rr.isEmpty())
                        continue
                } else {
                    rr = arrayOf(rect)
                }
                for (r in rr) {
                    val lp = ViewGroup.MarginLayoutParams(r.width(), r.height())
                    val v = View(fb.context)
                    v.layoutParams = lp
                    v.tag = r
                    v.setOnClickListener {
                        if (l.index != -1)
                            fb.app.runAction(ActionCode.PROCESS_HYPERLINK, BookModel.Label(null, l.index))
                        else
                            AboutPreferenceCompat.openUrlDialog(fb.context, l.url)
                    }
                    links.add(v)
                    fb.addView(v)
                }
            }
        }
    }

    fun update(x: Int, y: Int) {
        for (v in links) {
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
        for (v in links)
            v.visibility = View.GONE
    }

    fun show() {
        for (v in links)
            v.visibility = View.VISIBLE
    }

    fun close() {
        val old = ArrayList(links)
        // can be called during RelativeLayout onLayout
        fb.post {
            for (v in old)
                fb.removeView(v)
        }
        links.clear()
    }
}
