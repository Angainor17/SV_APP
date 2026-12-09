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

package org.geometerplus.zlibrary.text.view

import org.geometerplus.zlibrary.core.image.ZLImageManager
import org.geometerplus.zlibrary.core.resources.ZLResource
import org.geometerplus.zlibrary.text.model.ZLTextMark
import org.geometerplus.zlibrary.text.model.ZLTextModel
import org.geometerplus.zlibrary.text.model.ZLTextOtherStyleEntry
import org.geometerplus.zlibrary.text.model.ZLTextParagraph
import org.geometerplus.zlibrary.text.model.ZLTextStyleEntry
import org.vimgadgets.linebreak.LineBreaker

class ZLTextParagraphCursor internal constructor(
    cManager: CursorManager,
    val Model: ZLTextModel,
    index: Int,
) {
    internal val cursorManager: CursorManager = cManager

    val index: Int = minOf(index, Model.getParagraphsNumber() - 1)

    private val elements = ArrayList<ZLTextElement>()

    init {
        fill()
    }

    constructor(model: ZLTextModel, index: Int) : this(CursorManager(model, null), model, index)

    fun fill() {
        val paragraph = Model.getParagraph(index)!!
        when (paragraph.getKind()) {
            ZLTextParagraph.Kind.TEXT_PARAGRAPH ->
                Processor(
                    paragraph,
                    cursorManager.ExtensionManager,
                    LineBreaker(Model.getLanguage()!!),
                    Model.getMarks(),
                    index,
                    elements,
                ).fill()

            ZLTextParagraph.Kind.EMPTY_LINE_PARAGRAPH ->
                elements.add(ZLTextWord(SPACE_ARRAY, 0, 1, 0))

            ZLTextParagraph.Kind.ENCRYPTED_SECTION_PARAGRAPH -> {
                val entry = ZLTextOtherStyleEntry()
                entry.setFontModifier(ZLTextStyleEntry.FontModifier.FONT_MODIFIER_BOLD, true)
                elements.add(ZLTextStyleElement(entry))
                elements.add(ZLTextWord(ZLResource.resource("drm").getResource("encryptedSection").getValue(), 0))
            }

            else -> {}
        }
    }

    fun clear() {
        elements.clear()
    }

    fun isFirst(): Boolean = index == 0

    fun isLast(): Boolean = index + 1 >= Model.getParagraphsNumber()

    fun isLikeEndOfSection(): Boolean =
        when (Model.getParagraph(index)!!.getKind()) {
            ZLTextParagraph.Kind.END_OF_SECTION_PARAGRAPH,
            ZLTextParagraph.Kind.PSEUDO_END_OF_SECTION_PARAGRAPH,
            -> true

            else -> false
        }

    fun isEndOfSection(): Boolean =
        Model.getParagraph(index)!!.getKind() == ZLTextParagraph.Kind.END_OF_SECTION_PARAGRAPH

    fun getParagraphLength(): Int = elements.size

    fun previous(): ZLTextParagraphCursor? =
        if (isFirst()) null else cursorManager.get(index - 1)

    fun next(): ZLTextParagraphCursor? =
        if (isLast()) null else cursorManager.get(index + 1)

    fun getElement(index: Int): ZLTextElement? =
        try {
            elements[index]
        } catch (e: IndexOutOfBoundsException) {
            null
        }

    fun getParagraph(): ZLTextParagraph? = Model.getParagraph(index)

    override fun toString(): String =
        "ZLTextParagraphCursor [$index (0..${elements.size})]"

    private companion object {
        private val SPACE_ARRAY = charArrayOf(' ')
    }

    private class Processor(
        private val paragraph: ZLTextParagraph,
        private val extManager: ExtensionElementManager?,
        private val lineBreaker: LineBreaker,
        private val marks: List<ZLTextMark>,
        paragraphIndex: Int,
        private val elements: ArrayList<ZLTextElement>,
    ) {
        private var offset = 0
        private var firstMark = 0
        private var lastMark = 0

        init {
            val mark = ZLTextMark(paragraphIndex, 0, 0)
            var i = 0
            while (i < marks.size) {
                if (marks[i].compareTo(mark) >= 0) {
                    break
                }
                i++
            }
            firstMark = i
            lastMark = firstMark
            while (lastMark != marks.size && marks[lastMark].paragraphIndex == paragraphIndex) {
                lastMark++
            }
        }

        fun fill() {
            var hyperlinkDepth = 0
            var hyperlink: ZLTextHyperlink? = null

            val elements = this.elements
            val it = paragraph.iterator()!!
            while (it.next()) {
                when (it.getType()) {
                    ZLTextParagraph.Entry.TEXT ->
                        processTextEntry(it.getTextData(), it.getTextOffset(), it.getTextLength(), hyperlink)

                    ZLTextParagraph.Entry.CONTROL -> {
                        if (hyperlink != null) {
                            hyperlinkDepth += if (it.getControlIsStart()) 1 else -1
                            if (hyperlinkDepth == 0) {
                                hyperlink = null
                            }
                        }
                        elements.add(ZLTextControlElement.get(it.getControlKind(), it.getControlIsStart()))
                    }

                    ZLTextParagraph.Entry.HYPERLINK_CONTROL -> {
                        val hyperlinkType = it.getHyperlinkType()
                        if (hyperlinkType != 0.toByte()) {
                            val control = ZLTextHyperlinkControlElement(
                                it.getControlKind(), hyperlinkType, it.getHyperlinkId(),
                            )
                            elements.add(control)
                            hyperlink = control.Hyperlink
                            hyperlinkDepth = 1
                        }
                    }

                    ZLTextParagraph.Entry.IMAGE -> {
                        val imageEntry = it.getImageEntry()
                        val image = imageEntry.image
                        if (image != null) {
                            val data = ZLImageManager.Instance().getImageData(image)
                            if (data != null) {
                                if (hyperlink != null) {
                                    hyperlink.addElementIndex(elements.size)
                                }
                                elements.add(
                                    ZLTextImageElement(imageEntry.id, data, image.getURI(), imageEntry.isCover),
                                )
                            }
                        }
                    }

                    ZLTextParagraph.Entry.AUDIO -> {}

                    ZLTextParagraph.Entry.VIDEO ->
                        elements.add(ZLTextVideoElement(it.getVideoEntry().sources()))

                    ZLTextParagraph.Entry.EXTENSION -> {
                        val extManager = this.extManager
                        if (extManager != null) {
                            elements.addAll(extManager.getElements(it.getExtensionEntry()))
                        }
                    }

                    ZLTextParagraph.Entry.STYLE_CSS,
                    ZLTextParagraph.Entry.STYLE_OTHER,
                    ->
                        elements.add(ZLTextStyleElement(it.getStyleEntry()))

                    ZLTextParagraph.Entry.STYLE_CLOSE ->
                        elements.add(ZLTextElement.StyleClose)

                    ZLTextParagraph.Entry.FIXED_HSPACE ->
                        elements.add(ZLTextFixedHSpaceElement.getElement(it.getFixedHSpaceLength()))
                }
            }
        }

        private fun processTextEntry(
            data: CharArray,
            dataOffset: Int,
            length: Int,
            hyperlink: ZLTextHyperlink?,
        ) {
            if (length != 0) {
                if (ourBreaks.size < length) {
                    ourBreaks = ByteArray(length)
                }
                val breaks = ourBreaks
                lineBreaker.setLineBreaks(data, dataOffset, length, breaks)

                val hSpace = ZLTextElement.HSpace
                val nbSpace = ZLTextElement.NBSpace
                val elements = this.elements
                var ch = ' '
                var previousChar = ' '
                var spaceState = NO_SPACE
                var wordStart = 0
                var index = 0
                while (index < length) {
                    previousChar = ch
                    ch = data[dataOffset + index]
                    if (Character.isWhitespace(ch)) {
                        if (index > 0 && spaceState == NO_SPACE) {
                            addWord(data, dataOffset + wordStart, index - wordStart, offset + wordStart, hyperlink)
                        }
                        spaceState = SPACE
                    } else if (Character.isSpaceChar(ch)) {
                        if (index > 0 && spaceState == NO_SPACE) {
                            addWord(data, dataOffset + wordStart, index - wordStart, offset + wordStart, hyperlink)
                        }
                        elements.add(nbSpace)
                        if (spaceState != SPACE) {
                            spaceState = NON_BREAKABLE_SPACE
                        }
                    } else {
                        when (spaceState) {
                            SPACE -> {
                                elements.add(hSpace)
                                wordStart = index
                            }

                            NON_BREAKABLE_SPACE ->
                                wordStart = index

                            NO_SPACE -> {
                                if (index > 0 &&
                                    breaks[index - 1].toInt() != LineBreaker.NOBREAK.toInt() &&
                                    previousChar != '-' &&
                                    index != wordStart
                                ) {
                                    addWord(
                                        data, dataOffset + wordStart, index - wordStart,
                                        offset + wordStart, hyperlink,
                                    )
                                    wordStart = index
                                }
                            }
                        }
                        spaceState = NO_SPACE
                    }
                    ++index
                }
                when (spaceState) {
                    SPACE -> elements.add(hSpace)
                    NON_BREAKABLE_SPACE -> elements.add(nbSpace)
                    NO_SPACE ->
                        addWord(data, dataOffset + wordStart, length - wordStart, offset + wordStart, hyperlink)
                }
                offset += length
            }
        }

        private fun addWord(
            data: CharArray,
            dataOffset: Int,
            len: Int,
            paragraphOffset: Int,
            hyperlink: ZLTextHyperlink?,
        ) {
            val word = ZLTextWord(data, dataOffset, len, paragraphOffset)
            var i = firstMark
            while (i < lastMark) {
                val mark = marks[i]
                if (mark.offset < paragraphOffset + len && mark.offset + mark.length > paragraphOffset) {
                    word.addMark(mark.offset - paragraphOffset, mark.length)
                }
                i++
            }
            if (hyperlink != null) {
                hyperlink.addElementIndex(elements.size)
            }
            elements.add(word)
        }

        private companion object {
            private const val NO_SPACE = 0
            private const val SPACE = 1
            private const val NON_BREAKABLE_SPACE = 2
            private var ourBreaks = ByteArray(1024)
        }
    }
}
