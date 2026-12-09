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

package org.geometerplus.zlibrary.text.view.style

import org.geometerplus.zlibrary.core.fonts.FontEntry
import org.geometerplus.zlibrary.text.model.ZLTextMetrics
import org.geometerplus.zlibrary.text.view.ZLTextHyperlink
import org.geometerplus.zlibrary.text.view.ZLTextStyle

abstract class ZLTextDecoratedStyle(
    base: ZLTextStyle,
    hyperlink: ZLTextHyperlink?,
) : ZLTextStyle(base, hyperlink ?: base.Hyperlink) {

    protected val baseStyle: ZLTextBaseStyle =
        if (base is ZLTextBaseStyle) base else (base as ZLTextDecoratedStyle).baseStyle

    private var fontEntries: List<FontEntry>? = null
    private var isItalic = false
    private var isBold = false
    private var isUnderline = false
    private var isStrikeThrough = false
    private var lineSpacePercent = 0

    private var isNotCached = true

    private var fontSize = 0
    private var spaceBefore = 0
    private var spaceAfter = 0
    private var verticalAlign = 0
    private var isVerticallyAligned: Boolean? = null
    private var leftMargin = 0
    private var rightMargin = 0
    private var leftPadding = 0
    private var rightPadding = 0
    private var firstLineIndent = 0
    private var metrics: ZLTextMetrics? = null

    private fun initCache() {
        fontEntries = getFontEntriesInternal()
        isItalic = isItalicInternal()
        isBold = isBoldInternal()
        isUnderline = isUnderlineInternal()
        isStrikeThrough = isStrikeThroughInternal()
        lineSpacePercent = getLineSpacePercentInternal()

        isNotCached = false
    }

    private fun initMetricsCache(metrics: ZLTextMetrics) {
        this.metrics = metrics
        fontSize = getFontSizeInternal(metrics)
        spaceBefore = getSpaceBeforeInternal(metrics, fontSize)
        spaceAfter = getSpaceAfterInternal(metrics, fontSize)
        verticalAlign = getVerticalAlignInternal(metrics, fontSize)
        leftMargin = getLeftMarginInternal(metrics, fontSize)
        rightMargin = getRightMarginInternal(metrics, fontSize)
        leftPadding = getLeftPaddingInternal(metrics, fontSize)
        rightPadding = getRightPaddingInternal(metrics, fontSize)
        firstLineIndent = getFirstLineIndentInternal(metrics, fontSize)
    }

    final override fun getFontEntries(): List<FontEntry> {
        if (isNotCached) {
            initCache()
        }
        return fontEntries!!
    }

    protected abstract fun getFontEntriesInternal(): List<FontEntry>

    final override fun getFontSize(metrics: ZLTextMetrics): Int {
        if (metrics != this.metrics) {
            initMetricsCache(metrics)
        }
        return fontSize
    }

    protected abstract fun getFontSizeInternal(metrics: ZLTextMetrics): Int

    final override fun getSpaceBefore(metrics: ZLTextMetrics): Int {
        if (metrics != this.metrics) {
            initMetricsCache(metrics)
        }
        return spaceBefore
    }

    protected abstract fun getSpaceBeforeInternal(metrics: ZLTextMetrics, fontSize: Int): Int

    final override fun getSpaceAfter(metrics: ZLTextMetrics): Int {
        if (metrics != this.metrics) {
            initMetricsCache(metrics)
        }
        return spaceAfter
    }

    protected abstract fun getSpaceAfterInternal(metrics: ZLTextMetrics, fontSize: Int): Int

    final override fun isItalic(): Boolean {
        if (isNotCached) {
            initCache()
        }
        return isItalic
    }

    protected abstract fun isItalicInternal(): Boolean

    final override fun isBold(): Boolean {
        if (isNotCached) {
            initCache()
        }
        return isBold
    }

    protected abstract fun isBoldInternal(): Boolean

    final override fun isUnderline(): Boolean {
        if (isNotCached) {
            initCache()
        }
        return isUnderline
    }

    protected abstract fun isUnderlineInternal(): Boolean

    final override fun isStrikeThrough(): Boolean {
        if (isNotCached) {
            initCache()
        }
        return isStrikeThrough
    }

    protected abstract fun isStrikeThroughInternal(): Boolean

    final override fun getVerticalAlign(metrics: ZLTextMetrics): Int {
        if (metrics != this.metrics) {
            initMetricsCache(metrics)
        }
        return verticalAlign
    }

    protected abstract fun getVerticalAlignInternal(metrics: ZLTextMetrics, fontSize: Int): Int

    override fun isVerticallyAligned(): Boolean {
        if (isVerticallyAligned == null) {
            isVerticallyAligned = parent.isVerticallyAligned() || isVerticallyAlignedInternal()
        }
        return isVerticallyAligned!!
    }

    protected abstract fun isVerticallyAlignedInternal(): Boolean

    final override fun getLeftMargin(metrics: ZLTextMetrics): Int {
        if (metrics != this.metrics) {
            initMetricsCache(metrics)
        }
        return leftMargin
    }

    protected abstract fun getLeftMarginInternal(metrics: ZLTextMetrics, fontSize: Int): Int

    final override fun getRightMargin(metrics: ZLTextMetrics): Int {
        if (metrics != this.metrics) {
            initMetricsCache(metrics)
        }
        return rightMargin
    }

    protected abstract fun getRightMarginInternal(metrics: ZLTextMetrics, fontSize: Int): Int

    final override fun getLeftPadding(metrics: ZLTextMetrics): Int {
        if (metrics != this.metrics) {
            initMetricsCache(metrics)
        }
        return leftPadding
    }

    protected abstract fun getLeftPaddingInternal(metrics: ZLTextMetrics, fontSize: Int): Int

    final override fun getRightPadding(metrics: ZLTextMetrics): Int {
        if (metrics != this.metrics) {
            initMetricsCache(metrics)
        }
        return rightPadding
    }

    protected abstract fun getRightPaddingInternal(metrics: ZLTextMetrics, fontSize: Int): Int

    final override fun getFirstLineIndent(metrics: ZLTextMetrics): Int {
        if (metrics != this.metrics) {
            initMetricsCache(metrics)
        }
        return firstLineIndent
    }

    protected abstract fun getFirstLineIndentInternal(metrics: ZLTextMetrics, fontSize: Int): Int

    final override fun getLineSpacePercent(): Int {
        if (isNotCached) {
            initCache()
        }
        return lineSpacePercent
    }

    protected abstract fun getLineSpacePercentInternal(): Int
}
