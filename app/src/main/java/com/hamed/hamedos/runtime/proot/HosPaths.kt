package com.hamed.hamedos.runtime.proot

import java.io.File

/**
 * Where HamedOS keeps the Linux environment (all inside the app's private storage).
 *
 *   files/hamedos/rootfs/   Debian system  (replaceable)
 *   files/hamedos/home/     /root in Linux (persistent: kept when Debian is reinstalled)
 *   files/hamedos/lib/      libtalloc.so.2 link for proot
 *   files/hamedos/downloads rootfs archive while installing
 *   cache/proot-tmp/        proot's own temp files
 */
class HosPaths(filesDir: File, cacheDir: File, val nativeLibDir: File) {
    val base = File(filesDir, "hamedos")
    val rootfs = File(base, "rootfs")
    val rootfsPartial = File(base, "rootfs.partial")
    val home = File(base, "home")
    val libLinks = File(base, "lib")
    val downloads = File(base, "downloads")
    val prootTmp = File(cacheDir, "proot-tmp")

    val installedMarker = File(rootfs, ".hamedos-installed")
    val fakeProc = File(rootfs, "proc/.hamedos")

    val proot = File(nativeLibDir, "libproot.so")
    val prootLoader = File(nativeLibDir, "libproot-loader.so")
    val talloc = File(nativeLibDir, "libtalloc.so")

    /** Guest path /tmp/hamedos as seen from Android. */
    val guestRunDir = File(rootfs, "tmp/hamedos")

    fun isInstalled(): Boolean = installedMarker.isFile
    fun hasProot(): Boolean = proot.isFile && prootLoader.isFile && talloc.isFile
}
