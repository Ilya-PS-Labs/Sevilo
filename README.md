# Wuvilo — ووفيلو

متصفح Android مستقل مبني على **Mozilla GeckoView الرسمي (Release)** ومكونات **Android Components** وواجهة **Jetpack Compose RTL** عربية كاملة مستوحاة بدقة من التصميم المعتمد لووفيلو.

## المبادئ الهندسية المطبّقة
- **محرك رسمي بدون تعديل**: `org.mozilla.geckoview:geckoview:162.0.20261218144139` بدون ترقيع Gecko أو تعديل Firefox.
- **معمارية Fenix الحديثة (Modular)**: فصل تام بين المحرك، إدارة الحالة، التخزين المحلي، نظام الإضافات، وطبقة الواجهة.
- **إضافات Firefox (Maximum Compatibility)**: دمج مباشر مع `WebExtensionController` و`PromptDelegate` مع نموذج توافق ثلاثي (`متوافق` / `متوافق جزئياً` / `غير مدعوم`) وفحص صارم للمصادر والتواقيع.
- **الخصوصية والأمان (OWASP MASVS)**: عزل كامل لجلسات التصفح الخاص (وقاعدة بيانات مؤقتة في الذاكرة)، التحقق القياسي من TLS بدون تجاوز، مفاتيح تشفير عبر **Android Keystore**، وتقييد `guava:33.7.2-android` لمعالجة CVE-2026-102554.
- **بدون حسابات سحابية في v1.0**: تخزين محلي كامل عبر Room وDataStore مع دعم التصدير والاستيراد JSON.

## طريقة بناء APK من الهاتف عبر GitHub Actions
1. أنشئ مستودعاً جديداً على GitHub (مثلاً `wuvilo-browser`).
2. ارفع محتويات مجلد `Wuvilo` بالكامل إلى المستودع (فرع `main`).
3. أضف ملفات `gradlew` و`gradle/wrapper/gradle-wrapper.jar` مرة واحدة عبر `gradle wrapper` من أي بيئة أو جهاز يدعم Gradle، أو شغّل Workflow يدوي إن رغبت.
4. افتح تبويب **Actions** ← سيبدأ **Wuvilo CI** تلقائياً بتشغيل الاختبارات وبناء ملف `wuvilo-debug-apk` القابل للتحميل والتثبيت مباشرة على جهاز Android.

## ملاحظة حول التحقق
تم توليد المشروع والتحقق الهيكلي منه (صحة ملفات XML/TOML/YAML، توازن الأقواس في Kotlin، تطابق الوحدات في `settings.gradle.kts`، وسلامة الأيقونات المستخرجة) داخل بيئة معزولة لا تحتوي على Android SDK أو اتصال بالإنترنت، لذلك يجب تشغيل أول بناء فعلي عبر GitHub Actions أو Android Studio (مع JDK 17).
