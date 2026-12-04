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

class ZLTextLineInfo(
    val ParagraphCursor: ZLTextParagraphCursor,
    elementIndex: Int,
    charIndex: Int,
    var StartStyle: ZLTextStyle,
) {
    val paragraphCursorLength: Int = ParagraphCursor.getParagraphLength()

    val startElementIndex: Int = elementIndex
    val startCharIndex: Int = charIndex
    var realStartElementIndex: Int = elementIndex
    var realStartCharIndex: Int = charIndex
    var endElementIndex: Int = elementIndex
    var endCharIndex: Int = charIndex

    var isVisible: Boolean = false
    var leftIndent: Int = 0
    var width: Int = 0
    var height: Int = 0
    var descent: Int = 0
    var vSpaceBefore: Int = 0
    var vSpaceAfter: Int = 0
    var previousInfoUsed: Boolean = false
    var spaceCounter: Int = 0

    fun isEndOfParagraph(): Boolean = endElementIndex == paragraphCursorLength

    fun adjust(previous: ZLTextLineInfo?) {
        if (!previousInfoUsed && previous != null) {
            height -= minOf(previous.vSpaceAfter, vSpaceBefore)
            previousInfoUsed = true
        }
    }

    override fun equals(other: Any?): Boolean {
        val info = other as ZLTextLineInfo
        return (ParagraphCursor === info.ParagraphCursor) &&
                (startElementIndex == info.startElementIndex) &&
                (startCharIndex == info.startCharIndex)
    }

    override fun hashCode(): Int =
        ParagraphCursor.hashCode() + startElementIndex + 239 * startCharIndex
}
