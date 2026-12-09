/*
 * Copyright (C) 2007-2015 FBReader.ORG Limited <contact@fbreader.org>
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

package org.geometerplus.zlibrary.text.view

import org.geometerplus.zlibrary.text.model.ZLTextMark

class ZLTextWordCursor : ZLTextPosition {
    private var paragraphCursor: ZLTextParagraphCursor? = null
    private var currentElementIndex = 0
    private var currentCharIndex = 0

    constructor()

    constructor(cursor: ZLTextWordCursor) {
        setCursor(cursor)
    }

    constructor(paragraphCursor: ZLTextParagraphCursor) {
        setCursor(paragraphCursor)
    }

    fun setCursor(cursor: ZLTextWordCursor) {
        paragraphCursor = cursor.paragraphCursor
        currentElementIndex = cursor.currentElementIndex
        currentCharIndex = cursor.currentCharIndex
    }

    fun setCursor(paragraphCursor: ZLTextParagraphCursor) {
        this.paragraphCursor = paragraphCursor
        currentElementIndex = 0
        currentCharIndex = 0
    }

    fun isNull(): Boolean = paragraphCursor == null

    fun isStartOfParagraph(): Boolean = currentElementIndex == 0 && currentCharIndex == 0

    fun isStartOfText(): Boolean = isStartOfParagraph() && paragraphCursor!!.isFirst()

    val isEndOfParagraph: Boolean
        get() {
            val cursor = paragraphCursor ?: return false
            return currentElementIndex == cursor.getParagraphLength()
        }

    fun isEndOfText(): Boolean = isEndOfParagraph && paragraphCursor!!.isLast()

    override val paragraphIndex: Int
        get() = paragraphCursor?.index ?: 0

    override val elementIndex: Int
        get() = currentElementIndex

    override val charIndex: Int
        get() = currentCharIndex

    fun setCharIndex(charIndex: Int) {
        val ci = maxOf(0, charIndex)
        currentCharIndex = 0
        if (ci > 0) {
            val element = paragraphCursor!!.getElement(currentElementIndex)
            if (element is ZLTextWord) {
                if (ci <= element.length) {
                    currentCharIndex = ci
                }
            }
        }
    }

    val element: ZLTextElement
        get() = paragraphCursor!!.getElement(currentElementIndex)!!

    fun getParagraphCursor(): ZLTextParagraphCursor? = paragraphCursor

    fun getMark(): ZLTextMark? {
        val paragraph = paragraphCursor ?: return null
        val paragraphLength = paragraph.getParagraphLength()
        var wordIndex = currentElementIndex
        while (wordIndex < paragraphLength && paragraph.getElement(wordIndex) !is ZLTextWord) {
            wordIndex++
        }
        if (wordIndex < paragraphLength) {
            return ZLTextMark(
                paragraph.index,
                (paragraph.getElement(wordIndex) as ZLTextWord).getParagraphOffset(),
                0,
            )
        }
        return ZLTextMark(paragraph.index + 1, 0, 0)
    }

    fun nextWord() {
        currentElementIndex++
        currentCharIndex = 0
    }

    fun previousWord() {
        currentElementIndex--
        currentCharIndex = 0
    }

    fun nextParagraph(): Boolean {
        val cursor = paragraphCursor
        if (cursor != null) {
            if (!cursor.isLast()) {
                paragraphCursor = cursor.next()
                moveToParagraphStart()
                return true
            }
        }
        return false
    }

    fun previousParagraph(): Boolean {
        val cursor = paragraphCursor
        if (cursor != null) {
            if (!cursor.isFirst()) {
                paragraphCursor = cursor.previous()
                moveToParagraphStart()
                return true
            }
        }
        return false
    }

    fun moveToParagraphStart() {
        if (paragraphCursor != null) {
            currentElementIndex = 0
            currentCharIndex = 0
        }
    }

    fun moveToParagraphEnd() {
        val cursor = paragraphCursor
        if (cursor != null) {
            currentElementIndex = cursor.getParagraphLength()
            currentCharIndex = 0
        }
    }

    fun moveToParagraph(paragraphIndex: Int) {
        val cursor = paragraphCursor
        if (cursor != null && paragraphIndex != cursor.index) {
            val model = cursor.Model
            val clamped = maxOf(0, minOf(paragraphIndex, model.getParagraphsNumber() - 1))
            paragraphCursor = cursor.cursorManager.get(clamped)
            moveToParagraphStart()
        }
    }

    fun moveTo(position: ZLTextPosition) {
        moveToParagraph(position.paragraphIndex)
        moveTo(position.elementIndex, position.charIndex)
    }

    fun moveTo(wordIndex: Int, charIndex: Int) {
        val cursor = paragraphCursor
        if (cursor != null) {
            if (wordIndex == 0 && charIndex == 0) {
                currentElementIndex = 0
                currentCharIndex = 0
            } else {
                val wi = maxOf(0, wordIndex)
                val size = cursor.getParagraphLength()
                if (wi > size) {
                    currentElementIndex = size
                    currentCharIndex = 0
                } else {
                    currentElementIndex = wi
                    setCharIndex(charIndex)
                }
            }
        }
    }

    fun reset() {
        paragraphCursor = null
        currentElementIndex = 0
        currentCharIndex = 0
    }

    fun rebuild() {
        val cursor = paragraphCursor
        if (cursor != null) {
            cursor.clear()
            cursor.fill()
            moveTo(currentElementIndex, currentCharIndex)
        }
    }

    override fun toString(): String =
        super.toString() + " (" + paragraphCursor + "," + currentElementIndex + "," + currentCharIndex + ")"
}
