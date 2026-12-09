package com.github.axet.bookreader.app

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.github.axet.androidlibrary.app.Storage as AxetStorage
import com.github.axet.androidlibrary.widgets.WebViewCustom
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.util.HashMap
import java.util.TreeMap
import org.apache.commons.io.IOUtils
import org.geometerplus.fbreader.fbreader.FBView
import org.geometerplus.zlibrary.core.view.ZLPaintContext
import org.geometerplus.zlibrary.text.view.ZLTextFixedPosition
import org.geometerplus.zlibrary.text.view.ZLTextPosition
import org.geometerplus.zlibrary.text.view.ZLTextViewBase
import org.json.JSONObject

open class RecentInfo {
    var created: Long = 0 // date added to the my readings

    var last: Long = 0 // last write time

    var position: ZLTextPosition? = null

    var authors: String? = null

    var title: String? = null

    var coverUrl: String? = null // путь к обложке книги

    var bookFileUri: String? = null // URI файла книги для навигации

    var scales: MutableMap<String, ZLPaintContext.ScalingType> = HashMap() // individual scales

    var scale: ZLTextViewBase.ImageFitting? = null // all images

    var fontsize: Int? = null // FBView size or Reflow / 100

    var fontsizes: MutableMap<String, Int> = TreeMap() // per device fontsize

    var bookmarks: Bookmarks? = null

    constructor()

    constructor(info: RecentInfo) {
        created = info.created
        last = info.last
        info.position?.let { position = ZLTextFixedPosition(it) }
        authors = info.authors
        title = info.title
        coverUrl = info.coverUrl
        bookFileUri = info.bookFileUri
        scale = info.scale
        scales = HashMap(info.scales)
        fontsize = info.fontsize
        info.bookmarks?.let { bookmarks = Bookmarks(it) }
    }

    constructor(context: Context, f: File) {
        try {
            val inputStream = FileInputStream(f)
            load(context, inputStream)
        } catch (e: Exception) {
            throw StorageException("Unable to load recent info from $f", e)
        }
    }

    constructor(context: Context, u: Uri) {
        try {
            val resolver = context.contentResolver
            val inputStream: InputStream
            val s = u.scheme
            if (s == ContentResolver.SCHEME_CONTENT) {
                inputStream = checkNotNull(resolver.openInputStream(u)) { "Cannot open $u" }
            } else if (s == ContentResolver.SCHEME_FILE) {
                inputStream = FileInputStream(AxetStorage.getFile(u))
            } else {
                throw AxetStorage.UnknownUri()
            }
            load(context, inputStream)
        } catch (e: Exception) {
            throw StorageException("Unable to load recent info from $u", e)
        }
    }

    constructor(context: Context, o: JSONObject) {
        load(context, o)
    }

    fun load(context: Context, inputStream: InputStream) {
        val json = IOUtils.toString(inputStream, Charset.defaultCharset())
        val j = JSONObject(json)
        load(context, j)
        inputStream.close()
    }

    fun load(context: Context, o: JSONObject) {
        created = o.optLong("created", 0)
        last = o.getLong("last")
        authors = o.optString("authors", null)
        title = o.optString("title", null)
        position = Storage.loadPosition(o.optJSONArray("position"))
        coverUrl = o.optString("coverUrl", null)
        bookFileUri = o.optString("bookFileUri", null)
        val scaleStr = o.optString("scale")
        if (scaleStr != null && scaleStr.isNotEmpty())
            scale = imageFittingValueOf(scaleStr)
        val scalesObj = o.opt("scales")
        if (scalesObj != null) {
            val map = WebViewCustom.toMap(scalesObj as JSONObject)
            for (key in map.keys) {
                val v = map[key] as String
                scales[key] = ZLPaintContext.ScalingType.valueOf(v)
            }
        }
        val fontsizeId = "fontsize_" + Storage.getAndroidId(context)
        fontsize = o.optInt(fontsizeId, -1)
        if (fontsize == -1)
            fontsize = null
        val kk = o.keys()
        while (kk.hasNext()) {
            val k = kk.next()
            if (k.startsWith("fontsize_") && k != fontsizeId)
                fontsizes[k] = o.optInt(k)
        }
        val b = o.optJSONArray("bookmarks")
        if (b != null && b.length() > 0)
            bookmarks = Bookmarks(b)
    }

    fun save(context: Context): JSONObject {
        val o = JSONObject()
        o.put("created", created)
        o.put("last", last)
        o.put("authors", authors)
        o.put("title", title)
        if (coverUrl != null)
            o.put("coverUrl", coverUrl)
        if (bookFileUri != null)
            o.put("bookFileUri", bookFileUri)
        val p = Storage.savePosition(position)
        if (p != null)
            o.put("position", p)
        scale?.let { o.put("scale", it.name) }
        if (!scales.isEmpty())
            o.put("scales", WebViewCustom.toJSON(scales))
        if (fontsize != null)
            o.put("fontsize_" + Storage.getAndroidId(context), fontsize)
        for (k in fontsizes.keys)
            o.put(k, fontsizes[k])
        bookmarks?.let { if (it.size > 0) o.put("bookmarks", it.save()) }
        return o
    }

    fun merge(info: RecentInfo) {
        if (created > info.created)
            created = info.created
        if (position == null || last < info.last)
            position = info.position?.let { ZLTextFixedPosition(it) }
        if (authors == null || last < info.last)
            authors = info.authors
        if (title == null || last < info.last)
            title = info.title
        if (scale == null || last < info.last)
            scale = info.scale
        for (k in info.scales.keys) {
            val v = info.scales.getValue(k)
            if (last < info.last) // replace with new values
                scales[k] = v
            else if (!scales.containsKey(k)) // only add non existent values to the list
                scales[k] = v
        }
        if (fontsize == null || last < info.last)
            fontsize = info.fontsize
        merge(info.fontsizes, info.last)
        val mine = bookmarks
        val theirs = info.bookmarks
        if (mine == null) {
            bookmarks = theirs
        } else if (theirs != null) {
            for (b in theirs) {
                var found = false
                for (i in 0 until mine.size) {
                    val m = mine[i]
                    val bs = checkNotNull(b.start)
                    val be = checkNotNull(b.end)
                    if (bs.samePositionAs(checkNotNull(m.start)) && be.samePositionAs(checkNotNull(m.end)) && m.last < b.last) {
                        found = true
                        mine[i] = b
                    }
                }
                if (!found)
                    mine.add(b)
            }
        }
    }

    fun merge(fontsizes: MutableMap<String, Int>, last: Long) {
        for (k in fontsizes.keys) {
            if (!this.fontsizes.containsKey(k) || this.last < last)
                this.fontsizes[k] = fontsizes.getValue(k)
        }
    }
}
