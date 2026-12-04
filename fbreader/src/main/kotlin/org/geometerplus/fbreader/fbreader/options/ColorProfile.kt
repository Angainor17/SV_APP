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

import org.geometerplus.zlibrary.core.options.ZLColorOption
import org.geometerplus.zlibrary.core.options.ZLEnumOption
import org.geometerplus.zlibrary.core.options.ZLIntegerOption
import org.geometerplus.zlibrary.core.options.ZLStringOption
import org.geometerplus.zlibrary.core.util.ZLColor
import org.geometerplus.zlibrary.core.view.ZLPaintContext
import java.util.ArrayList
import java.util.Collections
import java.util.HashMap

class ColorProfile private constructor(name: String) {
    val name: String = name

    val wallpaperOption: ZLStringOption

    val fillModeOption: ZLEnumOption<ZLPaintContext.FillMode>

    val backgroundOption: ZLColorOption

    val selectionBackgroundOption: ZLColorOption

    val selectionForegroundOption: ZLColorOption

    val highlightingForegroundOption: ZLColorOption

    val highlightingBackgroundOption: ZLColorOption

    val regularTextOption: ZLColorOption

    val hyperlinkTextOption: ZLColorOption

    val visitedHyperlinkTextOption: ZLColorOption

    val footerFillOption: ZLColorOption

    val footerNgBackgroundOption: ZLColorOption

    val footerNgForegroundOption: ZLColorOption

    val footerNgForegroundUnreadOption: ZLColorOption

    init {
        if (NIGHT == name) {
            wallpaperOption = ZLStringOption("Colors", "$name:Wallpaper", "")
            fillModeOption = ZLEnumOption("Colors", "$name:FillMode", ZLPaintContext.FillMode.tile)
            backgroundOption = createOption(name, "Background", 0, 0, 0)
            selectionBackgroundOption = createOption(name, "SelectionBackground", 82, 131, 194)
            selectionForegroundOption = createNullOption(name, "SelectionForeground")
            highlightingBackgroundOption = createOption(name, "Highlighting", 96, 96, 128)
            highlightingForegroundOption = createNullOption(name, "HighlightingForeground")
            regularTextOption = createOption(name, "Text", 192, 192, 192)
            hyperlinkTextOption = createOption(name, "Hyperlink", 60, 142, 224)
            visitedHyperlinkTextOption = createOption(name, "VisitedHyperlink", 200, 139, 255)
            footerFillOption = createOption(name, "FooterFillOption", 85, 85, 85)
            footerNgBackgroundOption = createOption(name, "FooterNGBackgroundOption", 68, 68, 68)
            footerNgForegroundOption = createOption(name, "FooterNGForegroundOption", 187, 187, 187)
            footerNgForegroundUnreadOption =
                createOption(name, "FooterNGForegroundUnreadOption", 119, 119, 119)
        } else {
            wallpaperOption = ZLStringOption("Colors", "$name:Wallpaper", "wallpapers/sepia.jpg")
            fillModeOption = ZLEnumOption("Colors", "$name:FillMode", ZLPaintContext.FillMode.tile)
            backgroundOption = createOption(name, "Background", 255, 255, 255)
            selectionBackgroundOption = createOption(name, "SelectionBackground", 82, 131, 194)
            selectionForegroundOption = createNullOption(name, "SelectionForeground")
            highlightingBackgroundOption = createOption(name, "Highlighting", 255, 192, 128)
            highlightingForegroundOption = createNullOption(name, "HighlightingForeground")
            regularTextOption = createOption(name, "Text", 0, 0, 0)
            hyperlinkTextOption = createOption(name, "Hyperlink", 60, 139, 255)
            visitedHyperlinkTextOption = createOption(name, "VisitedHyperlink", 200, 139, 255)
            footerFillOption = createOption(name, "FooterFillOption", 170, 170, 170)
            footerNgBackgroundOption = createOption(name, "FooterNGBackgroundOption", 68, 68, 68)
            footerNgForegroundOption = createOption(name, "FooterNGForegroundOption", 187, 187, 187)
            footerNgForegroundUnreadOption =
                createOption(name, "FooterNGForegroundUnreadOption", 119, 119, 119)
        }
    }

    companion object {
        const val DAY = "defaultLight"
        const val NIGHT = "defaultDark"

        private val ourNames = ArrayList<String>()
        private val ourProfiles = HashMap<String, ColorProfile>()

        fun names(): List<String> {
            if (ourNames.isEmpty()) {
                val size = ZLIntegerOption("Colors", "NumberOfSchemes", 0).getValue()
                if (size == 0) {
                    ourNames.add(DAY)
                    ourNames.add(NIGHT)
                } else {
                    for (i in 0 until size) {
                        ourNames.add(ZLStringOption("Colors", "Scheme$i", "").getValue())
                    }
                }
            }
            return Collections.unmodifiableList(ourNames)
        }

        fun get(name: String): ColorProfile {
            var profile = ourProfiles[name]
            if (profile == null) {
                profile = ColorProfile(name)
                ourProfiles[name] = profile
            }
            return profile
        }

        private fun createOption(profileName: String, optionName: String, r: Int, g: Int, b: Int): ZLColorOption =
            ZLColorOption("Colors", "$profileName:$optionName", ZLColor(r, g, b))

        private fun createNullOption(profileName: String, optionName: String): ZLColorOption =
            ZLColorOption("Colors", "$profileName:$optionName", null)
    }
}
