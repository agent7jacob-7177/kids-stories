@file:Suppress(
    "MagicNumber",
    "ReturnCount",
    "ThrowsCount",
    "CyclomaticComplexMethod",
    "LongMethod",
    "ComplexCondition",
    "SwallowedException",
    "TopLevelPropertyNaming",
)

package com.code7.kidsstories.pack

import okio.FileSystem
import okio.IOException
import okio.Path
import okio.use

/** The file broke a rule of `docs/PACK_FORMAT.md` section 12. [message] has no content of the file in it. */
class FamilyPackException(
    message: String,
) : Exception(message)

/** Limits of section 12.5. */
object FamilyLimits {
    const val FILE_BYTES = 64L * 1024 * 1024
    const val TOTAL_BYTES = 64L * 1024 * 1024
    const val ENTRIES = 4000
    const val STORIES = 50
    const val DIRECTORY_BYTES = 1024 * 1024
    const val NAME_CHARS = 60
}

/** One entry of the zip's central directory, as read (nothing is trusted yet). */
internal class ZipItem(
    val name: String,
    val directory: Boolean,
    val declaredSize: Long,
)

private const val EOCD_SIZE = 22
private const val EOCD_SIG = 0x06054b50L
private const val CEN_SIG = 0x02014b50L
private const val CEN_FIXED = 46
private const val ZIP64_MARK = 0xFFFFFFFFL
private const val ENCRYPTED_FLAGS = 0x2041 // bit 0 encrypted, bit 6 strong encryption, bit 13 masked headers
private const val UNIX = 3
private const val TYPE_MASK = 0xF000
private const val TYPE_FILE = 0x8000
private const val TYPE_DIR = 0x4000
private const val METHOD_STORED = 0
private const val METHOD_DEFLATED = 8

private fun ByteArray.u16(at: Int): Int = (this[at].toInt() and 0xFF) or ((this[at + 1].toInt() and 0xFF) shl 8)

private fun ByteArray.u32(at: Int): Long = u16(at).toLong() or (u16(at + 2).toLong() shl 16)

/**
 * Reads the central directory of [file] and refuses everything section 12.5 refuses at this level: zip64, a comment,
 * several disks, a damaged directory, too many entries, encryption, unusual compression, links and other special
 * files, duplicate names and unsafe paths. Sizes in the result are only what the header claims.
 */
internal fun scanZip(
    fs: FileSystem,
    file: Path,
): List<ZipItem> {
    val items = ArrayList<ZipItem>()
    try {
        fs.openReadOnly(file).use { handle ->
            val size = handle.size()
            if (size < EOCD_SIZE) throw FamilyPackException("not a story pack file")
            if (size > FamilyLimits.FILE_BYTES) throw FamilyPackException("file is too big")
            val end = ByteArray(EOCD_SIZE)
            if (handle.read(size - EOCD_SIZE, end, 0, EOCD_SIZE) != EOCD_SIZE) throw FamilyPackException("damaged file")
            if (end.u32(0) != EOCD_SIG) throw FamilyPackException("not a plain zip (or it has a comment)")
            val entries = end.u16(10)
            val directorySize = end.u32(12)
            val directoryAt = end.u32(16)
            if (end.u16(4) != 0 || end.u16(6) != 0 || end.u16(8) != entries || end.u16(20) != 0) {
                throw FamilyPackException("several disks or a comment")
            }
            if (entries == 0xFFFF || directorySize == ZIP64_MARK || directoryAt == ZIP64_MARK) {
                throw FamilyPackException("zip64 is not accepted")
            }
            if (entries > FamilyLimits.ENTRIES) throw FamilyPackException("too many entries")
            if (entries == 0) throw FamilyPackException("empty file")
            if (directorySize > FamilyLimits.DIRECTORY_BYTES || directoryAt + directorySize != size - EOCD_SIZE) {
                throw FamilyPackException("damaged directory")
            }
            val dir = ByteArray(directorySize.toInt())
            if (handle.read(directoryAt, dir, 0, dir.size) != dir.size) throw FamilyPackException("damaged directory")
            var at = 0
            val seen = HashSet<String>()
            repeat(entries) {
                if (at + CEN_FIXED > dir.size || dir.u32(at) != CEN_SIG) throw FamilyPackException("damaged directory")
                val madeBy = dir.u16(at + 4) shr 8
                val flags = dir.u16(at + 8)
                val method = dir.u16(at + 10)
                val compressed = dir.u32(at + 20)
                val uncompressed = dir.u32(at + 24)
                val nameLength = dir.u16(at + 28)
                val extraLength = dir.u16(at + 30)
                val commentLength = dir.u16(at + 32)
                val external = dir.u32(at + 38)
                val localAt = dir.u32(at + 42)
                val next = at + CEN_FIXED + nameLength + extraLength + commentLength
                if (next > dir.size) throw FamilyPackException("damaged directory")
                if (flags and ENCRYPTED_FLAGS != 0) throw FamilyPackException("encrypted entry")
                if (method != METHOD_STORED &&
                    method != METHOD_DEFLATED
                ) {
                    throw FamilyPackException("unusual compression")
                }
                if (compressed == ZIP64_MARK || uncompressed == ZIP64_MARK || localAt == ZIP64_MARK) {
                    throw FamilyPackException("zip64 is not accepted")
                }
                if (localAt >= directoryAt) throw FamilyPackException("damaged directory")
                val raw = dir.copyOfRange(at + CEN_FIXED, at + CEN_FIXED + nameLength)
                if (raw.any { it < 0x20 || it > 0x7e }) throw FamilyPackException("unsafe file name")
                val name = raw.decodeToString()
                val directory = name.endsWith("/")
                val mode = (external shr 16).toInt() and 0xFFFF
                if (madeBy == UNIX && mode != 0) {
                    val type = mode and TYPE_MASK
                    if (type != TYPE_FILE && type != TYPE_DIR) throw FamilyPackException("link or special file")
                    if ((type == TYPE_DIR) != directory) throw FamilyPackException("link or special file")
                }
                val path = name.removeSuffix("/")
                if (!isSafePath(path)) throw FamilyPackException("unsafe file name")
                if (!seen.add(path)) throw FamilyPackException("two entries with one name")
                if (directory && uncompressed != 0L) throw FamilyPackException("damaged directory")
                items += ZipItem(path, directory, uncompressed)
                at = next
            }
            if (at != dir.size) throw FamilyPackException("damaged directory")
        }
    } catch (e: IOException) {
        throw FamilyPackException("could not read the file")
    }
    return items
}
