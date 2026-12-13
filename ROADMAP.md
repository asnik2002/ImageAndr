# Roadmap / next candidate stages
1. P0: Create private repo and candidate branch, CI build/lint, resolve compilation/dependency errors; run emulator API 29/33/34/35 and device acceptance. Confirm no INTERNET in merged manifest and no user photos in repo.
2. P0: Fix any Android runtime issues; secure index with Keystore-wrapped key and tested encrypted database, biometric gate, protected albums; cancellation and native isolation, crash recovery, per-image errors, explicit revocation handling.
3. P0: FTS pagination without 3000 truncation; fuzzy term dictionary and inverted index across all records; date semantics, exact identifiers, query parser/evidence and highlights; 100k-device benchmarks.
4. P0: Compare local OCR engines with licensed synthetic/consented Russian + English fixtures; deskew, contrast, perspective, orientations, text bounding boxes, tables, handwriting, per-field provenance/confidence; engineering-specific recognition.
5. P0: Compare multilingual text/image encoders, quantized ONNX/LiteRT on Android; license and accuracy gate; local ANN, hybrid retrieval, image query, object-based negative filters. Do not label lexical search semantic.
6. P1: SAF tree/SD directory selection, folder exclusions, work scheduling, robust file-generation checkpoints, EXIF/GPS and offline map, custom filters, bulk selection.
7. P1: dHash multi-scale/crop, blur ranking, exact group UI and verified recoverable trash flow (no automatic delete); full PDF/HTML/XLSX, backup and import.
8. P1: Grounded assistant, receipt aggregation by currency, expiration/registry and comparison of two documents; answer links with OCR bounding boxes, uncertainty. Local optional speech and opt-in face grouping with separate consent/storage.
9. P1: Complete interface sections, internationalization of category and field values, accessibility, large screens, battery/thermal/memory benchmarks. Full license/SBOM, acceptance, signed APK/AAB after manual approval.
