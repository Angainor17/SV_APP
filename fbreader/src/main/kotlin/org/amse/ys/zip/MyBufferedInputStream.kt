package org.amse.ys.zip

import org.geometerplus.zlibrary.core.util.InputStreamHolder
import java.io.InputStream

class MyBufferedInputStream(
    private val streamHolder: InputStreamHolder,
    bufferSize: Int
) : InputStream() {
    private lateinit var fileInputStream: InputStream
    private val buffer = ByteArray(bufferSize)
    private var bytesReady = 0
    private var positionInBuffer = 0
    private var currentPosition = 0

    init {
        fileInputStream = streamHolder.getInputStream()!!
    }

    constructor(streamHolder: InputStreamHolder) : this(streamHolder, 1 shl 10)

    override fun available(): Int = fileInputStream.available() + bytesReady

    internal fun offset(): Int = currentPosition

    override fun read(b: ByteArray?, off: Int, len: Int): Int {
        var ready = if (len < bytesReady) len else bytesReady
        var remaining = len
        var offset = off
        if (ready > 0) {
            if (b != null) {
                System.arraycopy(buffer, positionInBuffer, b, offset, ready)
            }
            remaining -= ready
            bytesReady -= ready
            positionInBuffer += ready
            offset += ready
        }
        if (remaining > 0) {
            val ready2 = fileInputStream.read(b, offset, remaining)
            if (ready2 >= 0) {
                ready += ready2
            }
        }
        currentPosition += ready
        return if (ready > 0) ready else -1
    }

    override fun read(): Int {
        currentPosition++
        if (bytesReady <= 0) {
            positionInBuffer = 0
            bytesReady = fileInputStream.read(buffer)
            if (bytesReady <= 0) {
                return -1
            }
        }
        bytesReady--
        return buffer[positionInBuffer++].toInt() and 255
    }

    internal fun read2Bytes(): Int {
        val low = read()
        val high = read()
        if (high < 0) {
            throw ZipException("unexpected end of file at position " + offset())
        }
        return (high shl 8) + low
    }

    internal fun read4Bytes(): Int {
        val firstByte = read()
        val secondByte = read()
        val thirdByte = read()
        val fourthByte = read()
        if (fourthByte < 0) {
            throw ZipException("unexpected end of file at position " + offset())
        }
        return (fourthByte shl 24) + (thirdByte shl 16) + (secondByte shl 8) + firstByte
    }

    internal fun readString(stringLength: Int): String {
        val array = ByteArray(stringLength)
        read(array)
        if (isUtf8String(array)) {
            return String(array, Charsets.UTF_8)
        }
        val chars = CharArray(stringLength)
        for (i in 0 until stringLength) {
            chars[i] = (array[i].toInt() and 0xFF).toChar()
        }
        return String(chars)
    }

    override fun skip(n: Long): Long {
        if (bytesReady.toLong() >= n) {
            bytesReady = (bytesReady.toLong() - n).toInt()
            positionInBuffer = (positionInBuffer.toLong() + n).toInt()
            currentPosition = (currentPosition.toLong() + n).toInt()
            return n
        } else {
            var left = n - bytesReady.toLong()
            bytesReady = 0
            left -= fileInputStream.skip(left)
            while (left > 0) {
                val skipped = fileInputStream.read(buffer, 0, minOf(left.toInt(), buffer.size))
                if (skipped <= 0) {
                    break
                }
                left -= skipped.toLong()
            }
            currentPosition = (currentPosition.toLong() + (n - left)).toInt()
            return n - left
        }
    }

    fun backSkip(n: Int) {
        if (n <= 0) {
            return
        }
        fileInputStream.close()
        fileInputStream = streamHolder.getInputStream()!!
        bytesReady = 0
        positionInBuffer = 0
        val position = currentPosition - n
        currentPosition = 0
        skip(position.toLong())
    }

    fun setPosition(position: Int) {
        if (currentPosition < position) {
            skip((position - currentPosition).toLong())
        } else {
            backSkip(currentPosition - position)
        }
    }

    override fun close() {
        fileInputStream.close()
        bytesReady = 0
    }
}

private fun isUtf8String(array: ByteArray): Boolean {
    var nonLeadingCharsCounter = 0
    for (b in array) {
        if (nonLeadingCharsCounter == 0) {
            if ((b.toInt() and 0x80) != 0) {
                if ((b.toInt() and 0xE0) == 0xC0) {
                    nonLeadingCharsCounter = 1
                } else if ((b.toInt() and 0xF0) == 0xE0) {
                    nonLeadingCharsCounter = 2
                } else if ((b.toInt() and 0xF8) == 0xF0) {
                    nonLeadingCharsCounter = 3
                } else {
                    return false
                }
            }
        } else {
            if ((b.toInt() and 0xC0) != 0x80) {
                return false
            }
            --nonLeadingCharsCounter
        }
    }
    return nonLeadingCharsCounter == 0
}
