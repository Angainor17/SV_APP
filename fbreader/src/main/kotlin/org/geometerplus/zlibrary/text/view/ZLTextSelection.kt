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

package org.geometerplus.zlibrary.text.view

import org.geometerplus.zlibrary.core.util.ZLColor
import org.geometerplus.zlibrary.core.view.SelectionCursor

class ZLTextSelection(private val view: ZLTextView) : ZLTextHighlighting() {
    private val cursorInMovementPoint = Point(-1, -1)
    private var leftMostRegionSoul: ZLTextRegion.Soul? = null
    private var rightMostRegionSoul: ZLTextRegion.Soul? = null

    private var cursorInMovement: SelectionCursor.Which? = null
    private var scroller: Scroller? = null

    override fun isEmpty(): Boolean = leftMostRegionSoul == null

    fun clear(): Boolean {
        if (isEmpty()) {
            return false
        }

        stop()
        leftMostRegionSoul = null
        rightMostRegionSoul = null
        cursorInMovement = null
        return true
    }

    fun setCursorInMovement(which: SelectionCursor.Which, x: Int, y: Int) {
        cursorInMovement = which
        cursorInMovementPoint.x = x
        cursorInMovementPoint.y = y
    }

    fun getCursorInMovement(): SelectionCursor.Which? = cursorInMovement

    fun getCursorInMovementPoint(): Point = cursorInMovementPoint

    fun start(x: Int, y: Int): Boolean {
        clear()

        val region = view.findRegion(
            x, y, view.maxSelectionDistance(), ZLTextRegion.AnyRegionFilter,
        )
        if (region == null) {
            return false
        }

        rightMostRegionSoul = region.soul
        leftMostRegionSoul = region.soul
        return true
    }

    fun stop() {
        cursorInMovement = null
        scroller?.stop()
        scroller = null
    }

    fun expandTo(page: ZLTextPage, x: Int, y: Int) {
        if (isEmpty()) {
            return
        }

        val vector = page.textElementMap
        val firstArea = vector.getFirstArea()
        val lastArea = vector.getLastArea()
        val current = scroller
        if (firstArea != null && y < firstArea.YStart) {
            if (current != null && current.scrollsForward()) {
                current.stop()
                scroller = null
            }
            if (scroller == null) {
                scroller = Scroller(page, false, x, y)
                return
            }
        } else if (lastArea != null && y > lastArea.YEnd) {
            if (current != null && !current.scrollsForward()) {
                current.stop()
                scroller = null
            }
            if (scroller == null) {
                scroller = Scroller(page, true, x, y)
                return
            }
        } else {
            if (current != null) {
                current.stop()
                scroller = null
            }
        }

        scroller?.setXY(x, y)

        var region = view.findRegion(x, y, view.maxSelectionDistance(), ZLTextRegion.AnyRegionFilter)
        if (region == null) {
            val pair = view.findRegionsPair(x, y, ZLTextRegion.AnyRegionFilter)
            val before = pair.before
            val after = pair.after
            if (before != null || after != null) {
                val base =
                    if (cursorInMovement == SelectionCursor.Which.Right) leftMostRegionSoul else rightMostRegionSoul
                if (before != null) {
                    region = if (base!!.compareTo(before.soul) <= 0) before else after
                } else {
                    region = if (base!!.compareTo(after!!.soul) >= 0) after else before
                }
            }
        }
        if (region == null) {
            return
        }

        val soul = region.soul
        if (cursorInMovement == SelectionCursor.Which.Right) {
            if (leftMostRegionSoul!!.compareTo(soul) <= 0) {
                rightMostRegionSoul = soul
            } else {
                rightMostRegionSoul = leftMostRegionSoul
                leftMostRegionSoul = soul
                cursorInMovement = SelectionCursor.Which.Left
            }
        } else {
            if (rightMostRegionSoul!!.compareTo(soul) >= 0) {
                leftMostRegionSoul = soul
            } else {
                leftMostRegionSoul = rightMostRegionSoul
                rightMostRegionSoul = soul
                cursorInMovement = SelectionCursor.Which.Right
            }
        }

        if (cursorInMovement == SelectionCursor.Which.Right) {
            if (hasPartAfterPage(page)) {
                view.turnPage(true, ZLTextView.ScrollingMode.SCROLL_LINES, 1)
                view.Application.getViewWidget()!!.reset()
                view.preparePaintInfo()
            }
        } else {
            if (hasPartBeforePage(page)) {
                view.turnPage(false, ZLTextView.ScrollingMode.SCROLL_LINES, 1)
                view.Application.getViewWidget()!!.reset()
                view.preparePaintInfo()
            }
        }
    }

    override fun getStartPosition(): ZLTextPosition? {
        if (isEmpty()) {
            return null
        }
        val soul = leftMostRegionSoul!!
        return ZLTextFixedPosition(soul.ParagraphIndex, soul.StartElementIndex, 0)
    }

    override fun getEndPosition(): ZLTextPosition? {
        if (isEmpty()) {
            return null
        }
        val soul = rightMostRegionSoul!!
        val cursor = view.cursor(soul.ParagraphIndex)
        val element = cursor!!.getElement(soul.EndElementIndex)
        return ZLTextFixedPosition(
            soul.ParagraphIndex,
            soul.EndElementIndex,
            if (element is ZLTextWord) element.length else 0,
        )
    }

    override fun getStartArea(page: ZLTextPage): ZLTextElementArea? {
        if (isEmpty()) {
            return null
        }
        val soul = leftMostRegionSoul!!
        val vector = page.textElementMap
        val region = vector.getRegion(soul)
        if (region != null) {
            return region.getFirstArea()
        }
        val firstArea = vector.getFirstArea()
        if (firstArea != null && soul.compareTo(firstArea) <= 0) {
            return firstArea
        }
        return null
    }

    override fun getEndArea(page: ZLTextPage): ZLTextElementArea? {
        if (isEmpty()) {
            return null
        }
        val soul = rightMostRegionSoul!!
        val vector = page.textElementMap
        val region = vector.getRegion(soul)
        if (region != null) {
            return region.getLastArea()
        }
        val lastArea = vector.getLastArea()
        if (lastArea != null && soul.compareTo(lastArea) >= 0) {
            return lastArea
        }
        return null
    }

    fun hasPartBeforePage(page: ZLTextPage): Boolean {
        if (isEmpty()) {
            return false
        }
        val soul = leftMostRegionSoul!!
        val firstPageArea = page.textElementMap.getFirstArea()
        if (firstPageArea == null) {
            return false
        }
        val cmp = soul.compareTo(firstPageArea)
        return cmp < 0 || (cmp == 0 && !firstPageArea.isFirstInElement())
    }

    fun hasPartAfterPage(page: ZLTextPage): Boolean {
        if (isEmpty()) {
            return false
        }
        val soul = rightMostRegionSoul!!
        val lastPageArea = page.textElementMap.getLastArea()
        if (lastPageArea == null) {
            return false
        }
        val cmp = soul.compareTo(lastPageArea)
        return cmp > 0 || (cmp == 0 && !lastPageArea.isLastInElement())
    }

    override fun getBackgroundColor(): ZLColor? = view.getSelectionBackgroundColor()

    override fun getForegroundColor(): ZLColor? = view.getSelectionForegroundColor()

    override fun getOutlineColor(): ZLColor? = null

    class Point(x: Int, y: Int) {
        var x: Int = x

        var y: Int = y
    }

    private inner class Scroller(
        private val page: ZLTextPage,
        private val scrollForward: Boolean,
        x: Int,
        y: Int,
    ) : Runnable {
        private var x = 0
        private var y = 0

        init {
            setXY(x, y)
            view.Application.addTimerTask(this, 400L)
        }

        fun scrollsForward(): Boolean = scrollForward

        fun setXY(x: Int, y: Int) {
            this.x = x
            this.y = y
        }

        override fun run() {
            view.turnPage(scrollForward, ZLTextView.ScrollingMode.SCROLL_LINES, 1)
            view.preparePaintInfo()
            expandTo(page, x, y)
            view.Application.getViewWidget()!!.reset()
            view.Application.getViewWidget()!!.repaint()
        }

        fun stop() {
            view.Application.removeTimerTask(this)
        }
    }
}
