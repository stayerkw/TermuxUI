package com.hamed.hamedos.runtime.proot

import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.PosixFilePermission

/** File helpers that never follow symlinks out of the Linux folders. */
object SafeFiles {

    /**
     * Deletes [dir] and everything in it. Symlinks are removed, never followed,
     * so a link like rootfs/x -> / can't make us delete anything outside.
     */
    fun deleteTree(dir: File) {
        val root = dir.toPath()
        if (!Files.exists(root, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return
        Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(d: Path, attrs: BasicFileAttributes): FileVisitResult {
                makeWritable(d)
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                Files.deleteIfExists(file)
                return FileVisitResult.CONTINUE
            }

            override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult {
                Files.deleteIfExists(file)
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(d: Path, exc: IOException?): FileVisitResult {
                Files.deleteIfExists(d)
                return FileVisitResult.CONTINUE
            }
        })
    }

    private fun makeWritable(d: Path) {
        try {
            val perms = Files.getPosixFilePermissions(d).toMutableSet()
            if (perms.addAll(listOf(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE,
                    PosixFilePermission.OWNER_EXECUTE,
                ))
            ) Files.setPosixFilePermissions(d, perms)
        } catch (_: Exception) {
        }
    }

    /** Writes a small text file, replacing a symlink or file at that path. */
    fun writeText(file: File, text: String) {
        val p = file.toPath()
        Files.createDirectories(p.parent)
        if (Files.isSymbolicLink(p) || Files.isRegularFile(p, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            Files.delete(p)
        }
        file.writeText(text)
    }
}
