# Testing Strategy & Verification Report — LectureMind AI

## مستويات الاختبار المنفذة
يعتمد المشروع على اختبارات JVM سريعة ومستقلة عبر **JUnit 4 + Robolectric (`@Config(sdk = [36])`) + Coroutines Test**:
1. **Unit Tests (`ExportFormatterTest`, `AcademicIntelligenceTest`)**:
   - اختبار تنسيق الطوابع الزمنية وتصفية أوضاع التصدير الأربعة (الكامل، شرح الدكتور فقط، الأسئلة والأجوبة الأكاديمية، مع الطوابع الزمنية).
   - اختبار قواعد عدم حذف المقاطع منخفضة الثقة ووسمها بـ `UNCERTAIN`.
   - اختبار رفض رفع المحاضرة دون موافقة صريحة (`ConsentRequiredException`).
2. **Database & Repository Tests (`LectureDatabaseTest`)**:
   - اختبار `Room` داخل الذاكرة (in-memory DB) لعمليات الإدراج، البحث، إعادة التسمية، تحديث حالة التفريغ، تعيين الدكتور يدوياً، استعادة جلسة التسجيل المتوقفة (`recording_sessions`)، والحذف التتابعي (`CASCADE`).
3. **Transcription Pipeline Tests (`TranscriptionPipelineTest`)**:
   - اختبار دمج المقاطع بترتيبها الزمني مع الحفاظ على `startOffsetMs`.
   - اختبار منع تكرار معالجة المقاطع المكتملة (`TRANSCRIBED`) عند الاستئناف بعد انقطاع الإنترنت.
   - اختبار التعامل مع فشل مزود الخدمة وحفظ رسالة الخطأ الحقيقية وحالة `FAILED` للاستئناف لاحقاً.
4. **Export Tests (`ExportExportersTest`)**:
   - اختبار توليد ملف `TXT` بترميز `UTF-8` ومحتوى عربي سليم.
   - اختبار توليد ملف `DOCX` حقيقي كأرشيف ZIP يحتوي على `word/document.xml` و`[Content_Types].xml` ووسوم الاتجاه العربي `bidi`/`rtl`.
   - اختبار هيكل مستند `PDF` العربي (`isRtl` وجميع الحقول)؛ أما التحقق من المخرج الثنائي `%PDF-` عبر `android.graphics.pdf.PdfDocument` فيتم تجاوزه تلقائياً في بيئة JVM (`Assume`) لأن Robolectric 4.16.1 لا يوفّر `nativeCreateDocument()`، ويحتاج التحقق منه على جهاز Android فعلي.
5. **Security & Formatters Tests (`FormattersAndSecurityTest`)**:
   - اختبار حظر اتصالات `http://` غير المشفرة في `CustomHttpsSttProvider` وإجبار المقاطع منخفضة الثقة على تصنيف `UNCERTAIN`.

> **ملاحظة بيئة التنفيذ**: لا يتوفر Emulator أو `adb` في بيئة البناء السحابية؛ لذلك يتم التحقق من الكود عبر اختبارات `Robolectric` وبناء Gradle الفعلي، وتُوثّق اختبارات الأجهزة الفعلية (إطفاء الشاشة أثناء التسجيل، سعة التخزين الحقيقية، استجابة الميكروفون الفعلي) للتجربة الميدانية على الهاتف.
