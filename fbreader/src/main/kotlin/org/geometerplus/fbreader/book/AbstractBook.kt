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

package org.geometerplus.fbreader.book

import org.fbreader.util.ComparisonUtil
import org.geometerplus.fbreader.sort.TitledEntity
import org.geometerplus.zlibrary.core.util.MiscUtil
import org.geometerplus.zlibrary.core.util.RationalNumber
import java.math.BigDecimal

abstract class AbstractBook internal constructor(
    id: Long,
    title: String?,
    encoding: String?,
    language: String?,
) : TitledEntity<AbstractBook>(title) {

    @Volatile
    var hasBookmark: Boolean = false

    @Volatile
    private var id: Long = id

    @Volatile
    internal var encoding: String? = encoding

    @Volatile
    internal var language: String? = language

    @Volatile
    internal var authors: MutableList<Author>? = null

    @Volatile
    internal var tags: MutableList<Tag>? = null

    @Volatile
    private var labels: MutableList<Label>? = null

    @Volatile
    internal var seriesInfo: SeriesInfo? = null

    @Volatile
    internal var uids: MutableList<UID>? = null

    @Volatile
    private var progress: RationalNumber? = null

    @Volatile
    internal var saveState: SaveState = SaveState.Saved

    abstract fun getPath(): String

    fun updateFrom(book: AbstractBook?) {
        if (book == null || id != book.id) {
            return
        }
        setTitle(book.getTitle())
        setEncoding(book.encoding)
        setLanguage(book.language)
        if (!ComparisonUtil.equal(authors, book.authors)) {
            authors = book.authors?.let { ArrayList(it) }
            saveState = SaveState.NotSaved
        }
        if (!ComparisonUtil.equal(tags, book.tags)) {
            tags = book.tags?.let { ArrayList(it) }
            saveState = SaveState.NotSaved
        }
        if (!MiscUtil.listsEquals(labels, book.labels)) {
            labels = book.labels?.let { ArrayList(it) }
            saveState = SaveState.NotSaved
        }
        if (!ComparisonUtil.equal(seriesInfo, book.seriesInfo)) {
            seriesInfo = book.seriesInfo
            saveState = SaveState.NotSaved
        }
        if (!MiscUtil.listsEquals(uids, book.uids)) {
            uids = book.uids?.let { ArrayList(it) }
            saveState = SaveState.NotSaved
        }
        setProgress(book.progress)
        if (hasBookmark != book.hasBookmark) {
            hasBookmark = book.hasBookmark
            saveState = SaveState.NotSaved
        }
    }

    fun authors(): List<Author> = authors ?: emptyList()

    fun authorsString(separator: String): String? {
        val authors = this.authors
        if (authors == null || authors.isEmpty()) {
            return null
        }

        val buffer = StringBuilder()
        var first = true
        for (a in authors) {
            if (!first) {
                buffer.append(separator)
            }
            buffer.append(a.DisplayName)
            first = false
        }
        return buffer.toString()
    }

    fun addAuthorWithNoCheck(author: Author) {
        val authors = this.authors ?: ArrayList<Author>().also { this.authors = it }
        authors.add(author)
    }

    fun removeAllAuthors() {
        if (authors != null) {
            authors = null
            saveState = SaveState.NotSaved
        }
    }

    fun addAuthor(author: Author?) {
        if (author == null) {
            return
        }
        val authors = this.authors ?: ArrayList<Author>().also { this.authors = it }
        if (!authors.contains(author)) {
            authors.add(author)
            saveState = SaveState.NotSaved
        }
    }

    fun addAuthor(name: String?) {
        addAuthor(name, null)
    }

    fun addAuthor(name: String?, sortKey: String?) {
        addAuthor(Author.create(name, sortKey))
    }

    fun getId(): Long = id

    override fun setTitle(title: String?) {
        if (title == null) {
            return
        }
        val t = title.trim()
        if (t.isEmpty()) {
            return
        }
        if (getTitle() != t) {
            super.setTitle(t)
            saveState = SaveState.NotSaved
        }
    }

    fun getSeriesInfo(): SeriesInfo? = seriesInfo

    fun setSeriesInfoWithNoCheck(name: String?, index: String?) {
        seriesInfo = SeriesInfo.createSeriesInfo(name, index)
    }

    fun setSeriesInfo(name: String?, index: String?) {
        setSeriesInfo(name, SeriesInfo.createIndex(index))
    }

    fun setSeriesInfo(name: String?, index: BigDecimal?) {
        val seriesInfo = this.seriesInfo
        if (seriesInfo == null) {
            if (name != null) {
                this.seriesInfo = SeriesInfo(name, index)
                saveState = SaveState.NotSaved
            }
        } else if (name == null) {
            this.seriesInfo = null
            saveState = SaveState.NotSaved
        } else if (name != seriesInfo.series.getTitle() || seriesInfo.index !== index) {
            this.seriesInfo = SeriesInfo(name, index)
            saveState = SaveState.NotSaved
        }
    }

    override fun getLanguage(): String = language ?: ""

    fun setLanguage(newLanguage: String?) {
        if (!ComparisonUtil.equal(language, newLanguage)) {
            language = newLanguage
            resetSortKey()
            saveState = SaveState.NotSaved
        }
    }

    fun getEncodingNoDetection(): String? = encoding

    fun setEncoding(newEncoding: String?) {
        if (!ComparisonUtil.equal(encoding, newEncoding)) {
            encoding = newEncoding
            saveState = SaveState.NotSaved
        }
    }

    fun tags(): List<Tag> = tags ?: emptyList()

    fun tagsString(separator: String): String? {
        val tags = this.tags
        if (tags == null || tags.isEmpty()) {
            return null
        }

        val tagNames = HashSet<String>()
        val buffer = StringBuilder()
        var first = true
        for (t in tags) {
            if (!first) {
                buffer.append(separator)
            }
            if (!tagNames.contains(t.Name)) {
                tagNames.add(t.Name)
                buffer.append(t.Name)
                first = false
            }
        }
        return buffer.toString()
    }

    fun addTagWithNoCheck(tag: Tag) {
        val tags = this.tags ?: ArrayList<Tag>().also { this.tags = it }
        tags.add(tag)
    }

    fun removeAllTags() {
        if (tags != null) {
            tags = null
            saveState = SaveState.NotSaved
        }
    }

    fun addTag(tag: Tag?) {
        if (tag != null) {
            val tags = this.tags ?: ArrayList<Tag>().also { this.tags = it }
            if (!tags.contains(tag)) {
                tags.add(tag)
                saveState = SaveState.NotSaved
            }
        }
    }

    fun addTag(tagName: String?) {
        addTag(Tag.getTag(null, tagName))
    }

    fun hasLabel(name: String): Boolean {
        for (l in labels()) {
            if (name == l.Name) {
                return true
            }
        }
        return false
    }

    fun labels(): List<Label> = labels ?: emptyList()

    fun addLabelWithNoCheck(label: Label) {
        val list = labels ?: ArrayList<Label>().also { labels = it }
        list.add(label)
    }

    fun addNewLabel(label: String) {
        addLabel(Label(label))
    }

    fun addLabel(label: Label) {
        val list = labels ?: ArrayList<Label>().also { labels = it }
        if (!list.contains(label)) {
            list.add(label)
            saveState = SaveState.NotSaved
        }
    }

    fun removeLabel(label: String) {
        val list = labels
        if (list != null && list.remove(Label(label))) {
            saveState = SaveState.NotSaved
        }
    }

    fun uids(): List<UID> = uids ?: emptyList()

    fun addUid(type: String, id: String) {
        addUid(UID(type, id))
    }

    fun addUidWithNoCheck(uid: UID?) {
        if (uid == null) {
            return
        }
        val uids = this.uids ?: ArrayList<UID>().also { this.uids = it }
        uids.add(uid)
    }

    fun addUid(uid: UID?) {
        if (uid == null) {
            return
        }
        val uids = this.uids ?: ArrayList<UID>().also { this.uids = it }
        if (!uids.contains(uid)) {
            uids.add(uid)
            saveState = SaveState.NotSaved
        }
    }

    fun matchesUid(uid: UID): Boolean = uids?.contains(uid) ?: false

    fun getProgress(): RationalNumber? = progress

    fun setProgress(progress: RationalNumber?) {
        if (!ComparisonUtil.equal(this.progress, progress)) {
            this.progress = progress
            if (saveState == SaveState.Saved) {
                saveState = SaveState.ProgressNotSaved
            }
        }
    }

    fun setProgressWithNoCheck(progress: RationalNumber?) {
        this.progress = progress
    }

    fun matches(pattern: String): Boolean {
        if (MiscUtil.matchesIgnoreCase(getTitle(), pattern)) {
            return true
        }
        val seriesInfo = this.seriesInfo
        if (seriesInfo != null && MiscUtil.matchesIgnoreCase(seriesInfo.series.getTitle(), pattern)) {
            return true
        }
        val authors = this.authors
        if (authors != null) {
            for (author in authors) {
                if (MiscUtil.matchesIgnoreCase(author.DisplayName, pattern)) {
                    return true
                }
            }
        }
        val tags = this.tags
        if (tags != null) {
            for (tag in tags) {
                if (MiscUtil.matchesIgnoreCase(tag.Name, pattern)) {
                    return true
                }
            }
        }

        var fileName = getPath()
        // first archive delimiter
        var index = fileName.indexOf(":")
        // last path delimiter before first archive delimiter
        if (index == -1) {
            index = fileName.lastIndexOf("/")
        } else {
            index = fileName.lastIndexOf("/", index)
        }
        fileName = fileName.substring(index + 1)
        return MiscUtil.matchesIgnoreCase(fileName, pattern)
    }

    override fun toString(): String =
        javaClass.name + "[" + getPath() + ", " + id + ", " + getTitle() + "]"

    internal enum class SaveState {
        Saved,
        ProgressNotSaved,
        NotSaved,
    }

    companion object {
        const val FAVORITE_LABEL = "favorite"
        const val READ_LABEL = "read"
        const val SYNCHRONISED_LABEL = "sync-success"
        const val SYNC_FAILURE_LABEL = "sync-failure"
        const val SYNC_DELETED_LABEL = "sync-deleted"
        const val SYNC_TOSYNC_LABEL = "sync-tosync"
    }
}
