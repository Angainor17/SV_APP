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

package org.geometerplus.zlibrary.ui.android.view.animation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import org.geometerplus.zlibrary.core.view.ZLViewEnums
import org.geometerplus.zlibrary.ui.android.view.ViewUtil

class NoneAnimationProvider(bitmapManager: BitmapManager) : AnimationProvider(bitmapManager) {
    private val paint = Paint()

    override fun drawInternal(canvas: Canvas) {
        drawBitmapFrom(canvas, 0, 0, paint)
    }

    override fun doStep() {
        if (getMode().Auto) {
            terminate()
        }
    }

    override fun setupAnimatedScrollingStart(x: Int?, y: Int?) {
        if (direction!!.IsHorizontal) {
            startX = if (scrollSpeed < 0f) width else 0
            endX = width - startX
            endY = 0
            startY = 0
        } else {
            endX = 0
            startX = 0
            startY = if (scrollSpeed < 0f) height else 0
            endY = height - startY
        }
    }

    override fun startAnimatedScrollingInternal(speed: Int) {
    }

    override fun getPageToScrollTo(x: Int, y: Int): ZLViewEnums.PageIndex {
        val direction = this.direction ?: return ZLViewEnums.PageIndex.current

        return when (direction) {
            ZLViewEnums.Direction.rightToLeft ->
                if (startX < x) ZLViewEnums.PageIndex.previous else ZLViewEnums.PageIndex.next
            ZLViewEnums.Direction.leftToRight ->
                if (startX < x) ZLViewEnums.PageIndex.next else ZLViewEnums.PageIndex.previous
            ZLViewEnums.Direction.up ->
                if (startY < y) ZLViewEnums.PageIndex.previous else ZLViewEnums.PageIndex.next
            ZLViewEnums.Direction.down ->
                if (startY < y) ZLViewEnums.PageIndex.next else ZLViewEnums.PageIndex.previous
        }
    }

    override fun drawFooterBitmapInternal(canvas: Canvas, footerBitmap: Bitmap, voffset: Int) {
        canvas.drawBitmap(footerBitmap, 0f, voffset.toFloat(), paint)
    }

    override fun setFilter() {
        ViewUtil.setColorLevel(paint, colorLevel)
    }
}
