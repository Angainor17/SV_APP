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

import java.util.ArrayList

class ZLTextPage {
    val startCursor = ZLTextWordCursor()

    val endCursor = ZLTextWordCursor()

    val lineInfos = ArrayList<ZLTextLineInfo>()

    var textElementMap = ZLTextElementAreaVector()

    var topMargin: Int = 0

    var column0Height: Int = 0

    var paintState: Int = PaintStateEnum.NOTHING_TO_PAINT

    private var columnWidth: Int = 0
    private var height: Int = 0
    private var twoColumnView: Boolean = false

    fun setSize(columnWidth: Int, height: Int, twoColumnView: Boolean, keepEndNotStart: Boolean) {
        if (this.columnWidth == columnWidth && this.height == height && this.columnWidth == columnWidth) {
            return
        }
        this.columnWidth = columnWidth
        this.height = height
        this.twoColumnView = twoColumnView

        if (paintState != PaintStateEnum.NOTHING_TO_PAINT) {
            lineInfos.clear()
            if (keepEndNotStart) {
                if (!endCursor.isNull()) {
                    startCursor.reset()
                    paintState = PaintStateEnum.END_IS_KNOWN
                } else if (!startCursor.isNull()) {
                    endCursor.reset()
                    paintState = PaintStateEnum.START_IS_KNOWN
                }
            } else {
                if (!startCursor.isNull()) {
                    endCursor.reset()
                    paintState = PaintStateEnum.START_IS_KNOWN
                } else if (!endCursor.isNull()) {
                    startCursor.reset()
                    paintState = PaintStateEnum.END_IS_KNOWN
                }
            }
        }
    }

    fun reset() {
        startCursor.reset()
        endCursor.reset()
        lineInfos.clear()
        paintState = PaintStateEnum.NOTHING_TO_PAINT
    }

    fun moveStartCursor(cursor: ZLTextParagraphCursor) {
        startCursor.setCursor(cursor)
        endCursor.reset()
        lineInfos.clear()
        paintState = PaintStateEnum.START_IS_KNOWN
    }

    fun moveStartCursor(paragraphIndex: Int, wordIndex: Int, charIndex: Int) {
        if (startCursor.isNull()) {
            startCursor.setCursor(endCursor)
        }
        startCursor.moveToParagraph(paragraphIndex)
        startCursor.moveTo(wordIndex, charIndex)
        endCursor.reset()
        lineInfos.clear()
        paintState = PaintStateEnum.START_IS_KNOWN
    }

    fun moveEndCursor(paragraphIndex: Int, wordIndex: Int, charIndex: Int) {
        if (endCursor.isNull()) {
            endCursor.setCursor(startCursor)
        }
        endCursor.moveToParagraph(paragraphIndex)
        if (paragraphIndex > 0 && wordIndex == 0 && charIndex == 0) {
            endCursor.previousParagraph()
            endCursor.moveToParagraphEnd()
        } else {
            endCursor.moveTo(wordIndex, charIndex)
        }
        startCursor.reset()
        lineInfos.clear()
        paintState = PaintStateEnum.END_IS_KNOWN
    }

    fun getTextWidth(): Int = columnWidth

    fun getTextHeight(): Int = height

    fun twoColumnView(): Boolean = twoColumnView

    fun isEmptyPage(): Boolean {
        for (info in lineInfos) {
            if (info.isVisible) {
                return false
            }
        }
        return true
    }

    fun findLineFromStart(cursor: ZLTextWordCursor, overlappingValue: Int) {
        if (lineInfos.isEmpty() || overlappingValue == 0) {
            cursor.reset()
            return
        }
        var info: ZLTextLineInfo? = null
        var value = overlappingValue
        for (i in lineInfos) {
            info = i
            if (info.isVisible) {
                --value
                if (value == 0) {
                    break
                }
            }
        }
        cursor.setCursor(info!!.ParagraphCursor)
        cursor.moveTo(info!!.endElementIndex, info!!.endCharIndex)
    }

    fun findLineFromEnd(cursor: ZLTextWordCursor, overlappingValue: Int) {
        if (lineInfos.isEmpty() || overlappingValue == 0) {
            cursor.reset()
            return
        }
        val infos = lineInfos
        val size = infos.size
        var info: ZLTextLineInfo? = null
        var value = overlappingValue
        for (i in size - 1 downTo 0) {
            info = infos[i]
            if (info.isVisible) {
                --value
                if (value == 0) {
                    break
                }
            }
        }
        cursor.setCursor(info!!.ParagraphCursor)
        cursor.moveTo(info!!.startElementIndex, info!!.startCharIndex)
    }

    fun findPercentFromStart(cursor: ZLTextWordCursor, percent: Int) {
        if (lineInfos.isEmpty()) {
            cursor.reset()
            return
        }
        var remaining = height * percent / 100
        var visibleLineOccured = false
        var info: ZLTextLineInfo? = null
        for (i in lineInfos) {
            info = i
            if (info.isVisible) {
                visibleLineOccured = true
            }
            remaining -= info.height + info.descent + info.vSpaceAfter
            if (visibleLineOccured && remaining <= 0) {
                break
            }
        }
        cursor.setCursor(info!!.ParagraphCursor)
        cursor.moveTo(info!!.endElementIndex, info!!.endCharIndex)
    }
}
