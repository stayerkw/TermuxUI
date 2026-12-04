package com.hamed.hamedos.runtime.proot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

class TarExtractorTest {

    /** Minimal ustar writer for tests. */
    private class TarBuilder {
        private val out = ByteArrayOutputStream()

        fun file(name: String, text: String, mode: Int = "644".toInt(8)) = entry(name, '0', text.toByteArray(), mode)
        fun dir(name: String) = entry(name, '5', ByteArray(0), "755".toInt(8))
        fun symlink(name: String, target: String) = entry(name, '2', ByteArray(0), "777".toInt(8), target)
        fun hardlink(name: String, target: String) = entry(name, '1', ByteArray(0), "644".toInt(8), target)

        private fun entry(name: String, type: Char, data: ByteArray, mode: Int, link: String = ""): TarBuilder {
            val h = ByteArray(512)
            put(h, 0, name, 100)
            put(h, 100, "%07o".format(mode), 8)
            put(h, 108, "0000000", 8)
            put(h, 116, "0000000", 8)
            put(h, 124, "%011o".format(data.size), 12)
            put(h, 136, "%011o".format(0), 12)
            for (i in 148 until 156) h[i] = ' '.code.toByte()
            h[156] = type.code.toByte()
            put(h, 157, link, 100)
            put(h, 257, "ustar", 6)
            put(h, 263, "00", 2)
            val sum = h.sumOf { it.toInt() and 0xFF }
            put(h, 148, "%06o".format(sum), 7)
            h[154] = 0; h[155] = ' '.code.toByte()
            out.write(h)
            out.write(data)
            val pad = (512 - data.size % 512) % 512
            out.write(ByteArray(pad))
            return this
        }

        private fun put(h: ByteArray, off: Int, s: String, len: Int) {
            val b = s.toByteArray()
            System.arraycopy(b, 0, h, off, minOf(b.size, len))
        }

        fun bytes(): ByteArray = out.toByteArray() + ByteArray(1024)
    }

    private fun tempRoot(): File = File(Files.createTempDirectory("tar").toFile(), "rootfs")

    @Test
    fun extractsFilesDirsSymlinksAndHardlinks() {
        val root = tempRoot()
        val tar = TarBuilder()
            .dir("./")
            .dir("./usr/")
            .dir("./usr/bin/")
            .file("./usr/bin/hello", "#!/bin/sh\necho hi\n", "755".toInt(8))
            .symlink("./bin", "usr/bin")
            .hardlink("./usr/bin/hello2", "./usr/bin/hello")
            .file("./etc/os-release", "NAME=Debian\n")
            .bytes()
        TarExtractor(root).extract(ByteArrayInputStream(tar))

        val hello = File(root, "usr/bin/hello")
        assertEquals("#!/bin/sh\necho hi\n", hello.readText())
        assertTrue(hello.canExecute())
        assertTrue(Files.isSymbolicLink(File(root, "bin").toPath()))
        assertEquals("usr/bin", Files.readSymbolicLink(File(root, "bin").toPath()).toString())
        assertEquals(hello.readText(), File(root, "usr/bin/hello2").readText())
        assertFalse(Files.isSymbolicLink(File(root, "usr/bin/hello2").toPath()))
        assertEquals("NAME=Debian\n", File(root, "etc/os-release").readText())
    }

    @Test
    fun rejectsDotDotPaths() {
        val root = tempRoot()
        val tar = TarBuilder().file("../evil", "x").bytes()
        try {
            TarExtractor(root).extract(ByteArrayInputStream(tar))
            fail("expected UnsafeEntryException")
        } catch (_: TarExtractor.UnsafeEntryException) {
        }
        assertFalse(File(root.parentFile, "evil").exists())
    }

    @Test
    fun rejectsWritingThroughSymlinkOutsideRoot() {
        val root = tempRoot()
        val outside = Files.createTempDirectory("outside").toFile()
        val tar = TarBuilder()
            .symlink("escape", outside.absolutePath)
            .file("escape/owned", "x")
            .bytes()
        try {
            TarExtractor(root).extract(ByteArrayInputStream(tar))
            fail("expected UnsafeEntryException")
        } catch (_: TarExtractor.UnsafeEntryException) {
        }
        assertFalse(File(outside, "owned").exists())
    }

    @Test
    fun deleteTreeDoesNotFollowSymlinks() {
        val root = tempRoot().apply { mkdirs() }
        val outside = Files.createTempDirectory("keep").toFile()
        File(outside, "important").writeText("keep me")
        Files.createSymbolicLink(File(root, "link").toPath(), outside.toPath())
        File(root, "sub").mkdirs()
        File(root, "sub/file").writeText("x")

        SafeFiles.deleteTree(root)

        assertFalse(root.exists())
        assertEquals("keep me", File(outside, "important").readText())
    }
}
