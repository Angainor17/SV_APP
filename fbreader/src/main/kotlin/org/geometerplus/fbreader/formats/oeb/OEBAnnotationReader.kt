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

package org.geometerplus.fbreader.formats.oeb

import org.geometerplus.zlibrary.core.constants.XMLNamespaces
import org.geometerplus.zlibrary.core.filesystem.ZLFile
import org.geometerplus.zlibrary.core.xml.ZLStringMap
import org.geometerplus.zlibrary.core.xml.ZLXMLProcessor
import org.geometerplus.zlibrary.core.xml.ZLXMLReaderAdapter
import java.io.IOException
import java.util.Locale

internal class OEBAnnotationReader : ZLXMLReaderAdapter(), XMLNamespaces {
    private val buffer = StringBuilder()
    private var readState = READ_NONE

    fun readAnnotation(file: ZLFile): String? {
        readState = READ_NONE
        buffer.delete(0, buffer.length)

        try {
            ZLXMLProcessor.read(this, file, 512)
            val len = buffer.length
            if (len > 1) {
                if (buffer[len - 1] == '\n') {
                    buffer.delete(len - 1, len)
                }
                return buffer.toString()
            }
            return null
        } catch (e: IOException) {
            return null
        }
    }

    override fun processNamespaces(): Boolean = true

    override fun startElementHandler(tag: String, attributes: ZLStringMap): Boolean {
        val lower = tag.lowercase(Locale.ROOT)
        if (testTag(XMLNamespaces.DublinCore, "description", lower) ||
            testTag(XMLNamespaces.DublinCoreLegacy, "description", lower)
        ) {
            readState = READ_DESCRIPTION
        } else if (readState == READ_DESCRIPTION) {
            // TODO: process tags
            buffer.append(" ")
        }
        return false
    }

    override fun characterDataHandler(ch: CharArray, start: Int, length: Int) {
        if (readState == READ_DESCRIPTION) {
            buffer.append(String(ch, start, length).trim())
        }
    }

    override fun endElementHandler(tag: String): Boolean {
        if (readState != READ_DESCRIPTION) {
            return false
        }
        val lower = tag.lowercase(Locale.ROOT)
        if (testTag(XMLNamespaces.DublinCore, "description", lower) ||
            testTag(XMLNamespaces.DublinCoreLegacy, "description", lower)
        ) {
            return true
        }
        // TODO: process tags
        buffer.append(" ")
        return false
    }

    companion object {
        private const val READ_NONE = 0
        private const val READ_DESCRIPTION = 1
    }
}
