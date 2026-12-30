# Changelog — LectureMind AI

## [1.0.0] - 2026-12-30
### Added
- تأسيس المشروع الأصلي باستخدام Kotlin وJetpack Compose وMaterial 3 ودعم RTL/LTR الكامل.
- نظام تسجيل صوتي احترافي `M4A/AAC` عبر `Foreground Service` (`microphone`) مع إيقاف مؤقت واستئناف واستعادة الجلسة بعد إعادة فتح التطبيق.
- قاعدة بيانات `Room` محلية تشمل `lectures`, `audio_chunks`, `speakers`, `transcript_segments`, `recording_sessions`.
- إعدادات `DataStore` (اللغة، المظهر، مزود التفريغ، حد حجم المقطع، إظهار الإعداد التمهيدي).
- محرك تفريغ هجين وقابل للاستئناف باستخدام `AudioChunker` و`WorkManager` و`Firebase AI Logic` (`gemini-4-hydrogen` + fallback `gemini-3.5-flash-lite`) مع `App Check`.
- حوار موافقة صريحة إلزامي قبل كل عملية رفع.
- نظام `Speaker Diarization` مع إلزام تحديد الدكتور يدوياً.
- محرك الذكاء الأكاديمي وتصنيف المقاطع (A–F) مع حماية المقاطع منخفضة الثقة.
- تصدير حقيقي يدعم العربية واتجاه RTL إلى `DOCX` و`PDF` و`TXT`.
- جميع الشاشات الـ 15 المطلوبة (Splash, Onboarding, Dashboard, Record, Lectures List, Lecture Detail, Audio Player, Transcription, Speaker Assignment, Transcript Review, Lecture Organization, Export, Settings, Storage Management, Providers & Connectivity).
- حزمة اختبارات JVM/Robolectric لوحدة البيانات والتفريغ والتصدير والخصوصية.
- التوثيق الهندسي الكامل (10 ملفات).
