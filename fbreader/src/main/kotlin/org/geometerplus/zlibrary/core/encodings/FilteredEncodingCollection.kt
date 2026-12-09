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

package org.geometerplus.zlibrary.core.encodings

import android.util.Xml
import org.geometerplus.zlibrary.core.filesystem.ZLResourceFile
import org.xml.sax.Attributes
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.util.ArrayList
import java.util.Collections
import java.util.HashMap
import java.util.Locale

abstract class FilteredEncodingCollection : EncodingCollection() {
    private val encodings = ArrayList<Encoding>()
    private val encodingByAlias = HashMap<String, Encoding>()

    init {
        try {
            val file = ZLResourceFile.createResourceFile("encodings/Encodings.xml")
            Xml.parse(file.getInputStream(), Xml.Encoding.UTF_8, EncodingCollectionReader())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    abstract fun isEncodingSupported(name: String): Boolean

    override fun encodings(): List<Encoding> = Collections.unmodifiableList(encodings)

    override fun getEncoding(alias: String): Encoding? {
        var e = encodingByAlias[alias]
        if (e == null && isEncodingSupported(alias)) {
            e = Encoding(null, alias, alias)
            encodingByAlias[alias] = e
            encodings.add(e)
        }
        return e
    }

    override fun getEncoding(code: Int): Encoding? = getEncoding(code.toString())

    fun providesConverterFor(alias: String): Boolean =
        encodingByAlias.containsKey(alias) || isEncodingSupported(alias)

    private inner class EncodingCollectionReader : DefaultHandler() {
        private var currentFamilyName: String? = null
        private var currentEncoding: Encoding? = null

        override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
            when (localName) {
                "group" -> currentFamilyName = attributes.getValue("name")
                "encoding" -> {
                    val name = attributes.getValue("name").lowercase(Locale.ROOT)
                    val region = attributes.getValue("region")
                    if (isEncodingSupported(name)) {
                        val encoding = Encoding(currentFamilyName, name, "$name ($region)")
                        currentEncoding = encoding
                        encodings.add(encoding)
                        encodingByAlias[name] = encoding
                    } else {
                        currentEncoding = null
                    }
                }
                "code" -> {
                    val encoding = currentEncoding
                    if (encoding != null) {
                        encodingByAlias[attributes.getValue("number")] = encoding
                    }
                }
                "alias" -> {
                    val encoding = currentEncoding
                    if (encoding != null) {
                        encodingByAlias[attributes.getValue("name").lowercase(Locale.ROOT)] = encoding
                    }
                }
            }
        }
    }
}
