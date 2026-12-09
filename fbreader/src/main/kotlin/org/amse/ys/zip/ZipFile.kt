package org.amse.ys.zip

import org.geometerplus.zlibrary.core.util.InputStreamHolder
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.util.LinkedList
import java.util.TreeMap

class ZipFile(private val streamHolder: InputStreamHolder) {

    constructor(fileName: String) : this(object : InputStreamHolder {
        override fun getInputStream(): InputStream? = FileInputStream(fileName)
    })

    constructor(file: File) : this(object : InputStreamHolder {
        override fun getInputStream(): InputStream? = FileInputStream(file)
    })

    private val fileHeaders = TreeMap<String, LocalFileHeader>(String.CASE_INSENSITIVE_ORDER)
    private val storedStreams = LinkedList<MyBufferedInputStream>()
    private var allFilesAreRead = false

    fun headers(): Collection<LocalFileHeader> {
        try {
            readAllHeaders()
        } catch (e: IOException) {
        }
        return fileHeaders.values
    }

    private fun readFileHeader(baseStream: MyBufferedInputStream, fileToFind: String?): Boolean {
        val header = LocalFileHeader()
        header.readFrom(baseStream)
        if (header.signature != LocalFileHeader.FILE_HEADER_SIGNATURE) {
            return false
        }
        val fileName = header.fileName
        if (fileName != null) {
            fileHeaders[fileName] = header
            if (fileName.equals(fileToFind, ignoreCase = true)) {
                return true
            }
        }
        if ((header.flags and 0x08) == 0) {
            baseStream.skip(header.compressedSize.toLong())
        } else {
            findAndReadDescriptor(baseStream, header)
        }
        return false
    }

    private fun readAllHeaders() {
        if (allFilesAreRead) {
            return
        }
        allFilesAreRead = true
        val baseStream = getBaseStream()
        baseStream.setPosition(0)
        fileHeaders.clear()
        try {
            while (baseStream.available() > 0) {
                readFileHeader(baseStream, null)
            }
        } finally {
            storeBaseStream(baseStream)
        }
    }

    private fun findAndReadDescriptor(baseStream: MyBufferedInputStream, header: LocalFileHeader) {
        val decompressor = Decompressor.init(baseStream, header)
        var uncompressedSize = 0
        while (true) {
            val blockSize = decompressor.read(null, 0, 2048)
            if (blockSize <= 0) {
                break
            }
            uncompressedSize += blockSize
        }
        header.uncompressedSize = uncompressedSize
        Decompressor.storeDecompressor(decompressor)
    }

    @Synchronized
    internal fun storeBaseStream(baseStream: MyBufferedInputStream) {
        storedStreams.add(baseStream)
    }

    @Synchronized
    internal fun getBaseStream(): MyBufferedInputStream {
        val stored = storedStreams.poll()
        if (stored != null) {
            return stored
        }
        return MyBufferedInputStream(streamHolder)
    }

    private fun createZipInputStream(header: LocalFileHeader): ZipInputStream =
        ZipInputStream(this, header)

    fun entryExists(entryName: String): Boolean =
        try {
            getHeader(entryName)
            true
        } catch (e: IOException) {
            false
        }

    fun getEntrySize(entryName: String): Int = getHeader(entryName).uncompressedSize

    fun getInputStream(entryName: String): InputStream = createZipInputStream(getHeader(entryName))

    fun getHeader(entryName: String): LocalFileHeader {
        if (fileHeaders.isNotEmpty()) {
            val header = fileHeaders[entryName]
            if (header != null) {
                return header
            }
            if (allFilesAreRead) {
                throw ZipException("Entry $entryName is not found")
            }
        }
        val baseStream = getBaseStream()
        baseStream.setPosition(0)
        try {
            while (baseStream.available() > 0 && !readFileHeader(baseStream, entryName)) {
            }
            val header = fileHeaders[entryName]
            if (header != null) {
                return header
            }
        } finally {
            storeBaseStream(baseStream)
        }
        throw ZipException("Entry $entryName is not found")
    }
}
