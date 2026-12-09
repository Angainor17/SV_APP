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

package org.geometerplus.zlibrary.text.hyphenation

class ZLTextTeXHyphenationPattern(
    pattern: CharArray,
    offset: Int,
    length: Int,
    useValues: Boolean,
) {
    private val symbols: CharArray
    private val values: ByteArray?
    private var length: Int
    private var cachedHashCode: Int = 0

    init {
        if (useValues) {
            var patternLength = 0
            for (i in 0 until length) {
                val symbol = pattern[offset + i]
                if (symbol > '9' || symbol < '0') {
                    ++patternLength
                }
            }
            val symbols = CharArray(patternLength)
            val values = ByteArray(patternLength + 1)

            var k = 0
            for (i in 0 until length) {
                val sym = pattern[offset + i]
                if (sym <= '9' && sym >= '0') {
                    values[k] = (sym - '0').toByte()
                } else {
                    symbols[k] = sym
                    ++k
                }
            }

            this.length = patternLength
            this.symbols = symbols
            this.values = values
        } else {
            val symbols = CharArray(length)
            System.arraycopy(pattern, offset, symbols, 0, length)
            this.length = length
            this.symbols = symbols
            this.values = null
        }
    }

    internal fun update(pattern: CharArray, offset: Int, length: Int) {
        // We assert
        //      1. this pattern doesn't use values
        //      length <= original pattern length
        System.arraycopy(pattern, offset, symbols, 0, length)
        this.length = length
        cachedHashCode = 0
    }

    internal fun apply(mask: ByteArray, position: Int) {
        val patternLength = length
        val values = this.values!!
        var j = position
        for (i in 0..patternLength) {
            val value = values[i]
            if (mask[j] < value) {
                mask[j] = value
            }
            ++j
        }
    }

    internal fun reset(length: Int) {
        this.length = length
        cachedHashCode = 0
    }

    internal fun length(): Int = length

    override fun equals(other: Any?): Boolean {
        val pattern = other as ZLTextTeXHyphenationPattern
        val len = length
        if (len != pattern.length) {
            return false
        }
        val symbols0 = symbols
        val symbols1 = pattern.symbols
        var index = len
        while (index > 0) {
            index--
            if (symbols0[index] != symbols1[index]) {
                return false
            }
        }
        return true
    }

    override fun hashCode(): Int {
        var hash = cachedHashCode
        if (hash == 0) {
            val symbols = this.symbols
            var index = length
            while (index > 0) {
                index--
                hash *= 31
                hash += symbols[index].code
            }
            cachedHashCode = hash
        }
        return hash
    }

    override fun toString(): String {
        val buffer = StringBuilder()
        val values = this.values
        for (i in 0 until length) {
            if (values != null) {
                buffer.append(values[i].toInt())
            }
            buffer.append(symbols[i])
        }
        if (values != null) {
            buffer.append(values[length].toInt())
        }
        return buffer.toString()
    }
}
