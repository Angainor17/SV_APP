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

open class InputStreamWithOffset(
    private val decoratedStream: InputStream,
) : InputStream() {
    private var offset: Int = 0

    override fun available(): Int = decoratedStream.available()

    override fun skip(n: Long): Long {
        var shift = decoratedStream.skip(n)
        if (shift > 0) {
            offset += shift.toInt()
        }
        while (shift < n && read() != -1) {
            ++shift
        }
        return shift
    }

    // does not call virtual methods
    protected fun baseSkip(n: Long): Long {
        var shift = decoratedStream.skip(n)
        while (shift < n && decoratedStream.read() != -1) {
            ++shift
        }
        offset = (offset + shift).toInt()
        return shift
    }

    override fun read(): Int {
        val result = decoratedStream.read()
        if (result != -1) {
            ++offset
        }
        return result
    }

    override fun read(b: ByteArray): Int = read(b, 0, b.size)

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val shift = decoratedStream.read(b, off, len)
        if (shift > 0) {
            offset += shift
        }
        return shift
    }

    open fun offset(): Int = offset

    override fun close() {
        offset = 0
        decoratedStream.close()
    }
}
