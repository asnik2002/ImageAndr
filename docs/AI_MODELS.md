# Model and dependency inventory

| Component | Pin / source | License / status |
|---|---|---|
| eng.traineddata, rus.traineddata | Debian packages tesseract-ocr-eng/rus 1:4.1.0-2, upstream tessdata_fast | Apache-2.0; bundled license and Debian provenance in assets/tessdata; SHA manifest |
| Tesseract4Android | cz.adaptech.tesseract4android:tesseract4android:4.9.0, https://github.com/adaptech-cz/Tesseract4Android | Apache-2.0 upstream; transitive Tesseract/Leptonica/jpeg/png notices and binary verification pending |
| ZXing core | 3.5.3, https://github.com/zxing/zxing | Apache-2.0 upstream; binary resolution pending |
| Kotlin/Compose/AndroidX/WorkManager | versions in Gradle files | Apache-2.0 upstream family; resolved transitive inventory pending |
| CLIP / ONNX / LiteRT / ML Kit / PaddleOCR | not bundled | must compare license, bilingual retrieval, size, memory, battery, accuracy before adopting |

Host separate RU/EN model fixtures passed using local Tesseract CLI; mixed-script exact words failed. Android JNI library not verified. No unlicensed vendor binaries or user data included. Actual artifact licenses and SBOM are release gates. Project code is not assigned a public open-source license; owner to decide distribution terms.
