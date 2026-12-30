# LectureMind AI

**LectureMind AI** هو تطبيق Android أصلي ومستقل لتحويل المحاضرات الصوتية إلى نصوص أكاديمية منظمة، مع دعم اللغة العربية الفصحى واللهجات العربية (خاصة اللهجة اليمنية) والمصطلحات الإنجليزية العلمية داخل الشرح العربي.

## أبرز المزايا الهندسية
- **تسجيل محلي احترافي (M4A/AAC)**: يعتمد على `Foreground Service` من نوع `microphone` مع استمرار التسجيل عند إطفاء الشاشة، دعم الإيقاف المؤقت والاستئناف، وحفظ الحالة للاستعادة بعد إغلاق التطبيق أو انقطاع الطاقة.
- **الخصوصية أولاً**: لا يتم رفع أي ملف صوتي تلقائياً؛ تتطلب كل عملية رفع موافقة صريحة توضح اسم الملف، حجمه، والجهة المستقبلة (`Firebase AI Logic / Gemini`).
- **تفريغ صوتي هجين وقابل للاستئناف**: تقسيم التسجيل إلى مقاطع باستخدام `MediaExtractor`/`MediaMuxer` (مع حد حجم آمن أقل من 20MB لكل مقطع)، حفظ تقدم كل مقطع في `Room`، وإعادة المحاولة عبر `WorkManager` دون تكرار أو فقدان الطوابع الزمنية.
- **تمييز المتحدثين (Speaker Diarization)**: تمييز المتحدثين وربط المقاطع بالطوابع الزمنية، مع إلزام تحديد «الدكتور» يدوياً دون افتراض أن المتحدث الأول هو المحاضر.
- **الذكاء الأكاديمي وتنقية المحاضرة**: تصنيف كل مقطع إلى (شرح الدكتور، سؤال الطالب، إجابة الدكتور، نقاش أكاديمي، حديث جانبي، محتوى غير مؤكد) مع الاحتفاظ الدائم بالتفريغ الخام والتسجيل الأصلي.
- **تصدير حقيقي يدعم العربية RTL**: توليد ملفات `DOCX` (OOXML حقيقي بـ `ZipOutputStream` مع `bidi`/`rtl`) و`PDF` (باستخدام `android.graphics.pdf.PdfDocument` وخطوط `IBM Plex Sans Arabic` المدمجة واتجاه RTL عبر `StaticLayout`) و`TXT` بترميز `UTF-8`.

## التقنيات المستخدمة
- Kotlin + Jetpack Compose + Material 3
- Clean Architecture / MVVM
- Room Database + Kotlin Coroutines & Flow
- DataStore Preferences
- WorkManager + Android Foreground Service (`microphone`)
- Media3 ExoPlayer للتشغيل الصوتي
- Firebase AI Logic (`gemini-4-hydrogen` + fallback `gemini-3.5-flash-lite`) مع App Check
- واجهة مزودي خدمة التفريغ الصوتي (`TranscriptionProvider`) قابلة للاستبدال

## تشغيل المشروع وبناؤه
راجع `BUILD_AND_RELEASE.md` لتعليمات البناء وإنتاج APK.
