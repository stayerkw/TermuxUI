package com.hamed.hamedos.runtime

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockLinuxRuntimeTest {

    @Test
    fun startsNotInstalled_andRefusesToStart() = runTest {
        val rt = MockLinuxRuntime(stepDelayMillis = 10)
        assertEquals(RuntimeState.NotInstalled, rt.status.value)
        val result = rt.start()
        assertTrue(result.isFailure)
        assertEquals(RuntimeState.NotInstalled, rt.status.value)
    }

    @Test
    fun fullLifecycle_installStartStop() = runTest {
        val rt = MockLinuxRuntime(stepDelayMillis = 10)
        assertTrue(rt.install().isSuccess)
        assertEquals(RuntimeState.Stopped, rt.status.value)
        assertTrue(rt.start().isSuccess)
        assertTrue(rt.status.value is RuntimeState.Running)
        assertTrue(rt.stop().isSuccess)
        assertEquals(RuntimeState.Stopped, rt.status.value)
    }

    @Test
    fun startAndStopAreIdempotent() = runTest {
        val rt = MockLinuxRuntime(stepDelayMillis = 10)
        rt.install()
        assertTrue(rt.start().isSuccess)
        assertTrue(rt.start().isSuccess)
        assertTrue(rt.status.value is RuntimeState.Running)
        assertTrue(rt.stop().isSuccess)
        assertTrue(rt.stop().isSuccess)
        assertEquals(RuntimeState.Stopped, rt.status.value)
    }

    @Test
    fun simulatedFailure_showsErrorState_thenRecovers() = runTest {
        val rt = MockLinuxRuntime(stepDelayMillis = 10)
        rt.install()
        rt.simulateStartFailure = true
        assertTrue(rt.start().isFailure)
        val state = rt.status.value
        assertTrue(state is RuntimeState.Error && state.code == ErrorCode.SIMULATED)

        rt.simulateStartFailure = false
        assertTrue(rt.start().isSuccess)
        assertTrue(rt.status.value is RuntimeState.Running)
    }

    @Test
    fun probesOnlyWorkWhileRunning_andAreLogged() = runTest {
        val rt = MockLinuxRuntime(stepDelayMillis = 10)
        rt.install()
        assertTrue(rt.runProbe(Probe.ARCH).isFailure)
        rt.start()
        assertTrue(rt.runProbe(Probe.ARCH).isSuccess)
        assertTrue(rt.getLogs().any { it.level == LogEntry.Level.COMMAND && it.text == "$ uname -m" })
        rt.clearLogs()
        assertTrue(rt.getLogs().isEmpty())
    }
}
