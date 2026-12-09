package com.github.axet.bookreader.app

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.preference.PreferenceManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import com.github.axet.androidlibrary.app.AlarmManager
import com.github.axet.androidlibrary.app.FileTypeDetector
import com.github.axet.androidlibrary.app.RarSAF
import com.github.axet.androidlibrary.app.Storage as AxetStorage
import com.github.axet.androidlibrary.net.HttpClient
import com.github.axet.androidlibrary.widgets.CacheImagesAdapter
import com.github.axet.androidlibrary.widgets.WebViewCustom
import com.github.axet.bookreader.R
import com.github.axet.bookreader.widgets.FBReaderView
import com.github.axet.wget.SpeedInfo
import de.innosystec.unrar.Archive
import de.innosystec.unrar.NativeStorage
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.UncheckedIOException
import java.util.ArrayList
import java.util.Locale
import java.util.regex.Pattern
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.apache.commons.io.IOUtils
import org.geometerplus.fbreader.book.Book as FbBook
import org.geometerplus.fbreader.book.BookUtil
import org.geometerplus.fbreader.formats.BookReadingException
import org.geometerplus.fbreader.formats.FormatPlugin
import org.geometerplus.fbreader.formats.PluginCollection
import org.geometerplus.zlibrary.core.image.ZLFileImageProxy
import org.geometerplus.zlibrary.core.image.ZLImage
import org.geometerplus.zlibrary.core.image.ZLStreamImage
import org.geometerplus.zlibrary.core.util.SystemInfo
import org.geometerplus.zlibrary.text.view.ZLTextFixedPosition
import org.geometerplus.zlibrary.text.view.ZLTextPosition
import org.geometerplus.zlibrary.text.view.ZLTextViewBase
import org.geometerplus.zlibrary.ui.android.image.ZLBitmapImage
import org.json.JSONArray
import org.json.JSONException
import timber.log.Timber

class Storage(context: Context) : AxetStorage(context) {
    companion object {
        const val MD5_SIZE = 32
        const val JSON_EXT = "json"
        const val ZIP_EXT = "zip"

        var TAG: String = Storage::class.java.name

        val SAF_RW: Int = AxetStorage.SAF_RW

        /**
         * Storage permissions for read-write access.
         * Updated for Android 13+ (API 33+) granular media permissions.
         */
        val PERMISSIONS_RW: Array<String> = PermissionHelper.STORAGE_PERMISSIONS_RW

        /**
         * Storage permissions for read-only access.
         * Updated for Android 13+ (API 33+) granular media permissions.
         */
        val PERMISSIONS_RO: Array<String> = PermissionHelper.STORAGE_PERMISSIONS_RO

        /**
         * Check if storage permissions are granted.
         * Updated for Android 13+ (API 33+) granular media permissions.
         */
        // Имя совпадает со static-методом родителя (com.github.axet.androidlibrary.app.Storage):
        // это Kotlin-обёртка, вызывающая PermissionHelper.
        fun permitted(context: Context, permissions: Array<String>): Boolean {
            return PermissionHelper.hasStoragePermissions(context, false)
        }

        fun supported(): Array<FileTypeDetector.Detector> {
            return arrayOf<FileTypeDetector.Detector>(
                FileTypeDetector.FileFB2(), FileTypeDetector.FileFB2Zip(),
                FileTypeDetector.FileEPUB(), FileTypeDetector.FileHTML(), FileTypeDetector.FileHTMLZip(),
                FileTypeDetector.FilePDF(), FileTypeDetector.FileDjvu(), FileTypeDetector.FileRTF(),
                FileTypeDetector.FileRTFZip(), FileTypeDetector.FileDoc(), FileTypeDetector.FileMobi(),
                FileTypeDetector.FileTxt(), FileTypeDetector.FileTxtZip(), FileCbz(), FileCbr()
            )
        }

        fun getPlugin(info: Info, b: FBook): FormatPlugin {
            val c = PluginCollection.Instance(info)
            val fb = b.requireBook()
            val f = BookUtil.fileByBook(fb)
            return when (f.getExtension()) {
                PDFPlugin.EXT -> PDFPlugin.create(info)
                DjvuPlugin.EXT -> DjvuPlugin.create(info)
                ComicsPlugin.CBZ, ComicsPlugin.CBR -> ComicsPlugin(info)
                else -> try {
                    BookUtil.getPlugin(c, fb)
                } catch (e: BookReadingException) {
                    throw StorageException("Unable to get format plugin for ${fb.getPath()}", e)
                }
            }
        }

        fun getAndroidId(context: Context): String {
            var id = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            if (id == null || id.isEmpty())
                id = Build.SERIAL
            return id
        }

        fun renderView(v: View): Bitmap {
            val m = v.context.resources.displayMetrics
            val w = (720 * m.density / 2).toInt()
            val h = (1280 * m.density / 2).toInt()
            val ws = View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY)
            val hs = View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            v.measure(ws, hs)
            v.layout(0, 0, v.measuredWidth, v.measuredHeight)
            val bm = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
            val c = Canvas(bm)
            v.draw(c)
            return bm
        }

        fun getTitle(book: Book, fbook: FBook): String? {
            var t: String? = fbook.requireBook().getTitle()
            if (t == book.md5)
                t = null
            return t
        }

        fun getTitle(info: RecentInfo): String {
            var s = ""
            val authors = info.authors
            if (!authors.isNullOrEmpty())
                s += authors
            val title = info.title
            if (!title.isNullOrEmpty()) {
                if (s.isNotEmpty())
                    s += " - "
                s += title
            }
            return s
        }

        fun coverFile(context: Context, book: Book): File {
            return CacheImagesAdapter.cacheUri(context, book.requireUrl())
        }

        fun recentFile(book: Book): File {
            val f = AxetStorage.getFile(book.requireUrl())
            val p = f.parentFile
            return File(p, book.requireMd5() + "." + JSON_EXT)
        }

        fun loadPosition(s: String?): ZLTextPosition? {
            if (s == null || s.isEmpty())
                return null
            return try {
                val o = JSONArray(s)
                loadPosition(o)
            } catch (e: JSONException) {
                throw StorageException("Unable to parse saved position", e)
            }
        }

        fun loadPosition(a: JSONArray?): ZLTextPosition? {
            if (a == null || a.length() == 0)
                return null
            return ZLTextFixedPosition(a.getInt(0), a.getInt(1), a.getInt(2))
        }

        fun savePosition(position: ZLTextPosition?): JSONArray? {
            if (position == null)
                return null
            val a = JSONArray()
            a.put(position.paragraphIndex)
            a.put(position.elementIndex)
            a.put(position.charIndex)
            return a
        }

        // Обёртки над static-функциями родителя com.github.axet.androidlibrary.app.Storage.
        // Вынесены в companion ради единой точки вызова из Kotlin-кода модуля.

        fun getFile(uri: Uri): File = AxetStorage.getFile(uri)

        fun exists(context: Context, uri: Uri): Boolean = AxetStorage.exists(context, uri)

        fun getName(context: Context, uri: Uri): String = AxetStorage.getName(context, uri)

        fun takePersistableUriPermission(context: Context, uri: Uri, modeFlags: Int) {
            AxetStorage.takePersistableUriPermission(context, uri, modeFlags)
        }

        fun getTypeByExt(ext: String): String = AxetStorage.getTypeByExt(ext)

        fun list(context: Context, uri: Uri): ArrayList<AxetStorage.Node> = AxetStorage.list(context, uri)
    }

    fun recentUri(book: Book): Uri {
        val url = book.requireUrl()
        val s = url.scheme
        return if (s == ContentResolver.SCHEME_CONTENT) {
            val id = book.requireMd5() + "." + JSON_EXT
            val doc = AxetStorage.getDocumentParent(context, url)
            AxetStorage.child(context, doc, id)
        } else if (s == ContentResolver.SCHEME_FILE) {
            Uri.fromFile(recentFile(book))
        } else {
            throw AxetStorage.UnknownUri()
        }
    }

    fun recentUris(book: Book): List<Uri> {
        val list = ArrayList<Uri>()
        val md5 = book.requireMd5()
        val storage = storagePath
        val s = storage.scheme
        if (s == ContentResolver.SCHEME_CONTENT) {
            val contentResolver = context.contentResolver
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(storage, DocumentsContract.getTreeDocumentId(storage))
            val childCursor = contentResolver.query(childrenUri, null, null, null, null)
            if (childCursor != null) {
                try {
                    while (childCursor.moveToNext()) {
                        val idIdx = childCursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val id = if (idIdx >= 0) childCursor.getString(idIdx) else ""
                        val tIdx = childCursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val t = if (tIdx >= 0) childCursor.getString(tIdx) else ""
                        val e = AxetStorage.getExt(t).lowercase(Locale.ROOT)
                        if (t.startsWith(md5) && e == JSON_EXT) {
                            val k = DocumentsContract.buildDocumentUriUsingTree(storage, id)
                            list.add(k)
                        }
                    }
                } finally {
                    childCursor.close()
                }
            }
        } else if (s == ContentResolver.SCHEME_FILE) {
            val dir = AxetStorage.getFile(storage)
            val ff = dir.listFiles { _, name ->
                val e = AxetStorage.getExt(name).lowercase(Locale.ROOT)
                name.startsWith(md5) && e == JSON_EXT
            }
            if (ff != null) {
                for (f in ff)
                    list.add(Uri.fromFile(f))
            }
        } else {
            throw AxetStorage.UnknownUri()
        }
        return list
    }

    fun save(book: Book) {
        val info = book.requireInfo()
        info.last = System.currentTimeMillis()
        // Сериализуем до открытия файла: ошибка сериализации не должна обнулить существующий JSON.
        val bytes = info.save(context).toString(2).toByteArray(Charsets.UTF_8)
        val u = recentUri(book)
        val s = u.scheme
        if (s == ContentResolver.SCHEME_CONTENT) {
            val root = AxetStorage.getDocumentTreeUri(u)
            val id = DocumentsContract.getTreeDocumentId(u)
            val path: String
            if (!id.contains(AxetStorage.COLON))
                path = AxetStorage.getDocumentName(context, u)
            else
                path = AxetStorage.getDocumentChildPath(u)
            val o = AxetStorage.createFile(context, root, path)
            try {
                // "rwt" обрезает файл: иначе при более коротком JSON в хвосте остаётся мусор старой версии.
                val fd = checkNotNull(context.contentResolver.openFileDescriptor(o, "rwt")) { "Unable to open $o" }
                ParcelFileDescriptor.AutoCloseOutputStream(fd).use { it.write(bytes) }
            } catch (e: Exception) {
                throw StorageException("Unable to write recent info to $u", e)
            }
        } else if (s == ContentResolver.SCHEME_FILE) {
            try {
                writeFileAtomically(AxetStorage.getFile(u), bytes)
            } catch (e: Exception) {
                throw StorageException("Unable to write recent info to $u", e)
            }
        } else {
            throw AxetStorage.UnknownUri()
        }
    }

    private fun writeFileAtomically(f: File, bytes: ByteArray) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        if (!tmp.renameTo(f)) {
            f.writeBytes(bytes)
            tmp.delete()
        }
    }

    /** Совпадает ли содержимое двух RecentInfo (без времени изменения и создания). */
    fun sameContent(a: RecentInfo, b: RecentInfo): Boolean {
        val ja = a.save(context)
        val jb = b.save(context)
        for (k in listOf("last", "created")) {
            ja.remove(k)
            jb.remove(k)
        }
        return ja.toString() == jb.toString()
    }

    /** Убирает в сторону нечитаемый JSON, чтобы его перезапись не уничтожила данные безвозвратно. Только для file://. */
    fun quarantine(uri: Uri) {
        if (uri.scheme != ContentResolver.SCHEME_FILE) return
        try {
            val f = AxetStorage.getFile(uri)
            val dst = File(f.parentFile, f.name + ".corrupt")
            dst.delete()
            f.renameTo(dst)
        } catch (e: Exception) {
            Timber.w(e, "Unable to quarantine corrupt json")
        }
    }

    fun load(uri: Uri): Book {
        return load(uri, null)
    }

    fun load(uri: Uri, progress: Progress?): Book {
        val book: Book
        var contentDisposition: String? = null
        val s = checkNotNull(uri.scheme) { "Uri has no scheme: $uri" }
        if (s == ContentResolver.SCHEME_CONTENT) {
            val resolver = context.contentResolver
            try {
                val meta = resolver.query(uri, null, null, null, null)
                if (meta != null) {
                    try {
                        if (meta.moveToFirst()) {
                            val displayNameIdx = meta.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                            if (displayNameIdx >= 0) {
                                contentDisposition = meta.getString(displayNameIdx)
                            }
                            contentDisposition = AxetStorage.getNameNoExt(contentDisposition)
                        }
                    } finally {
                        meta.close()
                    }
                }
                val fd = checkNotNull(resolver.openAssetFileDescriptor(uri, "r")) { "Unable to open $uri" }
                var stream: InputStream = AssetFileDescriptor.AutoCloseInputStream(fd)
                val len = fd.length
                stream = BufferedInputStream(stream)
                if (progress != null)
                    stream = ProgresInputstream(stream, len, progress)
                book = load(stream, uri)
                stream.close()
            } catch (e: IOException) {
                throw UncheckedIOException(e)
            }
        } else if (s.startsWith(WebViewCustom.SCHEME_HTTP)) {
            try {
                val client = HttpClient()
                val w = client.getResponse(null, uri.toString())
                val error = w.error
                if (error != null)
                    throw UncheckedIOException(IOException("Failed to download $uri: $error"))
                val disposition = w.contentDisposition
                if (disposition != null) {
                    val cp = Pattern.compile("filename=[\"]*([^\"]*)[\"]*")
                    val cm = cp.matcher(disposition)
                    if (cm.find()) {
                        contentDisposition = cm.group(1)
                        contentDisposition = AxetStorage.getNameNoExt(contentDisposition)
                    }
                }
                var stream: InputStream = BufferedInputStream(w.inputStream)
                if (progress != null)
                    stream = ProgresInputstream(stream, w.contentLength, progress)
                book = load(stream, uri)
            } catch (e: IOException) {
                throw UncheckedIOException(e)
            }
        } else {
            val f = AxetStorage.getFile(uri)
            try {
                val fis = FileInputStream(f)
                var stream: InputStream = fis
                stream = BufferedInputStream(stream)
                if (progress != null)
                    stream = ProgresInputstream(stream, fis.channel.size(), progress)
                book = load(stream, Uri.fromFile(f))
            } catch (e: IOException) {
                throw UncheckedIOException(e)
            }
        }
        val r = recentUri(book)
        if (AxetStorage.exists(context, r)) {
            try {
                book.info = RecentInfo(context, r)
            } catch (e: RuntimeException) {
                Timber.tag(TAG).e(e, "Unable to load info")
            }
        }
        val info = book.info ?: newInfo().also { book.info = it }
        load(book)
        if (info.title.isNullOrEmpty() || info.title == book.md5) {
            if (!contentDisposition.isNullOrEmpty())
                info.title = contentDisposition
            else
                info.title = AxetStorage.getNameNoExt(uri.lastPathSegment)
        }
        if (!AxetStorage.exists(context, r))
            save(book)
        return book
    }

    fun getCache(): File {
        val external = context.externalCacheDir
        return if (external == null || !AxetStorage.canWrite(external)) context.cacheDir else external
    }

    fun createTempBook(ext: String): File {
        return File.createTempFile("book", "." + ext, getCache())
    }

    fun load(inputStream: InputStream, u: Uri): Book {
        val storage = storagePath

        val s = storage.scheme

        if (s == ContentResolver.SCHEME_CONTENT && DocumentsContract.isDocumentUri(context, u)) {
            if (DocumentsContract.getDocumentId(u).startsWith(DocumentsContract.getTreeDocumentId(storage))) // else we can't get from content://storage to real path
                return Book(context, DocumentsContract.buildDocumentUriUsingTree(storage, DocumentsContract.getDocumentId(u)))
        }
        if (s == ContentResolver.SCHEME_FILE && AxetStorage.relative(storage.path, u.path) != null)
            return Book(context, u)

        var tmp = false
        var file: File? = null

        val book = Book()
        try {
            var os: OutputStream? = null

            if (u.scheme == ContentResolver.SCHEME_FILE) {
                file = AxetStorage.getFile(u)
            } else {
                file = createTempBook("tmp")
                os = BufferedOutputStream(FileOutputStream(file))
                tmp = true
            }

            val dd = supported()

            book.md5 = FileTypeDetector.detecting(context, dd, inputStream, os, u)

            for (d in dd) {
                if (d.detected) {
                    book.ext = d.ext
                    if (d is FileTypeDetector.FileTypeDetectorZipExtract.Handler) {
                        if (!tmp) { // !tmp
                            val z = file
                            file = createTempBook("tmp")
                            book.md5 = d.extract(z, file)
                            tmp = true // force to delete 'fbook.file'
                        } else { // tmp
                            val tt = createTempBook("tmp")
                            book.md5 = d.extract(file, tt)
                            file?.delete() // delete old
                            file = tt // tmp = true
                        }
                    }
                    break // priority first - more imporant
                }
            }

            if (book.ext == null)
                throw UnsupportedBookFormatException("Unsupported format: $u")

            if (book.ext == ComicsPlugin.CBR) { // handling cbz solid archives
                var cbz: File? = null
                try {
                    val archive = Archive(NativeStorage(file))
                    if (archive.mainHeader.isSolid) {
                        cbz = createTempBook("tmp")
                        val out = ZipOutputStream(BufferedOutputStream(FileOutputStream(cbz)))
                        val list = archive.fileHeaders
                        for (h in list) {
                            if (h.isDirectory)
                                continue

                            val entry = ZipEntry(RarSAF.getRarFileName(h))
                            out.putNextEntry(entry)

                            archive.extractFile(h, out)
                        }
                        out.close()
                        if (tmp)
                            file?.delete()
                        book.ext = ComicsPlugin.CBZ
                        file = cbz
                        tmp = true
                    }
                } catch (e: Exception) {
                    cbz?.delete()
                    throw UnsupportedBookFormatException("Unsupported RAR archive: $u", e)
                }
            }

            if (s == ContentResolver.SCHEME_CONTENT) {
                val contentResolver = context.contentResolver
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(storage, DocumentsContract.getTreeDocumentId(storage))
                val childCursor = contentResolver.query(childrenUri, null, null, null, null)
                if (childCursor != null) {
                    while (childCursor.moveToNext()) {
                        val idIdx = childCursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val id = if (idIdx >= 0) childCursor.getString(idIdx) else ""
                        val tIdx = childCursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val t = if (tIdx >= 0) childCursor.getString(tIdx) else ""
                        val n = AxetStorage.getNameNoExt(t)
                        val e = AxetStorage.getExt(t)
                        if (n == book.md5 && e != JSON_EXT) { // delete all but book and json
                            val k = DocumentsContract.buildDocumentUriUsingTree(childrenUri, id)
                            try {
                                AxetStorage.delete(context, k)
                            } catch (e1: RuntimeException) {
                                Timber.tag(TAG).w(e1)
                            }
                        }
                    }
                }
                val id = book.requireMd5() + "." + book.requireExt()
                val o = AxetStorage.createFile(context, storage, id)
                val resolver = context.contentResolver

                val fd = checkNotNull(resolver.openFileDescriptor(o, "rw")) { "Unable to open $o" }

                val out = fd.fileDescriptor
                val fis = FileInputStream(file)
                val fos = BufferedOutputStream(FileOutputStream(out))
                IOUtils.copy(fis, fos)
                fis.close()
                fos.close()

                book.url = o

                if (tmp)
                    file?.delete()
            } else if (s == ContentResolver.SCHEME_FILE) {
                val f = AxetStorage.getFile(storage)
                val md5 = book.requireMd5()
                val ff = f.listFiles { _, name -> name.startsWith(md5) }
                if (ff != null) {
                    for (k in ff) {
                        if (!AxetStorage.getExt(k).equals(JSON_EXT, ignoreCase = true))
                            k.delete()
                    }
                }
                val to = File(f, md5 + "." + book.requireExt())
                if (tmp)
                    AxetStorage.move(file, to)
                else
                    AxetStorage.copy(file, to)
                book.url = Uri.fromFile(to)
            } else {
                throw AxetStorage.UnknownUri()
            }
        } catch (e: RuntimeException) {
            if (tmp)
                file?.delete()
            throw e
        } catch (e: Exception) {
            if (tmp)
                file?.delete()
            throw StorageException("Unable to save book $u", e)
        }
        return book
    }

    fun loadCover(book: FBook): ZLImage? {
        val fb = book.requireBook()
        return try {
            val plugin = getPlugin(Info(context), book)
            val file = BookUtil.fileByBook(fb)
            plugin.readCover(file)
        } catch (e: RuntimeException) {
            throw e
        } catch (e: Exception) {
            throw StorageException("Unable to load cover for ${fb.getPath()}", e)
        }
    }

    fun load(book: Book) {
        if (book.info == null) {
            val r = recentUri(book)
            if (AxetStorage.exists(context, r))
                try {
                    book.info = RecentInfo(context, r)
                } catch (e: RuntimeException) {
                    Timber.tag(TAG).e(e, "Unable to load info")
                }
        }
        val info = book.info ?: newInfo().also { book.info = it }
        var fbook: FBook? = null
        if (info.authors.isNullOrEmpty()) {
            val fb = read(book)
            fbook = fb
            info.authors = fb.requireBook().authorsString(", ")
        }
        if (info.title.isNullOrEmpty() || info.title == book.md5) {
            val fb = fbook ?: read(book).also { fbook = it }
            info.title = getTitle(book, fb)
        }
        fbook?.close()
    }

    // Генерация обложки намеренно выполняется на фоновом потоке (вызывается из
    // Dispatchers.IO в ReaderViewModel.openBook): создание/измерение View без окна и запись файла —
    // тяжёлые операции. Lint не учитывает контекст корутин и считает смешение @UiThread- и
    // @WorkerThread-вызовов ошибкой.
    @SuppressLint("ThreadConstraint")
    fun createCover(fbook: FBook, cover: File) {
        var image = loadCover(fbook)
        if (image != null) {
            var bm: Bitmap? = null
            if (image is ZLFileImageProxy) {
                if (!image.isSynchronized)
                    image.synchronize()
                image = image.realImage
            }
            if (image is ZLStreamImage) {
                bm = CacheImagesAdapter.createScaled(image.inputStream())
            }
            if (image is ZLBitmapImage) {
                bm = image.getBitmap()
            }
            val fbBook = fbook.requireBook()
            val authors = fbBook.authors()
            val a = authors != null && authors.isNotEmpty()
            val title = fbBook.getTitle()
            val t = title != null && title.isNotEmpty()
            if (bm == null && (a || t)) {
                val inflater = LayoutInflater.from(context)
                val v = inflater.inflate(R.layout.cover_generate, null)
                val aa = v.findViewById<TextView>(R.id.author)
                aa.text = fbBook.authorsString(", ")
                val tt = v.findViewById<TextView>(R.id.title)
                tt.text = fbBook.getTitle()
                bm = renderView(v)
            }
            if (bm == null) {
                val fb = FBReaderView(context)
                fb.loadBook(fbook)
                bm = renderView(fb)
            }
            if (bm == null)
                return
            try {
                bm = CacheImagesAdapter.createScaled(bm)
                val os = BufferedOutputStream(FileOutputStream(cover))
                bm.compress(Bitmap.CompressFormat.PNG, 100, os)
                os.close()
                bm.recycle()
            } catch (e: IOException) {
                throw UncheckedIOException(e)
            }
        }
    }

    fun list(list: ArrayList<Book>, storage: File?) {
        if (storage == null)
            return
        val ff = storage.listFiles { _, name ->
            val n = AxetStorage.getNameNoExt(name)
            val e = AxetStorage.getExt(name).lowercase(Locale.ROOT)
            if (n.length != MD5_SIZE)
                return@listFiles false
            for (d in supported()) {
                if (e == d.ext)
                    return@listFiles true
            }
            false
        }
        if (ff == null)
            return
        for (f in ff) {
            val b = Book()
            b.md5 = AxetStorage.getNameNoExt(f)
            b.url = Uri.fromFile(f)
            val cover = coverFile(context, b)
            if (cover.exists())
                b.cover = cover
            val r = recentFile(b)
            if (r.exists()) {
                try {
                    b.info = RecentInfo(context, r)
                } catch (e: RuntimeException) {
                    Timber.tag(TAG).d(e, "Unable to load info")
                }
            }
            if (b.info == null)
                b.info = newInfo()
            list.add(b)
        }
    }

    fun list(): ArrayList<Book> {
        val uri = storagePath
        val list = ArrayList<Book>()
        val s = uri.scheme
        if (s == ContentResolver.SCHEME_CONTENT) {
            val contentResolver = context.contentResolver
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
            val childCursor = contentResolver.query(childrenUri, null, null, null, null)
            if (childCursor != null) {
                try {
                    while (childCursor.moveToNext()) {
                        val idIdx = childCursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val id = if (idIdx >= 0) childCursor.getString(idIdx) else ""
                        val tIdx = childCursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        var t = if (tIdx >= 0) childCursor.getString(tIdx) else ""
                        val sizeIdx = childCursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                        val size = if (sizeIdx >= 0) childCursor.getLong(sizeIdx) else 0L
                        if (size > 0) {
                            t = t.lowercase(Locale.ROOT)
                            val n = AxetStorage.getNameNoExt(t)
                            if (n.length != MD5_SIZE) // prevent scan *.fb2 and other books but only sync related files
                                continue
                            for (d in supported()) {
                                if (t.endsWith("." + d.ext)) {
                                    val k = DocumentsContract.buildDocumentUriUsingTree(uri, id)
                                    val b = Book()
                                    b.md5 = AxetStorage.getNameNoExt(context, k)
                                    b.url = k
                                    val cover = coverFile(context, b)
                                    if (cover.exists())
                                        b.cover = cover
                                    val r = recentUri(b)
                                    if (AxetStorage.exists(context, r)) {
                                        try {
                                            b.info = RecentInfo(context, r)
                                        } catch (e: RuntimeException) {
                                            Timber.tag(TAG).e(e, "Unable to load info")
                                        }
                                    }
                                    if (b.info == null)
                                        b.info = newInfo()
                                    list.add(b)
                                    break // break dd
                                }
                            }
                        }
                    }
                } finally {
                    childCursor.close()
                }
            }
        } else if (s == ContentResolver.SCHEME_FILE) {
            val dir = AxetStorage.getFile(uri)
            list(list, dir)
        } else {
            throw AxetStorage.UnknownUri()
        }
        return list
    }

    fun delete(book: Book) {
        AxetStorage.delete(context, book.requireUrl())
        book.cover?.delete()
        try {
            AxetStorage.delete(context, recentUri(book))
        } catch (e: RuntimeException) {
            Timber.tag(TAG).e(e, "failed to delete json") // not exists? IllegalArgument if not exists
        }
        // delete all md5.* files (old, cover images, and sync conflicts files)
        val md5 = book.requireMd5()
        val storage = storagePath
        val s = storage.scheme
        if (s == ContentResolver.SCHEME_CONTENT) {
            val contentResolver = context.contentResolver
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(storage, DocumentsContract.getTreeDocumentId(storage))
            val childCursor = contentResolver.query(childrenUri, null, null, null, null)
            if (childCursor != null) {
                try {
                    while (childCursor.moveToNext()) {
                        val idIdx = childCursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val id = if (idIdx >= 0) childCursor.getString(idIdx) else ""
                        val tIdx = childCursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val t = if (tIdx >= 0) childCursor.getString(tIdx) else ""
                        if (t.startsWith(md5)) { // delete all but json
                            val k = DocumentsContract.buildDocumentUriUsingTree(storage, id)
                            AxetStorage.delete(context, k)
                        }
                    }
                } finally {
                    childCursor.close()
                }
            }
        } else if (s == ContentResolver.SCHEME_FILE) {
            val dir = AxetStorage.getFile(storage)
            val ff = dir.listFiles { _, name -> name.startsWith(md5) }
            if (ff != null) {
                for (f in ff) {
                    f.delete()
                }
            }
        } else {
            throw AxetStorage.UnknownUri()
        }
    }

    fun read(b: Book): FBook {
        try {
            val fbook = FBook()
            b.info?.let { fbook.info = RecentInfo(it) }

            var file: File

            val url = b.requireUrl()
            val s = url.scheme
            if (s == ContentResolver.SCHEME_CONTENT) {
                val ext = AxetStorage.getExt(context, url)
                val tmpFile = createTempBook(ext)
                fbook.tmp = tmpFile
                val os = BufferedOutputStream(FileOutputStream(tmpFile))
                val resolver = context.contentResolver
                val inputStream = checkNotNull(resolver.openInputStream(url)) { "Unable to open $url" }
                IOUtils.copy(inputStream, os)
                file = tmpFile
                inputStream.close()
                os.close()
            } else if (s == ContentResolver.SCHEME_FILE) {
                file = AxetStorage.getFile(url)
            } else {
                throw AxetStorage.UnknownUri()
            }

            val ext = AxetStorage.getExt(file).lowercase(Locale.ROOT)
            if (ext == ZIP_EXT) { // handle zip files manually, better perfomance
                val dd = supported()
                try {
                    val inputStream = FileInputStream(file)
                    FileTypeDetector.detecting(context, dd, inputStream, null, Uri.fromFile(file))
                } catch (e: Exception) {
                    throw StorageException("Unable to detect type of $file", e)
                }
                for (d in dd) {
                    if (d.detected) {
                        if (d is FileTypeDetector.FileTypeDetectorZipExtract.Handler) {
                            if (fbook.tmp == null) { // !tmp
                                val z = file
                                file = createTempBook(d.ext)
                                d.extract(z, file)
                                fbook.tmp = file
                            } else { // tmp
                                val tt = createTempBook(d.ext)
                                d.extract(file, tt)
                                file.delete() // delete old
                                fbook.tmp = tt
                                file = tt
                            }
                        }
                        break // priority first - more imporant
                    }
                }
            }

            val fbBook = FbBook(-1L, file.path, null, null, null)
            fbook.book = fbBook
            val plugin = getPlugin(Info(context), fbook)
            try {
                plugin.readMetainfo(fbBook)
            } catch (e: BookReadingException) {
                throw StorageException("Unable to read metadata of $file", e)
            }

            return fbook
        } catch (e: IOException) {
            throw UncheckedIOException(e)
        }
    }

    val storagePath: Uri
        get() {
            val shared = PreferenceManager.getDefaultSharedPreferences(context)
            val path = shared.getString(ReaderPreferences.PREFERENCE_STORAGE, null)
            return if (path == null)
                Uri.fromFile(getLocalStorage())
            else
                getStoragePath(path)
        }

    override fun migrateLocalStorage() {
        migrateLocalStorage(getLocalInternal())
        migrateLocalStorage(getLocalExternal())
    }

    fun migrateLocalStorage(l: File?) {
        if (l == null)
            return

        if (!AxetStorage.canWrite(l))
            return

        val path = storagePath

        val s = path.scheme
        if (s == ContentResolver.SCHEME_FILE) {
            val p = AxetStorage.getFile(path)
            if (!AxetStorage.canWrite(p))
                return
            if (l == p) // same storage path
                return
        }

        val u = Uri.fromFile(l)
        if (u == path) // same storage path
            return

        val ff = l.listFiles()

        if (ff == null)
            return

        for (f in ff) {
            if (!f.isFile)
                continue
            var m = false
            val e = AxetStorage.getExt(f).lowercase(Locale.ROOT)
            if (e == JSON_EXT)
                m = true
            else {
                for (d in supported()) {
                    if (e == d.ext) {
                        m = true
                        break
                    }
                }
            }
            if (m)
                AxetStorage.migrate(context, f, path)
        }
    }

    fun move(u: Uri, dir: Uri): Uri {
        return try {
            var n = AxetStorage.getNextFile(context, storagePath, AxetStorage.getName(context, u), JSON_EXT)
            val inputStream: InputStream
            val os: OutputStream
            val s = u.scheme
            if (s == ContentResolver.SCHEME_CONTENT) {
                val resolver = context.contentResolver
                inputStream = checkNotNull(resolver.openInputStream(u)) { "Unable to open $u" }
                n = AxetStorage.createFile(context, dir, AxetStorage.getDocumentChildPath(n))
                os = checkNotNull(resolver.openOutputStream(n)) { "Unable to open $n" }
            } else if (s == ContentResolver.SCHEME_FILE) {
                inputStream = FileInputStream(AxetStorage.getFile(u))
                os = BufferedOutputStream(FileOutputStream(AxetStorage.getFile(n)))
            } else {
                throw AxetStorage.UnknownUri()
            }
            IOUtils.copy(inputStream, os)
            inputStream.close()
            os.close()
            AxetStorage.delete(context, u)
            n
        } catch (e: IOException) {
            throw UncheckedIOException(e)
        }
    }

    open class Info : SystemInfo {
        var context: Context

        constructor(context: Context) {
            this.context = context
        }

        override fun tempDirectory(): String? = context.cacheDir.path

        override fun networkCacheDirectory(): String? = context.cacheDir.path
    }

    open class Progress {
        var info: SpeedInfo = SpeedInfo()

        var last: Long = 0

        init {
            info.start(0L)
        }

        open fun update(read: Long, total: Long) {
            val time = System.currentTimeMillis()
            if (last + AlarmManager.SEC1 < time) {
                info.step(read)
                last = time
                progress(read, total)
            }
        }

        open fun progress(read: Long, total: Long) {
        }
    }

    open class ProgresInputstream(inputStream: InputStream, total: Long, progress: Progress) : InputStream() {
        private var read = 0L
        private val total: Long = total
        private val inputStream: InputStream = inputStream
        private val progress: Progress = progress

        init {
            this.progress.update(0, total)
        }

        override fun read(): Int {
            read++
            progress.update(read, total)
            return inputStream.read()
        }
    }

    open class FileCbz : FileTypeDetector.FileZip(ComicsPlugin.CBZ) { // we not treating all zip archives as comics, ext must be cbz
    }

    open class FileCbr : FileTypeDetector.FileRar(ComicsPlugin.CBR) { // we not treating all rar archives as comics, ext must be cbr
    }
}

/** Восстанавливает сохранённый в JSON режим масштабирования; неизвестное имя → null. */
internal fun imageFittingValueOf(name: String): ZLTextViewBase.ImageFitting? =
    ZLTextViewBase.ImageFitting.entries.firstOrNull { it.name == name }

private fun Book.requireUrl(): Uri = checkNotNull(url) { "Book.url is not set" }

private fun Book.requireMd5(): String = checkNotNull(md5) { "Book.md5 is not set" }

private fun Book.requireExt(): String = checkNotNull(ext) { "Book.ext is not set" }

private fun Book.requireInfo(): RecentInfo = checkNotNull(info) { "Book.info is not loaded" }

private fun FBook.requireBook(): FbBook = checkNotNull(book) { "FBook.book is not set" }

private fun newInfo(): RecentInfo = RecentInfo().also { it.created = System.currentTimeMillis() }
