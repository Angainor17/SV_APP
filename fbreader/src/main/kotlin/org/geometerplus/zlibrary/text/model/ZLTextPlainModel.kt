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

package org.geometerplus.zlibrary.text.model

import org.geometerplus.zlibrary.core.fonts.FontManager
import org.geometerplus.zlibrary.core.image.ZLImage
import org.geometerplus.zlibrary.core.util.ZLSearchPattern
import org.geometerplus.zlibrary.core.util.ZLSearchUtil

class ZLTextPlainModel(
    private val id: String,
    private val language: String,
    private val paragraphsNumber: Int,
    private val startEntryIndices: IntArray,
    private val startEntryOffsets: IntArray,
    private val paragraphLengths: IntArray,
    private val textSizes: IntArray,
    private val paragraphKinds: ByteArray,
    directoryName: String,
    fileExtension: String,
    blocksNumber: Int,
    private val imageMap: Map<String, ZLImage>,
    private val fontManager: FontManager,
) : ZLTextModel, ZLTextStyleEntry.Feature {

    private val storage = CachedCharStorage(directoryName, fileExtension, blocksNumber)
    private var marks: ArrayList<ZLTextMark>? = null

    override fun getId(): String? = id

    override fun getLanguage(): String? = language

    override fun getFirstMark(): ZLTextMark? {
        val marks = this.marks
        return if (marks == null || marks.isEmpty()) null else marks[0]
    }

    override fun getLastMark(): ZLTextMark? {
        val marks = this.marks
        return if (marks == null || marks.isEmpty()) null else marks[marks.size - 1]
    }

    override fun getNextMark(position: ZLTextMark): ZLTextMark? {
        val marks = this.marks ?: return null

        var mark: ZLTextMark? = null
        for (current in marks) {
            if (current.compareTo(position) >= 0) {
                if (mark == null || mark.compareTo(current) > 0) {
                    mark = current
                }
            }
        }
        return mark
    }

    override fun getPreviousMark(position: ZLTextMark): ZLTextMark? {
        val marks = this.marks ?: return null

        var mark: ZLTextMark? = null
        for (current in marks) {
            if (current.compareTo(position) < 0) {
                if (mark == null || mark.compareTo(current) < 0) {
                    mark = current
                }
            }
        }
        return mark
    }

    override fun search(text: String, startIndex: Int, endIndex: Int, ignoreCase: Boolean): Int {
        var count = 0
        val pattern = ZLSearchPattern(text, ignoreCase)
        val found = ArrayList<ZLTextMark>()
        marks = found
        var start = startIndex
        if (start > paragraphsNumber) {
            start = paragraphsNumber
        }
        var end = endIndex
        if (end > paragraphsNumber) {
            end = paragraphsNumber
        }
        var index = start
        val it = EntryIteratorImpl(index)
        while (true) {
            var offset = 0
            while (it.next()) {
                if (it.getType() == ZLTextParagraph.Entry.TEXT) {
                    val textData = it.getTextData()
                    val textOffset = it.getTextOffset()
                    val textLength = it.getTextLength()
                    var res = ZLSearchUtil.find(textData, textOffset, textLength, pattern)
                    while (res != null) {
                        found.add(ZLTextMark(index, offset + res.Start, res.Length))
                        ++count
                        res = ZLSearchUtil.find(textData, textOffset, textLength, pattern, res.Start + 1)
                    }
                    offset += textLength
                }
            }
            if (++index >= end) {
                break
            }
            it.reset(index)
        }
        return count
    }

    override fun getMarks(): List<ZLTextMark> = marks ?: emptyList()

    override fun removeAllMarks() {
        marks = null
    }

    override fun getParagraphsNumber(): Int = paragraphsNumber

    override fun getParagraph(index: Int): ZLTextParagraph {
        val kind = paragraphKinds[index]
        return if (kind == ZLTextParagraph.Kind.TEXT_PARAGRAPH) {
            ZLTextParagraphImpl(this, index)
        } else {
            ZLTextSpecialParagraphImpl(kind, this, index)
        }
    }

    override fun getTextLength(index: Int): Int {
        if (textSizes.isEmpty()) {
            return 0
        }
        return textSizes[maxOf(minOf(index, paragraphsNumber - 1), 0)]
    }

    override fun findParagraphByTextLength(length: Int): Int {
        val index = binarySearch(textSizes, paragraphsNumber, length)
        if (index >= 0) {
            return index
        }
        return minOf(-index - 1, paragraphsNumber - 1)
    }

    internal inner class EntryIteratorImpl(index: Int) : ZLTextParagraph.EntryIterator {
        private var dataIndex: Int = 0
        private var dataOffset: Int = 0
        private var counter: Int = 0
        private var length: Int = 0
        private var myType: Byte = 0

        // TextEntry data
        private var myTextData: CharArray? = null
        private var myTextOffset: Int = 0
        private var myTextLength: Int = 0

        // ControlEntry data
        private var controlKind: Byte = 0
        private var controlIsStart: Boolean = false

        // HyperlinkControlEntry data
        private var hyperlinkType: Byte = 0
        private var hyperlinkId: String? = null

        // ImageEntry
        private var imageEntry: ZLImageEntry? = null

        // VideoEntry
        private var videoEntry: ZLVideoEntry? = null

        // ExtensionEntry
        private var extensionEntry: ExtensionEntry? = null

        // StyleEntry
        private var styleEntry: ZLTextStyleEntry? = null

        // FixedHSpaceEntry data
        private var fixedHSpaceLength: Short = 0

        init {
            reset(index)
        }

        fun reset(index: Int) {
            counter = 0
            length = paragraphLengths[index]
            dataIndex = startEntryIndices[index]
            dataOffset = startEntryOffsets[index]
        }

        override fun getType(): Byte = myType

        override fun getTextData(): CharArray = myTextData!!

        override fun getTextOffset(): Int = myTextOffset

        override fun getTextLength(): Int = myTextLength

        override fun getControlKind(): Byte = controlKind

        override fun getControlIsStart(): Boolean = controlIsStart

        override fun getHyperlinkType(): Byte = hyperlinkType

        override fun getHyperlinkId(): String = hyperlinkId!!

        override fun getImageEntry(): ZLImageEntry = imageEntry!!

        override fun getVideoEntry(): ZLVideoEntry = videoEntry!!

        override fun getExtensionEntry(): ExtensionEntry = extensionEntry!!

        override fun getStyleEntry(): ZLTextStyleEntry = styleEntry!!

        override fun getFixedHSpaceLength(): Short = fixedHSpaceLength

        override fun next(): Boolean {
            if (counter >= length) {
                return false
            }

            var pos = dataOffset
            var data = storage.block(dataIndex) ?: return false
            if (pos >= data.size) {
                data = storage.block(++dataIndex) ?: return false
                pos = 0
            }
            var first = data[pos].toShort()
            var type = first.toByte()
            if (type == 0.toByte()) {
                data = storage.block(++dataIndex) ?: return false
                pos = 0
                first = data[0].toShort()
                type = first.toByte()
            }
            myType = type
            ++pos
            when (type) {
                ZLTextParagraph.Entry.TEXT -> {
                    var textLength = data[pos++].code
                    textLength += data[pos++].code shl 16
                    textLength = minOf(textLength, data.size - pos)
                    myTextLength = textLength
                    myTextData = data
                    myTextOffset = pos
                    pos += textLength
                }

                ZLTextParagraph.Entry.CONTROL -> {
                    val kind = data[pos++].toShort()
                    controlKind = kind.toByte()
                    controlIsStart = (kind.toInt() and 0x0100) == 0x0100
                    hyperlinkType = 0
                }

                ZLTextParagraph.Entry.HYPERLINK_CONTROL -> {
                    val kind = data[pos++].toShort()
                    controlKind = kind.toByte()
                    controlIsStart = true
                    hyperlinkType = (kind.toInt() shr 8).toByte()
                    val labelLength = data[pos++].toShort()
                    hyperlinkId = String(data, pos, labelLength.toInt())
                    pos += labelLength.toInt()
                }

                ZLTextParagraph.Entry.IMAGE -> {
                    val vOffset = data[pos++].toShort()
                    val len = data[pos++].toShort()
                    val id = String(data, pos, len.toInt())
                    pos += len.toInt()
                    val isCover = data[pos++] != ' '
                    imageEntry = ZLImageEntry(imageMap, id, vOffset, isCover)
                }

                ZLTextParagraph.Entry.FIXED_HSPACE -> {
                    fixedHSpaceLength = data[pos++].toShort()
                }

                ZLTextParagraph.Entry.STYLE_CSS,
                ZLTextParagraph.Entry.STYLE_OTHER,
                -> {
                    val depth = ((first.toInt() shr 8) and 0xFF).toShort()
                    val entry =
                        if (type == ZLTextParagraph.Entry.STYLE_CSS) {
                            ZLTextCSSStyleEntry(depth)
                        } else {
                            ZLTextOtherStyleEntry()
                        }

                    val mask = data[pos++].toShort()
                    for (i in 0 until ZLTextStyleEntry.Feature.NUMBER_OF_LENGTHS) {
                        if (ZLTextStyleEntry.isFeatureSupported(mask, i)) {
                            val size = data[pos++].toShort()
                            val unit = data[pos++].toByte()
                            entry.setLength(i, size, unit)
                        }
                    }
                    if (ZLTextStyleEntry.isFeatureSupported(mask, ZLTextStyleEntry.Feature.ALIGNMENT_TYPE) ||
                        ZLTextStyleEntry.isFeatureSupported(mask, ZLTextStyleEntry.Feature.NON_LENGTH_VERTICAL_ALIGN)
                    ) {
                        val value = data[pos++].toShort()
                        if (ZLTextStyleEntry.isFeatureSupported(mask, ZLTextStyleEntry.Feature.ALIGNMENT_TYPE)) {
                            entry.setAlignmentType((value.toInt() and 0xFF).toByte())
                        }
                        if (ZLTextStyleEntry.isFeatureSupported(mask, ZLTextStyleEntry.Feature.NON_LENGTH_VERTICAL_ALIGN)) {
                            entry.setVerticalAlignCode(((value.toInt() shr 8) and 0xFF).toByte())
                        }
                    }
                    if (ZLTextStyleEntry.isFeatureSupported(mask, ZLTextStyleEntry.Feature.FONT_FAMILY)) {
                        entry.setFontFamilies(fontManager, data[pos++].toShort().toInt())
                    }
                    if (ZLTextStyleEntry.isFeatureSupported(mask, ZLTextStyleEntry.Feature.FONT_STYLE_MODIFIER)) {
                        val value = data[pos++].toShort()
                        entry.setFontModifiers(
                            (value.toInt() and 0xFF).toByte(),
                            ((value.toInt() shr 8) and 0xFF).toByte(),
                        )
                    }

                    styleEntry = entry
                }

                ZLTextParagraph.Entry.STYLE_CLOSE,
                ZLTextParagraph.Entry.RESET_BIDI,
                ZLTextParagraph.Entry.AUDIO,
                -> {
                    // No data
                }

                ZLTextParagraph.Entry.VIDEO -> {
                    videoEntry = ZLVideoEntry()
                    val mapSize = data[pos++].toShort()
                    for (i in 0 until mapSize.toInt()) {
                        var len = data[pos++].toShort()
                        val mime = String(data, pos, len.toInt())
                        pos += len.toInt()
                        len = data[pos++].toShort()
                        val src = String(data, pos, len.toInt())
                        pos += len.toInt()
                        videoEntry!!.addSource(mime, src)
                    }
                }

                ZLTextParagraph.Entry.EXTENSION -> {
                    val kindLength = data[pos++].toShort()
                    val kind = String(data, pos, kindLength.toInt())
                    pos += kindLength.toInt()

                    val map = HashMap<String, String>()
                    val dataSize = ((first.toInt() shr 8) and 0xFF).toShort()
                    for (i in 0 until dataSize.toInt()) {
                        val keyLength = data[pos++].toShort()
                        val key = String(data, pos, keyLength.toInt())
                        pos += keyLength.toInt()
                        val valueLength = data[pos++].toShort()
                        map[key] = String(data, pos, valueLength.toInt())
                        pos += valueLength.toInt()
                    }
                    extensionEntry = ExtensionEntry(kind, map)
                }
            }
            ++counter
            dataOffset = pos
            return true
        }
    }

    companion object {
        private fun binarySearch(array: IntArray, length: Int, value: Int): Int {
            var lowIndex = 0
            var highIndex = length - 1

            while (lowIndex <= highIndex) {
                val midIndex = (lowIndex + highIndex) ushr 1
                val midValue = array[midIndex]
                if (midValue > value) {
                    highIndex = midIndex - 1
                } else if (midValue < value) {
                    lowIndex = midIndex + 1
                } else {
                    return midIndex
                }
            }
            return -lowIndex - 1
        }
    }
}
