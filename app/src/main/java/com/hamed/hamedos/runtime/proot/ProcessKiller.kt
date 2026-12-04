package com.hamed.hamedos.runtime.proot

import android.system.Os
import android.system.OsConstants
import java.io.File

/**
 * Stops Linux processes started by HamedOS. Android gives every app its own
 * Linux user, so we may only ever signal our own processes — never anything else.
 */
object ProcessKiller {

    private data class Proc(val pid: Int, val ppid: Int, val uid: Int)

    private fun snapshot(): List<Proc> {
        val out = ArrayList<Proc>()
        File("/proc").listFiles()?.forEach { dir ->
            val pid = dir.name.toIntOrNull() ?: return@forEach
            try {
                val stat = File(dir, "stat").readText()
                val after = stat.substring(stat.lastIndexOf(')') + 2).split(' ')
                val ppid = after[1].toInt()
                val uidLine = File(dir, "status").readLines().firstOrNull { it.startsWith("Uid:") }
                val uid = uidLine?.split(Regex("\\s+"))?.getOrNull(1)?.toInt() ?: -1
                out += Proc(pid, ppid, uid)
            } catch (_: Exception) {
            }
        }
        return out
    }

    /** All descendants of the given PIDs (plus the PIDs), limited to our user. */
    fun treeOf(roots: Collection<Int>): Set<Int> {
        val me = Os.getuid()
        val procs = snapshot().filter { it.uid == me }
        val children = procs.groupBy { it.ppid }
        val result = LinkedHashSet<Int>()
        val queue = ArrayDeque(roots.filter { r -> procs.any { it.pid == r } })
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            if (result.add(p)) children[p]?.forEach { queue.addLast(it.pid) }
        }
        return result
    }

    /** Every process of this app's Linux user except the app itself. */
    fun allOwnExceptApp(): Set<Int> {
        val me = Os.getuid()
        val self = Os.getpid()
        return snapshot().filter { it.uid == me && it.pid != self }.map { it.pid }.toSet()
    }

    /** SIGTERM, wait, then SIGKILL whatever is left. Returns how many were still alive at the end. */
    fun terminate(pids: Set<Int>, graceMillis: Long = 1500): Int {
        if (pids.isEmpty()) return 0
        pids.forEach { signal(it, OsConstants.SIGTERM) }
        val deadline = System.currentTimeMillis() + graceMillis
        while (System.currentTimeMillis() < deadline && pids.any { alive(it) }) Thread.sleep(100)
        pids.filter { alive(it) }.forEach { signal(it, OsConstants.SIGKILL) }
        Thread.sleep(200)
        return pids.count { alive(it) }
    }

    private fun signal(pid: Int, sig: Int) {
        try { Os.kill(pid, sig) } catch (_: Exception) { }
    }

    private fun alive(pid: Int): Boolean {
        val stat = File("/proc/$pid/stat")
        if (!stat.exists()) return false
        return try { // zombies count as gone
            val s = stat.readText()
            s.substring(s.lastIndexOf(')') + 2).firstOrNull() != 'Z'
        } catch (_: Exception) { false }
    }
}
