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
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.CornerPathEffect
import android.graphics.EmbossMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Typeface
import org.geometerplus.zlibrary.core.filesystem.ZLFile
import org.geometerplus.zlibrary.core.fonts.FontEntry
import org.geometerplus.zlibrary.core.image.ZLImageData
import org.geometerplus.zlibrary.core.options.ZLBooleanOption
import org.geometerplus.zlibrary.core.util.SystemInfo
import org.geometerplus.zlibrary.core.util.ZLColor
import org.geometerplus.zlibrary.core.view.ZLPaintContext
import org.geometerplus.zlibrary.ui.android.image.ZLAndroidImageData
import org.geometerplus.zlibrary.ui.android.util.ZLAndroidColorUtil

class ZLAndroidPaintContext(
    systemInfo: SystemInfo,
    private val canvas: Canvas,
    private val geometry: Geometry,
    private val scrollbarWidth: Int,
) : ZLPaintContext(systemInfo) {

    private val textPaint = Paint()
    private val linePaint = Paint()
    private val fillPaint = Paint()
    private val outlinePaint = Paint()
    private var backgroundColor = ZLColor(0, 0, 0)

    init {
        textPaint.isLinearText = false
        textPaint.isAntiAlias = AntiAliasOption.getValue()
        // DEV_KERN_TEXT_FLAG is deprecated and kerning is enabled by default
        textPaint.isDither = DitheringOption.getValue()
        textPaint.isSubpixelText = SubpixelOption.getValue()

        linePaint.style = Paint.Style.STROKE

        fillPaint.isAntiAlias = AntiAliasOption.getValue()

        outlinePaint.isAntiAlias = true
        outlinePaint.isDither = true
        outlinePaint.strokeWidth = 4f
        outlinePaint.style = Paint.Style.STROKE
        outlinePaint.pathEffect = CornerPathEffect(5f)
        outlinePaint.maskFilter = EmbossMaskFilter(floatArrayOf(1f, 1f, 1f), 0.4f, 6f, 3.5f)
    }

    override fun clear(wallpaperFile: ZLFile, mode: FillMode) {
        if (!wallpaperFile.equals(ourWallpaperFile) || mode != ourFillMode) {
            ourWallpaperFile = wallpaperFile
            ourFillMode = mode
            ourWallpaper = null
            try {
                val fileBitmap = BitmapFactory.decodeStream(wallpaperFile.getInputStream())
                when (mode) {
                    FillMode.tileMirror -> {
                        val w = fileBitmap.width
                        val h = fileBitmap.height
                        val wallpaper = Bitmap.createBitmap(2 * w, 2 * h, fileBitmap.config!!)
                        val wallpaperCanvas = Canvas(wallpaper)
                        val wallpaperPaint = Paint()

                        val m = Matrix()
                        wallpaperCanvas.drawBitmap(fileBitmap, m, wallpaperPaint)
                        m.preScale(-1f, 1f)
                        m.postTranslate((2 * w).toFloat(), 0f)
                        wallpaperCanvas.drawBitmap(fileBitmap, m, wallpaperPaint)
                        m.preScale(1f, -1f)
                        m.postTranslate(0f, (2 * h).toFloat())
                        wallpaperCanvas.drawBitmap(fileBitmap, m, wallpaperPaint)
                        m.preScale(-1f, 1f)
                        m.postTranslate((-2 * w).toFloat(), 0f)
                        wallpaperCanvas.drawBitmap(fileBitmap, m, wallpaperPaint)
                        ourWallpaper = wallpaper
                    }

                    else -> {
                        ourWallpaper = fileBitmap
                    }
                }
            } catch (t: Throwable) {
                t.printStackTrace()
            }
        }
        val wallpaper = ourWallpaper
        if (wallpaper != null) {
            backgroundColor = ZLAndroidColorUtil.getAverageColor(wallpaper)
            val w = wallpaper.width
            val h = wallpaper.height
            val g = geometry
            when (mode) {
                FillMode.fullscreen -> {
                    val m = Matrix()
                    m.preScale(1f * g.screenSize.Width / w, 1f * g.screenSize.Height / h)
                    m.postTranslate((-g.LeftMargin).toFloat(), (-g.TopMargin).toFloat())
                    canvas.drawBitmap(wallpaper, m, fillPaint)
                }

                FillMode.stretch -> {
                    val m = Matrix()
                    val sw = 1f * g.screenSize.Width / w
                    val sh = 1f * g.screenSize.Height / h
                    val scale: Float
                    var dx = g.LeftMargin.toFloat()
                    var dy = g.TopMargin.toFloat()
                    if (sw < sh) {
                        scale = sh
                        dx += (scale * w - g.screenSize.Width) / 2
                    } else {
                        scale = sw
                        dy += (scale * h - g.screenSize.Height) / 2
                    }
                    m.preScale(scale, scale)
                    m.postTranslate(-dx, -dy)
                    canvas.drawBitmap(wallpaper, m, fillPaint)
                }

                FillMode.tileVertically -> {
                    val m = Matrix()
                    val dx = g.LeftMargin
                    val dy = g.TopMargin % h
                    m.preScale(1f * g.screenSize.Width / w, 1f)
                    m.postTranslate((-dx).toFloat(), (-dy).toFloat())
                    var ch = g.areaSize.Height + dy
                    while (ch > 0) {
                        canvas.drawBitmap(wallpaper, m, fillPaint)
                        m.postTranslate(0f, h.toFloat())
                        ch -= h
                    }
                }

                FillMode.tileHorizontally -> {
                    val m = Matrix()
                    val dx = g.LeftMargin % w
                    val dy = g.TopMargin
                    m.preScale(1f, 1f * g.screenSize.Height / h)
                    m.postTranslate((-dx).toFloat(), (-dy).toFloat())
                    var cw = g.areaSize.Width + dx
                    while (cw > 0) {
                        canvas.drawBitmap(wallpaper, m, fillPaint)
                        m.postTranslate(w.toFloat(), 0f)
                        cw -= w
                    }
                }

                FillMode.tile,
                FillMode.tileMirror,
                -> {
                    val dx = g.LeftMargin % w
                    val dy = g.TopMargin % h
                    val fullw = g.areaSize.Width + dx
                    val fullh = g.areaSize.Height + dy
                    var cw = 0
                    while (cw < fullw) {
                        var ch = 0
                        while (ch < fullh) {
                            canvas.drawBitmap(wallpaper, (cw - dx).toFloat(), (ch - dy).toFloat(), fillPaint)
                            ch += h
                        }
                        cw += w
                    }
                }
            }
        } else {
            clear(ZLColor(128, 128, 128))
        }
    }

    override fun clear(color: ZLColor) {
        backgroundColor = color
        fillPaint.color = ZLAndroidColorUtil.rgb(color)
        canvas.drawRect(
            0f,
            0f,
            geometry.areaSize.Width.toFloat(),
            geometry.areaSize.Height.toFloat(),
            fillPaint,
        )
    }

    override fun getBackgroundColor(): ZLColor = backgroundColor

    override fun fillPolygon(xs: IntArray, ys: IntArray) {
        val path = Path()
        val last = xs.size - 1
        path.moveTo(xs[last].toFloat(), ys[last].toFloat())
        for (i in 0..last) {
            path.lineTo(xs[i].toFloat(), ys[i].toFloat())
        }
        canvas.drawPath(path, fillPaint)
    }

    override fun drawPolygonalLine(xs: IntArray, ys: IntArray) {
        val path = Path()
        val last = xs.size - 1
        path.moveTo(xs[last].toFloat(), ys[last].toFloat())
        for (i in 0..last) {
            path.lineTo(xs[i].toFloat(), ys[i].toFloat())
        }
        canvas.drawPath(path, linePaint)
    }

    override fun drawOutline(xs: IntArray, ys: IntArray) {
        val last = xs.size - 1
        var xStart = (xs[0] + xs[last]) / 2
        var yStart = (ys[0] + ys[last]) / 2
        var xEnd = xStart
        var yEnd = yStart
        if (xs[0] != xs[last]) {
            if (xs[0] > xs[last]) {
                xStart -= 5
                xEnd += 5
            } else {
                xStart += 5
                xEnd -= 5
            }
        } else {
            if (ys[0] > ys[last]) {
                yStart -= 5
                yEnd += 5
            } else {
                yStart += 5
                yEnd -= 5
            }
        }

        val path = Path()
        path.moveTo(xStart.toFloat(), yStart.toFloat())
        for (i in 0..last) {
            path.lineTo(xs[i].toFloat(), ys[i].toFloat())
        }
        path.lineTo(xEnd.toFloat(), yEnd.toFloat())
        canvas.drawPath(path, outlinePaint)
    }

    override fun setFontInternal(
        entries: List<FontEntry>,
        size: Int,
        bold: Boolean,
        italic: Boolean,
        underline: Boolean,
        strikeThrough: Boolean,
    ) {
        var typeface: Typeface? = null
        for (e in entries) {
            typeface = AndroidFontUtil.typeface(getSystemInfo(), e, bold, italic)
            if (typeface != null) {
                break
            }
        }
        textPaint.typeface = typeface
        textPaint.textSize = size.toFloat()
        textPaint.isUnderlineText = underline
        textPaint.isStrikeThruText = strikeThrough
    }

    override fun setTextColor(color: ZLColor) {
        textPaint.color = ZLAndroidColorUtil.rgb(color)
    }

    override fun setLineColor(color: ZLColor) {
        linePaint.color = ZLAndroidColorUtil.rgb(color)
        outlinePaint.color = ZLAndroidColorUtil.rgb(color)
    }

    override fun setLineWidth(width: Int) {
        linePaint.strokeWidth = width.toFloat()
    }

    override fun setFillColor(color: ZLColor, alpha: Int) {
        fillPaint.color = ZLAndroidColorUtil.rgba(color, alpha)
    }

    override fun getWidth(): Int = geometry.areaSize.Width - scrollbarWidth

    override fun getHeight(): Int = geometry.areaSize.Height

    override fun getStringWidth(string: CharArray, offset: Int, length: Int): Int {
        var containsSoftHyphen = false
        for (i in offset until offset + length) {
            if (string[i] == '­') {
                containsSoftHyphen = true
                break
            }
        }
        return if (!containsSoftHyphen) {
            (textPaint.measureText(String(string, offset, length)) + 0.5f).toInt()
        } else {
            val corrected = CharArray(length)
            var len = 0
            for (o in offset until offset + length) {
                val chr = string[o]
                if (chr != '­') {
                    corrected[len++] = chr
                }
            }
            (textPaint.measureText(corrected, 0, len) + 0.5f).toInt()
        }
    }

    override fun getSpaceWidthInternal(): Int =
        (textPaint.measureText(" ", 0, 1) + 0.5f).toInt()

    override fun getCharHeightInternal(chr: Char): Int {
        val r = Rect()
        val txt = charArrayOf(chr)
        textPaint.getTextBounds(txt, 0, 1, r)
        return r.bottom - r.top
    }

    override fun getStringHeightInternal(): Int = (textPaint.textSize + 0.5f).toInt()

    override fun getDescentInternal(): Int = (textPaint.descent() + 0.5f).toInt()

    override fun drawString(x: Int, y: Int, string: CharArray, offset: Int, length: Int) {
        var containsSoftHyphen = false
        for (i in offset until offset + length) {
            if (string[i] == '­') {
                containsSoftHyphen = true
                break
            }
        }
        if (!containsSoftHyphen) {
            canvas.drawText(string, offset, length, x.toFloat(), y.toFloat(), textPaint)
        } else {
            val corrected = CharArray(length)
            var len = 0
            for (o in offset until offset + length) {
                val chr = string[o]
                if (chr != '­') {
                    corrected[len++] = chr
                }
            }
            canvas.drawText(corrected, 0, len, x.toFloat(), y.toFloat(), textPaint)
        }
    }

    override fun imageSize(imageData: ZLImageData, maxSize: Size, scaling: ScalingType): Size? {
        val bitmap = (imageData as ZLAndroidImageData).getBitmap(maxSize, scaling)
        return if (bitmap != null && !bitmap.isRecycled) {
            Size(bitmap.width, bitmap.height)
        } else {
            null
        }
    }

    override fun drawImage(
        x: Int,
        y: Int,
        imageData: ZLImageData,
        maxSize: Size,
        scaling: ScalingType,
        adjustingMode: ColorAdjustingMode,
    ) {
        val bitmap = (imageData as ZLAndroidImageData).getBitmap(maxSize, scaling)
        if (bitmap != null && !bitmap.isRecycled) {
            when (adjustingMode) {
                ColorAdjustingMode.LIGHTEN_TO_BACKGROUND ->
                    fillPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)

                ColorAdjustingMode.DARKEN_TO_BACKGROUND ->
                    fillPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DARKEN)

                ColorAdjustingMode.NONE -> {}
            }
            canvas.drawBitmap(bitmap, x.toFloat(), (y - bitmap.height).toFloat(), fillPaint)
            fillPaint.xfermode = null
        }
    }

    override fun drawLine(x0: Int, y0: Int, x1: Int, y1: Int) {
        val canvas = this.canvas
        val paint = linePaint
        paint.isAntiAlias = false
        canvas.drawLine(x0.toFloat(), y0.toFloat(), x1.toFloat(), y1.toFloat(), paint)
        canvas.drawPoint(x0.toFloat(), y0.toFloat(), paint)
        canvas.drawPoint(x1.toFloat(), y1.toFloat(), paint)
        paint.isAntiAlias = true
    }

    override fun fillRectangle(x0: Int, y0: Int, x1: Int, y1: Int) {
        var xx0 = x0
        var yy0 = y0
        var xx1 = x1
        var yy1 = y1
        if (xx1 < xx0) {
            val swap = xx1
            xx1 = xx0
            xx0 = swap
        }
        if (yy1 < yy0) {
            val swap = yy1
            yy1 = yy0
            yy0 = swap
        }
        canvas.drawRect(xx0.toFloat(), yy0.toFloat(), (xx1 + 1).toFloat(), (yy1 + 1).toFloat(), fillPaint)
    }

    override fun fillCircle(x: Int, y: Int, radius: Int) {
        canvas.drawCircle(x.toFloat(), y.toFloat(), radius.toFloat(), fillPaint)
    }

    class Geometry(
        screenWidth: Int,
        screenHeight: Int,
        width: Int,
        height: Int,
        val LeftMargin: Int,
        val TopMargin: Int,
    ) {
        val screenSize: Size = Size(screenWidth, screenHeight)

        val areaSize: Size = Size(width, height)
    }

    companion object {
        val AntiAliasOption = ZLBooleanOption("Fonts", "AntiAlias", true)

        val DeviceKerningOption = ZLBooleanOption("Fonts", "DeviceKerning", false)

        val DitheringOption = ZLBooleanOption("Fonts", "Dithering", false)

        val SubpixelOption = ZLBooleanOption("Fonts", "Subpixel", false)

        private var ourWallpaperFile: ZLFile? = null
        private var ourWallpaper: Bitmap? = null
        private var ourFillMode: ZLPaintContext.FillMode? = null
    }
}
