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
import android.graphics.Path
import org.geometerplus.zlibrary.core.util.BitmapUtil
import org.geometerplus.zlibrary.core.view.ZLViewEnums
import org.geometerplus.zlibrary.ui.android.util.ZLAndroidColorUtil
import org.geometerplus.zlibrary.ui.android.view.ViewUtil
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

class CurlAnimationProvider(bitmapManager: BitmapManager) : AnimationProvider(bitmapManager) {
    private val fgPath = Path()
    private val edgePath = Path()
    private val quadPath = Path()
    private val paint = Paint()
    private val backPaint = Paint()
    private val edgePaint = Paint()
    private var speedFactor: Float = 1f
    private var buffer: Bitmap? = null

    @Volatile
    private var useCanvasHack: Boolean = false

    init {
        backPaint.isAntiAlias = true
        backPaint.alpha = 0x40

        edgePaint.isAntiAlias = true
        edgePaint.style = Paint.Style.FILL
        edgePaint.setShadowLayer(15f, 0f, 0f, 0xC0000000.toInt())
    }

    override fun drawInternal(canvas: Canvas) {
        if (useCanvasHack) {
            // This is a hack that disables hardware acceleration
            //   1) for GLES20Canvas we got an UnsupportedOperationException in clipPath
            //   2) View.setLayerType(LAYER_TYPE_SOFTWARE) does not work properly in some cases
            if (buffer == null || buffer!!.width != width || buffer!!.height != height) {
                buffer = BitmapUtil.createBitmap(width, height, getBitmapTo().config!!)
            }
            val softCanvas = Canvas(buffer!!)
            drawInternalNoHack(softCanvas)
            canvas.drawBitmap(buffer!!, 0f, 0f, paint)
        } else {
            try {
                drawInternalNoHack(canvas)
            } catch (e: UnsupportedOperationException) {
                useCanvasHack = true
                drawInternal(canvas)
            }
        }
    }

    private fun drawInternalNoHack(canvas: Canvas) {
        drawBitmapTo(canvas, 0, 0, paint)

        val cornerX = if (startX > width / 2) width else 0
        val cornerY = if (startY > height / 2) height else 0
        val oppositeX = abs(width - cornerX)
        val oppositeY = abs(height - cornerY)
        val x: Int
        val y: Int
        if (direction!!.IsHorizontal) {
            x = endX
            if (getMode().Auto) {
                y = endY
            } else {
                y = if (cornerY == 0) {
                    maxOf(1, minOf(height / 2, endY))
                } else {
                    maxOf(height / 2, minOf(height - 1, endY))
                }
            }
        } else {
            y = endY
            if (getMode().Auto) {
                x = endX
            } else {
                x = if (cornerX == 0) {
                    maxOf(1, minOf(width / 2, endX))
                } else {
                    maxOf(width / 2, minOf(width - 1, endX))
                }
            }
        }
        val dX = maxOf(1, abs(x - cornerX))
        val dY = maxOf(1, abs(y - cornerY))

        val x1 = if (cornerX == 0) {
            (dY * dY / dX + dX) / 2
        } else {
            cornerX - (dY * dY / dX + dX) / 2
        }
        val y1 = if (cornerY == 0) {
            (dX * dX / dY + dY) / 2
        } else {
            cornerY - (dX * dX / dY + dY) / 2
        }

        var sX: Float
        var sY: Float
        run {
            val d1 = (x - x1).toFloat()
            val d2 = (y - cornerY).toFloat()
            sX = (sqrt((d1 * d1 + d2 * d2).toDouble()) / 2).toFloat()
            if (cornerX == 0) {
                sX = -sX
            }
        }
        run {
            val d1 = (x - cornerX).toFloat()
            val d2 = (y - y1).toFloat()
            sY = (sqrt((d1 * d1 + d2 * d2).toDouble()) / 2).toFloat()
            if (cornerY == 0) {
                sY = -sY
            }
        }

        fgPath.rewind()
        fgPath.moveTo(x.toFloat(), y.toFloat())
        fgPath.lineTo(((x + cornerX) / 2).toFloat(), ((y + y1) / 2).toFloat())
        fgPath.quadTo(cornerX.toFloat(), y1.toFloat(), cornerX.toFloat(), y1 - sY)
        if (abs(y1 - sY - cornerY) < height.toFloat()) {
            fgPath.lineTo(cornerX.toFloat(), oppositeY.toFloat())
        }
        fgPath.lineTo(oppositeX.toFloat(), oppositeY.toFloat())
        if (abs(x1 - sX - cornerX) < width.toFloat()) {
            fgPath.lineTo(oppositeX.toFloat(), cornerY.toFloat())
        }
        fgPath.lineTo(x1 - sX, cornerY.toFloat())
        fgPath.quadTo(
            x1.toFloat(),
            cornerY.toFloat(),
            ((x + x1) / 2).toFloat(),
            ((y + cornerY) / 2).toFloat(),
        )

        quadPath.moveTo(x1 - sX, cornerY.toFloat())
        quadPath.quadTo(
            x1.toFloat(),
            cornerY.toFloat(),
            ((x + x1) / 2).toFloat(),
            ((y + cornerY) / 2).toFloat(),
        )
        canvas.drawPath(quadPath, edgePaint)
        quadPath.rewind()
        quadPath.moveTo(((x + cornerX) / 2).toFloat(), ((y + y1) / 2).toFloat())
        quadPath.quadTo(cornerX.toFloat(), y1.toFloat(), cornerX.toFloat(), y1 - sY)
        canvas.drawPath(quadPath, edgePaint)
        quadPath.rewind()

        canvas.save()
        canvas.clipPath(fgPath)
        drawBitmapFrom(canvas, 0, 0, paint)
        canvas.restore()

        edgePaint.setColor(ZLAndroidColorUtil.rgb(ZLAndroidColorUtil.getAverageColor(getBitmapFrom())))

        edgePath.rewind()
        edgePath.moveTo(x.toFloat(), y.toFloat())
        edgePath.lineTo(((x + cornerX) / 2).toFloat(), ((y + y1) / 2).toFloat())
        edgePath.quadTo(
            ((x + 3 * cornerX) / 4).toFloat(),
            ((y + 3 * y1) / 4).toFloat(),
            ((x + 7 * cornerX) / 8).toFloat(),
            (y + 7 * y1 - 2 * sY) / 8,
        )
        edgePath.lineTo(
            (x + 7 * x1 - 2 * sX) / 8,
            ((y + 7 * cornerY) / 8).toFloat(),
        )
        edgePath.quadTo(
            ((x + 3 * x1) / 4).toFloat(),
            ((y + 3 * cornerY) / 4).toFloat(),
            ((x + x1) / 2).toFloat(),
            ((y + cornerY) / 2).toFloat(),
        )

        canvas.drawPath(edgePath, edgePaint)
    }

    override fun getPageToScrollTo(x: Int, y: Int): ZLViewEnums.PageIndex {
        val direction = this.direction ?: return ZLViewEnums.PageIndex.current

        return when (direction) {
            ZLViewEnums.Direction.leftToRight ->
                if (startX < width / 2) ZLViewEnums.PageIndex.next else ZLViewEnums.PageIndex.previous
            ZLViewEnums.Direction.rightToLeft ->
                if (startX < width / 2) ZLViewEnums.PageIndex.previous else ZLViewEnums.PageIndex.next
            ZLViewEnums.Direction.up ->
                if (startY < height / 2) ZLViewEnums.PageIndex.previous else ZLViewEnums.PageIndex.next
            ZLViewEnums.Direction.down ->
                if (startY < height / 2) ZLViewEnums.PageIndex.next else ZLViewEnums.PageIndex.previous
        }
    }

    override fun startAnimatedScrollingInternal(speed: Int) {
        speedFactor = 2.0.pow(0.25 * speed).toFloat()
        scrollSpeed *= 1.5f
        doStep()
    }

    override fun setupAnimatedScrollingStart(x: Int?, y: Int?) {
        var newX = x
        var newY = y
        if (newX == null || newY == null) {
            if (direction!!.IsHorizontal) {
                newX = if (scrollSpeed < 0f) width - 3 else 3
                newY = 1
            } else {
                newX = 1
                newY = if (scrollSpeed < 0f) height - 3 else 3
            }
        } else {
            val cornerX = if (newX > width / 2) width else 0
            val cornerY = if (newY > height / 2) height else 0
            var deltaX = minOf(abs(newX - cornerX), width / 5)
            var deltaY = minOf(abs(newY - cornerY), height / 5)
            if (direction!!.IsHorizontal) {
                deltaY = minOf(deltaY, deltaX / 3)
            } else {
                deltaX = minOf(deltaX, deltaY / 3)
            }
            newX = abs(cornerX - deltaX)
            newY = abs(cornerY - deltaY)
        }
        endX = newX!!
        startX = newX
        endY = newY!!
        startY = newY
    }

    override fun doStep() {
        if (!getMode().Auto) {
            return
        }

        val speed = abs(scrollSpeed).toInt()
        scrollSpeed *= speedFactor

        val cornerX = if (startX > width / 2) width else 0
        val cornerY = if (startY > height / 2) height else 0

        val boundX: Int
        val boundY: Int
        if (getMode() == Mode.AnimatedScrollingForward) {
            boundX = if (cornerX == 0) 2 * width else -width
            boundY = if (cornerY == 0) 2 * height else -height
        } else {
            boundX = cornerX
            boundY = cornerY
        }

        val deltaX = abs(endX - cornerX)
        val deltaY = abs(endY - cornerY)
        val speedX: Int
        val speedY: Int
        if (deltaX == 0 || deltaY == 0) {
            speedX = speed
            speedY = speed
        } else if (deltaX < deltaY) {
            speedX = speed
            speedY = speed * deltaY / deltaX
        } else {
            speedX = speed * deltaX / deltaY
            speedY = speed
        }

        val xSpeedIsPositive: Boolean
        val ySpeedIsPositive: Boolean
        if (getMode() == Mode.AnimatedScrollingForward) {
            xSpeedIsPositive = cornerX == 0
            ySpeedIsPositive = cornerY == 0
        } else {
            xSpeedIsPositive = cornerX != 0
            ySpeedIsPositive = cornerY != 0
        }

        if (xSpeedIsPositive) {
            endX += speedX
            if (endX >= boundX) {
                terminate()
            }
        } else {
            endX -= speedX
            if (endX <= boundX) {
                terminate()
            }
        }

        if (ySpeedIsPositive) {
            endY += speedY
            if (endY >= boundY) {
                terminate()
            }
        } else {
            endY -= speedY
            if (endY <= boundY) {
                terminate()
            }
        }
    }

    override fun drawFooterBitmapInternal(canvas: Canvas, footerBitmap: Bitmap, voffset: Int) {
        canvas.drawBitmap(footerBitmap, 0f, voffset.toFloat(), paint)
    }

    override fun setFilter() {
        ViewUtil.setColorLevel(paint, colorLevel)
        ViewUtil.setColorLevel(backPaint, colorLevel)
        ViewUtil.setColorLevel(edgePaint, colorLevel)
    }
}
