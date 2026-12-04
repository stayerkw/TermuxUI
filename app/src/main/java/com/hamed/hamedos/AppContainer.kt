package com.hamed.hamedos

import android.content.Context
import com.hamed.hamedos.runtime.AndroidShellLinuxRuntime
import com.hamed.hamedos.runtime.LinuxRuntime
import com.hamed.hamedos.runtime.MockLinuxRuntime
import com.hamed.hamedos.runtime.RuntimeKind
import java.io.File

/**
 * Tiny manual dependency container (no DI library).
 * Engines live as long as the app process, so a running shell survives
 * screen rotation and navigation.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val settings = AppSettings(appContext)

    val mockRuntime = MockLinuxRuntime()

    /** Private folder only; nothing outside the app sandbox is touched. */
    val shellWorkDir: File = File(appContext.filesDir, "hamedos-shell")

    val shellRuntime = AndroidShellLinuxRuntime(workDir = shellWorkDir)

    fun runtimeFor(kind: RuntimeKind): LinuxRuntime = when (kind) {
        RuntimeKind.MOCK -> mockRuntime
        RuntimeKind.ANDROID_SHELL -> shellRuntime
    }
}
