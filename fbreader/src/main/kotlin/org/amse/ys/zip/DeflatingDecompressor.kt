package org.amse.ys.zip

internal class DeflatingDecompressor(
    inputStream: MyBufferedInputStream,
    header: LocalFileHeader
) : Decompressor() {
    private val inBuffer = ByteArray(IN_BUFFER_SIZE)
    private val outBuffer = ByteArray(OUT_BUFFER_SIZE)

    private lateinit var stream: MyBufferedInputStream
    private var compressedAvailable = 0
    private var available = 0
    private var inBufferOffset = 0
    private var inBufferLength = 0
    private var outBufferOffset = 0
    private var outBufferLength = 0

    @Volatile
    private var inflatorId = -1

    init {
        reset(inputStream, header)
    }

    internal fun reset(inputStream: MyBufferedInputStream, header: LocalFileHeader) {
        if (inflatorId != -1) {
            endInflating(inflatorId)
            inflatorId = -1
        }
        stream = inputStream
        compressedAvailable = header.compressedSize
        if (compressedAvailable <= 0) {
            compressedAvailable = Integer.MAX_VALUE
        }
        available = header.uncompressedSize
        if (available <= 0) {
            available = Integer.MAX_VALUE
        }
        inBufferOffset = IN_BUFFER_SIZE
        inBufferLength = 0
        outBufferOffset = OUT_BUFFER_SIZE
        outBufferLength = 0
        inflatorId = startInflating()
        if (inflatorId == -1) {
            throw ZipException("cannot start inflating")
        }
    }

    override fun available(): Int = available

    override fun read(b: ByteArray?, off: Int, len: Int): Int {
        if (available <= 0) {
            return -1
        }
        var readLen = if (len > available) available else len
        var offset = off
        var toFill = readLen
        while (toFill > 0) {
            if (outBufferLength == 0) {
                fillOutBuffer()
            }
            if (outBufferLength == 0) {
                readLen -= toFill
                break
            }
            val ready = if (toFill < outBufferLength) toFill else outBufferLength
            if (b != null) {
                System.arraycopy(outBuffer, outBufferOffset, b, offset, ready)
            }
            offset += ready
            outBufferOffset += ready
            toFill -= ready
            outBufferLength -= ready
        }
        if (readLen > 0) {
            available -= readLen
        } else {
            available = 0
        }
        return readLen
    }

    override fun read(): Int {
        if (available <= 0) {
            return -1
        }
        if (outBufferLength == 0) {
            fillOutBuffer()
        }
        if (outBufferLength == 0) {
            available = 0
            return -1
        }
        --available
        --outBufferLength
        return outBuffer[outBufferOffset++].toInt()
    }

    private fun fillOutBuffer() {
        if (inflatorId == -1) {
            return
        }
        while (outBufferLength == 0) {
            if (inBufferLength == 0) {
                inBufferOffset = 0
                val toRead = if (compressedAvailable < IN_BUFFER_SIZE) compressedAvailable else IN_BUFFER_SIZE
                inBufferLength = stream.read(inBuffer, 0, toRead)
                if (inBufferLength < toRead) {
                    compressedAvailable = 0
                } else {
                    compressedAvailable -= toRead
                }
            }
            if (inBufferLength <= 0) {
                break
            }
            val result = inflate(inflatorId, inBuffer, inBufferOffset, inBufferLength, outBuffer)
            if (result <= 0) {
                val extraInfo = StringBuilder()
                    .append(stream.offset()).append(":")
                    .append(inBufferOffset).append(":")
                    .append(inBufferLength).append(":")
                    .append(outBuffer.size).append(":")
                for (i in 0 until minOf(10, inBufferLength)) {
                    extraInfo.append(inBuffer[inBufferOffset + i]).append(",")
                }
                throw ZipException("Cannot inflate zip-compressed block, code = " + result + ";extra info = " + extraInfo)
            }
            val inCount = (result shr 16).toInt() and 0xFFFF
            if (inCount > inBufferLength) {
                throw ZipException("Invalid inflating result, code = " + result + "; buffer length = " + inBufferLength)
            }
            val outCount = result.toInt() and 0xFFFF
            inBufferOffset += inCount
            inBufferLength -= inCount
            outBufferOffset = 0
            outBufferLength = outCount
            if ((result and (1L shl 32)) != 0L) {
                endInflating(inflatorId)
                inflatorId = -1
                stream.backSkip(inBufferLength)
                break
            }
        }
    }

    private external fun startInflating(): Int

    private external fun endInflating(inflatorId: Int)

    private external fun inflate(inflatorId: Int, bytes: ByteArray, inOffset: Int, inLength: Int, out: ByteArray): Long

    companion object {
        private const val IN_BUFFER_SIZE = 2048
        private const val OUT_BUFFER_SIZE = 32768

        init {
            System.loadLibrary("DeflatingDecompressor-v3")
        }
    }
}
