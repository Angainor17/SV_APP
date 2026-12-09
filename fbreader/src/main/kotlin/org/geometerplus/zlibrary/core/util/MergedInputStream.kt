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

package org.geometerplus.zlibrary.core.util

import java.io.IOException
import java.io.InputStream

class MergedInputStream constructor(
    private val streams: Array<InputStream>,
) : InputStream() {
    private var currentStream: InputStream = streams[0]
    private var currentStreamNumber: Int = 0

    override fun read(): Int {
        var readed = -1
        var streamIsAvailable = true
        while (readed == -1 && streamIsAvailable) {
            readed = currentStream.read()
            if (readed == -1) {
                streamIsAvailable = nextStream()
            }
        }
        return readed
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        var bytesToRead = len
        var bytesReaded = 0
        var streamIsAvailable = true
        var offset = off
        while (bytesToRead > 0 && streamIsAvailable) {
            val readed = currentStream.read(b, offset, bytesToRead)
            if (readed != -1) {
                bytesToRead -= readed
                offset += readed
                bytesReaded += readed
            }
            if (bytesToRead != 0) {
                streamIsAvailable = nextStream()
            }
        }
        return if (bytesReaded == 0) -1 else bytesReaded
    }

    override fun skip(n: Long): Long {
        var skipped = currentStream.skip(n)
        var streamIsAvailable = true
        while (skipped < n && streamIsAvailable) {
            streamIsAvailable = nextStream()
            if (streamIsAvailable) {
                skipped += currentStream.skip(n - skipped)
            }
        }
        return skipped
    }

    override fun available(): Int {
        var total = 0
        for (i in currentStreamNumber until streams.size) {
            total += streams[i].available()
        }
        return total
    }

    private fun nextStream(): Boolean {
        if (currentStreamNumber + 1 >= streams.size) {
            return false
        }
        ++currentStreamNumber
        currentStream = streams[currentStreamNumber]
        return true
    }
}
