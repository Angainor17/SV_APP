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

package org.geometerplus.fbreader.fbreader.options

import org.geometerplus.fbreader.fbreader.FBView
import org.geometerplus.zlibrary.core.library.ZLibrary
import org.geometerplus.zlibrary.core.options.ZLBooleanOption
import org.geometerplus.zlibrary.core.options.ZLIntegerRangeOption
import org.geometerplus.zlibrary.core.options.ZLStringOption
import org.geometerplus.zlibrary.text.view.style.ZLTextStyleCollection

class ViewOptions {
    val twoColumnView: ZLBooleanOption

    val leftMargin: ZLIntegerRangeOption

    val rightMargin: ZLIntegerRangeOption

    val topMargin: ZLIntegerRangeOption

    val bottomMargin: ZLIntegerRangeOption

    val spaceBetweenColumns: ZLIntegerRangeOption

    val footerHeight: ZLIntegerRangeOption

    val colorProfileName: ZLStringOption

    val scrollbarType: ZLIntegerRangeOption

    private var cachedColorProfile: ColorProfile? = null
    private var cachedTextStyleCollection: ZLTextStyleCollection? = null
    private var cachedFooterOptions: FooterOptions? = null

    init {
        val zlibrary = ZLibrary.Instance()

        val dpi = zlibrary.getDisplayDPI()
        val x = zlibrary.getWidthInPixels()
        val y = zlibrary.getHeightInPixels()
        val horMargin = minOf(dpi / 5, minOf(x, y) / 30)

        twoColumnView =
            ZLBooleanOption("Options", "TwoColumnView", x * x + y * y >= 42 * dpi * dpi)
        leftMargin =
            ZLIntegerRangeOption("Options", "LeftMargin", 0, 100, horMargin)
        rightMargin =
            ZLIntegerRangeOption("Options", "RightMargin", 0, 100, horMargin)
        topMargin =
            ZLIntegerRangeOption("Options", "TopMargin", 0, 100, 0)
        bottomMargin =
            ZLIntegerRangeOption("Options", "BottomMargin", 0, 100, 4)
        spaceBetweenColumns =
            ZLIntegerRangeOption("Options", "SpaceBetweenColumns", 0, 300, 3 * horMargin)
        scrollbarType =
            ZLIntegerRangeOption("Options", "ScrollbarType", 0, 4, FBView.SCROLLBAR_SHOW_AS_FOOTER)
        footerHeight =
            ZLIntegerRangeOption("Options", "FooterHeight", 8, dpi / 8, dpi / 20)
        colorProfileName =
            ZLStringOption("Options", "ColorProfile", ColorProfile.DAY)
        colorProfileName.specialName = "colorProfile"
    }

    val colorProfile: ColorProfile
        get() {
            val name = colorProfileName.getValue()
            var profile = cachedColorProfile
            if (profile == null || name != profile.name) {
                profile = ColorProfile.get(name)
                cachedColorProfile = profile
            }
            return profile
        }

    val textStyleCollection: ZLTextStyleCollection
        get() {
            var collection = cachedTextStyleCollection
            if (collection == null) {
                collection = ZLTextStyleCollection("Base")
                cachedTextStyleCollection = collection
            }
            return collection
        }

    val footerOptions: FooterOptions
        get() {
            var options = cachedFooterOptions
            if (options == null) {
                options = FooterOptions()
                cachedFooterOptions = options
            }
            return options
        }
}
