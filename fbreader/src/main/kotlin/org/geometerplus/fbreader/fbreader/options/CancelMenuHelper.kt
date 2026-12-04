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

package org.geometerplus.fbreader.fbreader.options

import org.geometerplus.fbreader.book.Book
import org.geometerplus.fbreader.book.Bookmark
import org.geometerplus.fbreader.book.BookmarkQuery
import org.geometerplus.fbreader.book.IBookCollection
import org.geometerplus.zlibrary.core.options.Config
import org.geometerplus.zlibrary.core.options.ZLBooleanOption
import org.geometerplus.zlibrary.core.resources.ZLResource
import java.util.ArrayList
import java.util.Collections

class CancelMenuHelper {
    val showLibraryItemOption = ZLBooleanOption(GROUP_NAME, "library", true)

    val showPreviousBookItemOption = ZLBooleanOption(GROUP_NAME, "previousBook", false)

    val showPositionItemsOption = ZLBooleanOption(GROUP_NAME, "positions", true)

    init {
        Config.Instance().requestAllValuesForGroup(GROUP_NAME)
    }

    fun getActionsList(collection: IBookCollection<Book>): List<ActionDescription> {
        val list = ArrayList<ActionDescription>()

        if (showLibraryItemOption.getValue()) {
            list.add(ActionDescription(ActionType.library, null))
        }
        if (showPreviousBookItemOption.getValue()) {
            val previousBook = collection.getRecentBook(1)
            if (previousBook != null) {
                list.add(ActionDescription(ActionType.previousBook, previousBook.getTitle()))
            }
        }
        if (showPositionItemsOption.getValue()) {
            val currentBook = collection.getRecentBook(0)
            if (currentBook != null) {
                val bookmarks = collection.bookmarks(BookmarkQuery(currentBook, false, 3))
                Collections.sort(bookmarks, Bookmark.ByTimeComparator())
                for (b in bookmarks) {
                    list.add(BookmarkDescription(b))
                }
            }
        }
        list.add(ActionDescription(ActionType.close, null))

        return list
    }

    @Suppress("EnumEntryName")
    enum class ActionType {
        library, previousBook, returnTo, close
    }

    open class ActionDescription(type: ActionType, summary: String?) {
        val type: ActionType

        val title: String

        val summary: String?

        init {
            val resource = ZLResource.resource("cancelMenu")
            this.type = type
            this.title = resource.getResource(type.toString()).getValue()
            this.summary = summary
        }
    }

    class BookmarkDescription(b: Bookmark) : ActionDescription(ActionType.returnTo, b.getText()) {
        val bookmark: Bookmark = b
    }

    companion object {
        private const val GROUP_NAME = "CancelMenu"
    }
}
