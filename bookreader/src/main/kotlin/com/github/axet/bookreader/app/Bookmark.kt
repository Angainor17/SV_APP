package com.github.axet.bookreader.app

import java.util.ArrayList
import org.geometerplus.zlibrary.text.view.ZLTextPosition
import org.json.JSONArray
import org.json.JSONObject

open class Bookmark {
    var last: Long = 0 // last change event

    var name: String? = null

    var text: String? = null

    var color: Int = 0

    var start: ZLTextPosition? = null

    var end: ZLTextPosition? = null

    var coverUrl: String? = null // обложка книги на момент создания закладки

    var bookFileUri: String? = null // URI файла книги для навигации

    var sentenceBefore: String? = null // текст предложения до заметки (для контекста)

    var sentenceAfter: String? = null // текст предложения после заметки (для контекста)

    constructor()

    constructor(b: Bookmark) {
        last = b.last
        name = b.name
        text = b.text
        color = b.color
        start = b.start
        end = b.end
        coverUrl = b.coverUrl
        bookFileUri = b.bookFileUri
        sentenceBefore = b.sentenceBefore
        sentenceAfter = b.sentenceAfter
    }

    constructor(t: String, s: ZLTextPosition, e: ZLTextPosition) {
        last = System.currentTimeMillis()
        text = t
        start = s
        end = e
    }

    constructor(j: JSONObject) {
        load(j)
    }

    fun load(j: JSONObject) {
        last = j.optLong("last")
        name = j.optString("name")
        text = j.optString("text")
        color = j.optInt("color")
        start = Storage.loadPosition(j.optJSONArray("start"))
        end = Storage.loadPosition(j.optJSONArray("end"))
        coverUrl = j.optString("coverUrl", null)
        bookFileUri = j.optString("bookFileUri", null)
        sentenceBefore = j.optString("sentenceBefore", null)
        sentenceAfter = j.optString("sentenceAfter", null)
    }

    fun save(): JSONObject {
        val j = JSONObject()
        j.put("last", last)
        if (name != null)
            j.put("name", name)
        j.put("text", text)
        j.put("color", color)
        val s = Storage.savePosition(start)
        if (s != null)
            j.put("start", s)
        val e = Storage.savePosition(end)
        if (e != null)
            j.put("end", e)
        if (coverUrl != null)
            j.put("coverUrl", coverUrl)
        if (bookFileUri != null)
            j.put("bookFileUri", bookFileUri)
        if (sentenceBefore != null)
            j.put("sentenceBefore", sentenceBefore)
        if (sentenceAfter != null)
            j.put("sentenceAfter", sentenceAfter)
        return j
    }
}

open class Bookmarks : ArrayList<Bookmark> {
    constructor() : super()

    constructor(bb: Bookmarks) : super() {
        for (b in bb)
            add(Bookmark(b))
    }

    constructor(a: JSONArray) : super() {
        load(a)
    }

    fun save(): JSONArray {
        val a = JSONArray()
        for (b in this)
            a.put(b.save())
        return a
    }

    fun load(json: JSONArray) {
        for (i in 0 until json.length())
            add(Bookmark(json.getJSONObject(i)))
    }

    fun getBookmarks(page: PluginView.Selection.Page): ArrayList<Bookmark> {
        val list = ArrayList<Bookmark>()
        for (b in this) {
            if (b.start?.paragraphIndex == page.page || b.end?.paragraphIndex == page.page)
                list.add(b)
        }
        return list
    }
}
