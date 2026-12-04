package com.hamed.hamedos

import android.content.Context
import com.hamed.hamedos.runtime.AndroidShellLinuxRuntime
import com.hamed.hamedos.runtime.DebianProotRuntime
import com.hamed.hamedos.runtime.LinuxRuntime
import com.hamed.hamedos.runtime.MockLinuxRuntime
import com.hamed.hamedos.runtime.RuntimeKind
import com.hamed.hamedos.runtime.proot.HosPaths
import com.hamed.hamedos.runtime.proot.RootfsSpec
import java.io.File

/**
 * Tiny manual dependency container (no DI library).
 * Engines live as long as the app process, so a running Linux survives
 * screen rotation and navigation.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val settings = AppSettings(appContext)

    val paths = HosPaths(
        filesDir = appContext.filesDir,
        cacheDir = appContext.cacheDir,
        nativeLibDir = File(appContext.applicationInfo.nativeLibraryDir),
    )

    val debianRuntime = DebianProotRuntime(
        context = appContext,
        paths = paths,
        spec = RootfsSpec(
            version = BuildConfig.ROOTFS_VERSION,
            url = BuildConfig.ROOTFS_URL,
            sha256 = BuildConfig.ROOTFS_SHA256,
        ),
    )

    val mockRuntime = MockLinuxRuntime()

    /** Private folder only; nothing outside the app sandbox is touched. */
    val shellWorkDir: File = File(appContext.filesDir, "hamedos-shell")

    val shellRuntime = AndroidShellLinuxRuntime(workDir = shellWorkDir)

    fun runtimeFor(kind: RuntimeKind): LinuxRuntime = when (kind) {
        RuntimeKind.DEBIAN_PROOT -> debianRuntime
        RuntimeKind.MOCK -> mockRuntime
        RuntimeKind.ANDROID_SHELL -> shellRuntime
    }
}
