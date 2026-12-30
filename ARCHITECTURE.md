# Architecture & ADRs — LectureMind AI

## 1. البنية المعمارية العامة
يتبع المشروع معمارية **Clean Architecture + MVVM** مقسمة منطقياً إلى حزم واضحة داخل `com.example`:
- `data.local`: كيانات Room، DAOs، قاعدة البيانات `LectureMindDatabase`، وإعدادات `UserPreferencesRepository` (DataStore).
- `data.repository`: `LectureRepository` الذي يعزل طبقة البيانات عن `ViewModel`.
- `domain.model`: نماذج النطاق، حالات التفريغ، تصنيفات الذكاء الأكاديمي، وأنواع التصدير.
- `audio`: `LectureRecordingService` (Foreground Service `microphone`)، `AudioPlayerController` (Media3 ExoPlayer)، و`AudioChunker` (MediaExtractor/MediaMuxer).
- `transcription`: واجهة `TranscriptionProvider` المستقلة، `FirebaseAiTranscriptionProvider` (`gemini-4-hydrogen` + fallback `gemini-3.5-flash-lite`)، `CustomHttpsSttProvider` القابل للتهيئة، `TranscriptionPipelineCoordinator`، و`TranscriptionWorker` (WorkManager).
- `export`: `DocxExporter`, `PdfExporter`, `TxtExporter`, و`ExportFormatter`.
- `ui`: نظام التصميم (`theme`)، شجرة التنقل (`navigation`)، و15 شاشة Jetpack Compose تدعم RTL/LTR.

## 2. قرارات معمارية (ADRs)

### ADR-001: تخزين محلي صارم في Room دون مزامنة سحابية
- **القرار**: استخدام Room لتخزين بيانات المحاضرات، المقاطع الصوتية، التفريغ الخام، المقاطع المصنفة، وقائمة المتحدثين.
- **السبب**: متطلبات الخصوصية الصارمة في المشروع تلزم بحفظ التسجيلات والبيانات محلياً وعدم رفع أي محتوى إلا بعد موافقة صريحة للمعالجة فقط.

### ADR-002: استخدام Firebase AI Logic مع App Check بدلاً من تضمين API Keys
- **القرار**: استخدام `Firebase.ai` (`gemini-4-hydrogen` مع `ThinkingLevel.LOW` وfailover إلى `gemini-3.5-flash-lite` بـ `ThinkingLevel.MINIMAL`) للمحتوى الصوتي متعدد الوسائط والتحليل الأكاديمي المنظم (Structured JSON).
- **السبب**: منع تخزين أي `GEMINI_API_KEY` داخل APK أو المستودع، وتوفير مصادقة `App Check` مدمجة. كما يتم الإبقاء على واجهة `TranscriptionProvider` مفتوحة لتوصيل مزود STT خارجي (HTTPS) مستقبلاً.

### ADR-003: توليد ملفات DOCX وPDF أصلية بدون مكتبات ثقيلة خارجية
- **القرار**: بناء ملفات `.docx` (OOXML مضغوط عبر `ZipOutputStream` مع وسوم `<w:bidi/>` و`<w:rtl/>`) و`.pdf` (عبر `PdfDocument` و`StaticLayout` بخط `IBM Plex Sans Arabic` المدمج).
- **السبب**: ضمان عدم وجود تبعيات ثقيلة ترفع حجم APK أو تفشل في دعم RTL العربي، وضمان إنتاج ملفات حقيقية قابلة للفتح في Word وقارئات PDF.

### ADR-004: عدم افتراض أن المتحدث الأول هو الدكتور
- **القرار**: حفظ جميع المتحدثين في جدول `speakers` بقيمة افتراضية `isLecturer = false` وإلزام المستخدم بتحديد الدكتور يدوياً في شاشة تحديد المتحدثين.

### ADR-005: Foreground Service للتسجيل + WorkManager للتفريغ
- **القرار**: فصل عملية التسجيل الحي (تتطلب `foregroundServiceType="microphone"` وإشعاراً دائماً) عن عملية الرفع والمعالجة (`WorkManager` بشرط اتصال الشبكة وبعد الموافقة الصريحة).
