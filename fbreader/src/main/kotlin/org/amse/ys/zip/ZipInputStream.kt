package org.amse.ys.zip

import java.io.InputStream

internal class ZipInputStream(
    private val parent: ZipFile,
    header: LocalFileHeader
) : InputStream() {
    private val baseStream: MyBufferedInputStream = parent.getBaseStream()
    private val decompressor: Decompressor
    private var isClosed = false

    init {
        baseStream.setPosition(header.dataOffset)
        decompressor = Decompressor.init(baseStream, header)
    }

    override fun available(): Int = decompressor.available()

    override fun read(b: ByteArray?, off: Int, len: Int): Int {
        if (b == null) {
            throw NullPointerException()
        } else if (off < 0 || len < 0 || off + len > b.size) {
            throw IndexOutOfBoundsException()
        } else if (len == 0) {
            return 0
        }

        return decompressor.read(b, off, len)
    }

    override fun read(): Int = decompressor.read()

    override fun close() {
        if (!isClosed) {
            isClosed = true
            parent.storeBaseStream(baseStream)
            Decompressor.storeDecompressor(decompressor)
        }
    }

    @Suppress("DEPRECATION")
    protected fun finalize() {
        close()
    }
}
