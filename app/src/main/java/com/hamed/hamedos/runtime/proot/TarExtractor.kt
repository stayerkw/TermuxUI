package com.hamed.hamedos.runtime.proot

import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermission

/**
 * Minimal, dependency-free extractor for the HamedOS rootfs (.tar, ustar/GNU/pax).
 *
 * Safety rules (from docs/ARCHITECTURE.md):
 * - rejects absolute paths and ".." components,
 * - never writes through a symlink that points outside [root],
 * - device nodes and FIFOs are skipped,
 * - hard links are materialised as copies (apps cannot create hard links).
 */
class TarExtractor(private val root: File) {

    class UnsafeEntryException(message: String) : IOException(message)

    private val rootPath: Path = root.toPath().toAbsolutePath().normalize()
    private val rootReal: Path by lazy { rootPath.toRealPath() }
    private val checkedDirs = HashSet<Path>()
    private val dirModes = ArrayList<Pair<Path, Int>>()

    var filesWritten = 0
        private set

    /** Extracts the whole tar stream (already decompressed). */
    fun extract(input: InputStream) {
        Files.createDirectories(rootPath)
        val header = ByteArray(BLOCK)
        var longName: String? = null
        var longLink: String? = null
        var paxPath: String? = null
        var paxLink: String? = null
        var paxSize: Long? = null
        var zeroBlocks = 0

        while (true) {
            if (!readFully(input, header)) break
            if (header.all { it.toInt() == 0 }) {
                if (++zeroBlocks >= 2) break else continue
            }
            zeroBlocks = 0
            verifyChecksum(header)

            val type = header[156].toInt().toChar()
            val size = paxSize ?: parseNumber(header, 124, 12)
            val name = longName ?: paxPath ?: headerName(header)
            val link = longLink ?: paxLink ?: cString(header, 157, 100)

            when (type) {
                'L' -> { longName = readString(input, size); continue }
                'K' -> { longLink = readString(input, size); continue }
                'x' -> {
                    val pax = parsePax(readString(input, size))
                    paxPath = pax["path"]; paxLink = pax["linkpath"]; paxSize = pax["size"]?.toLongOrNull()
                    continue
                }
                'g' -> { skip(input, padded(size)); continue }
            }
            longName = null; longLink = null; paxPath = null; paxLink = null; paxSize = null

            val rel = safeRelative(name)
            val mode = parseNumber(header, 100, 8).toInt() and 0x1FF
            if (rel == null) { // the root entry "./"
                skip(input, padded(if (type == '0' || type == '\u0000') size else 0))
                continue
            }
            val target = rootPath.resolve(rel)

            when (type) {
                '0', '\u0000', '7' -> {
                    prepareParent(target)
                    deleteIfExists(target)
                    Files.newOutputStream(target).use { out -> copyExactly(input, out, size) }
                    skip(input, padded(size) - size)
                    setMode(target, mode or 0x180) // owner read+write
                    filesWritten++
                }
                '5' -> {
                    prepareParent(target)
                    if (Files.isSymbolicLink(target)) Files.delete(target)
                    Files.createDirectories(target)
                    checkInside(target)
                    dirModes.add(target to (mode or 0x1C0)) // owner rwx
                }
                '2' -> {
                    prepareParent(target)
                    deleteIfExists(target)
                    Files.createSymbolicLink(target, java.nio.file.Paths.get(link))
                    filesWritten++
                }
                '1' -> {
                    val sourceRel = safeRelative(link)
                        ?: throw UnsafeEntryException("bad hard link: $link")
                    val source = rootPath.resolve(sourceRel)
                    prepareParent(target)
                    deleteIfExists(target)
                    if (Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
                        Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES)
                    }
                    filesWritten++
                }
                else -> skip(input, padded(size)) // devices, FIFOs, unknown
            }
        }
        // Apply directory permissions last so read-only dirs don't block extraction.
        for ((dir, mode) in dirModes.asReversed()) setMode(dir, mode)
    }

    /** Returns a clean relative path, null for the archive root, or throws if unsafe. */
    fun safeRelative(raw: String): String? {
        val parts = raw.replace('\\', '/').split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.any { it == ".." }) throw UnsafeEntryException("path escapes root: $raw")
        return if (parts.isEmpty()) null else parts.joinToString("/")
    }

    private fun prepareParent(target: Path) {
        val parent = target.parent ?: return
        if (parent !in checkedDirs) {
            Files.createDirectories(parent)
            checkInside(parent)
            checkedDirs.add(parent)
        }
    }

    /** The real (symlink-resolved) location must stay inside the rootfs. */
    private fun checkInside(path: Path) {
        val real = path.toRealPath()
        if (!real.startsWith(rootReal)) throw UnsafeEntryException("escapes root via symlink: $path")
    }

    private fun deleteIfExists(path: Path) {
        if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) return
        Files.deleteIfExists(path)
    }

    private fun setMode(path: Path, mode: Int) {
        try {
            Files.setPosixFilePermissions(path, toPermissions(mode))
        } catch (_: UnsupportedOperationException) {
        } catch (_: IOException) {
        }
    }

    private fun headerName(h: ByteArray): String {
        val name = cString(h, 0, 100)
        val magic = cString(h, 257, 6)
        val prefix = if (magic.startsWith("ustar")) cString(h, 345, 155) else ""
        return if (prefix.isNotEmpty()) "$prefix/$name" else name
    }

    private fun verifyChecksum(h: ByteArray) {
        val stored = parseNumber(h, 148, 8)
        var sum = 0L
        for (i in 0 until BLOCK) sum += if (i in 148..155) 32 else (h[i].toInt() and 0xFF)
        if (stored != sum) throw IOException("corrupt tar header")
    }

    private fun readString(input: InputStream, size: Long): String {
        val bytes = ByteArray(size.toInt())
        if (!readFully(input, bytes)) throw EOFException()
        skip(input, padded(size) - size)
        return String(bytes, Charsets.UTF_8).trimEnd('\u0000', '\n')
    }

    companion object {
        private const val BLOCK = 512

        fun padded(size: Long): Long = (size + BLOCK - 1) / BLOCK * BLOCK

        internal fun cString(h: ByteArray, off: Int, len: Int): String {
            var end = off
            while (end < off + len && h[end].toInt() != 0) end++
            return String(h, off, end - off, Charsets.UTF_8)
        }

        internal fun parseNumber(h: ByteArray, off: Int, len: Int): Long {
            if (h[off].toInt() and 0x80 != 0) { // GNU base-256
                var v = 0L
                for (i in off + 1 until off + len) v = (v shl 8) or (h[i].toLong() and 0xFF)
                return v
            }
            val s = cString(h, off, len).trim()
            return if (s.isEmpty()) 0L else s.toLong(8)
        }

        internal fun parsePax(text: String): Map<String, String> {
            val out = HashMap<String, String>()
            for (line in text.split('\n')) {
                val sp = line.indexOf(' ')
                val eq = line.indexOf('=')
                if (sp in 0 until eq) out[line.substring(sp + 1, eq)] = line.substring(eq + 1)
            }
            return out
        }

        private fun readFully(input: InputStream, buf: ByteArray): Boolean {
            var read = 0
            while (read < buf.size) {
                val n = input.read(buf, read, buf.size - read)
                if (n < 0) {
                    if (read == 0) return false
                    throw EOFException("truncated archive")
                }
                read += n
            }
            return true
        }

        private fun copyExactly(input: InputStream, out: java.io.OutputStream, size: Long) {
            val buf = ByteArray(64 * 1024)
            var left = size
            while (left > 0) {
                val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                if (n < 0) throw EOFException("truncated file")
                out.write(buf, 0, n)
                left -= n
            }
        }

        private fun skip(input: InputStream, count: Long) {
            var left = count
            val buf = ByteArray(8192)
            while (left > 0) {
                val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                if (n < 0) throw EOFException()
                left -= n
            }
        }

        private fun toPermissions(mode: Int): Set<PosixFilePermission> {
            val p = HashSet<PosixFilePermission>()
            if (mode and 0x100 != 0) p.add(PosixFilePermission.OWNER_READ)
            if (mode and 0x80 != 0) p.add(PosixFilePermission.OWNER_WRITE)
            if (mode and 0x40 != 0) p.add(PosixFilePermission.OWNER_EXECUTE)
            if (mode and 0x20 != 0) p.add(PosixFilePermission.GROUP_READ)
            if (mode and 0x10 != 0) p.add(PosixFilePermission.GROUP_WRITE)
            if (mode and 0x8 != 0) p.add(PosixFilePermission.GROUP_EXECUTE)
            if (mode and 0x4 != 0) p.add(PosixFilePermission.OTHERS_READ)
            if (mode and 0x2 != 0) p.add(PosixFilePermission.OTHERS_WRITE)
            if (mode and 0x1 != 0) p.add(PosixFilePermission.OTHERS_EXECUTE)
            return p
        }
    }
}
