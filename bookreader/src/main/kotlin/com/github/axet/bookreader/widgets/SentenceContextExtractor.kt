package com.github.axet.bookreader.widgets

import com.github.axet.bookreader.app.Bookmark
import com.github.axet.bookreader.domain.cleanBookmarkText
import org.geometerplus.zlibrary.text.model.ZLTextParagraph
import org.geometerplus.zlibrary.text.view.ZLTextPosition

fun FBReaderView.extractSentenceContext(bookmark: Bookmark): Pair<String?, String?>? {
    if (app.bookTextView == null)
        return null

    if (pluginview != null) {
        return extractSentenceContextPDF(bookmark)
    }

    try {
        val view = app.bookTextView
        val model = view.model
        if (model == null)
            return null

        val start: ZLTextPosition = bookmark.start ?: return null
        val end: ZLTextPosition = bookmark.end ?: return null

        val contextParagraphs = 3
        val startParagraph = Math.max(0, start.paragraphIndex - contextParagraphs)
        val endParagraph = Math.min(model.getParagraphsNumber() - 1, end.paragraphIndex + contextParagraphs)

        val fullText = StringBuilder()
        for (i in startParagraph..endParagraph) {
            try {
                val paragraph = model.getParagraph(i)
                if (paragraph == null)
                    continue

                val iterator = paragraph.iterator() ?: continue

                while (iterator.next()) {
                    if (iterator.getType() == ZLTextParagraph.Entry.TEXT) {
                        val data = iterator.getTextData()
                        val offset = iterator.getTextOffset()
                        val length = iterator.getTextLength()
                        fullText.append(data, offset, length)
                    }
                }
                fullText.append(" ")
            } catch (e: Exception) {
                android.util.Log.e("FBReaderView", "Error extracting paragraph $i", e)
            }
        }

        val text = normalizeExtractedText(fullText.toString().trim())
        if (text.isEmpty())
            return null

        var noteText = normalizeExtractedText(bookmark.text ?: return null)
        var noteIndex = text.indexOf(noteText)

        if (noteIndex == -1) {
            noteIndex = text.lowercase().indexOf(noteText.lowercase())
            if (noteIndex == -1)
                return null
            noteText = text.substring(noteIndex, Math.min(noteIndex + noteText.length, text.length))
        }

        bookmark.text = noteText

        val sentenceStart = findSentenceStart(text, noteIndex)
        val sentenceEnd = findSentenceEnd(text, noteIndex + noteText.length)

        val before = text.substring(sentenceStart, noteIndex).trim()
        val after = text.substring(noteIndex + noteText.length, sentenceEnd).trim()

        return Pair(
            if (before.isEmpty()) null else before,
            if (after.isEmpty()) null else after
        )
    } catch (e: Exception) {
        android.util.Log.e("FBReaderView", "Error extracting sentence context", e)
        return null
    }
}

private fun FBReaderView.extractSentenceContextPDF(bookmark: Bookmark): Pair<String?, String?>? {
    try {
        val pageNum = (bookmark.start ?: return null).paragraphIndex
        val pv = pluginview ?: return null

        var pageText = pv.getPageText(pageNum)

        if (pageText == null || pageText.isEmpty())
            return null

        pageText = normalizeExtractedText(pageText)

        var noteText = bookmark.text
        if (noteText == null || noteText.isEmpty())
            return null

        noteText = normalizeExtractedText(noteText)

        var noteIndex = pageText.indexOf(noteText)

        if (noteIndex == -1) {
            noteIndex = pageText.lowercase().indexOf(noteText.lowercase())
            if (noteIndex == -1)
                return null
            noteText = pageText.substring(noteIndex, Math.min(noteIndex + noteText.length, pageText.length))
        }

        bookmark.text = noteText

        val sentenceStart = findSentenceStart(pageText, noteIndex)
        val sentenceEnd = findSentenceEnd(pageText, noteIndex + noteText.length)

        val before = pageText.substring(sentenceStart, noteIndex).trim()
        val after = pageText.substring(noteIndex + noteText.length, sentenceEnd).trim()

        val beforeClean = if (before.isEmpty()) null else cleanBookmarkText(before)
        val afterClean = if (after.isEmpty()) null else cleanBookmarkText(after)

        return Pair(beforeClean, afterClean)
    } catch (e: Exception) {
        android.util.Log.e("FBReaderView", "Error extracting PDF sentence context", e)
        return null
    }
}

private fun findSentenceStart(text: String, fromIndex: Int): Int {
    var index = fromIndex - 1
    while (index >= 0) {
        val c = text[index]
        if (c == '.' || c == '!' || c == '?') {
            return index + 1
        }
        index--
    }
    return 0
}

private fun findSentenceEnd(text: String, fromIndex: Int): Int {
    var index = fromIndex
    while (index < text.length) {
        val c = text[index]
        if (c == '.' || c == '!' || c == '?') {
            return index + 1
        }
        index++
    }
    return text.length
}

private fun normalizeExtractedText(text: String): String {
    val dehyphenated = text.replace(Regex("(\\p{L})-\\s+(\\p{Ll})"), "\$1\$2")
    val flattened = dehyphenated.replace(Regex("\\s*\\n\\s*"), " ")
    return flattened.replace(Regex(" {2,}"), " ")
}
