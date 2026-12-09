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

package org.geometerplus.zlibrary.ui.android.library

import android.app.Application
import android.content.Context
import android.content.pm.PackageInfo
import android.content.res.AssetFileDescriptor
import android.content.res.AssetManager
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import android.util.DisplayMetrics
import org.geometerplus.android.util.DeviceType
import org.geometerplus.zlibrary.core.filesystem.ZLFile
import org.geometerplus.zlibrary.core.filesystem.ZLResourceFile
import org.geometerplus.zlibrary.core.library.ZLibrary
import org.geometerplus.zlibrary.core.options.ZLBooleanOption
import org.geometerplus.zlibrary.core.options.ZLIntegerRangeOption
import java.io.IOException
import java.io.InputStream
import java.util.ArrayList
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.TreeSet

class ZLAndroidLibrary(private val application: Application) : ZLibrary() {
    val showStatusBarOption = ZLBooleanOption("LookNFeel", "ShowStatusBar", false)

    val oldShowActionBarOption = ZLBooleanOption("LookNFeel", "ShowActionBar", true)

    val showActionBarOption = ZLBooleanOption("LookNFeel", "ShowActionBarNew", false)

    val enableFullscreenModeOption = ZLBooleanOption("LookNFeel", "FullscreenMode", true)

    val disableButtonLightsOption =
        ZLBooleanOption("LookNFeel", "DisableButtonLights", !DeviceType.Instance().hasButtonLightsBug())

    val batteryLevelToTurnScreenOffOption =
        ZLIntegerRangeOption("LookNFeel", "BatteryLevelToTurnScreenOff", 0, 100, 50)

    val dontTurnScreenOffDuringChargingOption =
        ZLBooleanOption("LookNFeel", "DontTurnScreenOffDuringCharging", true)

    val screenBrightnessLevelOption = ZLIntegerRangeOption("LookNFeel", "ScreenBrightnessLevel", 0, 100, 0)

    private var metrics: DisplayMetrics? = null

    init {
        showStatusBarOption.specialName = "statusBar"
        oldShowActionBarOption.specialName = "actionBar"
        showActionBarOption.specialName = "actionBarNew"
        enableFullscreenModeOption.specialName = "enableFullscreen"
        disableButtonLightsOption.specialName = "disableButtonLights"
    }

    fun getAssets(): AssetManager = application.assets

    override fun createResourceFile(path: String): ZLResourceFile = AndroidAssetsFile(path)

    override fun createResourceFile(parent: ZLResourceFile, name: String): ZLResourceFile =
        AndroidAssetsFile(parent as AndroidAssetsFile, name)

    override fun getVersionName(): String {
        try {
            val info: PackageInfo =
                application.packageManager.getPackageInfo(application.packageName, 0)
            return info.versionName ?: ""
        } catch (e: Exception) {
            return ""
        }
    }

    override fun getFullVersionName(): String {
        try {
            val info: PackageInfo =
                application.packageManager.getPackageInfo(application.packageName, 0)
            return info.versionName + " (" + info.versionCode + ")"
        } catch (e: Exception) {
            return ""
        }
    }

    override fun getCurrentTimeString(): String =
        DateFormat.getTimeFormat(application.applicationContext).format(Date())

    private fun getMetrics(): DisplayMetrics {
        var current = metrics
        if (current == null) {
            current = application.applicationContext.resources.displayMetrics
            metrics = current
        }
        return current
    }

    override fun getDisplayDPI(): Int {
        val metrics = getMetrics()
        return (160 * metrics.density).toInt()
    }

    override fun getWidthInPixels(): Int = getMetrics().widthPixels

    override fun getHeightInPixels(): Int = getMetrics().heightPixels

    override fun defaultLanguageCodes(): List<String> {
        val set = TreeSet<String>()
        set.add(Locale.getDefault().language)
        val manager = application.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        if (manager != null) {
            var country0 = manager.simCountryIso
            if (country0 != null) {
                country0 = country0.lowercase(Locale.ROOT)
            }
            var country1 = manager.networkCountryIso
            if (country1 != null) {
                country1 = country1.lowercase(Locale.ROOT)
            }
            for (locale in Locale.getAvailableLocales()) {
                val country = locale.country.lowercase(Locale.ROOT)
                if (country.isNotEmpty() && (country == country0 || country == country1)) {
                    set.add(locale.language)
                }
            }
            if ("ru" == country0 || "ru" == country1) {
                set.add("ru")
            } else if ("by" == country0 || "by" == country1) {
                set.add("ru")
            } else if ("ua" == country0 || "ua" == country1) {
                set.add("ru")
            }
        }
        set.add("multi")
        return ArrayList(set)
    }

    override fun supportsAllOrientations(): Boolean = true

    private object StreamStatus {
        const val UNKNOWN = -1
        const val NULL = 0
        const val OK = 1
        const val EXCEPTION = 2
    }

    private inner class AndroidAssetsFile : ZLResourceFile {
        private val parent: AndroidAssetsFile?
        private var streamStatus: Int = StreamStatus.UNKNOWN
        private var size: Long = -1

        constructor(parent: AndroidAssetsFile, name: String) : super(
            if (parent.getPath().length == 0) name else parent.getPath() + '/' + name
        ) {
            this.parent = parent
        }

        constructor(path: String) : super(path) {
            if (path.length == 0) {
                parent = null
            } else {
                val index = path.lastIndexOf('/')
                parent = AndroidAssetsFile(if (index >= 0) path.substring(0, index) else "")
            }
        }

        protected override fun directoryEntries(): List<ZLFile> {
            try {
                val names = application.assets.list(getPath())
                if (names != null && names.isNotEmpty()) {
                    val files = ArrayList<ZLFile>(names.size)
                    for (n in names) {
                        files.add(AndroidAssetsFile(this, n))
                    }
                    return files
                }
            } catch (e: IOException) {
            }
            return Collections.emptyList()
        }

        private fun streamStatus(): Int {
            if (streamStatus == StreamStatus.UNKNOWN) {
                try {
                    val stream = application.assets.open(getPath())
                    if (stream == null) {
                        streamStatus = StreamStatus.NULL
                    } else {
                        stream.close()
                        streamStatus = StreamStatus.OK
                    }
                } catch (e: IOException) {
                    streamStatus = StreamStatus.EXCEPTION
                }
            }
            return streamStatus
        }

        override fun isDirectory(): Boolean = streamStatus() != StreamStatus.OK

        override fun exists(): Boolean {
            if (streamStatus() == StreamStatus.OK) {
                return true
            }
            val path = getPath()
            if ("" == path) {
                return true
            }
            // a hack: we store help files in fb2 format
            if (path.endsWith(".fb2")) {
                return false
            }
            try {
                val names = application.assets.list(getPath())
                if (names != null && names.isNotEmpty()) {
                    // directory exists
                    return true
                }
            } catch (e: IOException) {
            }
            return false
        }

        override fun size(): Long {
            if (size == -1L) {
                size = sizeInternal()
            }
            return size
        }

        private fun sizeInternal(): Long {
            try {
                val descriptor: AssetFileDescriptor? = application.assets.openFd(getPath())
                // for some files (archives, crt) descriptor cannot be opened
                if (descriptor == null) {
                    return sizeSlow()
                }
                val length = descriptor.length
                descriptor.close()
                return length
            } catch (e: IOException) {
                return sizeSlow()
            }
        }

        private fun sizeSlow(): Long {
            try {
                val stream = getInputStream()
                if (stream == null) {
                    return 0
                }
                var total = 0L
                val step = 1024L * 1024L
                while (true) {
                    // TODO: does skip work as expected for these files?
                    val offset = stream.skip(step)
                    total += offset
                    if (offset < step) {
                        break
                    }
                }
                return total
            } catch (e: IOException) {
                return 0
            }
        }

        override fun getInputStream(): InputStream? = application.assets.open(getPath())

        override fun getParent(): ZLFile? = parent
    }
}
