package com.hamed.hamedos.runtime.proot

import android.content.res.AssetManager
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions

/**
 * Copies HamedOS's own Linux files (assets/overlay, same files as
 * rootfs/app-assets/overlay) into the installed Debian before each start.
 * App updates therefore fix the Linux side too, without re-downloading Debian.
 */
class OverlaySync(private val assets: AssetManager, private val rootfs: File) {

    fun sync(): Int = copyDir("overlay", "")

    private fun copyDir(assetPath: String, rel: String): Int {
        val children = assets.list(assetPath) ?: return 0
        var count = 0
        for (name in children) {
            val childAsset = "$assetPath/$name"
            val childRel = if (rel.isEmpty()) name else "$rel/$name"
            val nested = assets.list(childAsset)
            if (nested != null && nested.isNotEmpty()) {
                count += copyDir(childAsset, childRel)
            } else {
                val target = File(rootfs, childRel)
                target.parentFile?.mkdirs()
                if (Files.isSymbolicLink(target.toPath())) Files.delete(target.toPath())
                assets.open(childAsset).use { input -> target.outputStream().use { input.copyTo(it) } }
                val mode = if (childRel.startsWith("usr/local/bin/")) "rwxr-xr-x" else "rw-r--r--"
                runCatching { Files.setPosixFilePermissions(target.toPath(), PosixFilePermissions.fromString(mode)) }
                count++
            }
        }
        return count
    }
}
