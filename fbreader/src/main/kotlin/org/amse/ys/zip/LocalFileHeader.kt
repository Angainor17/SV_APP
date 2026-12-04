package org.amse.ys.zip

/**
 * Class consists of constants, describing a compressed file. Contains only
 * constructor, all fields are final.
 */
class LocalFileHeader {
    var fileName: String? = null
    var signature: Int = 0
    var version: Int = 0
    var flags: Int = 0
    var compressionMethod: Int = 0
    var modificationTime: Int = 0
    var modificationDate: Int = 0
    var crc32: Int = 0
    var compressedSize: Int = 0
    var uncompressedSize: Int = 0
    var nameLength: Int = 0
    var extraLength: Int = 0
    var dataOffset: Int = 0

    fun readFrom(stream: MyBufferedInputStream) {
        signature = stream.read4Bytes()
        when (signature) {
            END_OF_CENTRAL_DIRECTORY_SIGNATURE -> {
                stream.skip(16L)
                val comment = stream.read2Bytes()
                stream.skip(comment.toLong())
            }
            FOLDER_HEADER_SIGNATURE -> {
                version = stream.read4Bytes()
                flags = stream.read2Bytes()
                compressionMethod = stream.read2Bytes()
                modificationTime = stream.read2Bytes()
                modificationDate = stream.read2Bytes()
                crc32 = stream.read4Bytes()
                compressedSize = stream.read4Bytes()
                uncompressedSize = stream.read4Bytes()
                if (compressionMethod == 0 && compressedSize != uncompressedSize) {
                    compressedSize = uncompressedSize
                }
                nameLength = stream.read2Bytes()
                extraLength = stream.read2Bytes()
                val comment = stream.read2Bytes()
                stream.skip(12L)
                fileName = stream.readString(nameLength)
                stream.skip(extraLength.toLong())
                stream.skip(comment.toLong())
            }
            FILE_HEADER_SIGNATURE -> {
                version = stream.read2Bytes()
                flags = stream.read2Bytes()
                compressionMethod = stream.read2Bytes()
                modificationTime = stream.read2Bytes()
                modificationDate = stream.read2Bytes()
                crc32 = stream.read4Bytes()
                compressedSize = stream.read4Bytes()
                uncompressedSize = stream.read4Bytes()
                if (compressionMethod == 0 && compressedSize != uncompressedSize) {
                    compressedSize = uncompressedSize
                }
                nameLength = stream.read2Bytes()
                extraLength = stream.read2Bytes()
                fileName = stream.readString(nameLength)
                stream.skip(extraLength.toLong())
            }
            DATA_DESCRIPTOR_SIGNATURE -> {
                crc32 = stream.read4Bytes()
                compressedSize = stream.read4Bytes()
                uncompressedSize = stream.read4Bytes()
            }
        }
        dataOffset = stream.offset()
    }

    companion object {
        const val FILE_HEADER_SIGNATURE = 0x04034b50
        const val FOLDER_HEADER_SIGNATURE = 0x02014b50
        const val END_OF_CENTRAL_DIRECTORY_SIGNATURE = 0x06054b50
        const val DATA_DESCRIPTOR_SIGNATURE = 0x08074b50
    }
}
