/*
 * Copyright (C) 2009-2015 FBReader.ORG Limited <contact@fbreader.org>
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA
 * 02110-1301, USA.
 */

package org.geometerplus.fbreader.book

import org.fbreader.util.ComparisonUtil
import org.geometerplus.fbreader.util.TextSnippet
import org.geometerplus.zlibrary.text.view.ZLTextFixedPosition
import org.geometerplus.zlibrary.text.view.ZLTextPosition
import java.util.Comparator
import java.util.UUID

class Bookmark(
    id: Long, uid: String?, versionUid: String?,
    bookId: Long, bookTitle: String?, text: String?, private var originalText: String?,
    creationTimestamp: Long, private var modificationTimestamp: Long?, private var accessTimestamp: Long?,
    modelId: String?,
    startParagraphIndex: Int, startElementIndex: Int, startCharIndex: Int,
    endParagraphIndex: Int, endElementIndex: Int, endCharIndex: Int,
    isVisible: Boolean,
    styleId: Int,
) : ZLTextFixedPosition(startParagraphIndex, startElementIndex, startCharIndex) {

    val uid: String? = verifiedUUID(uid)
    val bookId: Long = bookId
    val bookTitle: String? = bookTitle
    val creationTimestamp: Long = creationTimestamp
    val modelId: String? = modelId
    val isVisible: Boolean = isVisible

    private var id: Long = id
    private var versionUid: String? = verifiedUUID(versionUid)
    private var text: String? = text
    private var end: ZLTextFixedPosition? =
        if (endCharIndex >= 0) ZLTextFixedPosition(endParagraphIndex, endElementIndex, endCharIndex) else null
    private var length: Int = if (endCharIndex >= 0) 0 else endParagraphIndex
    private var styleId: Int = styleId

    // used for migration only
    private constructor(bookId: Long, original: Bookmark) : this(
        -1L, newUUID(), null,
        bookId, original.bookTitle, original.text, original.originalText,
        original.creationTimestamp, original.modificationTimestamp, original.accessTimestamp,
        original.modelId,
        original.paragraphIndex, original.elementIndex, original.charIndex,
        original.end?.paragraphIndex ?: original.length,
        original.end?.elementIndex ?: 0,
        original.end?.charIndex ?: -1,
        original.isVisible,
        original.styleId,
    )

    // creates new bookmark
    constructor(
        collection: IBookCollection<*>, book: Book, modelId: String?, snippet: TextSnippet, visible: Boolean,
    ) : this(
        -1L, newUUID(), null,
        book.getId(), book.getTitle(), snippet.getText(), null,
        System.currentTimeMillis(), null, null,
        modelId,
        snippet.getStart().paragraphIndex, snippet.getStart().elementIndex, snippet.getStart().charIndex,
        snippet.getEnd().paragraphIndex, snippet.getEnd().elementIndex, snippet.getEnd().charIndex,
        visible,
        collection.getDefaultHighlightingStyleId(),
    )

    fun getId(): Long = id

    fun setId(id: Long) {
        this.id = id
    }

    fun getVersionUid(): String? = versionUid

    private fun onModification() {
        versionUid = newUUID()
        modificationTimestamp = System.currentTimeMillis()
    }

    fun getStyleId(): Int = styleId

    fun setStyleId(styleId: Int) {
        if (styleId != this.styleId) {
            this.styleId = styleId
            onModification()
        }
    }

    fun getText(): String? = text

    fun setText(text: String) {
        if (text != this.text) {
            if (originalText == null) {
                originalText = this.text
            } else if (originalText == text) {
                originalText = null
            }
            this.text = text
            onModification()
        }
    }

    fun getOriginalText(): String? = originalText

    fun getTimestamp(type: DateType): Long? = when (type) {
        DateType.Creation -> creationTimestamp
        DateType.Modification -> modificationTimestamp
        DateType.Access -> accessTimestamp
        DateType.Latest -> {
            val latest: Long = modificationTimestamp ?: creationTimestamp
            val access = accessTimestamp
            if (access != null && latest < access) access else latest
        }
    }

    fun getEnd(): ZLTextPosition? = end

    fun setEnd(paragraphsIndex: Int, elementIndex: Int, charIndex: Int) {
        end = ZLTextFixedPosition(paragraphsIndex, elementIndex, charIndex)
    }

    fun getLength(): Int = length

    fun markAsAccessed() {
        versionUid = newUUID()
        accessTimestamp = System.currentTimeMillis()
    }

    fun update(other: Bookmark?) {
        if (other != null) {
            id = other.id
        }
    }

    fun transferToBook(book: AbstractBook): Bookmark? {
        val bookId = book.getId()
        return if (bookId != -1L) Bookmark(bookId, this) else null
    }

    // not equals, we do not compare ids
    fun sameAs(other: Bookmark): Boolean =
        paragraphIndex == other.paragraphIndex &&
            elementIndex == other.elementIndex &&
            charIndex == other.charIndex &&
            ComparisonUtil.equal(text, other.text)

    enum class DateType {
        Creation,
        Modification,
        Access,
        Latest,
    }

    class ByTimeComparator : Comparator<Bookmark> {
        override fun compare(bm0: Bookmark, bm1: Bookmark): Int {
            val ts0 = bm0.getTimestamp(DateType.Latest)
            val ts1 = bm1.getTimestamp(DateType.Latest)
            // yes, reverse order; yes, latest ts is not null
            return ts1!!.compareTo(ts0!!)
        }
    }

    companion object {
        private fun newUUID(): String = UUID.randomUUID().toString()

        private fun verifiedUUID(uid: String?): String? {
            if (uid == null || uid.length == 36) {
                return uid
            }
            throw IllegalArgumentException("INVALID UUID: $uid")
        }
    }
}
