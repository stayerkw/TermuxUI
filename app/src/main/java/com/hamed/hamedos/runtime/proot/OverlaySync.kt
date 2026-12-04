package com.hamed.hamedos.runtime.proot

import android.content.res.AssetManager
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest

/**
 * Copies HamedOS's own Linux files (assets/overlay = rootfs/app-assets/overlay)
 * into the installed Debian before each start, so app updates fix the Linux side
 * too without re-downloading Debian.
 *
 * Files changed inside Linux (by you or Claude Code) are never overwritten:
 * the SHA-256 of what HamedOS last wrote is kept in /etc/hamedos/overlay.sha256,
 * and a file whose content differs from that is treated as a local change.
 * Creating /etc/hamedos/no-sync turns syncing off completely.
 */
class OverlaySync(private val assets: AssetManager, private val rootfs: File) {

    data class Result(val updated: Int, val keptLocal: List<String>, val disabled: Boolean)

    private val manifestFile = File(rootfs, "etc/hamedos/overlay.sha256")

    fun sync(): Result {
        if (File(rootfs, "etc/hamedos/no-sync").exists()) return Result(0, emptyList(), true)
        val previous = readManifest()
        val next = HashMap<String, String>()
        val kept = ArrayList<String>()
        var updated = 0
        for (rel in listFiles("overlay", "")) {
            val data = assets.open("overlay/$rel").use { it.readBytes() }
            val newHash = sha256(data)
            val target = File(rootfs, rel)
            val current = if (target.isFile && !Files.isSymbolicLink(target.toPath())) sha256(target.readBytes()) else null
            val lastWritten = previous[rel]
            when {
                current == newHash -> next[rel] = newHash // already up to date
                current != null && lastWritten != null && current != lastWritten -> {
                    kept += rel // changed inside Linux: keep it
                    next[rel] = lastWritten
                }
                else -> {
                    write(target, rel, data)
                    next[rel] = newHash
                    updated++
                }
            }
        }
        writeManifest(next)
        return Result(updated, kept, false)
    }

    private fun write(target: File, rel: String, data: ByteArray) {
        target.parentFile?.mkdirs()
        if (Files.isSymbolicLink(target.toPath())) Files.delete(target.toPath())
        target.writeBytes(data)
        val mode = if (rel.startsWith("usr/local/bin/")) "rwxr-xr-x" else "rw-r--r--"
        runCatching { Files.setPosixFilePermissions(target.toPath(), PosixFilePermissions.fromString(mode)) }
    }

    private fun listFiles(assetPath: String, rel: String): List<String> {
        val out = ArrayList<String>()
        for (name in assets.list(assetPath) ?: emptyArray()) {
            val childAsset = "$assetPath/$name"
            val childRel = if (rel.isEmpty()) name else "$rel/$name"
            val nested = assets.list(childAsset)
            if (nested != null && nested.isNotEmpty()) out += listFiles(childAsset, childRel) else out += childRel
        }
        return out
    }

    private fun readManifest(): Map<String, String> =
        if (!manifestFile.isFile) emptyMap()
        else manifestFile.readLines().mapNotNull { line ->
            val parts = line.split("  ", limit = 2)
            if (parts.size == 2) parts[1] to parts[0] else null
        }.toMap()

    private fun writeManifest(m: Map<String, String>) {
        manifestFile.parentFile?.mkdirs()
        manifestFile.writeText(m.entries.sortedBy { it.key }.joinToString("") { "${it.value}  ${it.key}\n" })
    }

    private fun sha256(data: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
}
