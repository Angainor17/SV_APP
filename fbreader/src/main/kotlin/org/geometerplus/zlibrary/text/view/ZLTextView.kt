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

import org.geometerplus.zlibrary.core.application.ZLApplication
import org.geometerplus.zlibrary.core.util.RationalNumber
import org.geometerplus.zlibrary.core.util.RationalNumber.Companion.create
import org.geometerplus.zlibrary.core.util.ZLColor
import org.geometerplus.zlibrary.core.view.Hull
import org.geometerplus.zlibrary.core.view.SelectionCursor
import org.geometerplus.zlibrary.core.view.ZLPaintContext
import org.geometerplus.zlibrary.core.view.ZLPaintContext.ColorAdjustingMode
import org.geometerplus.zlibrary.core.view.ZLViewEnums
import org.geometerplus.zlibrary.core.view.ZLViewEnums.PageIndex
import org.geometerplus.zlibrary.text.hyphenation.ZLTextHyphenationInfo
import org.geometerplus.zlibrary.text.hyphenation.ZLTextHyphenator.Companion.Instance
import org.geometerplus.zlibrary.text.model.ZLTextAlignmentType
import org.geometerplus.zlibrary.text.model.ZLTextMark
import org.geometerplus.zlibrary.text.model.ZLTextModel
import org.geometerplus.zlibrary.text.model.ZLTextParagraph
import org.geometerplus.zlibrary.text.view.ZLTextElementAreaVector.RegionPair
import org.geometerplus.zlibrary.text.view.ZLTextRegion.Soul
import java.util.Collections
import java.util.LinkedList
import java.util.TreeSet
import kotlin.concurrent.Volatile
import kotlin.math.max
import kotlin.math.min

abstract class ZLTextView(application: ZLApplication) : ZLTextViewBase(application) {
    val selection: ZLTextSelection = ZLTextSelection(this)
    private val lineInfoCache = HashMap<ZLTextLineInfo?, ZLTextLineInfo?>()
    private val highlightings: MutableSet<ZLTextHighlighting> =
        Collections.synchronizedSet(
            TreeSet<ZLTextHighlighting>()
        )
    private val lettersBuffer = CharArray(512)
    var currentPage: ZLTextPage = ZLTextPage()
    var rtlDetected: Boolean = false
    var rtlMode: Boolean = false
    private var scrollingMode = 0
    private var overlappingValue = 0
    private var previousPage = ZLTextPage()
    private var nextPage = ZLTextPage()
    private var outlinedRegionSoul: Soul? = null
    private var showOutline = true
    private var cursorManager: CursorManager? = null
    private var lettersBufferLength = 0
    private var lettersModel: ZLTextModel? = null
    private var charWidth = -1f

    @Volatile
    private var cachedWord: ZLTextWord? = null

    @Volatile
    private var cachedInfo: ZLTextHyphenationInfo? = null

    /**
     * Индекс марки, к которой курсор перешёл при последнем search()/findNext()/findPrevious(),
     * среди всех найденных marks (0-based), либо -1 если ещё не определён.
     */
    var searchMarkIndex: Int = -1
        private set

    @set:Synchronized
    open var model: ZLTextModel? = null
        set(value) {
            cursorManager =
                if (value != null) CursorManager(value, this.extensionManager) else null

            selection.clear()
            highlightings.clear()

            field = value
            currentPage.reset()
            previousPage.reset()
            nextPage.reset()
            if (value != null) {
                val paragraphsNumber = value.getParagraphsNumber()
                if (paragraphsNumber > 0) {
                    currentPage.moveStartCursor(cursorManager!!.get(0)!!)
                }
                val ln = value.getLanguage()
                if (ln != null) rtlMode =
                    ln.startsWith("ar") || ln.startsWith("ps") || ln.startsWith("fa") || ln.startsWith(
                        "iw"
                    ) || ln.startsWith("he")
                rtlDetected = false
            }
            Application.getViewWidget()!!.reset()
        }

    val startCursor: ZLTextWordCursor
        get() {
            if (currentPage.startCursor.isNull()) {
                preparePaintInfo(currentPage)
            }
            return currentPage.startCursor
        }

    val endCursor: ZLTextWordCursor
        get() {
            if (currentPage.endCursor.isNull()) {
                preparePaintInfo(currentPage)
            }
            return currentPage.endCursor
        }

    @Synchronized
    private fun gotoMark(mark: ZLTextMark?) {
        if (mark == null) {
            return
        }

        previousPage.reset()
        nextPage.reset()
        var doRepaint = false
        if (currentPage.startCursor.isNull()) {
            doRepaint = true
            preparePaintInfo(currentPage)
        }
        if (currentPage.startCursor.isNull()) {
            return
        }
        if (currentPage.startCursor.paragraphIndex != mark.paragraphIndex ||
            currentPage.startCursor.getMark()!!.compareTo(mark) > 0
        ) {
            doRepaint = true
            gotoPosition(mark.paragraphIndex, 0, 0)
            preparePaintInfo(currentPage)
        }
        if (currentPage.endCursor.isNull()) {
            preparePaintInfo(currentPage)
        }
        while (mark.compareTo(currentPage.endCursor.getMark()!!) > 0) {
            doRepaint = true
            turnPage(true, ScrollingMode.NO_OVERLAPPING, 0)
            preparePaintInfo(currentPage)
        }
        if (doRepaint) {
            if (currentPage.startCursor.isNull()) {
                preparePaintInfo(currentPage)
            }
            Application.getViewWidget()!!.reset()
            Application.getViewWidget()!!.repaint()
        }
    }

    @Synchronized
    fun gotoHighlighting(highlighting: ZLTextHighlighting) {
        previousPage.reset()
        nextPage.reset()
        var doRepaint = false
        if (currentPage.startCursor.isNull()) {
            doRepaint = true
            preparePaintInfo(currentPage)
        }
        if (currentPage.startCursor.isNull()) {
            return
        }
        if (!highlighting.intersects(currentPage)) {
            gotoPosition(highlighting.getStartPosition()!!.paragraphIndex, 0, 0)
            preparePaintInfo(currentPage)
        }
        if (currentPage.endCursor.isNull()) {
            preparePaintInfo(currentPage)
        }
        while (!highlighting.intersects(currentPage)) {
            doRepaint = true
            turnPage(true, ScrollingMode.NO_OVERLAPPING, 0)
            preparePaintInfo(currentPage)
        }
        if (doRepaint) {
            if (currentPage.startCursor.isNull()) {
                preparePaintInfo(currentPage)
            }
            Application.getViewWidget()!!.reset()
            Application.getViewWidget()!!.repaint()
        }
    }

    @Synchronized
    fun search(
        text: String,
        ignoreCase: Boolean,
        wholeText: Boolean,
        backward: Boolean,
        thisSectionOnly: Boolean
    ): Int {
        if (model == null || text.length == 0) {
            return 0
        }
        val startIndex = 0
        val endIndex = model!!.getParagraphsNumber()
        if (thisSectionOnly) {
            // TODO: implement
        }
        val count = model!!.search(text, startIndex, endIndex, ignoreCase)
        previousPage.reset()
        nextPage.reset()
        this.searchMarkIndex = -1
        if (!currentPage.startCursor.isNull()) {
            rebuildPaintInfo()
            if (count > 0) {
                val mark = currentPage.startCursor.getMark()
                val target =
                    if (wholeText) (if (backward) model!!.getLastMark() else model!!.getFirstMark()) else (if (backward) model!!.getPreviousMark(
                        mark!!
                    ) else model!!.getNextMark(mark!!))
                gotoMark(target)
                if (target != null) {
                    this.searchMarkIndex = model!!.getMarks().indexOf(target)
                }
            }
            Application.getViewWidget()!!.reset()
            Application.getViewWidget()!!.repaint()
        }
        return count
    }

    fun canFindNext(): Boolean {
        val end = currentPage.endCursor
        return !end.isNull() && (model != null) && (model!!.getNextMark(end.getMark()!!) != null)
    }

    @Synchronized
    fun findNext() {
        val end = currentPage.endCursor
        if (!end.isNull()) {
            val target = model!!.getNextMark(end.getMark()!!)
            gotoMark(target)
            if (target != null) {
                this.searchMarkIndex = model!!.getMarks().indexOf(target)
            }
        }
    }

    fun canFindPrevious(): Boolean {
        val start = currentPage.startCursor
        return !start.isNull() && (model != null) && (model!!.getPreviousMark(start.getMark()!!) != null)
    }

    @Synchronized
    fun findPrevious() {
        val start = currentPage.startCursor
        if (!start.isNull()) {
            val target = model!!.getPreviousMark(start.getMark()!!)
            gotoMark(target)
            if (target != null) {
                this.searchMarkIndex = model!!.getMarks().indexOf(target)
            }
        }
    }

    fun clearFindResults() {
        if (!findResultsAreEmpty()) {
            model!!.removeAllMarks()
            rebuildPaintInfo()
            Application.getViewWidget()!!.reset()
            Application.getViewWidget()!!.repaint()
        }
    }

    fun findResultsAreEmpty(): Boolean {
        return model == null || model!!.getMarks().isEmpty()
    }

    @Synchronized
    public override fun onScrollingFinished(pageIndex: PageIndex) {
        when (pageIndex) {
            PageIndex.current -> {}
            PageIndex.previous -> {
                val swap = nextPage
                nextPage = currentPage
                currentPage = previousPage
                previousPage = swap
                previousPage.reset()
                if (currentPage.paintState == PaintStateEnum.NOTHING_TO_PAINT) {
                    preparePaintInfo(nextPage)
                    currentPage.endCursor.setCursor(nextPage.startCursor)
                    currentPage.paintState = PaintStateEnum.END_IS_KNOWN
                } else if (!currentPage.endCursor.isNull() && !nextPage.startCursor.isNull() && !currentPage.endCursor.samePositionAs(
                        nextPage.startCursor
                    )
                ) {
                    nextPage.reset()
                    nextPage.startCursor.setCursor(currentPage.endCursor)
                    nextPage.paintState = PaintStateEnum.START_IS_KNOWN
                    Application.getViewWidget()!!.reset()
                }
            }

            PageIndex.next -> {
                val swap = previousPage
                previousPage = currentPage
                currentPage = nextPage
                nextPage = swap
                nextPage.reset()
                when (currentPage.paintState) {
                    PaintStateEnum.NOTHING_TO_PAINT -> {
                        preparePaintInfo(previousPage)
                        currentPage.startCursor.setCursor(previousPage.endCursor)
                        currentPage.paintState = PaintStateEnum.START_IS_KNOWN
                    }

                    PaintStateEnum.READY -> {
                        nextPage.startCursor.setCursor(currentPage.endCursor)
                        nextPage.paintState = PaintStateEnum.START_IS_KNOWN
                    }
                }
            }
        }
    }

    fun removeHighlightings(type: Class<out ZLTextHighlighting?>): Boolean {
        var result = false
        synchronized(highlightings) {
            val it = highlightings.iterator()
            while (it.hasNext()) {
                val h = it.next()
                if (type.isInstance(h)) {
                    it.remove()
                    result = true
                }
            }
        }
        return result
    }

    fun highlight(start: ZLTextPosition, end: ZLTextPosition) {
        removeHighlightings(ZLTextManualHighlighting::class.java)
        addHighlighting(ZLTextManualHighlighting(this, start, end))
    }

    fun addHighlighting(h: ZLTextHighlighting?) {
        highlightings.add(h!!)
        Application.getViewWidget()!!.reset()
        Application.getViewWidget()!!.repaint()
    }

    fun addHighlightings(hilites: MutableCollection<ZLTextHighlighting>) {
        highlightings.addAll(hilites)
        Application.getViewWidget()!!.reset()
        Application.getViewWidget()!!.repaint()
    }

    fun clearHighlighting() {
        if (removeHighlightings(ZLTextManualHighlighting::class.java)) {
            Application.getViewWidget()!!.reset()
            Application.getViewWidget()!!.repaint()
        }
    }

    protected fun moveSelectionCursorTo(which: SelectionCursor.Which, x: Int, y: Int) {
        var y = y
        y -= getTextStyleCollection().baseStyle.getFontSize() / 2
        selection.setCursorInMovement(which, x, y)
        selection.expandTo(currentPage, x, y)
        Application.getViewWidget()!!.reset()
        Application.getViewWidget()!!.repaint()
    }

    protected open fun releaseSelectionCursor() {
        selection.stop()
        Application.getViewWidget()!!.reset()
        Application.getViewWidget()!!.repaint()
    }

    protected val selectionCursorInMovement: SelectionCursor.Which?
        get() = selection.getCursorInMovement()

    private fun getSelectionCursorPoint(
        page: ZLTextPage,
        which: SelectionCursor.Which?
    ): ZLTextSelection.Point? {
        if (which == null) {
            return null
        }

        if (which == selection.getCursorInMovement()) {
            return selection.getCursorInMovementPoint()
        }

        if (which == SelectionCursor.Which.Left) {
            if (selection.hasPartBeforePage(page)) {
                return null
            }
            val area = selection.getStartArea(page)
            if (area != null) {
                return ZLTextSelection.Point(
                    if (rtlMode) area.XEnd else area.XStart,
                    (area.YStart + area.YEnd) / 2
                )
            }
        } else {
            if (selection.hasPartAfterPage(page)) {
                return null
            }
            val area = selection.getEndArea(page)
            if (area != null) {
                return ZLTextSelection.Point(
                    if (rtlMode) area.XStart else area.XEnd,
                    (area.YStart + area.YEnd) / 2
                )
            }
        }
        return null
    }

    private fun distance2ToCursor(x: Int, y: Int, which: SelectionCursor.Which?): Float {
        val point = getSelectionCursorPoint(currentPage, which)
        if (point == null) {
            return Float.MAX_VALUE
        }
        val dX = (x - point.x).toFloat()
        val dY = (y - point.y).toFloat()
        return dX * dX + dY * dY
    }

    protected fun findSelectionCursor(x: Int, y: Int): SelectionCursor.Which? {
        return findSelectionCursor(x, y, Float.MAX_VALUE)
    }

    protected fun findSelectionCursor(x: Int, y: Int, maxDistance2: Float): SelectionCursor.Which? {
        if (selection.isEmpty()) {
            return null
        }

        val leftDistance2 = distance2ToCursor(x, y, SelectionCursor.Which.Left)
        val rightDistance2 = distance2ToCursor(x, y, SelectionCursor.Which.Right)

        if (rightDistance2 < leftDistance2) {
            return if (rightDistance2 <= maxDistance2) SelectionCursor.Which.Right else null
        } else {
            return if (leftDistance2 <= maxDistance2) SelectionCursor.Which.Left else null
        }
    }

    fun drawSelectionCursor(
        context: ZLPaintContext,
        page: ZLTextPage,
        which: SelectionCursor.Which?
    ) {
        val pt = getSelectionCursorPoint(page, which)
        if (pt != null) {
            SelectionCursor.draw(context, which!!, pt.x, pt.y, getSelectionBackgroundColor()!!)
        }
    }

    @Synchronized
    public override fun preparePage(context: ZLPaintContext, pageIndex: PageIndex) {
        setContext(context)
        preparePaintInfo(getPage(pageIndex))
    }

    @Synchronized
    public override fun paint(context: ZLPaintContext, pageIndex: PageIndex) {
        setContext(context)
        val wallpaper = getWallpaperFile()
        if (wallpaper != null) {
            context.clear(wallpaper, getFillMode())
        } else {
            context.clear(getBackgroundColor()!!)
        }

        if (model == null || model!!.getParagraphsNumber() == 0) {
            return
        }

        val page: ZLTextPage
        when (pageIndex) {
            PageIndex.current -> page = currentPage
            PageIndex.previous -> {
                page = previousPage
                if (previousPage.paintState == PaintStateEnum.NOTHING_TO_PAINT) {
                    preparePaintInfo(currentPage)
                    previousPage.endCursor.setCursor(currentPage.startCursor)
                    previousPage.paintState = PaintStateEnum.END_IS_KNOWN
                }
            }

            PageIndex.next -> {
                page = nextPage
                if (nextPage.paintState == PaintStateEnum.NOTHING_TO_PAINT) {
                    preparePaintInfo(currentPage)
                    nextPage.startCursor.setCursor(currentPage.endCursor)
                    nextPage.paintState = PaintStateEnum.START_IS_KNOWN
                }
            }

            else -> page = currentPage
        }

        page.textElementMap.clear()

        preparePaintInfo(page)

        if (page.startCursor.isNull() || page.endCursor.isNull()) {
            return
        }

        val lineInfos = page.lineInfos
        val labels = IntArray(lineInfos.size + 1)
        var x =
            (if (rtlMode) ((if (page.twoColumnView()) page.getTextWidth() * 2 + getSpaceBetweenColumns() else page.getTextWidth()) + getLeftMargin()) else getLeftMargin())
        var y = getTopMargin() + page.topMargin
        var index = 0
        var columnIndex = 0
        var previousInfo: ZLTextLineInfo? = null
        for (info in lineInfos) {
            info.adjust(previousInfo)
            val first = page.textElementMap.size()
            prepareTextLine(page, info, x, y, columnIndex)
            rtlDetected = rtlDetected or page.textElementMap.swapRtl(
                rtlMode,
                first,
                page.textElementMap.size()
            )
            y += info.height + info.descent + info.vSpaceAfter
            labels[++index] = page.textElementMap.size()
            if (index == page.column0Height) {
                y = getTopMargin() + page.topMargin
                x += (page.getTextWidth() + getSpaceBetweenColumns()) * (if (rtlMode) -1 else 1)
                columnIndex = 1
            }
            previousInfo = info
        }

        val hilites = findHilites(page)

        x =
            if (rtlMode) ((if (page.twoColumnView()) page.getTextWidth() * 2 + getSpaceBetweenColumns() else page.getTextWidth()) + getLeftMargin()) else getLeftMargin()
        y = getTopMargin() + page.topMargin
        index = 0
        for (info in lineInfos) {
            drawTextLine(page, hilites, info, labels[index], labels[index + 1])
            y += info.height + info.descent + info.vSpaceAfter
            ++index
            if (index == page.column0Height) {
                y = getTopMargin() + page.topMargin
                x += (page.getTextWidth() + getSpaceBetweenColumns()) * (if (rtlMode) -1 else 1)
            }
        }

        for (h in hilites) {
            var mode = Hull.DrawMode.None

            val bgColor = h.getBackgroundColor()
            if (bgColor != null) {
                context.setFillColor(bgColor, 128)
                mode = mode or Hull.DrawMode.Fill
            }

            val outlineColor = h.getOutlineColor()
            if (outlineColor != null) {
                context.setLineColor(outlineColor)
                mode = mode or Hull.DrawMode.Outline
            }

            if (mode != Hull.DrawMode.None) {
                h.hull(page).draw(getContext(), mode)
            }
        }

        val outlinedElementRegion = getOutlinedRegion(page)
        if (outlinedElementRegion != null && showOutline) {
            context.setLineColor(getSelectionBackgroundColor()!!)
            outlinedElementRegion.hull().draw(context, Hull.DrawMode.Outline)
        }

        drawSelectionCursor(context, page, SelectionCursor.Which.Left)
        drawSelectionCursor(context, page, SelectionCursor.Which.Right)
    }

    private fun getPage(pageIndex: PageIndex): ZLTextPage {
        when (pageIndex) {
            PageIndex.current -> return currentPage
            PageIndex.previous -> return previousPage
            PageIndex.next -> return nextPage
            else -> return currentPage
        }
    }

    abstract fun scrollbarType(): Int

    public override fun isScrollbarShown(): Boolean {
        return scrollbarType() == SCROLLBAR_SHOW || scrollbarType() == SCROLLBAR_SHOW_AS_PROGRESS
    }

    @Synchronized
    protected fun sizeOfTextBeforeParagraph(paragraphIndex: Int): Int {
        return if (model != null) model!!.getTextLength(paragraphIndex - 1) else 0
    }

    @Synchronized
    protected fun sizeOfFullText(): Int {
        if (model == null || model!!.getParagraphsNumber() == 0) {
            return 1
        }
        return model!!.getTextLength(model!!.getParagraphsNumber() - 1)
    }

    @Synchronized
    private fun getCurrentCharNumber(pageIndex: PageIndex, startNotEndOfPage: Boolean): Int {
        if (model == null || model!!.getParagraphsNumber() == 0) {
            return 0
        }
        val page = getPage(pageIndex)
        preparePaintInfo(page)
        if (startNotEndOfPage) {
            return max(0, sizeOfTextBeforeCursor(page.startCursor))
        } else {
            var end = sizeOfTextBeforeCursor(page.endCursor)
            if (end == -1) {
                end = model!!.getTextLength(model!!.getParagraphsNumber() - 1) - 1
            }
            return max(1, end)
        }
    }

    @Synchronized
    public override fun getScrollbarFullSize(): Int {
        return sizeOfFullText()
    }

    @Synchronized
    public override fun getScrollbarThumbPosition(pageIndex: PageIndex): Int {
        return if (scrollbarType() == SCROLLBAR_SHOW_AS_PROGRESS) 0 else getCurrentCharNumber(
            pageIndex,
            true
        )
    }

    @Synchronized
    public override fun getScrollbarThumbLength(pageIndex: PageIndex): Int {
        val start = if (scrollbarType() == SCROLLBAR_SHOW_AS_PROGRESS)
            0
        else
            getCurrentCharNumber(pageIndex, true)
        val end = getCurrentCharNumber(pageIndex, false)
        return max(1, end - start)
    }

    private fun sizeOfTextBeforeCursor(wordCursor: ZLTextWordCursor): Int {
        val paragraphCursor = wordCursor.getParagraphCursor()
        if (paragraphCursor == null) {
            return -1
        }
        val paragraphIndex = paragraphCursor.index
        var sizeOfText = model!!.getTextLength(paragraphIndex - 1)
        val paragraphLength = paragraphCursor.getParagraphLength()
        if (paragraphLength > 0) {
            sizeOfText +=
                ((model!!.getTextLength(paragraphIndex) - sizeOfText)
                        * wordCursor.elementIndex
                        / paragraphLength)
        }
        return sizeOfText
    }

    // Can be called only when (model.getParagraphsNumber() != 0)
    @Synchronized
    private fun computeCharsPerPage(): Float {
        setTextStyle(getTextStyleCollection().baseStyle)

        val textWidth = getTextColumnWidth()
        val textHeight = getTextAreaHeight()

        val num = model!!.getParagraphsNumber()
        val totalTextSize = model!!.getTextLength(num - 1)
        val charsPerParagraph = (totalTextSize.toFloat()) / num

        val charWidth = computeCharWidth()

        val indentWidth = getElementWidth(ZLTextElement.Indent, 0)
        val effectiveWidth = textWidth - (indentWidth + 0.5f * textWidth) / charsPerParagraph
        val charsPerLine = min(
            effectiveWidth / charWidth,
            charsPerParagraph * 1.2f
        )

        val strHeight = getWordHeight() + getContext().getDescent()
        val effectiveHeight = (textHeight -
                (getTextStyle().getSpaceBefore(metrics())
                        + getTextStyle().getSpaceAfter(metrics()) / 2) / charsPerParagraph).toInt()
        val linesPerPage = effectiveHeight / strHeight

        return charsPerLine * linesPerPage
    }

    @Synchronized
    private fun computeTextPageNumber(textSize: Int): Int {
        if (model == null || model!!.getParagraphsNumber() == 0) {
            return 1
        }

        val factor = 1.0f / computeCharsPerPage()
        val pages = textSize * factor
        return max((pages + 1.0f - 0.5f * factor).toInt(), 1)
    }

    private fun computeCharWidth(): Float {
        if (lettersModel !== model) {
            lettersModel = model
            lettersBufferLength = 0
            charWidth = -1f

            var paragraph = 0
            val textSize = model!!.getTextLength(model!!.getParagraphsNumber() - 1)
            if (textSize > lettersBuffer.size) {
                paragraph =
                    model!!.findParagraphByTextLength((textSize - lettersBuffer.size) / 2)
            }
            while (paragraph < model!!.getParagraphsNumber()
                && lettersBufferLength < lettersBuffer.size
            ) {
                val it = model!!.getParagraph(paragraph++)!!.iterator()
                while (lettersBufferLength < lettersBuffer.size && it!!.next()) {
                    if (it.getType() == ZLTextParagraph.Entry.TEXT) {
                        val len = min(
                            it.getTextLength(),
                            lettersBuffer.size - lettersBufferLength
                        )
                        System.arraycopy(
                            it.getTextData(), it.getTextOffset(),
                            lettersBuffer, lettersBufferLength, len
                        )
                        lettersBufferLength += len
                    }
                }
            }

            if (lettersBufferLength == 0) {
                lettersBufferLength = min(lettersBuffer.size, ourDefaultLetters.size)
                System.arraycopy(ourDefaultLetters, 0, lettersBuffer, 0, lettersBufferLength)
            }
        }

        if (charWidth < 0f) {
            charWidth = computeCharWidth(lettersBuffer, lettersBufferLength)
        }
        return charWidth
    }

    private fun computeCharWidth(pattern: CharArray, length: Int): Float {
        return getContext().getStringWidth(pattern, 0, length) / (length.toFloat())
    }

    @Synchronized
    open fun pagePosition(): PagePosition {
        var current = computeTextPageNumber(getCurrentCharNumber(PageIndex.current, false))
        var total = computeTextPageNumber(sizeOfFullText())

        if (total > 3) {
            return PagePosition(current, total)
        }

        preparePaintInfo(currentPage)
        var cursor = currentPage.startCursor
        if (cursor == null || cursor.isNull()) {
            return PagePosition(current, total)
        }

        if (cursor.isStartOfText()) {
            current = 1
        } else {
            var prevCursor = previousPage.startCursor
            if (prevCursor == null || prevCursor.isNull()) {
                preparePaintInfo(previousPage)
                prevCursor = previousPage.startCursor
            }
            if (prevCursor != null && !prevCursor.isNull()) {
                current = if (prevCursor.isStartOfText()) 2 else 3
            }
        }

        total = current
        cursor = currentPage.endCursor
        if (cursor == null || cursor.isNull()) {
            return PagePosition(current, total)
        }
        if (!cursor.isEndOfText()) {
            var nextCursor = nextPage.endCursor
            if (nextCursor == null || nextCursor.isNull()) {
                preparePaintInfo(nextPage)
                nextCursor = nextPage.endCursor
            }
            if (nextCursor != null) {
                total += if (nextCursor.isEndOfText()) 1 else 2
            }
        }

        return PagePosition(current, total)
    }

    val progress: RationalNumber?
        get() {
            val position = pagePosition()
            return create(position.Current.toLong(), position.Total.toLong())
        }

    @Synchronized
    open fun gotoPage(page: Int) {
        if (model == null || model!!.getParagraphsNumber() == 0) {
            return
        }

        val factor = computeCharsPerPage()
        val textSize = page * factor

        var intTextSize = textSize.toInt()
        var paragraphIndex = model!!.findParagraphByTextLength(intTextSize)

        if (paragraphIndex > 0 && model!!.getTextLength(paragraphIndex) > intTextSize) {
            --paragraphIndex
        }
        intTextSize = model!!.getTextLength(paragraphIndex)

        var sizeOfTextBefore = model!!.getTextLength(paragraphIndex - 1)
        while (paragraphIndex > 0 && intTextSize == sizeOfTextBefore) {
            --paragraphIndex
            intTextSize = sizeOfTextBefore
            sizeOfTextBefore = model!!.getTextLength(paragraphIndex - 1)
        }

        val paragraphLength = intTextSize - sizeOfTextBefore

        val wordIndex: Int
        if (paragraphLength == 0) {
            wordIndex = 0
        } else {
            preparePaintInfo(currentPage)
            val cursor = ZLTextWordCursor(currentPage.endCursor)
            cursor.moveToParagraph(paragraphIndex)
            wordIndex = cursor.getParagraphCursor()!!.getParagraphLength()
        }

        gotoPositionByEnd(paragraphIndex, wordIndex, 0)
    }

    open fun gotoHome() {
        val cursor = this.startCursor
        if (!cursor.isNull() && cursor.isStartOfParagraph() && cursor.paragraphIndex == 0) {
            return
        }
        gotoPosition(0, 0, 0)
        preparePaintInfo()
    }

    private fun findHilites(page: ZLTextPage): MutableList<ZLTextHighlighting> {
        val hilites = LinkedList<ZLTextHighlighting>()
        if (selection.intersects(page)) {
            hilites.add(selection)
        }
        synchronized(highlightings) {
            for (h in highlightings) {
                if (h.intersects(page)) {
                    hilites.add(h)
                }
            }
        }
        return hilites
    }

    protected abstract val adjustingModeForImages: ColorAdjustingMode?

    private fun drawTextLine(
        page: ZLTextPage,
        hilites: MutableList<ZLTextHighlighting>,
        info: ZLTextLineInfo,
        from: Int,
        to: Int
    ) {
        val context = getContext()
        val paragraph = info.ParagraphCursor
        var index = from
        val endElementIndex = info.endElementIndex
        var charIndex = info.realStartCharIndex
        val pageAreas: List<ZLTextElementArea> = page.textElementMap.areas()
        if (to > pageAreas.size) {
            return
        }
        var wordIndex = info.realStartElementIndex
        while (wordIndex < endElementIndex && index < to) {
            val element = paragraph.getElement(wordIndex)!!
            val area = pageAreas.get(index)
            if (element === area.Element) {
                ++index
                if (area.ChangeStyle) {
                    setTextStyle(area.Style)
                }
                val areaX = area.XStart
                val areaY =
                    area.YEnd - getElementDescent(element) - getTextStyle().getVerticalAlign(metrics())
                if (element is ZLTextWord) {
                    val pos: ZLTextPosition =
                        ZLTextFixedPosition(info.ParagraphCursor.index, wordIndex, 0)
                    val hl = getWordHilite(pos, hilites)
                    val hlColor = if (hl != null) hl.getForegroundColor() else null
                    drawWord(
                        areaX, areaY, element, charIndex, -1, false,
                        if (hlColor != null) hlColor else getTextColor(getTextStyle().Hyperlink!!)!!
                    )
                } else if (element is ZLTextImageElement) {
                    val imageElement = element
                    context.drawImage(
                        areaX, areaY,
                        imageElement.ImageData!!,
                        getTextAreaSize(),
                        getScalingType(imageElement),
                        this.adjustingModeForImages!!
                    )
                } else if (element is ZLTextVideoElement) {
                    // TODO: draw
                    context.setLineColor(getTextColor(ZLTextHyperlink.NO_LINK)!!)
                    context.setFillColor(ZLColor(127, 127, 127))
                    val xStart = area.XStart + 10
                    val xEnd = area.XEnd - 10
                    val yStart = area.YStart + 10
                    val yEnd = area.YEnd - 10
                    context.fillRectangle(xStart, yStart, xEnd, yEnd)
                    context.drawLine(xStart, yStart, xStart, yEnd)
                    context.drawLine(xStart, yEnd, xEnd, yEnd)
                    context.drawLine(xEnd, yEnd, xEnd, yStart)
                    context.drawLine(xEnd, yStart, xStart, yStart)
                    val l = xStart + (xEnd - xStart) * 7 / 16
                    val r = xStart + (xEnd - xStart) * 10 / 16
                    val t = yStart + (yEnd - yStart) * 2 / 6
                    val b = yStart + (yEnd - yStart) * 4 / 6
                    val c = yStart + (yEnd - yStart) / 2
                    context.setFillColor(ZLColor(196, 196, 196))
                    context.fillPolygon(intArrayOf(l, l, r), intArrayOf(t, b, c))
                } else if (element is ExtensionElement) {
                    element.draw(context, area)
                } else if (element === ZLTextElement.HSpace || element === ZLTextElement.NBSpace) {
                    val cw = context.getSpaceWidth()
                    var len = 0
                    while (len < area.XEnd - area.XStart) {
                        context.drawString(areaX + len, areaY, SPACE, 0, 1)
                        len += cw
                    }
                }
            }
            ++wordIndex
            charIndex = 0
        }
        if (index != to) {
            val area = pageAreas.get(index++)
            if (area.ChangeStyle) {
                setTextStyle(area.Style)
            }
            val start = if (info.startElementIndex == info.endElementIndex)
                info.startCharIndex
            else
                0
            val len = info.endCharIndex - start
            val word = paragraph.getElement(info.endElementIndex) as ZLTextWord
            val pos: ZLTextPosition =
                ZLTextFixedPosition(info.ParagraphCursor.index, info.endElementIndex, 0)
            val hl = getWordHilite(pos, hilites)
            val hlColor = if (hl != null) hl.getForegroundColor() else null
            drawWord(
                area.XStart,
                area.YEnd - context.getDescent() - getTextStyle().getVerticalAlign(metrics()),
                word,
                start,
                len,
                area.AddHyphenationSign,
                if (hlColor != null) hlColor else getTextColor(getTextStyle().Hyperlink!!)!!
            )
        }
    }

    private fun getWordHilite(
        pos: ZLTextPosition,
        hilites: MutableList<ZLTextHighlighting>
    ): ZLTextHighlighting? {
        for (h in hilites) {
            if (h.getStartPosition()!!.compareToIgnoreChar(pos) <= 0
                && pos.compareToIgnoreChar(h.getEndPosition()!!) <= 0
            ) {
                return h
            }
        }
        return null
    }

    private fun buildInfos(page: ZLTextPage, start: ZLTextWordCursor, result: ZLTextWordCursor) {
        val end =
            if (result.isNull() || result.samePositionAs(start)) null else ZLTextFixedPosition(
                result
            )
        result.setCursor(start)
        var textAreaHeight = page.getTextHeight()
        page.lineInfos.clear()
        page.column0Height = 0
        var nextParagraph: Boolean
        var info: ZLTextLineInfo? = null
        do {
            val previousInfo = info
            resetTextStyle()
            val paragraphCursor = result.getParagraphCursor()
            val wordIndex = result.elementIndex
            applyStyleChanges(paragraphCursor!!, 0, wordIndex)
            info = ZLTextLineInfo(paragraphCursor!!, wordIndex, result.charIndex, getTextStyle())
            val endIndex = info.paragraphCursorLength
            while (info!!.endElementIndex != endIndex) {
                info = processTextLine(
                    page,
                    paragraphCursor,
                    info.endElementIndex,
                    info.endCharIndex,
                    endIndex,
                    previousInfo
                )
                textAreaHeight -= info.height + info.descent
                if (textAreaHeight < 0 && page.lineInfos.size > page.column0Height) {
                    if (page.column0Height == 0 && page.twoColumnView()) {
                        textAreaHeight = page.getTextHeight()
                        textAreaHeight -= info.height + info.descent
                        page.column0Height = page.lineInfos.size
                    } else {
                        break
                    }
                }
                textAreaHeight -= info.vSpaceAfter
                if (end != null && result.compareTo(end) >= 0) {
                    break
                }
                result.moveTo(info.endElementIndex, info.endCharIndex)
                page.lineInfos.add(info)
                if (textAreaHeight < 0) {
                    if (page.column0Height == 0 && page.twoColumnView()) {
                        textAreaHeight = page.getTextHeight()
                        page.column0Height = page.lineInfos.size
                    } else {
                        break
                    }
                }
            }
            nextParagraph = result.isEndOfParagraph && result.nextParagraph()
            if (nextParagraph && result.getParagraphCursor()!!.isEndOfSection()) {
                if (page.column0Height == 0 && page.twoColumnView() && !page.lineInfos.isEmpty()) {
                    textAreaHeight = page.getTextHeight()
                    page.column0Height = page.lineInfos.size
                }
            }
        } while (nextParagraph && textAreaHeight >= 0 &&
            (!result.getParagraphCursor()!!.isEndOfSection() ||
                    page.lineInfos.size == page.column0Height)
        )
        if (end != null && result.compareTo(end) >= 0) {
            if ((info.endElementIndex != info.paragraphCursorLength || nextParagraph) && textAreaHeight >= 0 && (!result.getParagraphCursor()!!
                    .isEndOfSection() || page.lineInfos.size == page.column0Height)
            ) page.topMargin = textAreaHeight
            else page.topMargin = 0
            val last = page.lineInfos.size - 1
            if (last >= 0) {
                info = page.lineInfos.get(last)
                if (end.compareTo(
                        ZLTextFixedPosition(
                            info.ParagraphCursor.index,
                            info.endElementIndex,
                            info.endCharIndex
                        )
                    ) < 0
                ) {
                    info.endElementIndex = end.elementIndex
                    info.endCharIndex = end.charIndex
                }
            }
            result.moveTo(end)
        } else {
            page.topMargin = 0
        }
        resetTextStyle()
    }

    private val isHyphenationPossible: Boolean
        get() = getTextStyleCollection().baseStyle.autoHyphenationOption.getValue()
                && getTextStyle().allowHyphenations()

    @Synchronized
    private fun getHyphenationInfo(word: ZLTextWord): ZLTextHyphenationInfo {
        if (cachedWord != word) {
            cachedWord = word
            cachedInfo = Instance().getInfo(word)
        }
        return cachedInfo!!
    }

    private fun processTextLine(
        page: ZLTextPage,
        paragraphCursor: ZLTextParagraphCursor,
        startIndex: Int,
        startCharIndex: Int,
        endIndex: Int,
        previousInfo: ZLTextLineInfo?
    ): ZLTextLineInfo {
        val info = processTextLineInternal(
            page, paragraphCursor, startIndex, startCharIndex, endIndex, previousInfo
        )
        if (info.endElementIndex == startIndex && info.endCharIndex == startCharIndex) {
            info.endElementIndex = paragraphCursor.getParagraphLength()
            info.endCharIndex = 0
            // TODO: add error element
        }
        return info
    }

    private fun processTextLineInternal(
        page: ZLTextPage,
        paragraphCursor: ZLTextParagraphCursor,
        startIndex: Int,
        startCharIndex: Int,
        endIndex: Int,
        previousInfo: ZLTextLineInfo?
    ): ZLTextLineInfo {
        val context = getContext()
        val info = ZLTextLineInfo(paragraphCursor, startIndex, startCharIndex, getTextStyle())
        val cachedInfo = lineInfoCache.get(info)
        if (cachedInfo != null) {
            cachedInfo.adjust(previousInfo)
            applyStyleChanges(paragraphCursor, startIndex, cachedInfo.endElementIndex)
            return cachedInfo
        }

        var currentElementIndex = startIndex
        var currentCharIndex = startCharIndex
        val isFirstLine = startIndex == 0 && startCharIndex == 0

        if (isFirstLine) {
            var element = paragraphCursor.getElement(currentElementIndex)!!
            while (isStyleChangeElement(element)) {
                applyStyleChangeElement(element)
                ++currentElementIndex
                currentCharIndex = 0
                if (currentElementIndex == endIndex) {
                    break
                }
                element = paragraphCursor.getElement(currentElementIndex)!!
            }
            info.StartStyle = getTextStyle()
            info.realStartElementIndex = currentElementIndex
            info.realStartCharIndex = currentCharIndex
        }

        var storedStyle = getTextStyle()

        val maxWidth = page.getTextWidth() - storedStyle.getRightIndent(metrics())
        info.leftIndent = storedStyle.getLeftIndent(metrics())
        if (isFirstLine && storedStyle.getAlignment() != ZLTextAlignmentType.ALIGN_CENTER) {
            info.leftIndent += storedStyle.getFirstLineIndent(metrics())
        }
        if (info.leftIndent > maxWidth - 20) {
            info.leftIndent = maxWidth * 3 / 4
        }

        info.width = info.leftIndent

        if (info.realStartElementIndex == endIndex) {
            info.endElementIndex = info.realStartElementIndex
            info.endCharIndex = info.realStartCharIndex
            return info
        }

        var newWidth = info.width
        var newHeight = info.height
        var newDescent = info.descent
        var wordOccurred = false
        var isVisible = false
        var lastSpaceWidth = 0
        var internalSpaceCounter = 0
        var removeLastSpace = false

        do {
            var element = paragraphCursor.getElement(currentElementIndex)!!
            newWidth += getElementWidth(element, currentCharIndex)
            newHeight = max(newHeight, getElementHeight(element))
            newDescent = max(newDescent, getElementDescent(element))
            if (element === ZLTextElement.HSpace) {
                if (wordOccurred) {
                    wordOccurred = false
                    internalSpaceCounter++
                    lastSpaceWidth = context.getSpaceWidth()
                    newWidth += lastSpaceWidth
                }
            } else if (element === ZLTextElement.NBSpace) {
                wordOccurred = true
            } else if (element is ZLTextWord) {
                wordOccurred = true
                isVisible = true
            } else if (element is ZLTextImageElement) {
                wordOccurred = true
                isVisible = true
            } else if (element is ZLTextVideoElement) {
                wordOccurred = true
                isVisible = true
            } else if (element is ExtensionElement) {
                wordOccurred = true
                isVisible = true
            } else if (isStyleChangeElement(element)) {
                applyStyleChangeElement(element)
            }
            if (newWidth > maxWidth) {
                if (info.endElementIndex != startIndex || element is ZLTextWord) {
                    break
                }
            }
            val previousElement = element
            ++currentElementIndex
            currentCharIndex = 0
            var allowBreak = currentElementIndex == endIndex
            if (!allowBreak) {
                element = paragraphCursor.getElement(currentElementIndex)!!
                allowBreak =
                    previousElement !== ZLTextElement.NBSpace && element !== ZLTextElement.NBSpace &&
                            (element !is ZLTextWord || previousElement is ZLTextWord) && (element !is ZLTextImageElement) && (element !is ZLTextControlElement)
            }
            if (allowBreak) {
                info.isVisible = isVisible
                info.width = newWidth
                if (info.height < newHeight) {
                    info.height = newHeight
                }
                if (info.descent < newDescent) {
                    info.descent = newDescent
                }
                info.endElementIndex = currentElementIndex
                info.endCharIndex = currentCharIndex
                info.spaceCounter = internalSpaceCounter
                storedStyle = getTextStyle()
                removeLastSpace = !wordOccurred && (internalSpaceCounter > 0)
            }
        } while (currentElementIndex != endIndex)

        if (currentElementIndex != endIndex &&
            (this.isHyphenationPossible || info.endElementIndex == startIndex)
        ) {
            val element = paragraphCursor.getElement(currentElementIndex)
            if (element is ZLTextWord) {
                val word = element
                newWidth -= getWordWidth(word, currentCharIndex)
                val spaceLeft = maxWidth - newWidth
                if ((word.length > 3 && spaceLeft > 2 * context.getSpaceWidth())
                    || info.endElementIndex == startIndex
                ) {
                    val hyphenationInfo = getHyphenationInfo(word)
                    var hyphenationPosition = currentCharIndex
                    var subwordWidth = 0
                    var right = word.length - 1
                    var left = currentCharIndex
                    while (right > left) {
                        val mid = (right + left + 1) / 2
                        var m1 = mid
                        while (m1 > left && !hyphenationInfo.isHyphenationPossible(m1)) {
                            --m1
                        }
                        if (m1 > left) {
                            val w = getWordWidth(
                                word,
                                currentCharIndex,
                                m1 - currentCharIndex,
                                word.data[word.offset + m1 - 1] != '-'
                            )
                            if (w < spaceLeft) {
                                left = mid
                                hyphenationPosition = m1
                                subwordWidth = w
                            } else {
                                right = mid - 1
                            }
                        } else {
                            left = mid
                        }
                    }
                    if (hyphenationPosition == currentCharIndex && info.endElementIndex == startIndex) {
                        subwordWidth = getWordWidth(word, currentCharIndex, 1, false)
                        var right =
                            if (word.length == currentCharIndex + 1) word.length else word.length - 1
                        var left = currentCharIndex + 1
                        while (right > left) {
                            val mid = (right + left + 1) / 2
                            val w = getWordWidth(
                                word,
                                currentCharIndex,
                                mid - currentCharIndex,
                                word.data[word.offset + mid - 1] != '-'
                            )
                            if (w <= spaceLeft) {
                                left = mid
                                subwordWidth = w
                            } else {
                                right = mid - 1
                            }
                        }
                        hyphenationPosition = right
                    }
                    if (hyphenationPosition > currentCharIndex) {
                        info.isVisible = true
                        info.width = newWidth + subwordWidth
                        if (info.height < newHeight) {
                            info.height = newHeight
                        }
                        if (info.descent < newDescent) {
                            info.descent = newDescent
                        }
                        info.endElementIndex = currentElementIndex
                        info.endCharIndex = hyphenationPosition
                        info.spaceCounter = internalSpaceCounter
                        storedStyle = getTextStyle()
                        removeLastSpace = false
                    }
                }
            }
        }

        if (removeLastSpace) {
            info.width -= lastSpaceWidth
            info.spaceCounter--
        }

        setTextStyle(storedStyle)

        if (isFirstLine) {
            info.vSpaceBefore = info.StartStyle.getSpaceBefore(metrics())
            if (previousInfo != null) {
                info.previousInfoUsed = true
                info.height += max(0, info.vSpaceBefore - previousInfo.vSpaceAfter)
            } else {
                info.previousInfoUsed = false
                info.height += info.vSpaceBefore
            }
        }
        if (info.isEndOfParagraph()) {
            info.vSpaceAfter = getTextStyle().getSpaceAfter(metrics())
        }

        if (info.endElementIndex != endIndex || endIndex == info.paragraphCursorLength) {
            lineInfoCache.put(info, info)
        }

        return info
    }

    private fun prepareTextLine(
        page: ZLTextPage,
        info: ZLTextLineInfo,
        x: Int,
        y: Int,
        columnIndex: Int
    ) {
        var x = x
        var y = y
        y = min(y + info.height, getTopMargin() + page.getTextHeight() + page.topMargin - 1)

        val context = getContext()
        val paragraphCursor = info.ParagraphCursor

        setTextStyle(info.StartStyle)
        var spaceCounter = info.spaceCounter
        var fullCorrection = 0
        val endOfParagraph = info.isEndOfParagraph()
        var wordOccurred = false
        var changeStyle = true
        x += info.leftIndent * (if (rtlMode) -1 else 1)

        val maxWidth = page.getTextWidth()
        when (getTextStyle().getAlignment()) {
            ZLTextAlignmentType.ALIGN_RIGHT -> x += (maxWidth - getTextStyle().getRightIndent(
                metrics()
            ) - info.width) * (if (rtlMode) 0 else 1)

            ZLTextAlignmentType.ALIGN_CENTER -> x += ((maxWidth - getTextStyle().getRightIndent(
                metrics()
            ) - info.width) / 2) * (if (rtlMode) -1 else 1)

            ZLTextAlignmentType.ALIGN_JUSTIFY -> if (!endOfParagraph && (paragraphCursor.getElement(
                    info.endElementIndex
                ) !== ZLTextElement.AfterParagraph)
            ) {
                fullCorrection = maxWidth - getTextStyle().getRightIndent(metrics()) - info.width
            }

            ZLTextAlignmentType.ALIGN_LEFT -> x -= (maxWidth - getTextStyle().getLeftIndent(metrics()) - info.width) * (if (rtlMode) 1 else 0)
            ZLTextAlignmentType.ALIGN_UNDEFINED -> {}
        }

        val paragraph = info.ParagraphCursor
        val paragraphIndex = paragraph.index
        val endElementIndex = info.endElementIndex
        var charIndex = info.realStartCharIndex
        var spaceElement: ZLTextElementArea? = null
        var wordIndex = info.realStartElementIndex
        while (wordIndex < endElementIndex) {
            val element = paragraph.getElement(wordIndex)!!
            val width = getElementWidth(element, charIndex)
            if (element === ZLTextElement.HSpace) {
                if (wordOccurred && spaceCounter > 0) {
                    val correction = fullCorrection / spaceCounter
                    val spaceLength = context.getSpaceWidth() + correction
                    if (getTextStyle().isUnderline()) {
                        spaceElement = ZLTextElementArea(
                            paragraphIndex,
                            wordIndex,
                            0,
                            0,  // length
                            true,  // is last in element
                            false,  // add hyphenation sign
                            false,  // changed style
                            getTextStyle(),
                            element,
                            (if (rtlMode) x - spaceLength else x),
                            (if (rtlMode) x else x + spaceLength),
                            y,
                            y,
                            columnIndex
                        )
                    } else {
                        spaceElement = null
                    }
                    x += spaceLength * (if (rtlMode) -1 else 1)
                    fullCorrection -= correction
                    wordOccurred = false
                    --spaceCounter
                }
            } else if (element is ZLTextWord || element is ZLTextImageElement || element is ZLTextVideoElement || element is ExtensionElement) {
                val height = getElementHeight(element)
                val descent = getElementDescent(element)
                val length = if (element is ZLTextWord) element.length else 0
                if (spaceElement != null) {
                    page.textElementMap.add(spaceElement)
                    spaceElement = null
                }
                page.textElementMap.add(
                    ZLTextElementArea(
                        paragraphIndex,
                        wordIndex,
                        charIndex,
                        length - charIndex,
                        true,  // is last in element
                        false,  // add hyphenation sign
                        changeStyle,
                        getTextStyle(),
                        element,
                        (if (rtlMode) x - width else x),
                        (if (rtlMode) x else x + width) - 1,
                        y - height + 1,
                        y + descent,
                        columnIndex
                    )
                )
                changeStyle = false
                wordOccurred = true
            } else if (isStyleChangeElement(element)) {
                applyStyleChangeElement(element)
                changeStyle = true
            }
            x += width * (if (rtlMode) -1 else 1)
            ++wordIndex
            charIndex = 0
        }
        if (!endOfParagraph) {
            val len = info.endCharIndex
            if (len > 0) {
                val wordIndex = info.endElementIndex
                val word = paragraph.getElement(wordIndex) as ZLTextWord
                val addHyphenationSign = word.data[word.offset + len - 1] != '-'
                val width = getWordWidth(word, 0, len, addHyphenationSign)
                val height = getElementHeight(word)
                val descent = context.getDescent()
                page.textElementMap.add(
                    ZLTextElementArea(
                        paragraphIndex,
                        wordIndex,
                        0,
                        len,
                        false,  // is last in element
                        addHyphenationSign,
                        changeStyle,
                        getTextStyle(),
                        word,
                        (if (rtlMode) x - width else x),
                        (if (rtlMode) (x + 1) else (x + width - 1)),
                        y - height + 1,
                        y + descent,
                        columnIndex
                    )
                )
            }
        }
    }

    @Synchronized
    fun turnPage(forward: Boolean, scrollingMode: Int, value: Int) {
        preparePaintInfo(currentPage)
        previousPage.reset()
        nextPage.reset()
        if (currentPage.paintState == PaintStateEnum.READY) {
            currentPage.paintState =
                if (forward) PaintStateEnum.TO_SCROLL_FORWARD else PaintStateEnum.TO_SCROLL_BACKWARD
            this.scrollingMode = scrollingMode
            overlappingValue = value
        }
    }

    @Synchronized
    fun gotoPosition(position: ZLTextPosition?) {
        if (position != null) {
            gotoPosition(position.paragraphIndex, position.elementIndex, position.charIndex)
        }
    }

    @Synchronized
    fun gotoPosition(paragraphIndex: Int, wordIndex: Int, charIndex: Int) {
        if (model != null && model!!.getParagraphsNumber() > 0) {
            Application.getViewWidget()!!.reset()
            currentPage.moveStartCursor(paragraphIndex, wordIndex, charIndex)
            previousPage.reset()
            nextPage.reset()
            preparePaintInfo(currentPage)
            if (currentPage.isEmptyPage()) {
                turnPage(true, ScrollingMode.NO_OVERLAPPING, 0)
            }
        }
    }

    @Synchronized
    private fun gotoPositionByEnd(paragraphIndex: Int, wordIndex: Int, charIndex: Int) {
        if (model != null && model!!.getParagraphsNumber() > 0) {
            currentPage.moveEndCursor(paragraphIndex, wordIndex, charIndex)
            previousPage.reset()
            nextPage.reset()
            preparePaintInfo(currentPage)
            if (currentPage.isEmptyPage()) {
                turnPage(false, ScrollingMode.NO_OVERLAPPING, 0)
            }
        }
    }

    @Synchronized
    fun gotoPosition(start: ZLTextPosition, end: ZLTextPosition?) {
        Application.getViewWidget()!!.reset()
        currentPage.startCursor.moveTo(start)
        if (end == null) currentPage.endCursor.reset()
        else currentPage.endCursor.moveTo(end)
        currentPage.paintState = PaintStateEnum.START_IS_KNOWN
        previousPage.reset()
        nextPage.reset()
        preparePaintInfo(currentPage)
    }

    @Synchronized
    fun preparePaintInfo() {
        previousPage.reset()
        nextPage.reset()
        preparePaintInfo(currentPage)
    }

    @Synchronized
    private fun preparePaintInfo(page: ZLTextPage) {
        page.setSize(
            getTextColumnWidth(),
            getTextAreaHeight(),
            twoColumnView(),
            page == previousPage
        )

        if (page.paintState == PaintStateEnum.NOTHING_TO_PAINT || page.paintState == PaintStateEnum.READY) {
            return
        }
        val oldState = page.paintState

        val cache = lineInfoCache
        for (info in page.lineInfos) {
            cache.put(info, info)
        }

        when (page.paintState) {
            PaintStateEnum.TO_SCROLL_FORWARD -> if (!page.endCursor.isEndOfText()) {
                val startCursor = ZLTextWordCursor()
                when (scrollingMode) {
                    ScrollingMode.NO_OVERLAPPING -> {}
                    ScrollingMode.KEEP_LINES -> page.findLineFromEnd(
                        startCursor,
                        overlappingValue
                    )

                    ScrollingMode.SCROLL_LINES -> {
                        page.findLineFromStart(startCursor, overlappingValue)
                        if (startCursor.isEndOfParagraph) {
                            startCursor.nextParagraph()
                        }
                    }

                    ScrollingMode.SCROLL_PERCENTAGE -> page.findPercentFromStart(
                        startCursor,
                        overlappingValue
                    )
                }

                if (!startCursor.isNull() && startCursor.samePositionAs(page.startCursor)) {
                    page.findLineFromStart(startCursor, 1)
                }

                var handled = false
                if (!startCursor.isNull()) {
                    val endCursor = ZLTextWordCursor()
                    buildInfos(page, startCursor, endCursor)
                    if (!page.isEmptyPage() && (scrollingMode != ScrollingMode.KEEP_LINES || !endCursor.samePositionAs(
                            page.endCursor
                        ))
                    ) {
                        page.startCursor.setCursor(startCursor)
                        page.endCursor.setCursor(endCursor)
                        handled = true
                    }
                }

                if (!handled) {
                    page.startCursor.setCursor(page.endCursor)
                    buildInfos(page, page.startCursor, page.endCursor)
                }
            }

            PaintStateEnum.TO_SCROLL_BACKWARD -> if (!page.startCursor.isStartOfText()) {
                when (scrollingMode) {
                    ScrollingMode.NO_OVERLAPPING -> page.startCursor.setCursor(
                        findStartOfPrevousPage(page, page.startCursor)
                    )

                    ScrollingMode.KEEP_LINES -> {
                        val endCursor = ZLTextWordCursor()
                        page.findLineFromStart(endCursor, overlappingValue)
                        if (!endCursor.isNull() && endCursor.samePositionAs(page.endCursor)) {
                            page.findLineFromEnd(endCursor, 1)
                        }
                        if (!endCursor.isNull()) {
                            val startCursor = findStartOfPrevousPage(page, endCursor)
                            if (startCursor.samePositionAs(page.startCursor)) {
                                page.startCursor.setCursor(
                                    findStartOfPrevousPage(
                                        page,
                                        page.startCursor
                                    )
                                )
                            } else {
                                page.startCursor.setCursor(startCursor)
                            }
                        } else {
                            page.startCursor.setCursor(
                                findStartOfPrevousPage(
                                    page,
                                    page.startCursor
                                )
                            )
                        }
                    }

                    ScrollingMode.SCROLL_LINES -> page.startCursor.setCursor(
                        findStart(
                            page,
                            page.startCursor,
                            SizeUnit.Companion.LINE_UNIT,
                            overlappingValue
                        )
                    )

                    ScrollingMode.SCROLL_PERCENTAGE -> page.startCursor.setCursor(
                        findStart(
                            page,
                            page.startCursor,
                            SizeUnit.Companion.PIXEL_UNIT,
                            page.getTextHeight() * overlappingValue / 100
                        )
                    )
                }
                buildInfos(page, page.startCursor, page.endCursor)
                if (page.isEmptyPage()) {
                    page.startCursor.setCursor(
                        findStart(
                            page,
                            page.startCursor,
                            SizeUnit.Companion.LINE_UNIT,
                            1
                        )
                    )
                    buildInfos(page, page.startCursor, page.endCursor)
                }
            }

            PaintStateEnum.START_IS_KNOWN -> if (!page.startCursor.isNull()) {
                buildInfos(page, page.startCursor, page.endCursor)
            }

            PaintStateEnum.END_IS_KNOWN -> if (!page.endCursor.isNull()) {
                page.startCursor.setCursor(findStartOfPrevousPage(page, page.endCursor))
                buildInfos(page, page.startCursor, page.endCursor)
            }

            else -> {}
        }
        page.paintState = PaintStateEnum.READY
        // TODO: cache?
        lineInfoCache.clear()

        if (page == currentPage) {
            if (oldState != PaintStateEnum.START_IS_KNOWN) {
                previousPage.reset()
            }
            if (oldState != PaintStateEnum.END_IS_KNOWN) {
                nextPage.reset()
            }
        }
    }

    fun clearCaches() {
        resetMetrics()
        rebuildPaintInfo()
        Application.getViewWidget()!!.reset()
        charWidth = -1f
    }

    @Synchronized
    protected fun rebuildPaintInfo() {
        previousPage.reset()
        nextPage.reset()
        if (cursorManager != null) {
            cursorManager!!.evictAll()
        }

        if (currentPage.paintState != PaintStateEnum.NOTHING_TO_PAINT) {
            currentPage.lineInfos.clear()
            if (!currentPage.startCursor.isNull()) {
                currentPage.startCursor.rebuild()
                currentPage.endCursor.reset()
                currentPage.paintState = PaintStateEnum.START_IS_KNOWN
            } else if (!currentPage.endCursor.isNull()) {
                currentPage.endCursor.rebuild()
                currentPage.startCursor.reset()
                currentPage.paintState = PaintStateEnum.END_IS_KNOWN
            }
        }

        lineInfoCache.clear()
    }

    private fun infoSize(info: ZLTextLineInfo, unit: Int): Int {
        return if (unit == SizeUnit.Companion.PIXEL_UNIT) (info.height + info.descent + info.vSpaceAfter) else (if (info.isVisible) 1 else 0)
    }

    private fun paragraphSize(
        page: ZLTextPage,
        cursor: ZLTextWordCursor,
        beforeCurrentPosition: Boolean,
        unit: Int
    ): ParagraphSize {
        val size = ParagraphSize()

        val paragraphCursor = cursor.getParagraphCursor()
        if (paragraphCursor == null) {
            return size
        }
        val endElementIndex =
            if (beforeCurrentPosition) cursor.elementIndex else paragraphCursor.getParagraphLength()

        resetTextStyle()

        var wordIndex = 0
        var charIndex = 0
        var info: ZLTextLineInfo? = null
        while (wordIndex != endElementIndex) {
            val prev = info
            info =
                processTextLine(page, paragraphCursor, wordIndex, charIndex, endElementIndex, prev)
            wordIndex = info.endElementIndex
            charIndex = info.endCharIndex
            size.height += infoSize(info, unit)
            if (prev == null) {
                size.topMargin = info.vSpaceBefore
            }
            size.bottomMargin = info.vSpaceAfter
        }

        return size
    }

    private fun skip(page: ZLTextPage, cursor: ZLTextWordCursor, unit: Int, size: Int) {
        var size = size
        val paragraphCursor = cursor.getParagraphCursor()
        if (paragraphCursor == null) {
            return
        }
        val endElementIndex = paragraphCursor.getParagraphLength()

        resetTextStyle()
        applyStyleChanges(paragraphCursor, 0, cursor.elementIndex)

        var info: ZLTextLineInfo? = null
        while (!cursor.isEndOfParagraph && size > 0) {
            info = processTextLine(
                page,
                paragraphCursor,
                cursor.elementIndex,
                cursor.charIndex,
                endElementIndex,
                info
            )
            cursor.moveTo(info.endElementIndex, info.endCharIndex)
            size -= infoSize(info, unit)
        }
    }

    private fun findStartOfPrevousPage(page: ZLTextPage, end: ZLTextWordCursor): ZLTextWordCursor {
        var end = end
        if (twoColumnView()) {
            end = findStart(page, end, SizeUnit.Companion.PIXEL_UNIT, page.getTextHeight())
        }
        end = findStart(page, end, SizeUnit.Companion.PIXEL_UNIT, page.getTextHeight())
        return end
    }

    private fun findStart(
        page: ZLTextPage,
        end: ZLTextWordCursor,
        unit: Int,
        height: Int
    ): ZLTextWordCursor {
        var height = height
        val start = ZLTextWordCursor(end)
        var size = paragraphSize(page, start, true, unit)
        height -= size.height
        var positionChanged = !start.isStartOfParagraph()
        start.moveToParagraphStart()
        while (height > 0) {
            val previousSize = size
            if (positionChanged && start.getParagraphCursor()!!.isEndOfSection()) {
                break
            }
            if (!start.previousParagraph()) {
                break
            }
            if (!start.getParagraphCursor()!!.isEndOfSection()) {
                positionChanged = true
            }
            size = paragraphSize(page, start, false, unit)
            height -= size.height
            if (previousSize != null) {
                height += min(size.bottomMargin, previousSize.topMargin)
            }
        }
        skip(page, start, unit, -height)

        if (unit == SizeUnit.Companion.PIXEL_UNIT) {
            var sameStart = start.samePositionAs(end)
            if (!sameStart && start.isEndOfParagraph && end.isStartOfParagraph()) {
                val startCopy = ZLTextWordCursor(start)
                startCopy.nextParagraph()
                sameStart = startCopy.samePositionAs(end)
            }
            if (sameStart) {
                start.setCursor(findStart(page, end, SizeUnit.Companion.LINE_UNIT, 1))
            }
        }

        return start
    }

    protected fun getElementByCoordinates(x: Int, y: Int): ZLTextElementArea? {
        return currentPage.textElementMap.binarySearch(x, y)
    }

    fun outlineRegion(region: ZLTextRegion?) {
        outlineRegion(if (region != null) region.soul else null)
    }

    fun outlineRegion(soul: Soul?) {
        showOutline = true
        outlinedRegionSoul = soul
    }

    open fun hideOutline() {
        showOutline = false
        Application.getViewWidget()!!.reset()
    }

    private fun getOutlinedRegion(page: ZLTextPage): ZLTextRegion? {
        return page.textElementMap.getRegion(outlinedRegionSoul)
    }

    val outlinedRegion: ZLTextRegion?
        get() = getOutlinedRegion(currentPage)

    protected fun findHighlighting(x: Int, y: Int, maxDistance: Int): ZLTextHighlighting? {
        val region = findRegion(x, y, maxDistance, ZLTextRegion.AnyRegionFilter)
        if (region == null) {
            return null
        }
        synchronized(highlightings) {
            for (h in highlightings) {
                if (h.getBackgroundColor() != null && h.intersects(region)) {
                    return h
                }
            }
        }
        return null
    }

    fun findRegion(x: Int, y: Int, filter: ZLTextRegion.Filter): ZLTextRegion? {
        return findRegion(x, y, Int.MAX_VALUE - 1, filter)
    }

    open fun findRegion(
        x: Int,
        y: Int,
        maxDistance: Int,
        filter: ZLTextRegion.Filter
    ): ZLTextRegion? {
        return currentPage.textElementMap.findRegion(x, y, maxDistance, filter)
    }

    fun findRegionsPair(x: Int, y: Int, filter: ZLTextRegion.Filter): RegionPair {
        return currentPage.textElementMap.findRegionsPair(x, y, getColumnIndex(x), filter)
    }

    /*
	public void resetRegionPointer() {
		outlinedRegionSoul = null;
		showOutline = true;
	}
*/
    protected fun initSelection(x: Int, y: Int): Boolean {
        var y = y
        y -= getTextStyleCollection().baseStyle.getFontSize() / 2
        if (!selection.start(x, y)) {
            return false
        }
        Application.getViewWidget()!!.reset()
        Application.getViewWidget()!!.repaint()
        return true
    }

    fun clearSelection() {
        if (selection.clear()) {
            Application.getViewWidget()!!.reset()
            Application.getViewWidget()!!.repaint()
        }
    }

    val selectionHighlighting: ZLTextHighlighting
        get() = selection

    open val selectionStartY: Int
        get() {
            if (selection.isEmpty()) {
                return 0
            }
            val selectionStartArea = selection.getStartArea(currentPage)
            if (selectionStartArea != null) {
                return selectionStartArea.YStart
            }
            if (selection.hasPartBeforePage(currentPage)) {
                val firstArea = currentPage.textElementMap.getFirstArea()
                return if (firstArea != null) firstArea.YStart else 0
            } else {
                val lastArea = currentPage.textElementMap.getLastArea()
                return if (lastArea != null) lastArea.YEnd else 0
            }
        }

    open val selectionEndY: Int
        get() {
            if (selection.isEmpty()) {
                return 0
            }
            val selectionEndArea = selection.getEndArea(currentPage)
            if (selectionEndArea != null) {
                return selectionEndArea.YEnd
            }
            if (selection.hasPartAfterPage(currentPage)) {
                val lastArea = currentPage.textElementMap.getLastArea()
                return if (lastArea != null) lastArea.YEnd else 0
            } else {
                val firstArea = currentPage.textElementMap.getFirstArea()
                return if (firstArea != null) firstArea.YStart else 0
            }
        }

    val selectionStartPosition: ZLTextPosition?
        get() = selection.getStartPosition()

    val selectionEndPosition: ZLTextPosition?
        get() = selection.getEndPosition()

    val isSelectionEmpty: Boolean
        get() = selection.isEmpty()

    fun nextRegion(direction: ZLViewEnums.Direction, filter: ZLTextRegion.Filter): ZLTextRegion? {
        return currentPage.textElementMap.nextRegion(this.outlinedRegion, direction, filter)
    }

    public override fun canScroll(index: PageIndex): Boolean {
        when (index) {
            PageIndex.next -> {
                val cursor = this.endCursor
                return cursor != null && !cursor.isNull() && !cursor.isEndOfText()
            }

            PageIndex.previous -> {
                val cursor = this.startCursor
                return cursor != null && !cursor.isNull() && !cursor.isStartOfText()
            }

            else -> return true
        }
    }

    fun cursor(index: Int): ZLTextParagraphCursor? {
        return cursorManager!!.get(index)
    }

    protected abstract val extensionManager: ExtensionElementManager?

    interface ScrollingMode {
        companion object {
            const val NO_OVERLAPPING: Int = 0
            const val KEEP_LINES: Int = 1
            const val SCROLL_LINES: Int = 2
            const val SCROLL_PERCENTAGE: Int = 3
        }
    }

    private interface SizeUnit {
        companion object {
            const val PIXEL_UNIT: Int = 0
            const val LINE_UNIT: Int = 1
        }
    }

    class PagePosition(val Current: Int, val Total: Int)

    private class ParagraphSize {
        var height: Int = 0
        var topMargin: Int = 0
        var bottomMargin: Int = 0
    }

    companion object {
        const val SCROLLBAR_HIDE: Int = 0
        const val SCROLLBAR_SHOW: Int = 1
        const val SCROLLBAR_SHOW_AS_PROGRESS: Int = 2
        private val ourDefaultLetters =
            "System developers have used modeling languages for decades to specify, visualize, construct, and document systems. The Unified Modeling Language (UML) is one of those languages. UML makes it possible for team members to collaborate by providing a common language that applies to a multitude of different systems. Essentially, it enables you to communicate solutions in a consistent, tool-supported language.".toCharArray()
        private val SPACE = charArrayOf(' ')
        fun isRtl(rtlMode: Boolean, s: String): Boolean {
            if (isRtl(s)) return true
            if (rtlMode && isLtr(s)) return false
            if (!rtlMode) return false
            return true
        }

        fun isRtl(s: String): Boolean {
            for (c in s.toCharArray()) {
                when (Character.getDirectionality(c)) {
                    Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC, Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING, Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE -> return true
                }
            }
            return false
        }

        fun isLtr(s: String): Boolean {
            for (c in s.toCharArray()) {
                when (Character.getDirectionality(c)) {
                    Character.DIRECTIONALITY_LEFT_TO_RIGHT, Character.DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING, Character.DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE -> return true
                }
            }
            return false
        }
    }
}
