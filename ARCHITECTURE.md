# Architecture

## Modules and runtime flow
- `core`: dependency-free Kotlin/JVM parser, normalization, bounded edit distance, document rules and field extraction, digest and CSV protection. No Android types.
- `app/data`: MediaStore and persistent SAF URI grants; WorkManager; SQLiteOpenHelper; FTS4 unicode61; incremental metadata/hash checks; scoped query and UI persistence.
- `app/ai`: interchangeable `OcrEngine`, single Tesseract instance per worker, ImageDecoder downsample, ZXing, color histogram, dHash. No remote inference.
- `app/ui`: Compose/Material 3; explicit access, worker controls, list/grid paging, detail/edit, export and dynamic album queries.

`MediaStore / SAF -> metadata -> SHA-256 stream -> bounded bitmap -> Tesseract + dHash + colors + barcode -> document rules/fields -> atomic photos + FTS transaction -> query + filters -> UI.`

## Decisions
- SQLiteOpenHelper + FTS4 instead of Room for the first candidate: explicit transactions, no annotation processing, Android built-in database. Evaluate Room migration later without data loss. No destructive schema migration.
- Single worker + WorkManager retry after time budget/thermal severe. Constraints battery/storage-not-low and optional charging. No permanent foreground service; very long jobs, pause semantics and retry starvation still need device testing.
- Full MediaStore permissions on API 33+, older READ_EXTERNAL_STORAGE limited to API <=32. Explicit SAF OpenMultipleDocuments fallback. No all-files permission or broad write.
- Target API 35/AGP 8.7.3, pinned Kotlin 2.0.21, JDK 17/Gradle 8.9. These are a compatibility baseline, not newest versions; compile and Android 16/17 behavior not verified.
- No model download at runtime; Russian/English tessdata_fast bundled. Mixed-script OCR fixture misread an English word; manual single-language selection added. Tesseract4Android single-thread choice is provisional; comparative mobile OCR tests not yet performed. CLIP, ONNX/LiteRT, PaddleOCR/ML Kit excluded until licensed bilingual benchmarks.
- Database stores only metadata, OCR, small descriptors and user labels; no copied source images or thumbnail disk cache. Thumbnails decoded on demand. Native decoder/OCR process isolation and memory profiling pending.
- Date filter currently uses capture/modified time. Field confidence is a heuristic scaled OCR confidence, not calibrated probability. Similarity dHash cannot reliably identify crops or semantic equivalence. No face recognition.
- Full storage permissions checked before MediaStore search; when missing, only persisted SAF-selected photos visible. Revoked SAF grants pruned. Native work cancellation is cooperative and must be device-tested. Original URIs read only.
