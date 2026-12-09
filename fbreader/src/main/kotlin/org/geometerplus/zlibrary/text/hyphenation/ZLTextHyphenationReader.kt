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

import org.geometerplus.zlibrary.core.util.ZLArrayUtils
import org.geometerplus.zlibrary.core.xml.ZLStringMap
import org.geometerplus.zlibrary.core.xml.ZLXMLReaderAdapter

internal class ZLTextHyphenationReader(
    private val hyphenator: ZLTextTeXHyphenator,
) : ZLXMLReaderAdapter() {

    private var readPattern: Boolean = false
    private var buffer: CharArray = CharArray(10)
    private var bufferLength: Int = 0

    override fun startElementHandler(tag: String, attributes: ZLStringMap): Boolean {
        if (PATTERN == tag) {
            readPattern = true
        }
        return false
    }

    override fun endElementHandler(tag: String): Boolean {
        if (PATTERN == tag) {
            readPattern = false
            val len = bufferLength
            if (len != 0) {
                hyphenator.addPattern(ZLTextTeXHyphenationPattern(buffer, 0, len, true))
            }
            bufferLength = 0
        }
        return false
    }

    override fun characterDataHandler(ch: CharArray, start: Int, length: Int) {
        if (readPattern) {
            var buffer = this.buffer
            val oldLen = bufferLength
            val newLen = oldLen + length
            if (newLen > buffer.size) {
                buffer = ZLArrayUtils.createCopy(buffer, oldLen, newLen + 10)
                this.buffer = buffer
            }
            System.arraycopy(ch, start, buffer, oldLen, length)
            bufferLength = newLen
        }
    }

    companion object {
        private const val PATTERN = "pattern"
    }
}
