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

package org.geometerplus.zlibrary.core.application

import org.fbreader.util.Boolean3
import org.geometerplus.zlibrary.core.util.SystemInfo
import org.geometerplus.zlibrary.core.view.ZLView
import org.geometerplus.zlibrary.core.view.ZLViewWidget
import java.util.Timer
import java.util.TimerTask

abstract class ZLApplication protected constructor(val SystemInfo: SystemInfo?) {
    private val idToActionMap = HashMap<String, ZLAction>()
    private val dummyExecutor = object : SynchronousExecutor {
        override fun execute(action: Runnable, uiPostAction: Runnable?) {
            action.run()
        }

        override fun executeAux(key: String, action: Runnable) {
            action.run()
        }
    }
    internal val popups = HashMap<String, PopupPanel>()
    private val timerTaskPeriods = HashMap<Runnable, Long>()
    private val timerTasks = HashMap<Runnable, TimerTask>()
    private val timerLock = Any()

    @Volatile
    private var window: ZLApplicationWindow? = null

    @Volatile
    private var view: ZLView? = null

    private var activePopup: PopupPanel? = null

    @Volatile
    private var timer: Timer? = null

    init {
        ourInstance = this
    }

    fun setView(view: ZLView?) {
        if (view != null) {
            this.view = view
            val widget = getViewWidget()
            if (widget != null) {
                widget.reset()
                widget.repaint()
            }
            hideActivePopup()
        }
    }

    fun getCurrentView(): ZLView? = view

    fun setWindow(window: ZLApplicationWindow) {
        this.window = window
    }

    fun initWindow() {
        setView(view)
    }

    protected fun setTitle(title: String) {
        window?.setWindowTitle(title)
    }

    protected fun showErrorMessage(resourceKey: String) {
        window?.showErrorMessage(resourceKey)
    }

    protected fun showErrorMessage(resourceKey: String, parameter: String) {
        window?.showErrorMessage(resourceKey, parameter)
    }

    protected fun createExecutor(key: String): SynchronousExecutor {
        return window?.createExecutor(key) ?: dummyExecutor
    }

    protected fun processException(e: Exception) {
        window?.processException(e)
    }

    fun getViewWidget(): ZLViewWidget? = window?.getViewWidget()

    fun onRepaintFinished() {
        window?.refresh()
        for (popup in popupPanels()) {
            popup.update()
        }
    }

    fun hideActivePopup() {
        val popup = activePopup
        if (popup != null) {
            popup.hide_()
            activePopup = null
        }
    }

    fun showPopup(id: String) {
        hideActivePopup()
        activePopup = popups[id]
        activePopup?.show_()
    }

    fun addAction(actionId: String, action: ZLAction) {
        idToActionMap[actionId] = action
    }

    fun removeAction(actionId: String) {
        idToActionMap.remove(actionId)
    }

    fun isActionVisible(actionId: String): Boolean {
        val action = idToActionMap[actionId]
        return action != null && action.isVisible()
    }

    fun isActionEnabled(actionId: String?): Boolean {
        if (actionId == null) {
            return false
        }
        val action = idToActionMap[actionId]
        return action != null && action.isEnabled()
    }

    fun isActionChecked(actionId: String): Boolean3 {
        val action = idToActionMap[actionId]
        return if (action != null) action.isChecked() else Boolean3.UNDEFINED
    }

    fun runAction(actionId: String?, vararg params: Any?) {
        if (actionId == null) {
            return
        }
        val action = idToActionMap[actionId]
        if (action != null) {
            action.checkAndRun(*params)
        }
    }

    // may be protected
    abstract fun keyBindings(): ZLKeyBindings

    fun runActionByKey(key: Int, longPress: Boolean): Boolean {
        val actionId = keyBindings().getBinding(key, longPress)
        val action = idToActionMap[actionId]
        return action != null && action.checkAndRun()
    }

    fun closeWindow(): Boolean {
        onWindowClosing()
        window?.close()
        return true
    }

    open fun onWindowClosing() {
    }

    fun popupPanels(): Collection<PopupPanel> = popups.values

    fun getActivePopup(): PopupPanel? = activePopup

    fun getPopupById(id: String): PopupPanel? = popups[id]

    fun getBatteryLevel(): Int = window?.getBatteryLevel() ?: 0

    private fun addTimerTaskInternal(runnable: Runnable, periodMilliseconds: Long) {
        val task = MyTimerTask(runnable)
        timer!!.schedule(task, periodMilliseconds / 2, periodMilliseconds)
        timerTasks[runnable] = task
    }

    fun startTimer() {
        synchronized(timerLock) {
            if (timer == null) {
                timer = Timer()
                for (entry in timerTaskPeriods.entries) {
                    addTimerTaskInternal(entry.key, entry.value)
                }
            }
        }
    }

    fun stopTimer() {
        synchronized(timerLock) {
            if (timer != null) {
                timer!!.cancel()
                timer = null
                timerTasks.clear()
            }
        }
    }

    fun addTimerTask(runnable: Runnable, periodMilliseconds: Long) {
        synchronized(timerLock) {
            removeTimerTask(runnable)
            timerTaskPeriods[runnable] = periodMilliseconds
            if (timer != null) {
                addTimerTaskInternal(runnable, periodMilliseconds)
            }
        }
    }

    fun removeTimerTask(runnable: Runnable) {
        synchronized(timerLock) {
            val task = timerTasks[runnable]
            if (task != null) {
                task.cancel()
                timerTasks.remove(runnable)
            }
            timerTaskPeriods.remove(runnable)
        }
    }

    interface SynchronousExecutor {
        fun execute(action: Runnable, uiPostAction: Runnable?)

        fun executeAux(key: String, action: Runnable)
    }

    // Action
    abstract class ZLAction {
        open fun isVisible(): Boolean = true

        open fun isEnabled(): Boolean = isVisible()

        open fun isChecked(): Boolean3 = Boolean3.UNDEFINED

        fun checkAndRun(vararg params: Any?): Boolean {
            if (isEnabled()) {
                run(*params)
                return true
            }
            return false
        }

        protected abstract fun run(vararg params: Any?)
    }

    abstract class PopupPanel(protected val Application: ZLApplication) {
        init {
            Application.popups[getId()] = this
        }

        abstract fun getId(): String

        abstract fun update()

        abstract fun hide_()

        abstract fun show_()
    }

    private class MyTimerTask(private val runnable: Runnable) : TimerTask() {
        override fun run() {
            runnable.run()
        }
    }

    companion object {
        const val NoAction = "none"

        private var ourInstance: ZLApplication? = null

        fun Instance(): ZLApplication = ourInstance!!
    }
}
