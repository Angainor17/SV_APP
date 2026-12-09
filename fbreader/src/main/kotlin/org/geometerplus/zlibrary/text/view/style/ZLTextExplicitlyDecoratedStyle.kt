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

import org.fbreader.util.Boolean3
import org.geometerplus.zlibrary.core.fonts.FontEntry
import org.geometerplus.zlibrary.text.model.ZLTextCSSStyleEntry
import org.geometerplus.zlibrary.text.model.ZLTextMetrics
import org.geometerplus.zlibrary.text.model.ZLTextStyleEntry
import org.geometerplus.zlibrary.text.model.ZLTextStyleEntry.Feature
import org.geometerplus.zlibrary.text.model.ZLTextStyleEntry.FontModifier
import org.geometerplus.zlibrary.text.view.ZLTextStyle
import java.util.ArrayList

class ZLTextExplicitlyDecoratedStyle(
    parent: ZLTextStyle,
    private val entry: ZLTextStyleEntry,
) : ZLTextDecoratedStyle(parent, parent.Hyperlink), Feature, FontModifier {

    private var treeParent: ZLTextStyle? = null

    override fun getFontEntriesInternal(): List<FontEntry> {
        val parentEntries = parent.getFontEntries()
        if (entry is ZLTextCSSStyleEntry && !baseStyle.useCssFontFamilyOption.getValue()) {
            return parentEntries
        }

        if (!entry.isFeatureSupported(Feature.FONT_FAMILY)) {
            return parentEntries
        }

        val entries = entry.getFontEntries()!!
        val lSize = entries.size
        if (lSize == 0) {
            return parentEntries
        }

        val pSize = parentEntries.size
        if (pSize > lSize && entries == parentEntries.subList(0, lSize)) {
            return parentEntries
        }

        val allEntries = ArrayList<FontEntry>(pSize + lSize)
        allEntries.addAll(entries)
        allEntries.addAll(parentEntries)
        return allEntries
    }

    private fun computeTreeParent(): ZLTextStyle {
        if (entry.depth.toInt() == 0) {
            return parent.parent
        }
        var count = 0
        var p = parent
        while (p !== p.parent) {
            if (p is ZLTextExplicitlyDecoratedStyle) {
                if (p.entry.depth != entry.depth) {
                    return p
                }
            } else {
                if (++count > 1) {
                    return p
                }
            }
            p = p.parent
        }
        return p
    }

    private fun getTreeParent(): ZLTextStyle {
        val cached = treeParent
        if (cached != null) {
            return cached
        }
        val computed = computeTreeParent()
        treeParent = computed
        return computed
    }

    override fun getFontSizeInternal(metrics: ZLTextMetrics): Int {
        if (entry is ZLTextCSSStyleEntry && !baseStyle.useCssFontSizeOption.getValue()) {
            return parent.getFontSize(metrics)
        }

        val baseFontSize = getTreeParent().getFontSize(metrics)
        if (entry.isFeatureSupported(Feature.FONT_STYLE_MODIFIER)) {
            if (entry.getFontModifier(FontModifier.FONT_MODIFIER_INHERIT) == Boolean3.TRUE) {
                return baseFontSize
            }
            if (entry.getFontModifier(FontModifier.FONT_MODIFIER_LARGER) == Boolean3.TRUE) {
                return baseFontSize * 120 / 100
            }
            if (entry.getFontModifier(FontModifier.FONT_MODIFIER_SMALLER) == Boolean3.TRUE) {
                return baseFontSize * 100 / 120
            }
        }
        if (entry.isFeatureSupported(Feature.LENGTH_FONT_SIZE)) {
            return entry.getLength(Feature.LENGTH_FONT_SIZE, metrics, baseFontSize)
        }
        return parent.getFontSize(metrics)
    }

    override fun isBoldInternal(): Boolean =
        when (entry.getFontModifier(FontModifier.FONT_MODIFIER_BOLD)) {
            Boolean3.TRUE -> true
            Boolean3.FALSE -> false
            else -> parent.isBold()
        }

    override fun isItalicInternal(): Boolean =
        when (entry.getFontModifier(FontModifier.FONT_MODIFIER_ITALIC)) {
            Boolean3.TRUE -> true
            Boolean3.FALSE -> false
            else -> parent.isItalic()
        }

    override fun isUnderlineInternal(): Boolean =
        when (entry.getFontModifier(FontModifier.FONT_MODIFIER_UNDERLINED)) {
            Boolean3.TRUE -> true
            Boolean3.FALSE -> false
            else -> parent.isUnderline()
        }

    override fun isStrikeThroughInternal(): Boolean =
        when (entry.getFontModifier(FontModifier.FONT_MODIFIER_STRIKEDTHROUGH)) {
            Boolean3.TRUE -> true
            Boolean3.FALSE -> false
            else -> parent.isStrikeThrough()
        }

    override fun getLeftMarginInternal(metrics: ZLTextMetrics, fontSize: Int): Int {
        if (entry is ZLTextCSSStyleEntry && !baseStyle.useCssMarginsOption.getValue()) {
            return parent.getLeftMargin(metrics)
        }

        if (!entry.isFeatureSupported(Feature.LENGTH_MARGIN_LEFT)) {
            return parent.getLeftMargin(metrics)
        }
        return getTreeParent().getLeftMargin(metrics) + entry.getLength(Feature.LENGTH_MARGIN_LEFT, metrics, fontSize)
    }

    override fun getRightMarginInternal(metrics: ZLTextMetrics, fontSize: Int): Int {
        if (entry is ZLTextCSSStyleEntry && !baseStyle.useCssMarginsOption.getValue()) {
            return parent.getRightMargin(metrics)
        }

        if (!entry.isFeatureSupported(Feature.LENGTH_MARGIN_RIGHT)) {
            return parent.getRightMargin(metrics)
        }
        return getTreeParent().getRightMargin(metrics) + entry.getLength(Feature.LENGTH_MARGIN_RIGHT, metrics, fontSize)
    }

    override fun getLeftPaddingInternal(metrics: ZLTextMetrics, fontSize: Int): Int {
        if (entry is ZLTextCSSStyleEntry && !baseStyle.useCssMarginsOption.getValue()) {
            return parent.getLeftPadding(metrics)
        }

        if (!entry.isFeatureSupported(Feature.LENGTH_PADDING_LEFT)) {
            return parent.getLeftPadding(metrics)
        }
        return getTreeParent().getLeftPadding(metrics) + entry.getLength(Feature.LENGTH_PADDING_LEFT, metrics, fontSize)
    }

    override fun getRightPaddingInternal(metrics: ZLTextMetrics, fontSize: Int): Int {
        if (entry is ZLTextCSSStyleEntry && !baseStyle.useCssMarginsOption.getValue()) {
            return parent.getRightPadding(metrics)
        }

        if (!entry.isFeatureSupported(Feature.LENGTH_PADDING_RIGHT)) {
            return parent.getRightPadding(metrics)
        }
        return getTreeParent().getRightPadding(metrics) + entry.getLength(Feature.LENGTH_PADDING_RIGHT, metrics, fontSize)
    }

    override fun getFirstLineIndentInternal(metrics: ZLTextMetrics, fontSize: Int): Int {
        if (entry is ZLTextCSSStyleEntry && !baseStyle.useCssMarginsOption.getValue()) {
            return parent.getFirstLineIndent(metrics)
        }

        if (!entry.isFeatureSupported(Feature.LENGTH_FIRST_LINE_INDENT)) {
            return parent.getFirstLineIndent(metrics)
        }
        return entry.getLength(Feature.LENGTH_FIRST_LINE_INDENT, metrics, fontSize)
    }

    override fun getLineSpacePercentInternal(): Int =
        parent.getLineSpacePercent()

    override fun getVerticalAlignInternal(metrics: ZLTextMetrics, fontSize: Int): Int {
        if (entry.isFeatureSupported(Feature.LENGTH_VERTICAL_ALIGN)) {
            return entry.getLength(Feature.LENGTH_VERTICAL_ALIGN, metrics, fontSize)
        } else if (entry.isFeatureSupported(Feature.NON_LENGTH_VERTICAL_ALIGN)) {
            return when (entry.getVerticalAlignCode().toInt()) {
                0 -> ZLTextStyleEntry.compute(
                    ZLTextStyleEntry.Length((-50).toShort(), ZLTextStyleEntry.SizeUnit.EM_100),
                    metrics, fontSize, Feature.LENGTH_VERTICAL_ALIGN,
                )
                1 -> ZLTextStyleEntry.compute(
                    ZLTextStyleEntry.Length(50.toShort(), ZLTextStyleEntry.SizeUnit.EM_100),
                    metrics, fontSize, Feature.LENGTH_VERTICAL_ALIGN,
                )
                else -> parent.getVerticalAlign(metrics)
            }
        } else {
            return parent.getVerticalAlign(metrics)
        }
    }

    override fun isVerticallyAlignedInternal(): Boolean {
        if (entry.isFeatureSupported(Feature.LENGTH_VERTICAL_ALIGN)) {
            return entry.hasNonZeroLength(Feature.LENGTH_VERTICAL_ALIGN)
        } else if (entry.isFeatureSupported(Feature.NON_LENGTH_VERTICAL_ALIGN)) {
            return when (entry.getVerticalAlignCode().toInt()) {
                0, 1 -> true
                else -> false
            }
        } else {
            return false
        }
    }

    override fun getSpaceBeforeInternal(metrics: ZLTextMetrics, fontSize: Int): Int {
        if (entry is ZLTextCSSStyleEntry && !baseStyle.useCssMarginsOption.getValue()) {
            return parent.getSpaceBefore(metrics)
        }

        if (!entry.isFeatureSupported(Feature.LENGTH_SPACE_BEFORE)) {
            return parent.getSpaceBefore(metrics)
        }
        return entry.getLength(Feature.LENGTH_SPACE_BEFORE, metrics, fontSize)
    }

    override fun getSpaceAfterInternal(metrics: ZLTextMetrics, fontSize: Int): Int {
        if (entry is ZLTextCSSStyleEntry && !baseStyle.useCssMarginsOption.getValue()) {
            return parent.getSpaceAfter(metrics)
        }

        if (!entry.isFeatureSupported(Feature.LENGTH_SPACE_AFTER)) {
            return parent.getSpaceAfter(metrics)
        }
        return entry.getLength(Feature.LENGTH_SPACE_AFTER, metrics, fontSize)
    }

    override fun getAlignment(): Byte =
        if (entry is ZLTextCSSStyleEntry && !baseStyle.useCssTextAlignmentOption.getValue()) {
            parent.getAlignment()
        } else {
            if (entry.isFeatureSupported(Feature.ALIGNMENT_TYPE)) entry.getAlignmentType() else parent.getAlignment()
        }

    override fun allowHyphenations(): Boolean =
        parent.allowHyphenations()
}
