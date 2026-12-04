package com.hamed.hamedos.runtime.proot

import com.hamed.hamedos.runtime.ErrorCode
import com.hamed.hamedos.runtime.InstallStage
import com.hamed.hamedos.runtime.RuntimeFailure
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/** Where to get Debian and how to check it. */
data class RootfsSpec(val version: String, val url: String, val sha256: String)

/**
 * Downloads (resumable), verifies (SHA-256) and extracts the Debian rootfs.
 * Extraction goes to rootfs.partial and is renamed only when complete, so a
 * failed install never leaves a half-working system. /root lives outside the
 * rootfs (paths.home) and is never touched here except for first-time setup.
 */
class RootfsInstaller(
    private val paths: HosPaths,
    private val spec: RootfsSpec,
    private val log: (String) -> Unit,
) {
    fun interface Progress { fun update(stage: InstallStage, fraction: Float) }

    fun install(progress: Progress) {
        if (spec.sha256.length != 64) {
            throw RuntimeFailure(ErrorCode.ROOTFS_UNAVAILABLE, "no pinned checksum in this build")
        }
        paths.downloads.mkdirs()
        val archive = File(paths.downloads, "rootfs-v${spec.version}.tar.gz")

        if (!archive.isFile || !sha256Matches(archive, progress)) {
            download(archive, progress)
            if (!sha256Matches(archive, progress)) {
                archive.delete()
                throw RuntimeFailure(ErrorCode.CHECKSUM_MISMATCH, "rootfs checksum does not match")
            }
        }

        progress.update(InstallStage.EXTRACT, 0f)
        SafeFiles.deleteTree(paths.rootfsPartial)
        val total = archive.length().coerceAtLeast(1)
        val counting = CountingInputStream(BufferedInputStream(FileInputStream(archive), 256 * 1024))
        val extractor = TarExtractor(paths.rootfsPartial)
        val ticker = Thread {
            while (!Thread.currentThread().isInterrupted) {
                progress.update(InstallStage.EXTRACT, counting.count.toFloat() / total)
                try { Thread.sleep(300) } catch (_: InterruptedException) { break }
            }
        }
        ticker.start()
        try {
            GZIPInputStream(counting, 64 * 1024).use { extractor.extract(it) }
        } catch (e: IOException) {
            if (e.message?.contains("ENOSPC") == true || e.message?.contains("No space") == true) {
                throw RuntimeFailure(ErrorCode.NO_SPACE, e.message)
            }
            throw RuntimeFailure(ErrorCode.INSTALL_FAILED, "extract: ${e.message}")
        } finally {
            ticker.interrupt()
        }
        log("extracted ${extractor.filesWritten} files")

        progress.update(InstallStage.CONFIGURE, 0f)
        configure(paths.rootfsPartial)
        File(paths.rootfsPartial, ".hamedos-installed").writeText("rootfs-v${spec.version}\n")

        SafeFiles.deleteTree(paths.rootfs)
        if (!paths.rootfsPartial.renameTo(paths.rootfs)) {
            throw RuntimeFailure(ErrorCode.INSTALL_FAILED, "cannot move rootfs into place")
        }
        prepareHome()
        archive.delete()
        progress.update(InstallStage.CONFIGURE, 1f)
    }

    private fun download(target: File, progress: Progress) {
        var attempt = 0
        while (true) {
            try {
                downloadOnce(target, progress)
                return
            } catch (e: IOException) {
                if (++attempt >= 4) {
                    throw RuntimeFailure(ErrorCode.DOWNLOAD_FAILED, e.message)
                }
                log("download interrupted (${e.message}), retrying…")
                Thread.sleep(2000L * attempt)
            }
        }
    }

    private fun downloadOnce(target: File, progress: Progress) {
        val have = if (target.isFile) target.length() else 0L
        val conn = (URL(spec.url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 30_000
            if (have > 0) setRequestProperty("Range", "bytes=$have-")
        }
        try {
            val code = conn.responseCode
            if (code == 416) { // our partial file is already complete or broken: start over
                target.delete()
                throw IOException("restarting download")
            }
            val append = code == HttpURLConnection.HTTP_PARTIAL && have > 0
            if (code != HttpURLConnection.HTTP_OK && !append) {
                throw IOException("HTTP $code")
            }
            val start = if (append) have else 0L
            val total = start + conn.contentLengthLong.coerceAtLeast(0)
            log(if (append) "resuming download at ${start / 1_048_576} MB" else "downloading Debian (${total / 1_048_576} MB)")
            conn.inputStream.use { input ->
                FileOutputStream(target, append).use { out ->
                    val buf = ByteArray(256 * 1024)
                    var done = start
                    var lastReport = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done - lastReport > 1_000_000 && total > 0) {
                            lastReport = done
                            progress.update(InstallStage.DOWNLOAD, done.toFloat() / total)
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256Matches(file: File, progress: Progress): Boolean {
        progress.update(InstallStage.VERIFY, 0f)
        val digest = MessageDigest.getInstance("SHA-256")
        val total = file.length().coerceAtLeast(1)
        var done = 0L
        FileInputStream(file).use { input ->
            val buf = ByteArray(1024 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
                done += n
                progress.update(InstallStage.VERIFY, done.toFloat() / total)
            }
        }
        val hex = digest.digest().joinToString("") { "%02x".format(it) }
        val ok = hex.equals(spec.sha256, ignoreCase = true)
        log(if (ok) "checksum OK" else "checksum mismatch")
        return ok
    }

    /** Android-specific fixes inside the fresh rootfs. */
    private fun configure(rootfs: File) {
        SafeFiles.writeText(File(rootfs, "etc/resolv.conf"), "nameserver 8.8.8.8\nnameserver 1.1.1.1\n")
        SafeFiles.writeText(
            File(rootfs, "etc/hosts"),
            "127.0.0.1 localhost\n127.0.1.1 hamedos\n::1 localhost ip6-localhost ip6-loopback\n",
        )
        SafeFiles.writeText(File(rootfs, "etc/hostname"), "hamedos\n")
        File(rootfs, "tmp").apply { mkdirs(); setWritable(true, false); setReadable(true, false); setExecutable(true, false) }
        FakeProc.write(File(rootfs, "proc/.hamedos"))
    }

    /** First install only: give /root the default dotfiles. Never overwrites. */
    private fun prepareHome() {
        paths.home.mkdirs()
        if (paths.home.list()?.isNotEmpty() == true) return
        val skel = File(paths.rootfs, "root")
        skel.listFiles()?.forEach { f ->
            if (f.isFile) Files.copy(f.toPath(), File(paths.home, f.name).toPath())
        }
        log("prepared home folder")
    }

    private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
        @Volatile var count = 0L
        override fun read(): Int = super.read().also { if (it >= 0) count++ }
        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, len).also { if (it > 0) count += it }
    }
}
