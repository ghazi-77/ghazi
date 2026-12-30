# Database Schema — LectureMind AI (`Room` v1)

## الجداول (Entities)

### 1. `lectures`
| العمود | النوع | الوصف |
|---|---|---|
| `id` | `TEXT PK` | UUID فريد للمحاضرة |
| `title` | `TEXT` | عنوان المحاضرة |
| `courseName` | `TEXT` | اسم المادة |
| `lecturerName` | `TEXT NULL` | اسم الدكتور (اختياري) |
| `createdAtEpochMs` | `INTEGER` | تاريخ الإنشاء |
| `durationMs` | `INTEGER` | مدة التسجيل بالملي ثانية |
| `audioFilePath` | `TEXT` | المسار المحلي لملف `.m4a` |
| `audioFileSizeBytes` | `INTEGER` | حجم الملف بالبايت |
| `transcriptionStatus` | `TEXT` | `NOT_STARTED`, `PREPARING`, `AWAITING_CONSENT`, `IN_PROGRESS`, `PAUSED`, `COMPLETED`, `FAILED` |
| `reviewStatus` | `TEXT` | `UNREVIEWED`, `IN_REVIEW`, `APPROVED` |
| `rawTranscript` | `TEXT` | النسخة الخام الكاملة للتفريغ (غير قابلة للاستبدال بالتنقية) |
| `refinedTranscript` | `TEXT` | النسخة الأكاديمية المنقحة |
| `lastConsentEpochMs` | `INTEGER NULL` | آخر وقت موافقة صريحة على الرفع |
| `lastConsentProvider` | `TEXT NULL` | اسم المزود الذي وافق المستخدم على الرفع إليه |
| `lastErrorMessage` | `TEXT NULL` | تفاصيل آخر خطأ حقيقي |

### 2. `audio_chunks`
| العمود | النوع | الوصف |
|---|---|---|
| `id` | `TEXT PK` | UUID للمقطع |
| `lectureId` | `TEXT FK` | مرجع إلى `lectures(id)` مع `CASCADE` |
| `chunkIndex` | `INTEGER` | الترتيب المتسلسل |
| `startOffsetMs` | `INTEGER` | بداية المقطع داخل المحاضرة الأصلية |
| `endOffsetMs` | `INTEGER` | نهاية المقطع |
| `filePath` | `TEXT` | مسار المقطع المؤقت |
| `fileSizeBytes` | `INTEGER` | حجم المقطع |
| `status` | `TEXT` | `PENDING`, `UPLOADING`, `TRANSCRIBED`, `FAILED` |
| `rawJsonResponse` | `TEXT NULL` | نتيجة التفريغ الخام لهذا المقطع لمنع تكرار المعالجة |
| `attemptCount` | `INTEGER` | عدد محاولات الرفع |
| `errorMessage` | `TEXT NULL` | رسالة الخطأ إن وجدت |

### 3. `speakers`
| العمود | النوع | الوصف |
|---|---|---|
| `id` | `TEXT PK` | UUID |
| `lectureId` | `TEXT FK` | مرجع إلى `lectures(id)` |
| `speakerKey` | `TEXT` | مفتاح المتحدث القادم من المحرك (مثل `S1`, `S2`) |
| `displayName` | `TEXT` | الاسم القابل للتعديل يدوياً |
| `isLecturer` | `BOOLEAN` | افتراضياً `false` — يحدده المستخدم يدوياً |

### 4. `transcript_segments`
| العمود | النوع | الوصف |
|---|---|---|
| `id` | `TEXT PK` | UUID |
| `lectureId` | `TEXT FK` | مرجع إلى `lectures(id)` |
| `chunkIndex` | `INTEGER` | رقم المقطع الصوتي المصدر |
| `sequenceIndex` | `INTEGER` | الترتيب النهائي داخل المحاضرة |
| `speakerKey` | `TEXT` | مفتاح المتحدث |
| `startMs` | `INTEGER` | الطابع الزمني لبداية الجملة |
| `endMs` | `INTEGER` | الطابع الزمني لنهاية الجملة |
| `rawText` | `TEXT` | النص الأصلي الخام |
| `editedText` | `TEXT NULL` | النص بعد مراجعة المستخدم إن عدّله |
| `confidence` | `REAL` | مستوى الثقة (0.0 – 1.0) |
| `category` | `TEXT` | `LECTURER_EXPLANATION`, `STUDENT_QUESTION`, `LECTURER_ANSWER`, `ACADEMIC_DISCUSSION`, `SIDE_CHAT`, `UNCERTAIN` |
| `isExcludedFromAcademic` | `BOOLEAN` | خيار الاستبعاد من النسخة الأكاديمية فقط (لا يحذف أبداً) |
| `linkedQuestionSegmentId` | `TEXT NULL` | ربط إجابة الدكتور بسؤال الطالب |
| `reviewNote` | `TEXT NULL` | سبب التصنيف أو ملاحظة عدم اليقين |

### 5. `recording_sessions`
| العمود | النوع | الوصف |
|---|---|---|
| `id` | `INTEGER PK` | سجل الجلسة النشطة `1` |
| `lectureId` | `TEXT NULL` | المحاضرة قيد التسجيل |
| `audioFilePath` | `TEXT NULL` | مسار الملف المفتوح |
| `state` | `TEXT` | `IDLE`, `RECORDING`, `PAUSED`, `INTERRUPTED` |
| `startedAtEpochMs` | `INTEGER` | وقت البدء |
| `accumulatedDurationMs` | `INTEGER` | المدة التراكمية للاستعادة بعد إعادة فتح التطبيق |
| `updatedAtEpochMs` | `INTEGER` | آخر نبضة حفظ |
