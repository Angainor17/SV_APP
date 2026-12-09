/*
 * Copyright (C) 2012-2015 FBReader.ORG Limited <contact@fbreader.org>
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

package org.geometerplus.zlibrary.core.filetypes

import org.geometerplus.zlibrary.core.filesystem.ZLFile
import org.geometerplus.zlibrary.core.util.MimeType

class SimpleFileType(
    id: String,
    private val extension: String,
    private val mimeTypes: List<MimeType>
) : FileType(id) {

    override fun acceptsFile(file: ZLFile): Boolean =
        extension.equals(file.getExtension(), ignoreCase = true)

    override fun mimeTypes(): List<MimeType> = mimeTypes

    override fun mimeType(file: ZLFile): MimeType =
        if (acceptsFile(file)) mimeTypes[0] else MimeType.NULL

    override fun defaultExtension(mime: MimeType): String = extension

    override fun toString(): String = "SimpleFileType [$Id]"
}
