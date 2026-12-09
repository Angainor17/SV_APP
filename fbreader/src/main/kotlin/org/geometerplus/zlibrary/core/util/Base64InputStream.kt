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

class Base64InputStream(
    private val baseStream: InputStream,
) : InputStream() {
    private val buffer = ByteArray(32768)
    private var decoded0: Int = -1
    private var decoded1: Int = -1
    private var decoded2: Int = -1
    private var bufferOffset: Int = 0
    private var bufferLength: Int = 0

    override fun available(): Int =
        (bufferLength + baseStream.available()) * 3 / 4

    override fun skip(n: Long): Long {
        var skipped = 0L
        while (skipped < n) {
            if (read() == -1) {
                return skipped
            }
            ++skipped
        }
        return n
    }

    override fun read(): Int {
        var result = decoded0
        if (result != -1) {
            decoded0 = -1
            return result
        }
        result = decoded1
        if (result != -1) {
            decoded1 = -1
            return result
        }
        result = decoded2
        if (result != -1) {
            decoded2 = -1
            return result
        }

        fillDecodedBuffer()
        result = decoded0
        decoded0 = -1
        return result
    }

    override fun close() {
        baseStream.close()
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) {
            return 0
        }
        var ready = 0
        if (decoded0 != -1) {
            b[off] = decoded0.toByte()
            decoded0 = -1
            if (len == 1) {
                return 1
            }
            b[off + 1] = decoded1.toByte()
            decoded1 = -1
            if (len == 2) {
                return 2
            }
            b[off + 2] = decoded2.toByte()
            decoded2 = -1
            ready = 3
        } else if (decoded1 != -1) {
            b[off] = decoded1.toByte()
            decoded1 = -1
            if (len == 1) {
                return 1
            }
            b[off + 1] = decoded2.toByte()
            decoded2 = -1
            ready = 2
        } else if (decoded2 != -1) {
            b[off] = decoded2.toByte()
            decoded2 = -1
            ready = 1
        }
        while (ready < len - 2) {
            var first = -1
            var second = -1
            var third = -1
            var fourth = -1
            mainLoop@ while (bufferLength >= 0) {
                while (bufferLength > 0) {
                    bufferLength--
                    val digit = decode(buffer[bufferOffset++])
                    if (digit != -1) {
                        when {
                            first == -1 -> first = digit
                            second == -1 -> second = digit
                            third == -1 -> third = digit
                            else -> {
                                fourth = digit
                                break@mainLoop
                            }
                        }
                    }
                }
                fillBuffer()
            }
            if (first == -1) {
                return if (ready > 0) ready else -1
            }
            b[off + ready] = ((first shl 2) or (second shr 4)).toByte()
            b[off + ready + 1] = ((second shl 4) or (third shr 2)).toByte()
            b[off + ready + 2] = ((third shl 6) or fourth).toByte()
            ready += 3
        }
        fillDecodedBuffer()
        while (ready < len) {
            val num = read()
            if (num == -1) {
                return if (ready > 0) ready else -1
            }
            b[off + ready] = num.toByte()
            ++ready
        }
        return len
    }

    private fun fillDecodedBuffer() {
        var first = -1
        var second = -1
        var third = -1
        var fourth = -1
        mainLoop@ while (bufferLength >= 0) {
            while (bufferLength > 0) {
                bufferLength--
                val digit = decode(buffer[bufferOffset++])
                if (digit != -1) {
                    when {
                        first == -1 -> first = digit
                        second == -1 -> second = digit
                        third == -1 -> third = digit
                        else -> {
                            fourth = digit
                            break@mainLoop
                        }
                    }
                }
            }
            fillBuffer()
        }
        if (first != -1) {
            decoded0 = (first shl 2) or (second shr 4)
            decoded1 = 0xFF and ((second shl 4) or (third shr 2))
            decoded2 = 0xFF and ((third shl 6) or fourth)
        }
    }

    private fun fillBuffer() {
        bufferLength = baseStream.read(buffer)
        bufferOffset = 0
    }

    private companion object {
        private fun decode(b: Byte): Int {
            val value = b.toInt()
            return when (value) {
                in 'A'.code..'Z'.code -> value - 'A'.code
                in 'a'.code..'z'.code -> value - 'a'.code + 26
                in '0'.code..'9'.code -> value - '0'.code + 52
                '+'.code -> 62
                '/'.code -> 63
                '='.code -> 64
                else -> -1
            }
        }
    }
}
