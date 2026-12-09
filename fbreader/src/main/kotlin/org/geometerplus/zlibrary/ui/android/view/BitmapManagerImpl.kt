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

package org.geometerplus.zlibrary.ui.android.view

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import org.geometerplus.zlibrary.core.view.ZLViewEnums
import org.geometerplus.zlibrary.ui.android.view.animation.BitmapManager

class BitmapManagerImpl(private val widget: ZLAndroidWidget) : BitmapManager {

    private val bitmaps = arrayOfNulls<Bitmap>(SIZE)
    private val indexes = arrayOfNulls<ZLViewEnums.PageIndex>(SIZE)
    private var width = 0
    private var height = 0

    fun setSize(w: Int, h: Int) {
        if (width != w || height != h) {
            width = w
            height = h
            for (i in 0 until SIZE) {
                bitmaps[i] = null
                indexes[i] = null
            }
            System.gc()
            System.gc()
            System.gc()
        }
    }

    override fun getBitmap(index: ZLViewEnums.PageIndex): Bitmap {
        for (i in 0 until SIZE) {
            if (index == indexes[i]) {
                return bitmaps[i]!!
            }
        }
        val iIndex = getInternalIndex(index)
        indexes[iIndex] = index
        if (bitmaps[iIndex] == null) {
            try {
                bitmaps[iIndex] = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            } catch (e: OutOfMemoryError) {
                System.gc()
                System.gc()
                bitmaps[iIndex] = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            }
        }
        widget.drawOnBitmap(bitmaps[iIndex]!!, index)
        return bitmaps[iIndex]!!
    }

    override fun drawBitmap(canvas: Canvas, x: Int, y: Int, index: ZLViewEnums.PageIndex, paint: Paint) {
        canvas.drawBitmap(getBitmap(index), x.toFloat(), y.toFloat(), paint)
    }

    private fun getInternalIndex(index: ZLViewEnums.PageIndex): Int {
        for (i in 0 until SIZE) {
            if (indexes[i] == null) {
                return i
            }
        }
        for (i in 0 until SIZE) {
            if (indexes[i] != ZLViewEnums.PageIndex.current) {
                return i
            }
        }
        throw IllegalStateException("No bitmap slot available: all $SIZE indexes are current")
    }

    fun reset() {
        for (i in 0 until SIZE) {
            indexes[i] = null
        }
    }

    fun shift(forward: Boolean) {
        for (i in 0 until SIZE) {
            if (indexes[i] == null) {
                continue
            }
            indexes[i] = if (forward) indexes[i]!!.getPrevious() else indexes[i]!!.getNext()
        }
    }

    companion object {
        private const val SIZE = 2
    }
}
