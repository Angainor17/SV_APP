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

package org.geometerplus.fbreader.formats.fb2

import org.geometerplus.zlibrary.core.filesystem.ZLFile
import org.geometerplus.zlibrary.core.xml.ZLStringMap
import org.geometerplus.zlibrary.core.xml.ZLXMLProcessor
import org.geometerplus.zlibrary.core.xml.ZLXMLReaderAdapter
import java.io.IOException

class FB2AnnotationReader : ZLXMLReaderAdapter() {
    private val buffer = StringBuilder()
    private var readState = READ_NOTHING

    override fun dontCacheAttributeValues(): Boolean = true

    fun readAnnotation(file: ZLFile): String? {
        readState = READ_NOTHING
        buffer.delete(0, buffer.length)
        if (readDocument(file)) {
            val len = buffer.length
            if (len > 1) {
                if (buffer[len - 1] == '\n') {
                    buffer.delete(len - 1, len)
                }
                return buffer.toString()
            }
        }
        return null
    }

    override fun startElementHandler(tag: String, attributes: ZLStringMap): Boolean {
        if ("body".equals(tag, ignoreCase = true)) {
            return true
        } else if ("annotation".equals(tag, ignoreCase = true)) {
            readState = READ_ANNOTATION
        } else if (readState == READ_ANNOTATION) {
            // TODO: add tag to buffer
            buffer.append(" ")
        }
        return false
    }

    override fun endElementHandler(tag: String): Boolean {
        if (readState != READ_ANNOTATION) {
            return false
        }
        if ("annotation".equals(tag, ignoreCase = true)) {
            return true
        } else if ("p".equals(tag, ignoreCase = true)) {
            buffer.append("\n")
        } else {
            // TODO: add tag to buffer
            buffer.append(" ")
        }
        return false
    }

    override fun characterDataHandler(ch: CharArray, start: Int, length: Int) {
        if (readState == READ_ANNOTATION) {
            buffer.append(String(ch, start, length).trim())
        }
    }

    private fun readDocument(file: ZLFile): Boolean =
        try {
            ZLXMLProcessor.read(this, file, 512)
            true
        } catch (e: IOException) {
            false
        }

    companion object {
        private const val READ_NOTHING = 0
        private const val READ_ANNOTATION = 1
    }
}
