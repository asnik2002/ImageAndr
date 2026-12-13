# Photo Explorer Professional for Android

**0.1.0-candidate / 2026-12-13. Not a release or MASTER.**

Native Kotlin/Compose application, Android 10+ (API 29), target API 35. Local text search, document catalog, engineering mode, SHA-256 duplicates, dHash similarity, tags and saved searches. Bundled Russian and English OCR model files. No account, Internet permission, or original modification.

Open this directory in Android Studio; see [BUILD](BUILD.md). No APK is included: Android SDK/Gradle/emulator were unavailable when the source candidate was prepared. Host core tests and SQLite/OCR fixtures are documented in [QA](docs/QA.md). The Android application has not yet been compiled or installed.

## Использование
1. Выдайте полный доступ к изображениям или выберите конкретные файлы через системный файловый диалог. При частичном доступе через MediaStore приложение намеренно использует только явно выбранные SAF-файлы.
2. Нажмите «Индексировать». Первая обработка создаёт локальный индекс; повторный запуск пропускает неизменившиеся MediaStore-файлы. SAF-файлы повторно проверяются.
3. Введите запрос: `договор 123/25`, `договоры за 2025 год`, `«САПР»`, `чеки более 10000`, `красный`. Год относится к дате снимка/изменения, не к дате документа. Для сумм валюта не нормализуется; проверяйте исходный текст.
4. Откройте карточку для OCR, тегов, реквизитов и визуального сходства. Экспорт CSV/JSON/TXT охватывает только текущую страницу. Экспорт требует системного выбора файла и может содержать конфиденциальный текст.
5. Очистка индекса не меняет оригиналы. Не выполнены шифрование БД, биометрия и отдельное хранилище чувствительных материалов.

Mixed-script OCR currently fails one exact-word host fixture; single-language RU and EN fixtures pass. Choose `rus` or `eng` in settings for predominantly monolingual documents.

Search is lexical and heuristic, not a CLIP/LLM implementation. Fuzzy candidate pool: latest 1000; constrained result pool: up to 3000 candidates; similarity: latest 5000. Negative matches refer only to indexed text/color/tags, not detected objects. No claims of full 100k device performance. No destructive photo actions exist in this candidate.

See [requirements matrix](docs/requirements-matrix.csv), [security](SECURITY.md), [model inventory](docs/AI_MODELS.md), [roadmap](ROADMAP.md).
