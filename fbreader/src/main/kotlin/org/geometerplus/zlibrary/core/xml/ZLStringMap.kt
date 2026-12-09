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

package org.geometerplus.zlibrary.core.xml

import org.geometerplus.zlibrary.core.util.ZLArrayUtils

// optimized partially implemented map String -> String
// key must be interned
// there is no remove() in this implementation
// put with the same key does not remove old entry

class ZLStringMap {
    private var keys: Array<String?> = arrayOfNulls(8)
    private var values: Array<String?> = arrayOfNulls(8)
    private var size: Int = 0

    fun put(key: String, value: String) {
        val index = size++
        var current = keys
        if (current.size == index) {
            current = ZLArrayUtils.createCopy(current, index, index shl 1)
            keys = current
            values = ZLArrayUtils.createCopy(values, index, index shl 1)
        }
        current[index] = key
        values[index] = value
    }

    /*
     * Parameter `key` must be an interned string.
     */
    fun getValue(key: String): String? {
        var index = size
        if (index > 0) {
            val keys = this.keys
            while (--index >= 0) {
                if (keys[index] === key) {
                    return values[index]
                }
            }
        }
        return null
    }

    fun getSize(): Int = size

    fun getKey(index: Int): String? = keys[index]

    fun getValue(index: Int): String? = values[index]

    fun clear() {
        size = 0
    }
}
