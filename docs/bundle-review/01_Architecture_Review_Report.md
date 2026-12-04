# التقرير التقني ومراجعة معمارية HamedOS Launcher

**الجهاز المستهدف:** Samsung Galaxy S25 Ultra (Snapdragon 8 Elite، Android 15/16، One UI 7/8)  
**الهدف:** تشغيل وإدارة بيئة Debian ARM64 user-space مستقلة دون Root بجانب Android عبر Launcher معياري.  
**المرجع:** `HamedOS_Project_Plan_0.1.pdf`

---

## 1. مراجعة أفضل طريقة لتشغيل Linux دون Root على S25 Ultra

توجد 3 مسارات تقنية معروفة لتشغيل Linux على Android دون Root، وبعد التقييم الميداني لعتاد ونظام S25 Ultra، النتيجة كالتالي:

| المسار التقني | حالة الدعم على S25 Ultra | التقييم والقرار |
| :--- | :--- | :--- |
| **Android Virtualization Framework (AVF / pKVM)** | **غير مدعوم على S25 Ultra** (معالج Snapdragon 8 Elite ونظام One UI على S25 لا يُفعّلان `android.software.virtualization_framework` ولا تطبيق Linux Terminal الرسمي). | **مستبعد حالياً**، لكن يجب تصميم المعمارية بواجهة تجريدية تسمح بإضافته مستقبلاً لأجهزة S26+ أو Pixel. |
| **QEMU / Limbo / Vectras (محاكاة كاملة)** | يعمل لكن دون تسريع KVM؛ يعتمد على TCG البرمجي فقط. | **غير مناسب** لبيئة يومية خفيفة؛ استهلاك عالٍ جداً للبطارية والحرارة وأداء I/O بطيء. |
| **User-space عبر PRoot (عبر Termux + proot-distro)** | **يعمل بكفاءة كاملة دون Root**؛ يعتمد على نواة Linux الفعلية للجهاز مع اعتراض استدعاءات النظام (`ptrace`). | **الخيار الأمثل والوحيد العملي حالياً** لتشغيل Debian ARM64 على S25 Ultra دون Root. |

**التوصية القابلة للتنفيذ:**
- اعتماد **PRoot + Debian ARM64** كـ Backend أساسي في المرحلة الحالية (Phase 2).
- عدم محاولة بناء أو تضمين محرك تنفيذ ثنائيات (ELF) مباشرة داخل APK الخاص بـ HamedOS Launcher؛ لأن استهداف `targetSdkVersion >= 29` يفرض قيود **W^X / SELinux** التي تمنع تنفيذ ملفات (`exec()`) من مجلد بيانات التطبيق القابل للكتابة (`app_data_file`).

---

## 2. تقييم PRoot وتكامل Termux (`Termux Integration`)

### أ. تقييم PRoot (`proot-distro`)
- **المزايا:** لا يحتاج Root، يستخدم نواة الجهاز مباشرة (سرعة CPU قريبة من الأصلية للحسابات)، يدعم `proot-distro` إدارة صور Debian ARM64 وعمليات النسخ الاحتياطي والاستعادة بشكل ناضج.
- **القيود الجوهرية:**
  - عبء `ptrace` على عمليات الإدخال/الإخراج الكثيفة (مثل `apt upgrade` أو `npm install` أو فك ضغط آلاف الملفات الصغيرة).
  - لا يدعم `systemd`، ولا `Docker daemon`، ولا `mount` الحقيقي، ولا أدوات التصحيح المعتمدة على `ptrace` مثل `gdb` أو `strace` داخل الحاوية.

### ب. تقييم التكامل مع Termux (`RUN_COMMAND` Intent)
أفضل طريقة لربط HamedOS Launcher مع Termux دون كسر قيود Android الحديثة هي عبر **`RUN_COMMAND` Intent** الرسمي:

- **المتطلبات الإلزامية:**
  1. تثبيت Termux من **F-Droid أو GitHub Releases حصراً** (نسخة Google Play قديمة وغير متوافقة).
  2. تفعيل `allow-external-apps=true` داخل ملف `~/.termux/termux.properties`.
  3. إضافة الصلاحية `com.termux.permission.RUN_COMMAND` في `AndroidManifest.xml` وطلبها من المستخدم.
  4. إضافة بلوك `<queries>` لحزمة `com.termux` و `com.termux.x11` في `AndroidManifest.xml` (إلزامي عند `targetSdkVersion >= 30`).
  5. تمرير `PendingIntent` مع العلم `FLAG_MUTABLE` (إلزامي على Android 12+) لاستلام `STDOUT` و `EXIT_CODE`.

**التوصية القابلة للتنفيذ:**
- لا ترسل أوامر Shell معقدة وطويلة من تطبيق Android. بدلاً من ذلك، ضع **سكربتات تحكم صغيرة وموقعة الإصدار** داخل `$HOME/hamedos/bin/` (مثل `hamedos-ctl start|stop|status|backup|restore`)، واجعل HamedOS Launcher يستدعي هذا السكربت فقط عبر `RUN_COMMAND` مع مخرجات JSON منظمة.
- هذا الأسلوب يقلل الأخطاء، يسهل الفحص، ويمنع تسرب منطق Bash إلى كود Kotlin.

---

## 3. دراسة تشغيل الواجهة الرسومية باستخدام Termux:X11

تطبيق **Termux:X11** (المبني على خادم X محلي عبر Android NDK — مكتبة `lorie`) يتفوق بفارق ضخم على VNC من حيث الاستجابة، السلاسة، دعم اللمس، وتغيير الدقة الفوري.

### آلية التشغيل الموصى بها (Phase 4):
1. تثبيت تطبيق `termux-x11-universal-release.apk` (من GitHub Releases الرسمي) وحزمة `termux-x11-nightly` داخل Termux (`pkg install x11-repo termux-x11-nightly`).
2. تشغيل خادم X11 على مستوى Termux مع مشاركة `/tmp`:
   - `termux-x11 :1 &`
   - `proot-distro login debian --shared-tmp --bind ...`
   - داخل Debian: `export DISPLAY=:1 && dbus-launch --exit-with-session xfce4-session`
3. التحكم بالإعدادات برمجياً عبر الأداة الرسمية `termux-x11-preference` (ضبط DPI، وضع اللمس المباشر مقابل Touchpad، إخفاء شريط المفاتيح الإضافي، ودعم التدوير التلقائي).

### توصيات الأداء والتوافق على S25 Ultra:
- **البدء بـ XFCE الخفيف** (مع تعطيل Compositor الثقيل في البداية) على التصيير البرمجي (`llvmpipe`) لضمان الاستقرار 100% أولاً.
- **تأجيل تسريع GPU (Turnip / VirGL)** إلى ما بعد Release 1؛ لأن معمارية Adreno 830 على Snapdragon 8 Elite تواجه تغيرات مستمرة في دعم Turnip وقد تسبب انهيارات عشوائية في الجلسة الرسومية.
- **الصوت:** تشغيل PulseAudio في Termux عبر TCP (`module-native-protocol-tcp auth-ip-acl=127.0.0.1`) وتمرير `PULSE_SERVER=127.0.0.1` داخل Debian.

---

## 4. دراسة قيود Android وSamsung One UI على العمليات الخلفية

تُعد القيود الخلفية **السبب رقم 1 لفشل بيئات Linux على أجهزة Samsung الحديثة**. يجب معالجة 4 طبقات متداخلة:

1. **Phantom Process Killer (Android 12+):**
   - يقتل النظام أي تطبيق يتجاوز 32 عملية فرعية (Child Processes) بإشارة `SIGKILL (Signal 9)` — وهو ما يحدث فوراً عند فتح XFCE + متصفح أو محرر كود.
   - **الحل الإلزامي على S25 Ultra (Android 15/16):** تفعيل خيار المطورين **"تعطيل قيود العمليات الفرعية" (Disable child process restrictions)** ثم إعادة تشغيل الجهاز.
   - **تنبيه مهم:** إغلاق خيارات المطورين أو تثبيت تحديث نظام One UI قد يعيد تفعيل هذا القيد تلقائياً؛ لذا يجب على HamedOS فحصه أو تنبيه المستخدم بعد كل تحديث.

2. **قيود Foreground Services (Android 14/15/16):**
   - استدعاء `startForeground()` دون تحديد `foregroundServiceType` يرمي `MissingForegroundServiceTypeException`.
   - النوع `dataSync` مقيد بـ 6 ساعات كل 24 ساعة في Android 15، ولا يُسمح ببدئه من `BOOT_COMPLETED`.
   - **الحل:** الاعتماد على Foreground Service الخاص بـ Termux مع `termux-wake-lock` لإبقاء بيئة Linux حية، واستخدام نوع `specialUse` فقط في HamedOS Launcher إذا احتاج لخدمة مراقبة مستمرة (مع توثيق واضح في Manifest)، مع تجنب التشغيل التلقائي القسري من `BOOT_COMPLETED`.

3. **قيود Background Activity Launch (BAL):**
   - Android 14+ يمنع التطبيقات في الخلفية من فتح شاشات (Activities) فجأة.
   - **الحل:** يجب أن يكون إطلاق `Termux:X11` ناتجاً مباشرة عن نقرة مستخدم من HamedOS Launcher وهو في المقدمة (Foreground)، وتمرير `EXTRA_BACKGROUND=true` لأوامر التحكم الخلفية لـ Termux.

4. **قيود Samsung One UI (`Device Care`):**
   - يضع One UI التطبيقات في قوائم "التطبيقات النائمة" و"النوم العميق" بقوة أكبر من Android الخام.
   - **الحل الإلزامي (تُضاف في شاشة الإعداد الأولي Preflight):**
     - ضبط البطارية إلى **غير مقيد (Unrestricted)** لكل من: `HamedOS Launcher`، `Termux`، و`Termux:X11`.
     - إضافتها جميعاً إلى قائمة **"التطبيقات التي لا تدخل في وضع السكون أبداً" (Never auto sleeping apps)**.

---

## 5. طريقة فصل Linux `rootfs` عن بيانات المستخدم

لتحقيق مبدأ الأمان والاستعادة السريعة دون فقدان الملفات، يجب الفصل الصارم بين **نظام التشغيل (Ephemeral)** و**بيانات المستخدم (Persistent)**:

### هيكل المسارات المقترح (داخل بيئة Termux المعزولة):
```text
$HOME/hamedos/
├── bin/                   # سكربتات التحكم (hamedos-ctl) وإصداراتها
├── config/                # إعدادات البيئة وملف runtime-state.json
├── logs/                  # سجلات التشغيل والأخطاء (محدودة الحجم بـ logrotate)
├── user-home/             # بيانات المستخدم الدائمة -> تُربط عبر --bind إلى /home/hamed
└── backups/               # النسخ الاحتياطية (منفصلة تماماً عن TermuxUI و PocketLinux)
    ├── user-home/         # نسخ يومية سريعة (tar.zst + sha256)
    └── rootfs-golden/     # صورة نظيفة للنظام بعد تثبيت الحزم الأساسية
```

### قواعد الربط (`--bind`) الحرجة:
- **ممنوع** وضع `/home/hamed` مباشرة على `/sdcard` (مساحة التخزين المشتركة)؛ لأن نظام ملفات Android FUSE/Scoped Storage لا يدعم صلاحيات POSIX أو الروابط الرمزية (Symlinks) أو مقابس UNIX، مما يكسر `git` و`ssh` و`npm` و`dbus`.
- يُحفظ `user-home` على التخزين الداخلي السريع (`ext4/f2fs`) داخل `$HOME/hamedos/user-home` ويُربط عند الدخول:  
  `--bind $HOME/hamedos/user-home:/home/hamed`
- يُربط مجلد تبادل ملفات منفصل فقط للوصول من Android:  
  `--bind /sdcard/HamedOS_Shared:/mnt/shared`

**الفائدة العملية:** عند تلف حزمة أو كسر النظام (`rootfs`)، يمكن حذف `rootfs` وإعادة تثبيته أو استعادة `rootfs-golden` خلال دقائق، بينما يبقى مجلد `user-home` (مشاريعك، إعداداتك، مفاتيحك) سليماً 100%.

---

## 6. اقتراح بنية Modules صغيرة وقابلة للتطوير

راجع الملف التفصيلي `02_Modules_and_Runtime_Contract.md` للاطلاع على العقود والاعتماديات الكاملة. الملخص المعماري:

- `:app` — نقطة الدخول، شاشة Launcher، وربط Dependency Injection.
- `:core-model` — نماذج البيانات والحالات فقط (بدون اعتماد على Android SDK).
- `:runtime-api` — واجهات مجردة (`LinuxRuntimeController`, `DesktopController`, `BackupController`). **الواجهة تتحدث مع هذا الموديل فقط.**
- `:runtime-mock` — محاكاة كاملة لاختبار الواجهة (Phase 1) دون الحاجة لتشغيل Linux فعلياً.
- `:runtime-termux` — التنفيذ الفعلي عبر Termux `RUN_COMMAND` + `hamedos-ctl`. (يمكن لاحقاً إضافة `:runtime-avf` دون تعديل سطر واحد في الواجهة).
- `:desktop-x11` — إطلاق وضبط `Termux:X11` وملفات الدقة والتدوير.
- `:diagnostics` — فحوصات ما قبل التشغيل (Preflight: نسخة Termux، `allow-external-apps`، حالة البطارية، إشعارات X11، وتنبيه Phantom Process Killer).
- `:storage-backup` — إدارة النسخ الاحتياطي والاستعادة والتحقق من بصمات `SHA-256`.

---

## 7. المخاطر التقنية التي قد تمنع عمل المشروع

تم توثيق السجل الكامل في `03_Risk_Register.csv`. أهم المخاطر القاتلة (Showstoppers):

1. **القتل المفاجئ للجلسة (`Signal 9`)** بسبب Phantom Process Killer أو Samsung `Device Care` — يمنع أي عمل جاد.
2. **تثبيت Termux من Google Play** — يكسر المستودعات وتكامل Termux:X11 فوراً.
3. **غياب المزامنة في `RUN_COMMAND` (حالات معلقة / Zombie States)** — إذا قُتلت عملية في الخلفية وبقيت الواجهة تعرض حالة "Running". (الحل: التحقق دائماً من PID/Lockfile فعلي عبر `hamedos-ctl status` وليس الاعتماد على الذاكرة المؤقتة للتطبيق).
4. **مخالفة سياسات `W^X` أو `BAL`** إذا حُاول تنفيذ ملفات مباشرة من HamedOS أو فتح X11 من الخلفية.
5. **تلف أو تداخل ملفات المستخدم السابقة (`TermuxUI` / `PocketLinux`)** في حال عدم عزل المسارات داخل `$HOME/hamedos/`.
6. **انهيار الجلسة الرسومية عند تدوير الشاشة أو تبديل النوافذ** إذا لم تُضبط إعدادات `termux-x11-preference` وXFCE بشكل صحيح.

---

## 8. ملخص خطة الاختبار الفعلية على Samsung Galaxy S25 Ultra

التفاصيل الكاملة مع أوامر التحقق ومعايير القبول موجودة في `04_S25_Ultra_Test_Plan.md`. تغطي الخطة جميع شروط **Release Gate** في خطة المشروع:
- **المرحلة A (التحقق المسبق وحماية البيانات):** التأكد من سلامة نسخ `TermuxUI` و`PocketLinux` وفحص Preflight.
- **المرحلة B (دورة حياة الطرفية):** التثبيت النظيف، التشغيل الأول، الإيقاف النظيف (بدون عمليات يتيمة)، وإعادة التشغيل المتكرر.
- **المرحلة C (الصمود ضد قيود Android/One UI):** إغلاق قسري (Force-Stop) لتطبيق HamedOS، قفل الشاشة 30 دقيقة، إعادة تشغيل الهاتف، واختبار إجهاد >35 عملية فرعية (اختبار Signal 9).
- **المرحلة D (الفصل والاستعادة):** نسخ `user-home`، مسح وإعادة بناء `rootfs`، استعادة البيانات، والتحقق من بصمة `SHA-256`.
- **المرحلة E (الواجهة الرسومية Termux:X11):** تشغيل XFCE، اختبار اللمس والتدوير (عمودي/أفقي)، لوحة المفاتيح، والإغلاق النظيف دون تسريب ذاكرة.
