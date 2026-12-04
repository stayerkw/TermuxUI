# بنية الـ Modules وعقود التشغيل (Runtime Contract)

تلتزم هذه البنية بالقاعدة الذهبية في `HamedOS_Project_Plan_0.1.pdf`:
> **"UI must use a runtime interface; no shell commands directly from UI."**

## 1. خريطة الـ Gradle Modules

```text
:app (Android Launcher Entry, DI, Navigation)
 ├── :ui-dashboard       (Jetpack Compose UI - RTL/LTR - يعتمد فقط على :core-model و :runtime-api)
 ├── :core-model         (Kotlin Pure - Data classes, Sealed States, Errors)
 ├── :runtime-api        (Kotlin Pure - Interfaces فقط، لا يوجد كود Android أو Shell)
 ├── :runtime-mock       (تنفيذ وهمي لاختبار Phase 1 واختبارات Unit Tests)
 ├── :runtime-termux     (تنفيذ فعلي عبر Termux RUN_COMMAND + سكربت hamedos-ctl)
 ├── :desktop-x11        (إدارة Intent الخاص بـ Termux:X11 وضبط termux-x11-preference)
 ├── :storage-backup     (تنسيق النسخ الاحتياطي، التحقق من SHA-256، فصل rootfs عن home)
 └── :diagnostics        (فحوصات Preflight: الصلاحيات، البطارية، نسخة Termux، مساحة التخزين)
```

## 2. العقود البرمجية المقترحة داخل `:runtime-api`

### أ. `LinuxRuntimeController`
- `suspend fun checkEnvironment(): Result<EnvStatus>` — يفحص وجود `rootfs`، وحالة التشغيل الفعلية (عبر PID/Lockfile)، وحالة الـ Bind mounts.
- `suspend fun installRootfs(source: RootfsSource): Flow<InstallProgress>` — تثبيت Debian ARM64 مع تقارير تقدم.
- `suspend fun startSession(): Result<SessionInfo>` — تشغيل البيئة وربط `user-home` وتفعيل WakeLock.
- `suspend fun stopSession(force: Boolean = false): Result<Unit>` — إيقاف نظيف لجميع عمليات الجلسة وإغلاق X11 إن كان يعمل.
- `fun observeLogs(maxLines: Int = 200): Flow<LogEntry>` — قراءة منظمة من `$HOME/hamedos/logs/`.

### ب. `DesktopController`
- `suspend fun launchDesktop(profile: DisplayProfile): Result<Unit>` — يضبط `termux-x11-preference`، يشغل خادم X11 + XFCE، ثم يطلق Activity تطبيق `Termux:X11` من الواجهة الأمامية.
- `suspend fun stopDesktop(): Result<Unit>` — يغلق جلسة XFCE وخادم `termux-x11` بنظافة.

### ج. `BackupController`
- `suspend fun backupUserHome(): Result<BackupArtifact>` — يضغط `$HOME/hamedos/user-home` بصيغة `tar.zst` مع ملف `.sha256`.
- `suspend fun restoreUserHome(artifactId: String): Result<Unit>` — يتحقق من البصمة أولاً ثم يستعيد البيانات بعد التأكد من إيقاف الجلسة.
- `suspend fun resetRootfsKeepHome(): Result<Unit>` — يعيد بناء `rootfs` دون لمس `user-home`.

### د. `PreflightChecker` (داخل `:diagnostics`)
يعيد قائمة منظمة من حالات الجاهزية (`PASS` / `WARN` / `BLOCK`):
1. `TERMUX_INSTALLED_FDROID` — التحقق من تثبيت `com.termux` وتنبيه المستخدم إذا كانت من Google Play.
2. `TERMUX_RUN_COMMAND_PERMISSION` — التحقق من منح صلاحية `com.termux.permission.RUN_COMMAND`.
3. `TERMUX_EXTERNAL_APPS_ENABLED` — اختبار استدعاء `hamedos-ctl ping` للتحقق من `allow-external-apps=true`.
4. `BATTERY_UNRESTRICTED` — التحقق عبر `PowerManager.isIgnoringBatteryOptimizations` وتوجيه المستخدم لإعدادات Samsung One UI.
5. `PHANTOM_PROCESS_WARNING` — تذكير/فحص حالة تعطيل قيود العمليات الفرعية في خيارات المطورين.
6. `TERMUX_X11_INSTALLED` — التحقق من وجود `com.termux.x11` (مطلوب في Phase 4 فقط).

## 3. لماذا هذه البنية مستقبلية؟
- **فصل مهام أدوات الذكاء الاصطناعي:** يعمل Claude Code على `:ui-dashboard` مع `:runtime-mock` دون الحاجة لتثبيت Debian، بينما تُبنى `:runtime-termux` و`:desktop-x11` لاحقاً بعقد ثابت.
- **الجاهزية لـ AVF مستقبلاً:** إذا انتقل المشروع لاحقاً إلى جهاز يدعم Android Virtualization Framework (مثل Galaxy S26+ أو Pixel)، يكفي إضافة موديل `:runtime-avf` يطبق نفس `LinuxRuntimeController` دون تغيير الواجهة أو منطق التطبيق.
