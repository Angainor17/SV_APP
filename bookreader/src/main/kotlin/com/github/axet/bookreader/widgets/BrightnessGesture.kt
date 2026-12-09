package com.github.axet.bookreader.widgets

import android.view.MotionEvent
import com.github.axet.androidlibrary.widgets.ThemeUtils

open class BrightnessGesture(private val fb: FBReaderView) {
    private var startY: Int = 0
    private var isBrightnessAdjustmentInProgress: Boolean = false
    private var startBrightness: Int = 0
    var areaWidth: Int = ThemeUtils.dp2px(fb.context, 36f)
    private var colorLevel: Int? = null

    fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x.toInt()
        val y = e.y.toInt()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (fb.app!!.miscOptions.allowScreenBrightnessAdjustment.getValue() && x < areaWidth) {
                    isBrightnessAdjustmentInProgress = true
                    startY = y
                    startBrightness = fb.widget!!.getScreenBrightness()
                    return true
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (isBrightnessAdjustmentInProgress) {
                    if (x >= areaWidth * 2) {
                        isBrightnessAdjustmentInProgress = false
                        return false
                    } else {
                        val delta =
                            ((startBrightness + 30) * (startY - y) / fb.height).toFloat()
                        fb.widget!!.setScreenBrightness((startBrightness + delta).toInt())
                        return true
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isBrightnessAdjustmentInProgress) {
                    isBrightnessAdjustmentInProgress = false
                    return true
                }
            }
        }
        return false
    }

    fun setScreenBrightness(percent: Int): Int? {
        var percent = percent
        if (percent < 1)
            percent = 1
        else if (percent > 100)
            percent = 100

        val level: Float
        if (percent >= 25) {
            level = .01f + (percent - 25) * .99f / 75
            colorLevel = null
        } else {
            level = .01f
            colorLevel = 0x60 + ((0xFF - 0x60) * kotlin.math.max(percent, 0) / 25)
        }

        val attrs = fb.w!!.attributes
        attrs.screenBrightness = level
        fb.w!!.attributes = attrs

        return colorLevel
    }

    fun getScreenBrightness(): Int {
        if (colorLevel != null)
            return (colorLevel!! - 0x60) * 25 / (0xFF - 0x60)

        var level = fb.w!!.attributes.screenBrightness
        level = if (level >= 0) level else .5f

        return 25 + ((level - .01f) * 75 / .99f).toInt()
    }
}
