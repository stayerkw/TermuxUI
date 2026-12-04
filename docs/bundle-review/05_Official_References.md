# المصادر الرسمية المعتمدة

تستند جميع التوصيات والقرارات المعمارية في هذا التقرير إلى الوثائق الرسمية التالية:

## 1. Android Developers & AOSP
1. **Android Foreground Service Types (Android 14+):**  
   https://developer.android.com/about/versions/14/changes/fgs-types-required
2. **Foreground Service Types Reference & Timeouts:**  
   https://developer.android.com/develop/background-work/services/fgs/service-types
3. **Changes to Foreground Service Types in Android 15 (dataSync 6h limit & BOOT_COMPLETED restrictions):**  
   https://developer.android.com/about/versions/15/changes/foreground-service-types
4. **Package Visibility Filtering on Android (API 30+ `<queries>`):**  
   https://developer.android.com/training/package-visibility
5. **Restrictions on Starting Activities from the Background (BAL):**  
   https://developer.android.com/guide/components/activities/background-starts
6. **Android Virtualization Framework (AVF) Overview:**  
   https://source.android.com/docs/core/virtualization

## 2. Termux & PRoot Ecosystem
7. **Termux `RUN_COMMAND` Intent Official Specification:**  
   https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent
8. **Termux:X11 Official Repository & CLI Preferences (`termux-x11-preference`):**  
   https://github.com/termux/termux-x11
9. **Termux `proot-distro` Official Repository:**  
   https://github.com/termux/proot-distro
10. **Termux Phantom Process Killer (Signal 9) Official Issue & Technical Analysis:**  
    https://github.com/termux/termux-app/issues/2366

## 3. ملاحظة حول دعم AVF على Samsung Galaxy S25 Ultra
- تقارير مجتمع مطوري Samsung وتفكيكات One UI 7/8 تؤكد عدم تفعيل `android.software.virtualization_framework` (AVF) على سلسلة Galaxy S25 (بمعالج Snapdragon 8 Elite)، مما يجعل مسار PRoot هو المسار العملي المعتمد حالياً لهذا الجهاز.
