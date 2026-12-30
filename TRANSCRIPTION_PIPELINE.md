# Transcription & Academic Intelligence Pipeline

## المراحل الخمس للتفريغ الهجين
1. **التسجيل والمعالجة الأولية محلياً**: تسجيل `.m4a` (`AAC-LC`, 16kHz/32kHz أو 44.1kHz أحادي mono ببت ريت مقتصد 64kbps لحجم ملف مثالي للمحاضرات الطويلة).
2. **إعداد المقاطع (`AudioChunker`)**: تقسيم الملفات الأكبر من الحد الآمن (~12–15MB أو 12 دقيقة) باستخدام `MediaExtractor` + `MediaMuxer` دون إعادة ترميز وبحفاظ كامل على الطوابع الزمنية (`startOffsetMs`, `endOffsetMs`).
3. **الموافقة الصريحة ثم الرفع (`WorkManager`)**:
   - لا تبدأ `TranscriptionWorker` إلا بعد تمرير `consentToken` (وقت موافقة المستخدم المسجل في `lectures.lastConsentEpochMs`).
   - كل مقطع يُفحص أولاً؛ إذا كانت حالته `TRANSCRIBED` يتم تجاوزه فوراً لمنع تكرار المعالجة.
   - عند فشل الشبكة يتم حفظ حالة `FAILED` / `PAUSED` مع عدد المحاولات، ويمكن الاستئناف بنقرة واحدة بعد موافقة المستخدم.
4. **الاستلام والدمج**:
   - تُعاد النتائج بصيغة JSON صارمة تتضمن `segments[]`: (`speakerKey`, `startMs`, `endMs`, `text`, `confidence`, `category`, `linkedQuestionIndex`, `reviewNote`).
   - تُجمع إزاحة الوقت `startOffsetMs` لكل مقطع للحصول على طوابع زمنية دقيقة على مستوى المحاضرة الكاملة.
   - يُبنى `rawTranscript` بدمج جميع المقاطع دون حذف أي حرف.
5. **الذكاء الأكاديمي والتنقية**:
   - نموذج مخصص يدعم الفصحى واللهجة اليمنية والمصطلحات الإنجليزية داخل المحاضرات العربية.
   - تُحتفظ المقاطع منخفضة الثقة (`confidence < 0.65`) تلقائياً تحت تصنيف `UNCERTAIN` للمراجعة اليدوية ولا تُحذف نهائياً.
   - تحديد الدكتور يتم يدوياً من قبل المستخدم ولا يُفترض أن `S1` هو الدكتور.

## مزودو الخدمة (Provider Abstraction)
- الواجهة `TranscriptionProvider` تفصل منطق التفريغ عن التطبيق.
- `FirebaseAiTranscriptionProvider`: التنفيذ النشط عبر `Firebase.ai` (`gemini-4-hydrogen` بـ `ThinkingLevel.LOW` مع failover إلى `gemini-3.5-flash-lite` بـ `ThinkingLevel.MINIMAL`).
- `CustomHttpsSttProvider`: محول HTTPS اختياري للمؤسسات أو الخوادم الخاصة القادرة على ربط نماذج Whisper / Speech-to-Text، قابل للتهيئة من شاشة إدارة خدمات التفريغ بدون تخزين مفاتيح داخل APK.
