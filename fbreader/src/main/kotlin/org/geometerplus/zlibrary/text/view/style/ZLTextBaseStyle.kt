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
import org.geometerplus.zlibrary.core.library.ZLibrary
import org.geometerplus.zlibrary.core.options.ZLBooleanOption
import org.geometerplus.zlibrary.core.options.ZLIntegerRangeOption
import org.geometerplus.zlibrary.core.options.ZLStringOption
import org.geometerplus.zlibrary.text.model.ZLTextAlignmentType
import org.geometerplus.zlibrary.text.model.ZLTextMetrics
import org.geometerplus.zlibrary.text.view.ZLTextHyperlink
import org.geometerplus.zlibrary.text.view.ZLTextStyle

class ZLTextBaseStyle(prefix: String, fontFamily: String, fontSize: Int) :
    ZLTextStyle(null, ZLTextHyperlink.NO_LINK) {

    val useCssTextAlignmentOption =
        ZLBooleanOption("Style", "css:textAlignment", true)

    val useCssMarginsOption =
        ZLBooleanOption("Style", "css:margins", true)

    val useCssFontSizeOption =
        ZLBooleanOption("Style", "css:fontSize", true)

    val useCssFontFamilyOption =
        ZLBooleanOption("Style", "css:fontFamily", true)

    val autoHyphenationOption =
        ZLBooleanOption(OPTIONS, "AutoHyphenation", true)

    val boldOption: ZLBooleanOption

    val italicOption: ZLBooleanOption

    val underlineOption: ZLBooleanOption

    val strikeThroughOption: ZLBooleanOption

    val alignmentOption: ZLIntegerRangeOption

    val lineSpaceOption: ZLIntegerRangeOption

    val fontFamilyOption: ZLStringOption

    val fontSizeOption: ZLIntegerRangeOption

    private var myFontFamily: String? = null
    private var myFontEntries: List<FontEntry>? = null

    init {
        fontFamilyOption = ZLStringOption(GROUP, "$prefix:fontFamily", fontFamily)
        val scaledFontSize = fontSize * ZLibrary.Instance().getDisplayDPI() / 160
        fontSizeOption = ZLIntegerRangeOption(
            GROUP, "$prefix:fontSize", 5, maxOf(144, scaledFontSize * 2), scaledFontSize,
        )
        boldOption = ZLBooleanOption(GROUP, "$prefix:bold", false)
        italicOption = ZLBooleanOption(GROUP, "$prefix:italic", false)
        underlineOption = ZLBooleanOption(GROUP, "$prefix:underline", false)
        strikeThroughOption = ZLBooleanOption(GROUP, "$prefix:strikeThrough", false)
        alignmentOption = ZLIntegerRangeOption(
            GROUP, "$prefix:alignment", 1, 4, ZLTextAlignmentType.ALIGN_JUSTIFY.toInt(),
        )
        lineSpaceOption = ZLIntegerRangeOption(GROUP, "$prefix:lineSpacing", 5, 20, 12)
    }

    override fun getFontEntries(): List<FontEntry> {
        val family = fontFamilyOption.getValue()
        if (myFontEntries == null || family != myFontFamily) {
            myFontEntries = listOf(FontEntry.systemEntry(family))
        }
        return myFontEntries!!
    }

    fun getFontSize(): Int = fontSizeOption.getValue()

    override fun getFontSize(metrics: ZLTextMetrics): Int = getFontSize()

    override fun isBold(): Boolean = boldOption.getValue()

    override fun isItalic(): Boolean = italicOption.getValue()

    override fun isUnderline(): Boolean = underlineOption.getValue()

    override fun isStrikeThrough(): Boolean = strikeThroughOption.getValue()

    override fun getLeftMargin(metrics: ZLTextMetrics): Int = 0

    override fun getRightMargin(metrics: ZLTextMetrics): Int = 0

    override fun getLeftPadding(metrics: ZLTextMetrics): Int = 0

    override fun getRightPadding(metrics: ZLTextMetrics): Int = 0

    override fun getFirstLineIndent(metrics: ZLTextMetrics): Int = 0

    override fun getLineSpacePercent(): Int = lineSpaceOption.getValue() * 10

    override fun getVerticalAlign(metrics: ZLTextMetrics): Int = 0

    override fun isVerticallyAligned(): Boolean = false

    override fun getSpaceBefore(metrics: ZLTextMetrics): Int = 0

    override fun getSpaceAfter(metrics: ZLTextMetrics): Int = 0

    override fun getAlignment(): Byte = alignmentOption.getValue().toByte()

    override fun allowHyphenations(): Boolean = true

    companion object {
        private const val GROUP = "Style"
        private const val OPTIONS = "Options"
    }
}
