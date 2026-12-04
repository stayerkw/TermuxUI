package com.hamed.hamedos.runtime

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Runs the real shell engine on the build machine (Linux CI) using /bin/sh.
 * On the phone the same code uses /system/bin/sh.
 */
class AndroidShellLinuxRuntimeTest {

    private fun newRuntime(): AndroidShellLinuxRuntime {
        val dir = File(Files.createTempDirectory("hos").toFile(), "shell")
        return AndroidShellLinuxRuntime(workDir = dir, shellPath = "/bin/sh")
    }

    @Test
    fun realShell_lifecycle_andOutput() = runBlocking {
        assumeTrue(File("/bin/sh").canExecute())
        val rt = newRuntime()
        assertEquals(RuntimeState.NotInstalled, rt.status.value)
        assertTrue(rt.install().isSuccess)
        assertEquals(RuntimeState.Stopped, rt.status.value)

        assertTrue(rt.start().isSuccess)
        assertTrue(rt.getStatus() is RuntimeState.Running)
        assertTrue(rt.runProbe(Probe.ARCH).isSuccess)

        // Wait for the shell's answer to arrive in the log.
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline &&
            rt.getLogs().none { it.level == LogEntry.Level.OUTPUT && it.text.contains("shell ready") }
        ) {
            Thread.sleep(50)
        }
        assertTrue(rt.getLogs().any { it.level == LogEntry.Level.OUTPUT && it.text.contains("shell ready") })

        assertTrue(rt.stop().isSuccess)
        assertEquals(RuntimeState.Stopped, rt.getStatus())
        // Stopping twice is fine.
        assertTrue(rt.stop().isSuccess)
    }

    @Test
    fun missingShell_reportsError() = runBlocking {
        val dir = File(Files.createTempDirectory("hos").toFile(), "shell")
        val rt = AndroidShellLinuxRuntime(workDir = dir, shellPath = "/does/not/exist/sh")
        assertTrue(rt.install().isFailure)
        val s = rt.status.value
        assertTrue(s is RuntimeState.Error && s.code == ErrorCode.SHELL_MISSING)
    }
}
