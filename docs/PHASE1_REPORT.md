# تقرير المرحلة الأولى — HamedOS Launcher 0.1

التاريخ: 4 ديسمبر 2026 — الفرع: `hamedos-foundation`

## 1. الأخطاء التي وُجدت في الحزمة المرفقة (HamedOS_Complete_Bundle_0.1)

| # | الملف | المشكلة | ما تم |
|---|---|---|---|
| 1 | `HamedOS_Starter/app/.../MainActivity.kt` | يستخدم `LocalLayoutDirection` بدون `import` ← **خطأ ترجمة**، لا يُبنى. | أُعيدت كتابة الواجهة كاملة. |
| 2 | `HamedOS_Starter` | لا توجد ملفات Gradle إطلاقاً (`settings`, `build.gradle`, wrapper) ولا `namespace` ← المشروع غير قابل للبناء. | أُضيفت كل ملفات البناء + Gradle wrapper. |
| 3 | `res/values-ar/strings.xml` | لا يوجد `values/strings.xml` افتراضي، وكل النصوص مكتوبة داخل الكود، فالتبديل بين اللغتين لا يستخدم ملفات اللغة. | ملفان كاملان للعربية والإنجليزية (70+ نصاً). |
| 4 | `04-splash-screen/themes.xml` | يعتمد على `Theme.SplashScreen` و`Theme.Material3` ← يتطلب مكتبتين إضافيتين (core-splashscreen وMaterial Components) غير ضروريتين، ويتعارض مع `styles.xml` في الـ Starter (ثيمان مختلفان للتطبيق). | ثيم واحد من Android نفسه + شاشة البداية الأصلية في Android 12+ بدون مكتبات. |
| 5 | `splash_mark.xml` | المربع (80 من 120) أكبر من الدائرة التي يعرضها Android 12 في شاشة البداية ← تُقص زواياه. | رُسم من جديد بزوايا دائرية داخل المنطقة الآمنة. |
| 6 | `DESIGN_SYSTEM.md` مقابل `hamedos-identity` | قيم متعارضة: لون النص الثانوي `#9BAEB4`/`#9FB0B8`، الحدود `#263840`/`#22313B`، السطح المرتفع `#1A272F`/`#18242C`، نصف القطر 18/16 و14/12، الخط Noto Sans Arabic مقابل IBM Plex Sans Arabic. | اعتُمدت حزمة الهوية كمرجع؛ ألوان التحذير/الخطأ/النجاح أُخذت من DESIGN_SYSTEM لأنها غير موجودة في الهوية. |
| 7 | `hamedos-identity/README.md` | يطلب خطوط IBM Plex Sans Arabic وInter وJetBrains Mono لكنها **غير موجودة** في الحزمة. | يُستخدم خط النظام مؤقتاً (خط سامسونج العربي)؛ إضافة الخطوط في المرحلة الثانية. |
| 8 | التصميم | الشريط السفلي يحتاج أيقونتي «الرئيسية» و«التطبيقات» وليستا ضمن أيقونات الهوية السبع. | رُسمتا بنفس الأسلوب (خط 1.75، زوايا دائرية، لونان). |
| 9 | الـ Starter والنموذج | نص الحقوق «مصمم ومطور بواسطة حامد الدهاش» يختلف عن صيغتك المعتمدة. | «من تطوير: حامد الدهاش». |
| 10 | المراجعة المعمارية | تقترح 8 وحدات Gradle وواجهة `LinuxRuntimeController`، بينما ARCHITECTURE.md وطلبك يحددان `LinuxRuntime` بسيطة. 8 وحدات مبكرة جداً لمرحلة الواجهة. | وحدة واحدة مقسمة بحزم (`runtime/`, `ui/`)؛ يمكن فصلها لاحقاً بدون تغيير الكود. |
| 11 | المراجعة المعمارية | تبني المرحلة الثانية على تطبيق **Termux الخارجي** (RUN_COMMAND)، وهذا يتعارض مع هدفك بتطبيق خاص بك تتحكم فيه بالكامل. | قرار للمرحلة الثانية (انظر القسم 5). |
| 12 | المراجعة المعمارية | جملة «AVF غير مدعوم على S25 Ultra» مصدرها «تقارير مجتمع» فقط وليس مرجعاً رسمياً. | تُعامل كفرضية تُفحص على الجهاز. |
| 13 | `ic_launcher.xml` | لا توجد أيقونات PNG للأجهزة الأقدم من Android 8. | حُدد الحد الأدنى Android 8.0 (API 26) فلا حاجة لها. |

## 2. ما تم تنفيذه (مطابق للمطلوب)

1. مشروع Android Studio قابل للبناء: Gradle 8.14.3، AGP 8.11.1، Kotlin 2.2.0، compileSdk/targetSdk 35، minSdk 26.
2. Kotlin + Jetpack Compose (Material 3) فقط. الاعتماديات: `activity-compose` و`compose ui/foundation/material3`. للاختبار: JUnit و`coroutines-test`.
3. الشاشة الرئيسية حسب النموذج: الترويسة مع الشعار وزر اللغة، بطاقة الحالة مع شارة الحالة ومؤشر التقدم ورسالة الخطأ، زر رئيسي واحد (تجهيز ← تشغيل ← إيقاف ← إعادة المحاولة)، الوصول السريع، الحقوق.
4. العربية RTL افتراضياً + الإنجليزية LTR، تبديل فوري يُحفظ، والطرفية دائماً LTR.
5. الهوية: الألوان والأبعاد، أيقونة التطبيق التكيفية (مع monochrome لأندرويد 13+)، الأيقونات السبع، الشعار، شاشة البداية.
6. `LinuxRuntime`: `install()`, `start()`, `stop()`, `getStatus()`, `getLogs()` + `runProbe()` لأوامر ثابتة. كل العمليات تتحمل التكرار (الضغط مرتين لا يشغّل جلستين).
7. `MockLinuxRuntime`: كل الحالات + خيار «محاكاة فشل التشغيل» في الإعدادات لاختبار شاشة الخطأ.
8. التنقل: 4 تبويبات + صفحتا الطرفية وسطح المكتب، وزر الرجوع في الجهاز يعمل، والحالة تبقى عند تدوير الشاشة.
9. APK تجريبي عبر GitHub Actions (انظر README).

**إضافة بطلبك («ادمج نظام لينكس بسيط»):** `AndroidShellLinuxRuntime` — Linux حقيقي بدون تثبيت: صدفة Android المدمجة (النواة + toybox)، داخل مجلد التطبيق الخاص فقط، بدون Root، بدون تعديل Android، وبدون Debian أو PRoot. الحالة «يعمل» لا تظهر إلا بعد أن تردّ العملية فعلياً، وعند العودة للتطبيق تُفحص الحالة الحقيقية من جديد.

لم يُلمس: أي ملف PocketLinux، ولا Debian، ولا PRoot، ولا نظام Android.

## 3. الملفات المنشأة

**البناء:** `settings.gradle.kts`، `build.gradle.kts`، `gradle.properties`، `gradlew`، `gradlew.bat`، `gradle/wrapper/*`، `app/build.gradle.kts`، `app/hamedos-debug.keystore`، `.gitignore`، `.github/workflows/build-apk.yml`

**الكود (`app/src/main/java/com/hamed/hamedos/`):**
- `MainActivity.kt` — نقطة الدخول، شاشة البداية، فحص الحالة عند العودة.
- `HamedOSApplication.kt`، `AppContainer.kt` — إنشاء المحركات (بدون مكتبة DI).
- `AppSettings.kt` — حفظ اللغة والمحرك.
- `MainViewModel.kt` — يربط الأزرار بالمحرك؛ لا ينفذ أوامر.
- `runtime/LinuxRuntime.kt` — الواجهة، الحالات، رموز الأخطاء، الأوامر الثابتة.
- `runtime/LogBuffer.kt` — سجل محدود (500 سطر).
- `runtime/MockLinuxRuntime.kt` — المحرك التجريبي.
- `runtime/AndroidShellLinuxRuntime.kt` — محرك Linux الحقيقي البسيط.
- `ui/theme/Theme.kt`، `ui/Localization.kt`، `ui/Components.kt`، `ui/HamedOSApp.kt` (التنقل)
- `ui/screens/HomeScreen.kt`، `TerminalScreen.kt`، `SettingsScreen.kt`، `OtherScreens.kt` (التطبيقات، الملفات، سطح المكتب)، `RuntimeText.kt`

**الموارد (`app/src/main/res/`):** `values/strings.xml`، `values-ar/strings.xml`، `values/themes.xml`، `values-v31/themes.xml`، `values/colors.xml` و`dimens.xml` (من الهوية)، `mipmap-anydpi-v26/ic_launcher.xml` (من الهوية)، `drawable/`: 9 من الهوية + `splash_mark.xml` (مُصلح) + `ic_home.xml`، `ic_apps.xml`، `ic_arrow_back.xml`، `ic_logo_mark.xml` (جديدة).

**الاختبارات:** `app/src/test/.../MockLinuxRuntimeTest.kt` (5 اختبارات)، `AndroidShellLinuxRuntimeTest.kt` (2 — يشغّل صدفة حقيقية على خادم البناء).

**التوثيق:** `README.md`، `docs/PHASE1_REPORT.md`؛ ونُسخت كما هي: `docs/ROADMAP.md`، `ARCHITECTURE.md`، `ACCEPTANCE.md`، `docs/bundle-review/*`، `design/*`، `branding/*`.

## 4. قائمة الاختبار اليدوي على S25 Ultra

- [ ] التطبيق يفتح بدون توقف، بشاشة بداية داكنة وشعار غير مقصوص.
- [ ] الواجهة بالعربية ومن اليمين لليسار؛ زر EN يقلبها للإنجليزية ومن اليسار لليمين، ويبقى الاختيار بعد إغلاق التطبيق.
- [ ] الشاشة الرئيسية تتسع للجوال بدون قص؛ كل الأزرار سهلة اللمس.
- [ ] المحرك التجريبي: تجهيز ← شريط تقدم ← «متوقف — تجريبي» ← تشغيل ← «يعمل — تجريبي» ← إيقاف.
- [ ] الإعدادات ← «محاكاة فشل التشغيل» ← تشغيل ← تظهر بطاقة خطأ حمراء وزر «إعادة المحاولة».
- [ ] لا يمكن تبديل المحرك أثناء التشغيل (تظهر رسالة).
- [ ] صدفة Android: تجهيز ← تشغيل ← في الطرفية سطر `shell ready: Linux aarch64`.
- [ ] أزرار الطرفية الثمانية تعطي مخرجات حقيقية (`aarch64`، `uid=...`، عدد الأنوية...).
- [ ] تدوير الشاشة أثناء التشغيل لا يوقف الصدفة ولا يغير التبويب.
- [ ] إيقاف ← «متوقف» وفي السجل `stopped (exit code 0)`.
- [ ] تشغيل ثم «إيقاف إجباري» للتطبيق من إعدادات Android ثم فتحه: الحالة «متوقف» وليست «يعمل» وهمية.
- [ ] زر الرجوع: من الطرفية ← الرئيسية؛ من تبويب آخر ← الرئيسية؛ من الرئيسية ← خروج.

## 5. المهام المتبقية للمرحلة الثانية

**قرار أولاً (يحتاج موافقتك):** كيف يعمل Debian؟
- **أ) داخل HamedOS نفسه (مُوصى به لهدفك):** تضمين `proot` (مفتوح المصدر، GPL-2.0) كملف `libproot.so` داخل APK — ملفات مجلد المكتبات مسموح تنفيذها رغم قيود Android 10+. هذه طريقة تطبيقات مثل UserLAnd وAndronix. لا يحتاج Termux، وكل شيء قابل للتعديل.
- **ب) عبر تطبيق Termux الخارجي** (كما في المراجعة المعمارية): أسرع بداية، لكنه يعتمد على تطبيق لا تتحكم فيه.
- ملاحظة ترخيص: أي كود مأخوذ من Termux أو proot (GPL) يجعل التطبيق نفسه GPL إن وُزِّع؛ مناسب لمشروع مفتوح، ويجب ذكره قبل أي نشر.

**المهام بعد القرار:**
1. محرك `DebianProotRuntime` ينفذ نفس `LinuxRuntime` (تثبيت، تشغيل، إيقاف، حالة، سجلات).
2. تنزيل Debian ARM64 rootfs مع التحقق من SHA-256 ومنع مسارات الأرشيف الخطرة.
3. فصل `rootfs` عن `user-home` (المنزل لا يُمسح عند إعادة تثبيت النظام).
4. فحص الحالة الحقيقي عبر PID/ملف قفل، وإيقاف نظيف لكل العمليات الفرعية.
5. شاشة فحص الجاهزية (Preflight): البطارية «غير مقيد»، تنبيه Phantom Process Killer، المساحة المتاحة.
6. Foreground Service من نوع `specialUse` لإبقاء الجلسة حية مع إشعار.
7. طرفية تفاعلية حقيقية (إدخال حر داخل Debian فقط، مع دعم العربية).
8. تضمين خطوط IBM Plex Sans Arabic وInter وJetBrains Mono (رخصة OFL) إن وافقت على زيادة حجم APK.
9. اختبارات المجموعتين 1 و2 من `docs/bundle-review/04_S25_Ultra_Test_Plan.md` على الجهاز.
10. لاحقاً (المرحلة 3–4): النسخ الاحتياطي والاستعادة، ثم سطح مكتب XFCE.
