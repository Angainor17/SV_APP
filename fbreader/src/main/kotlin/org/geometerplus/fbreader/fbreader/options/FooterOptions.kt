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

import org.geometerplus.zlibrary.core.options.ZLBooleanOption
import org.geometerplus.zlibrary.core.options.ZLEnumOption
import org.geometerplus.zlibrary.core.options.ZLIntegerRangeOption
import org.geometerplus.zlibrary.core.options.ZLStringOption

class FooterOptions {
    val showTocMarks: ZLBooleanOption = ZLBooleanOption("Options", "FooterShowTOCMarks", true)

    val maxTocMarks: ZLIntegerRangeOption =
        ZLIntegerRangeOption("Options", "FooterMaxTOCMarks", 10, 1000, 100)

    val showClock: ZLBooleanOption = ZLBooleanOption("Options", "ShowClockInFooter", true)

    val showBattery: ZLBooleanOption = ZLBooleanOption("Options", "ShowBatteryInFooter", true)

    val showProgress: ZLEnumOption<ProgressDisplayType> =
        ZLEnumOption("Options", "DisplayProgressInFooter", ProgressDisplayType.asPages)

    val font: ZLStringOption = ZLStringOption("Options", "FooterFont", "Droid Sans")

    init {
        val oldShowProgress = ZLBooleanOption("Options", "ShowProgressInFooter", true)
        if (!oldShowProgress.getValue()) {
            oldShowProgress.setValue(true)
            showProgress.setValue(ProgressDisplayType.dontDisplay)
        }
    }

    fun showProgressAsPercentage(): Boolean {
        return when (showProgress.getValue()) {
            ProgressDisplayType.asPercentage,
            ProgressDisplayType.asPagesAndPercentage -> true
            else -> false
        }
    }

    fun showProgressAsPages(): Boolean {
        return when (showProgress.getValue()) {
            ProgressDisplayType.asPages,
            ProgressDisplayType.asPagesAndPercentage -> true
            else -> false
        }
    }

    enum class ProgressDisplayType {
        dontDisplay, asPages, asPercentage, asPagesAndPercentage,
    }
}
