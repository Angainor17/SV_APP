package com.github.axet.bookreader.widgets

import android.view.GestureDetector
import android.view.MotionEvent
import androidx.core.view.GestureDetectorCompat
import org.geometerplus.zlibrary.text.view.ZLTextElementAreaVector

internal class ScrollGestures(private val scroll: ScrollWidget) : GestureDetector.OnGestureListener, ZoomGestureHandler.ZoomListener {
    private val fb: FBReaderView = scroll.fb
    private val adapter get() = scroll.adapter
    var e: MotionEvent? = null
    var x: Int = 0
    var y: Int = 0
    var v: ScrollWidget.ScrollAdapter.PageView? = null
    var c: ScrollWidget.ScrollAdapter.PageCursor? = null
    lateinit var gestures: GestureDetectorCompat
    lateinit var brightness: BrightnessGesture
    lateinit var zoomHandler: ZoomGestureHandler

    init {
        gestures = GestureDetectorCompat(fb.context, this)
        brightness = BrightnessGesture(fb)
        zoomHandler = ZoomGestureHandler(fb.context, this)
    }

    override fun onZoomChange(scale: Float, pivotX: Float, pivotY: Float) {
        fb.listener?.onZoomChange(scale, pivotX, pivotY)
        // Apply zoom to FBReaderView
        fb.scaleX = scale
        fb.scaleY = scale
        fb.pivotX = pivotX
        fb.pivotY = pivotY
    }

    override fun onZoomEnd() {
        fb.listener?.onZoomEnd()
        // Reset zoom on FBReaderView
        fb.scaleX = 1.0f
        fb.scaleY = 1.0f
        fb.pivotX = 0f
        fb.pivotY = 0f
    }

    override fun getPageContentWidth(): Int? {
        // Get page content width for fit-width zoom calculation
        val current = fb.pluginview?.current
        if (current != null) {
            // Use current.w - the rendered page width on screen (in pixels)
            // This accounts for actual display size including margins
            return current.w
        }
        // Default: use widget width
        return scroll.width
    }

    override fun getScreenWidth(): Int {
        return scroll.width
    }

    override fun getScreenHeight(): Int {
        return scroll.height
    }

    override fun onPanChange(offsetX: Float, offsetY: Float) {
        // Apply translation offset for pan when zoomed
        fb.translationX = offsetX
        fb.translationY = offsetY
    }

    fun open(e: MotionEvent): Boolean {
        if (!openCursor(e))
            return false
        return openText(e)
    }

    fun openCursor(e: MotionEvent): Boolean {
        this.e = e
        val view = scroll.findView(e)
        v = view
        if (view == null)
            return false
        // Adapt coordinates for zoom if needed
        val zoomAdapter = fb.getZoomTouchAdapter()
        x = zoomAdapter.adaptX(e.x, view)
        y = zoomAdapter.adaptY(e.y, view)
        val pos = checkNotNull(view.holder) { "PageView is not bound to a holder" }.adapterPosition
        if (pos == -1)
            return false
        c = adapter.pages[pos]
        return true
    }

    fun openText(e: MotionEvent): Boolean {
        val text = checkNotNull(v) { "openCursor must be called first" }.text ?: return false
        val start = checkNotNull(c?.start) { "Page cursor has no start position" }
        if (!fb.app.bookTextView.startCursor.samePositionAs(start))
            fb.app.bookTextView.gotoPosition(start)
        fb.app.bookTextView.currentPage.textElementMap = text
        return true
    }

    private fun invalidateView() {
        val view = v ?: return
        view.invalidate()
        view.holder?.let { adapter.invalidates.add(it) }
    }

    fun closeText() {
        fb.app.bookTextView.currentPage.textElementMap = ZLTextElementAreaVector()
    }

    override fun onDown(e: MotionEvent): Boolean {
        if (fb.app.bookTextView.selection.isEmpty())
            return false
        if (!open(e))
            return false
        fb.app.bookTextView.onFingerPress(x, y)
        v?.invalidate()
        closeText()
        return true
    }

    override fun onShowPress(e: MotionEvent) {
    }

    override fun onSingleTapUp(e: MotionEvent): Boolean {
        if (!open(e)) { // pluginview or reflow
            (fb.app.bookTextView as FBReaderView.CustomView).onFingerSingleTapLastResort(e)
            return true
        }
        fb.app.bookTextView.onFingerSingleTap(x, y)
        invalidateView()
        closeText()
        return true
    }

    override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
        if (fb.app.bookTextView.selection.isEmpty())
            return false
        if (!open(checkNotNull(e) { "onScroll without prior touch" }))
            return false
        fb.app.bookTextView.onFingerMove(x, y)
        invalidateView()
        closeText()
        return true
    }

    override fun onLongPress(e: MotionEvent) {
        if (!openCursor(e))
            return
        val pv = fb.pluginview
        if (pv != null) {
            val view = checkNotNull(v)
            val s = pv.select(checkNotNull(c?.start), view.info, view.width, view.height, x, y)
            if (s != null) {
                fb.selectionOpen(s)
                return
            }
            fb.selectionClose()
        }
        if (!openText(e))
            return
        // onFingerReleaseAfterLongPress будет вызван при ACTION_UP через onReleaseCheck
        fb.app.bookTextView.onFingerLongPress(x, y)
        invalidateView()
        closeText()
    }

    override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
        return false
    }

    fun onReleaseCheck(e: MotionEvent): Boolean {
        if (fb.app.bookTextView.selection.isEmpty())
            return false
        if (e.action == MotionEvent.ACTION_UP) {
            if (!open(e))
                return false
            fb.app.bookTextView.onFingerRelease(x, y)
            v?.invalidate()
            closeText()
            return true
        }
        return false
    }

    fun onCancelCheck(e: MotionEvent): Boolean {
        if (fb.app.bookTextView.selection.isEmpty())
            return false
        if (e.action == MotionEvent.ACTION_CANCEL) {
            fb.app.bookTextView.onFingerEventCancelled()
            v?.invalidate()
            return true
        }
        return false
    }

    fun onFilter(e: MotionEvent): Boolean {
        return !fb.app.bookTextView.selection.isEmpty()
    }

    fun onTouchEvent(e: MotionEvent): Boolean {
        // Process zoom gestures first, but don't intercept (returns false)
        // Only enable zoom for PDF/DJVU without reflow
        if (fb.pluginview?.reflow == false) {
            zoomHandler.onTouchEvent(e)
        }
        onReleaseCheck(e)
        onCancelCheck(e)
        if (brightness.onTouchEvent(e))
            return true
        if (gestures.onTouchEvent(e))
            return true
        return onFilter(e)
    }
}
