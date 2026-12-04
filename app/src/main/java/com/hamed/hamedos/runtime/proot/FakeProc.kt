package com.hamed.hamedos.runtime.proot

import java.io.File
import java.io.FileInputStream

/**
 * Android hides some /proc files from apps. Linux tools (top, free, XFCE panel,
 * Node) expect them, so — like proot-distro — we bind small stand-ins, but only
 * for files the phone really refuses to show.
 */
object FakeProc {
    private val files = mapOf(
        "loadavg" to "0.12 0.07 0.02 2/165 765\n",
        "stat" to buildString {
            append("cpu  1957 0 2877 93280 262 342 254 87 0 0\n")
            for (i in 0 until 8) append("cpu$i 245 0 360 11660 33 43 32 11 0 0\n")
            append("intr 63361 0 0 0 0 0 0 0 0 0\nctxt 38014093\nbtime 1694292441\n")
            append("processes 26442\nprocs_running 1\nprocs_blocked 0\n")
            append("softirq 75663 0 5903 6 25375 10774 0 243 11685 0 21677\n")
        },
        "uptime" to "124.08 932.80\n",
        "version" to "Linux version 6.6.0-hamedos (hamedos@android) #1 SMP PREEMPT\n",
        "vmstat" to "nr_free_pages 1743136\nnr_zone_inactive_anon 179281\nnr_zone_active_anon 7183\n" +
            "nr_zone_inactive_file 22858\nnr_zone_active_file 51328\nnr_zone_unevictable 642\n",
        "cap_last_cap" to "40\n",
    )

    private val hostPaths = mapOf(
        "loadavg" to "/proc/loadavg",
        "stat" to "/proc/stat",
        "uptime" to "/proc/uptime",
        "version" to "/proc/version",
        "vmstat" to "/proc/vmstat",
        "cap_last_cap" to "/proc/sys/kernel/cap_last_cap",
    )

    fun write(dir: File) {
        dir.mkdirs()
        for ((name, text) in files) SafeFiles.writeText(File(dir, name), text)
    }

    /** proot -b arguments for the files this phone does not let us read. */
    fun bindArgs(dir: File): List<String> {
        val args = ArrayList<String>()
        for ((name, host) in hostPaths) {
            val fake = File(dir, name)
            if (fake.isFile && !readable(host)) {
                args += "-b"
                args += "${fake.absolutePath}:$host"
            }
        }
        return args
    }

    private fun readable(path: String): Boolean = try {
        FileInputStream(path).use { it.read() }
        true
    } catch (_: Exception) {
        false
    }
}
