# Build and Release Guide — LectureMind AI

## متطلبات البناء
- **JDK**: 11+ (يفضل JDK 17/21 المدمج مع Android Studio الحديث)
- **Android Gradle Plugin**: مضبوط في `gradle/libs.versions.toml`
- **compileSdk / targetSdk**: 37 (`minSdk`: 24)

## أوامر البناء والاختبار
```bash
# تشغيل اختبارات الوحدة وRobolectric
./gradlew :app:testDebugUnitTest

# بناء APK نسخة Debug القابلة للتثبيت والاختبار
./gradlew :app:assembleDebug

# بناء APK نسخة Release (يتطلب متغيرات التوقيع البيئية)
export KEYSTORE_PATH=/path/to/my-upload-key.jks
export STORE_PASSWORD=...
export KEY_PASSWORD=...
./gradlew :app:assembleRelease
```

## مخرجات APK
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

## ملاحظات مهمة قبل النشر للإنتاج
1. يتم تهيئة **App Check** تلقائياً في وضع Debug عبر `FIREBASE_APPCHECK_DEBUG_TOKEN`.
2. في وضع Release، يستخدم التطبيق مفتاح `recaptcha_site_key` المعرف في `app/src/main/res/values/firebase_applet_config.xml`.
3. لا تقم أبداً بإضافة مفاتيح API خاصة إلى `BuildConfig` أو المستودع.
