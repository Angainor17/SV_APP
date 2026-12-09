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
import org.geometerplus.zlibrary.core.library.ZLibrary
import org.geometerplus.zlibrary.core.view.ZLViewEnums
import java.util.LinkedList
import kotlin.math.abs
import kotlin.math.sqrt

abstract class AnimationProvider protected constructor(
    private val bitmapManager: BitmapManager,
) {
    private val drawInfos = LinkedList<DrawInfo>()
    protected var startX: Int = 0
    protected var startY: Int = 0
    protected var endX: Int = 0
    protected var endY: Int = 0
    protected var direction: ZLViewEnums.Direction? = null
    protected var scrollSpeed: Float = 0f
    protected var width: Int = 0
    protected var height: Int = 0
    protected var colorLevel: Int? = null
    private var mode: Mode = Mode.NoScrolling

    fun getMode(): Mode = mode

    fun terminate() {
        mode = Mode.NoScrolling
        scrollSpeed = 0f
        drawInfos.clear()
    }

    fun startManualScrolling(x: Int, y: Int) {
        if (!mode.Auto) {
            mode = Mode.PreManualScrolling
            endX = x
            startX = x
            endY = y
            startY = y
        }
    }

    private fun detectManualMode(): Mode {
        val dX = abs(startX - endX)
        val dY = abs(startY - endY)
        val direction = this.direction!!
        if (direction.IsHorizontal) {
            if (dY > ZLibrary.Instance().getDisplayDPI() / 2 && dY > dX) {
                return Mode.NoScrolling
            } else if (dX > ZLibrary.Instance().getDisplayDPI() / 10) {
                return Mode.ManualScrolling
            }
        } else {
            if (dX > ZLibrary.Instance().getDisplayDPI() / 2 && dX > dY) {
                return Mode.NoScrolling
            } else if (dY > ZLibrary.Instance().getDisplayDPI() / 10) {
                return Mode.ManualScrolling
            }
        }
        return Mode.PreManualScrolling
    }

    fun scrollTo(x: Int, y: Int) {
        when (mode) {
            Mode.ManualScrolling -> {
                endX = x
                endY = y
            }
            Mode.PreManualScrolling -> {
                endX = x
                endY = y
                mode = detectManualMode()
            }
            else -> {
            }
        }
    }

    fun startAnimatedScrolling(x: Int, y: Int, speed: Int) {
        if (mode != Mode.ManualScrolling) {
            return
        }

        if (getPageToScrollTo(x, y) == ZLViewEnums.PageIndex.current) {
            return
        }

        val direction = this.direction!!
        val dpi = ZLibrary.Instance().getDisplayDPI()
        val diff = if (direction.IsHorizontal) x - startX else y - startY
        val minDiff = if (direction.IsHorizontal) {
            if (width > height) width / 4 else width / 3
        } else {
            if (height > width) height / 4 else height / 3
        }
        var forward = abs(diff) > minOf(minDiff, dpi / 2)

        mode = if (forward) Mode.AnimatedScrollingForward else Mode.AnimatedScrollingBackward

        var velocity = 15f
        if (drawInfos.size > 1) {
            var duration = 0
            for (info in drawInfos) {
                duration += info.duration
            }
            duration /= drawInfos.size
            val time = System.currentTimeMillis()
            drawInfos.add(DrawInfo(x, y, time, time + duration))
            velocity = 0f
            for (i in 1 until drawInfos.size) {
                val info0 = drawInfos[i - 1]
                val info1 = drawInfos[i]
                val dX = (info0.x - info1.x).toFloat()
                val dY = (info0.y - info1.y).toFloat()
                velocity += (sqrt((dX * dX + dY * dY).toDouble()) / maxOf(1L, info1.start - info0.start)).toFloat()
            }
            velocity /= drawInfos.size - 1
            velocity *= duration
            velocity = minOf(100f, maxOf(15f, velocity))
        }
        drawInfos.clear()

        if (getPageToScrollTo() == ZLViewEnums.PageIndex.previous) {
            forward = !forward
        }

        scrollSpeed = when (direction) {
            ZLViewEnums.Direction.up,
            ZLViewEnums.Direction.rightToLeft,
            -> if (forward) -velocity else velocity

            ZLViewEnums.Direction.leftToRight,
            ZLViewEnums.Direction.down,
            -> if (forward) velocity else -velocity
        }

        startAnimatedScrollingInternal(speed)
    }

    fun startAnimatedScrolling(pageIndex: ZLViewEnums.PageIndex, x: Int?, y: Int?, speed: Int) {
        if (mode.Auto) {
            return
        }

        terminate()
        mode = Mode.AnimatedScrollingForward

        scrollSpeed = when (direction!!) {
            ZLViewEnums.Direction.up,
            ZLViewEnums.Direction.rightToLeft,
            -> if (pageIndex == ZLViewEnums.PageIndex.next) -15f else 15f

            ZLViewEnums.Direction.leftToRight,
            ZLViewEnums.Direction.down,
            -> if (pageIndex == ZLViewEnums.PageIndex.next) 15f else -15f
        }
        setupAnimatedScrollingStart(x, y)
        startAnimatedScrollingInternal(speed)
    }

    protected abstract fun startAnimatedScrollingInternal(speed: Int)

    protected abstract fun setupAnimatedScrollingStart(x: Int?, y: Int?)

    fun inProgress(): Boolean {
        return when (mode) {
            Mode.NoScrolling,
            Mode.PreManualScrolling,
            -> false

            else -> true
        }
    }

    protected fun getScrollingShift(): Int =
        if (direction!!.IsHorizontal) endX - startX else endY - startY

    fun setup(direction: ZLViewEnums.Direction, width: Int, height: Int, colorLevel: Int?) {
        this.direction = direction
        this.width = width
        this.height = height
        this.colorLevel = colorLevel
    }

    abstract fun doStep()

    fun getScrolledPercent(): Int {
        val full = if (direction!!.IsHorizontal) width else height
        val shift = abs(getScrollingShift())
        return 100 * shift / full
    }

    fun draw(canvas: Canvas) {
        val start = System.currentTimeMillis()
        setFilter()
        drawInternal(canvas)
        drawInfos.add(DrawInfo(endX, endY, start, System.currentTimeMillis()))
        if (drawInfos.size > 3) {
            drawInfos.removeAt(0)
        }
    }

    fun drawFooterBitmap(canvas: Canvas, footerBitmap: Bitmap, voffset: Int) {
        setFilter()
        drawFooterBitmapInternal(canvas, footerBitmap, voffset)
    }

    protected abstract fun setFilter()

    protected abstract fun drawInternal(canvas: Canvas)

    protected abstract fun drawFooterBitmapInternal(canvas: Canvas, footerBitmap: Bitmap, voffset: Int)

    abstract fun getPageToScrollTo(x: Int, y: Int): ZLViewEnums.PageIndex

    fun getPageToScrollTo(): ZLViewEnums.PageIndex = getPageToScrollTo(endX, endY)

    protected fun getBitmapFrom(): Bitmap =
        bitmapManager.getBitmap(ZLViewEnums.PageIndex.current)!!

    protected fun getBitmapTo(): Bitmap =
        bitmapManager.getBitmap(getPageToScrollTo())!!

    protected fun drawBitmapFrom(canvas: Canvas, x: Int, y: Int, paint: Paint) {
        bitmapManager.drawBitmap(canvas, x, y, ZLViewEnums.PageIndex.current, paint)
    }

    protected fun drawBitmapTo(canvas: Canvas, x: Int, y: Int, paint: Paint) {
        bitmapManager.drawBitmap(canvas, x, y, getPageToScrollTo(), paint)
    }

    enum class Mode(val Auto: Boolean) {
        NoScrolling(false),
        PreManualScrolling(false),
        ManualScrolling(false),
        AnimatedScrollingForward(true),
        AnimatedScrollingBackward(true),
    }

    private class DrawInfo(x: Int, y: Int, start: Long, finish: Long) {
        val x: Int = x
        val y: Int = y
        val start: Long = start
        val duration: Int = (finish - start).toInt()
    }
}
