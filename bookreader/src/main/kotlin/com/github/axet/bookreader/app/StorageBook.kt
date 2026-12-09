package com.github.axet.bookreader.app

import android.content.Context
import android.net.Uri
import com.github.axet.androidlibrary.app.Storage as AxetStorage
import java.io.File
import org.geometerplus.fbreader.book.Book as FbBook

open class FBook {
    var tmp: File? = null

    var book: FbBook? = null

    var info: RecentInfo? = null

    open fun close() {
        tmp?.delete()
        tmp = null
        book = null
    }
}

open class Book {
    var url: Uri? = null

    var ext: String? = null

    var md5: String? = null // can be filename if user renamed file

    var info: RecentInfo? = null

    var cover: File? = null

    constructor()

    constructor(context: Context, u: Uri) {
        val name = AxetStorage.getName(context, u)
        url = u
        md5 = AxetStorage.getNameNoExt(name)
        ext = AxetStorage.getExt(name)
    }
}
