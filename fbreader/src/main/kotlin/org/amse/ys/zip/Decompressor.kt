package org.amse.ys.zip

import java.io.IOException
import java.util.LinkedList
import java.util.Queue

abstract class Decompressor {
    constructor(inputStream: MyBufferedInputStream, header: LocalFileHeader)

    protected constructor()

    abstract fun read(b: ByteArray?, off: Int, len: Int): Int

    abstract fun read(): Int

    open fun available(): Int = -1

    companion object {
        private val ourDeflators: Queue<DeflatingDecompressor> = LinkedList()

        fun storeDecompressor(decompressor: Decompressor) {
            if (decompressor is DeflatingDecompressor) {
                synchronized(ourDeflators) {
                    ourDeflators.add(decompressor)
                }
            }
        }

        fun init(inputStream: MyBufferedInputStream, header: LocalFileHeader): Decompressor {
            when (header.compressionMethod) {
                0 -> return NoCompressionDecompressor(inputStream, header)
                8 -> {
                    synchronized(ourDeflators) {
                        if (!ourDeflators.isEmpty()) {
                            val decompressor = ourDeflators.poll()!!
                            decompressor.reset(inputStream, header)
                            return decompressor
                        }
                    }
                    return DeflatingDecompressor(inputStream, header)
                }
                else -> throw ZipException("Unsupported method of compression")
            }
        }
    }
}
