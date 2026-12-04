package com.hamed.hamedos.runtime.proot

import java.io.File
import java.nio.file.Files

/**
 * Builds and starts `proot` sessions into the Debian rootfs.
 * Flags follow proot-distro's login (Termux), adapted for an embedded app.
 * Commands are fixed strings from HamedOS code; UI text never reaches here.
 */
class ProotLauncher(private val paths: HosPaths) {

    /** proot needs libtalloc.so.2; Android only installs files named lib*.so. */
    fun prepare() {
        paths.libLinks.mkdirs()
        paths.prootTmp.mkdirs()
        val link = File(paths.libLinks, "libtalloc.so.2").toPath()
        Files.deleteIfExists(link) // the native dir changes on every app update
        Files.createSymbolicLink(link, paths.talloc.toPath())
    }

    /**
     * [fakeRoot]: the terminal runs as (fake) root so apt and installs work.
     * The desktop runs as the real app user: GLib/D-Bus send the user id through
     * the kernel, which refuses a faked id, and XFCE then cannot start.
     */
    fun command(guestCommand: String, guestEnv: Map<String, String>, fakeRoot: Boolean = true): List<String> {
        val rootfs = paths.rootfs.absolutePath
        val args = ArrayList<String>()
        // A tiny host shell prints proot's PID first, then becomes proot (exec).
        args += listOf("/system/bin/sh", "-c", "echo HOSPID=\$\$; exec \"\$0\" \"\$@\"")
        args += paths.proot.absolutePath
        args += listOf(
            "--kill-on-exit",
            "--link2symlink",
            "--sysvipc",
            "--kernel-release=6.6.0-hamedos",
            "-L",
        )
        if (fakeRoot) args += "--change-id=0:0"
        args += listOf(
            "--rootfs=$rootfs",
            "--cwd=/root",
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys",
            "-b", "/dev/urandom:/dev/random",
            "-b", "/proc/self/fd:/dev/fd",
            "-b", "/proc/self/fd/0:/dev/stdin",
            "-b", "/proc/self/fd/1:/dev/stdout",
            "-b", "/proc/self/fd/2:/dev/stderr",
            "-b", "$rootfs/tmp:/dev/shm",
            "-b", "${paths.home.absolutePath}:/root",
        )
        args += FakeProc.bindArgs(paths.fakeProc)
        args += listOf("/usr/bin/env", "-i")
        val env = linkedMapOf(
            "HOME" to "/root",
            "USER" to "root",
            "LOGNAME" to "root",
            "SHELL" to "/bin/bash",
            "LANG" to "C.UTF-8",
            "TERM" to "xterm-256color",
            "COLORTERM" to "truecolor",
            "TMPDIR" to "/tmp",
            "PATH" to "/root/.local/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
        )
        env.putAll(guestEnv)
        env.forEach { (k, v) -> args += "$k=$v" }
        args += listOf("/bin/bash", "-lc", guestCommand)
        return args
    }

    fun start(guestCommand: String, guestEnv: Map<String, String> = emptyMap(), fakeRoot: Boolean = true): Process {
        prepare()
        val pb = ProcessBuilder(command(guestCommand, guestEnv, fakeRoot))
            .directory(paths.base)
            .redirectErrorStream(true)
        pb.environment().apply {
            put("PROOT_TMP_DIR", paths.prootTmp.absolutePath)
            put("PROOT_LOADER", paths.prootLoader.absolutePath)
            put("LD_LIBRARY_PATH", "${paths.libLinks.absolutePath}:${paths.nativeLibDir.absolutePath}")
            remove("LD_PRELOAD")
        }
        return pb.start()
    }
}
