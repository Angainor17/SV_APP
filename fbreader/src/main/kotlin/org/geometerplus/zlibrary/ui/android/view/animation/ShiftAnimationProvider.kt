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
import android.graphics.Color
import android.graphics.Paint
import org.geometerplus.zlibrary.ui.android.view.ViewUtil

class ShiftAnimationProvider(bitmapManager: BitmapManager) : SimpleAnimationProvider(bitmapManager) {
    private val paint = Paint()

    init {
        paint.setColor(Color.rgb(127, 127, 127))
    }

    override fun drawInternal(canvas: Canvas) {
        if (direction!!.IsHorizontal) {
            val dX = endX - startX
            drawBitmapTo(canvas, if (dX > 0) dX - width else dX + width, 0, paint)
            drawBitmapFrom(canvas, dX, 0, paint)
            if (dX > 0 && dX < width) {
                canvas.drawLine(dX.toFloat(), 0f, dX.toFloat(), (height + 1).toFloat(), paint)
            } else if (dX < 0 && dX > -width) {
                canvas.drawLine(
                    (dX + width).toFloat(),
                    0f,
                    (dX + width).toFloat(),
                    (height + 1).toFloat(),
                    paint,
                )
            }
        } else {
            val dY = endY - startY
            drawBitmapTo(canvas, 0, if (dY > 0) dY - height else dY + height, paint)
            drawBitmapFrom(canvas, 0, dY, paint)
            if (dY > 0 && dY < height) {
                canvas.drawLine(0f, dY.toFloat(), (width + 1).toFloat(), dY.toFloat(), paint)
            } else if (dY < 0 && dY > -height) {
                canvas.drawLine(
                    0f,
                    (dY + height).toFloat(),
                    (width + 1).toFloat(),
                    (dY + height).toFloat(),
                    paint,
                )
            }
        }
    }

    override fun drawFooterBitmapInternal(canvas: Canvas, footerBitmap: Bitmap, voffset: Int) {
        canvas.drawBitmap(footerBitmap, 0f, voffset.toFloat(), paint)
        if (direction!!.IsHorizontal) {
            val dX = endX - startX
            if (dX > 0 && dX < width) {
                canvas.drawLine(
                    dX.toFloat(),
                    voffset.toFloat(),
                    dX.toFloat(),
                    (voffset + footerBitmap.height).toFloat(),
                    paint,
                )
            } else if (dX < 0 && dX > -width) {
                canvas.drawLine(
                    (dX + width).toFloat(),
                    voffset.toFloat(),
                    (dX + width).toFloat(),
                    (voffset + footerBitmap.height).toFloat(),
                    paint,
                )
            }
        }
    }

    override fun setFilter() {
        ViewUtil.setColorLevel(paint, colorLevel)
    }
}
