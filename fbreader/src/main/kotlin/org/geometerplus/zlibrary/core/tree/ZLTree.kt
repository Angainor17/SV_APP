/*
 * Copyright (C) 2009-2015 FBReader.ORG Limited <contact@fbreader.org>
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

package org.geometerplus.zlibrary.core.tree

import java.util.ArrayList
import java.util.Collections
import java.util.LinkedList
import kotlin.jvm.Volatile

@Suppress("UNCHECKED_CAST")
abstract class ZLTree<T : ZLTree<T>> : Iterable<T> {
    val parent: T?

    val level: Int

    private var size: Int = 1

    @Volatile
    private var subtrees: MutableList<T>? = null

    protected constructor() : this(null)

    protected constructor(parent: T?) : this(parent, -1)

    protected constructor(parent: T?, position: Int) {
        var pos = position
        if (pos == -1) {
            pos = if (parent == null) 0 else parent.subtrees().size
        }
        if (parent != null && (pos < 0 || pos > parent.subtrees().size)) {
            throw IndexOutOfBoundsException(
                "`position` value equals $pos but must be in range [0; ${parent.subtrees().size}]"
            )
        }
        this.parent = parent
        if (parent != null) {
            this.level = parent.level + 1
            parent.addSubtree(this as T, pos)
        } else {
            this.level = 0
        }
    }

    fun getSize(): Int = size

    fun hasChildren(): Boolean = subtrees != null && subtrees!!.isNotEmpty()

    fun subtrees(): List<T> {
        val childList = subtrees
        if (childList == null) {
            return Collections.emptyList()
        }
        synchronized(childList) {
            return ArrayList(childList)
        }
    }

    @Synchronized
    fun getTreeByParagraphNumber(index: Int): T? {
        if (index < 0 || index >= size) {
            // TODO: throw an exception?
            return null
        }
        if (index == 0) {
            return this as T
        }
        var i = index - 1
        val childList = subtrees
        if (childList != null) {
            synchronized(childList) {
                for (subtree in childList) {
                    if (subtree.size <= i) {
                        i -= subtree.size
                    } else {
                        return subtree.getTreeByParagraphNumber(i)
                    }
                }
            }
        }
        throw IllegalStateException("Tree paragraph index out of bounds: $i")
    }

    @Synchronized
    private fun addSubtree(subtree: T, position: Int) {
        var sub = subtree
        if (subtrees == null) {
            subtrees = Collections.synchronizedList(ArrayList<T>())
        }
        val subtreeSize = sub.getSize()
        synchronized(subtrees!!) {
            val thisSubtreesSize = subtrees!!.size
            var pos = position
            while (pos < thisSubtreesSize) {
                sub = subtrees!!.set(pos++, sub)
            }
            subtrees!!.add(sub)
            var parent: ZLTree<*>? = this
            while (parent != null) {
                parent.size += subtreeSize
                parent = parent.parent
            }
        }
    }

    @Synchronized
    fun moveSubtree(subtree: T, index: Int) {
        val childList = subtrees
        if (childList == null || !childList.contains(subtree)) {
            return
        }
        if (index < 0 || index >= childList.size) {
            return
        }
        childList.remove(subtree)
        childList.add(index, subtree)
    }

    fun removeSelf() {
        val subtreeSize = getSize()
        var parent: ZLTree<*>? = parent
        if (parent != null) {
            (parent.subtrees!! as MutableList<Any?>).remove(this)
            while (parent != null) {
                parent.size -= subtreeSize
                parent = parent.parent
            }
        }
    }

    fun clear() {
        val subtreesSize = size - 1
        subtrees?.clear()
        size = 1
        if (subtreesSize > 0) {
            var parent: ZLTree<*>? = parent
            while (parent != null) {
                parent.size -= subtreesSize
                parent = parent.parent
            }
        }
    }

    override fun iterator(): Iterator<T> = TreeIterator(Int.MAX_VALUE)

    fun allSubtrees(maxLevel: Int): Iterable<T> =
        object : Iterable<T> {
            override fun iterator(): Iterator<T> = TreeIterator(maxLevel)
        }

    private inner class TreeIterator(private val maxLevel: Int) : Iterator<T> {
        private val indexStack = LinkedList<Int>()
        private var currentElement: T? = this@ZLTree as T

        override fun hasNext(): Boolean = currentElement != null

        override fun next(): T {
            val element = currentElement!!
            if (element.hasChildren() && element.level < maxLevel) {
                currentElement = element.subtrees!![0]
                indexStack.add(0)
            } else {
                var parent = element
                while (indexStack.isNotEmpty()) {
                    val index = indexStack.removeLast() + 1
                    parent = parent.parent!!
                    synchronized(parent.subtrees!!) {
                        if (parent.subtrees!!.size > index) {
                            currentElement = parent.subtrees!![index]
                            indexStack.add(index)
                            break
                        }
                    }
                }
                if (indexStack.isEmpty()) {
                    currentElement = null
                }
            }
            return element
        }

    }
}
