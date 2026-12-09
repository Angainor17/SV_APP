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

import org.geometerplus.zlibrary.core.view.ZLPaintContext

class ZLTextWord : ZLTextElement {
    val data: CharArray
    val offset: Int
    val length: Int

    private var width: Int = -1
    private var mark: Mark? = null
    private var paragraphOffset: Int

    constructor(word: String, paragraphOffset: Int) :
            this(word.toCharArray(), 0, word.length, paragraphOffset)

    constructor(data: CharArray, offset: Int, length: Int, paragraphOffset: Int) {
        this.data = data
        this.offset = offset
        this.length = length
        this.paragraphOffset = paragraphOffset
    }

    fun isASpace(): Boolean {
        for (i in offset until offset + length) {
            if (!Character.isWhitespace(data[i])) {
                return false
            }
        }
        return true
    }

    fun getMark(): Mark? = mark

    fun getParagraphOffset(): Int = paragraphOffset

    fun addMark(start: Int, length: Int) {
        val newMark = Mark(start, length)
        val existingMark = mark
        if (existingMark == null || existingMark.Start > start) {
            newMark.setNext(existingMark)
            mark = newMark
        } else {
            var current = existingMark!!
            while (current.getNext() != null && current.getNext()!!.Start < start) {
                current = current.getNext()!!
            }
            newMark.setNext(current.getNext())
            current.setNext(newMark)
        }
    }

    fun getWidth(context: ZLPaintContext): Int {
        var computed = width
        if (computed <= 1) {
            computed = context.getStringWidth(data, offset, length)
            width = computed
        }
        return computed
    }

    override fun toString(): String = getString()

    fun getString(): String = String(data, offset, length)

    inner class Mark(
        val Start: Int,
        val Length: Int,
    ) {
        private var next: Mark? = null

        fun getNext(): Mark? = next

        internal fun setNext(mark: Mark?) {
            next = mark
        }
    }
}
