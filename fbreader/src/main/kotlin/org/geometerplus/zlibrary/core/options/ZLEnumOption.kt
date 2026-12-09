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

package org.geometerplus.zlibrary.core.options

class ZLEnumOption<T : Enum<T>>(
    group: String,
    optionName: String,
    private val defaultValue: T,
) : ZLOption(group, optionName, defaultValue.toString()) {

    private var value: T? = null
    private var stringValue: String? = null
    private val enumClass: Class<T> = defaultValue.declaringJavaClass

    fun getValue(): T {
        val rawValue = getConfigValue()
        if (rawValue != stringValue) {
            stringValue = rawValue
            try {
                this.value = java.lang.Enum.valueOf(enumClass, rawValue)
            } catch (t: Throwable) {
            }
        }
        return value ?: defaultValue
    }

    fun setValue(value: T?) {
        if (value == null) {
            return
        }
        this.value = value
        stringValue = value.toString()
        setConfigValue(value.toString())
    }
}
