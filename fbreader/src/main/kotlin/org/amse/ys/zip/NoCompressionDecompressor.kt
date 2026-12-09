package org.amse.ys.zip

class NoCompressionDecompressor(
    inputStream: MyBufferedInputStream,
    private val header: LocalFileHeader
) : Decompressor() {
    private val stream: MyBufferedInputStream = inputStream
    private var currentPosition = 0

    override fun read(b: ByteArray?, off: Int, len: Int): Int {
        val left = available()
        if (left <= 0) {
            return -1
        }
        val r = stream.read(b, off, minOf(len, left))
        currentPosition += r
        return r
    }

    override fun read(): Int {
        return if (currentPosition < header.compressedSize) {
            currentPosition++
            stream.read()
        } else {
            -1
        }
    }

    override fun available(): Int = header.uncompressedSize - currentPosition
}
