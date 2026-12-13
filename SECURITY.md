# Security

- App manifest removes INTERNET even if a transitive dependency declares it; verify merged manifest/APK in CI before release. No telemetry, cloud API, token storage, contacts, or camera access.
- Read-only content URI access; no original delete, move, rename or overwrite implementation. Explicit confirmation to erase index. Export uses SAF CreateDocument only.
- FLAG_SECURE on main window; no platform auto-backup; private app database; secure_delete and VACUUM on logical clearing. Do not promise forensic erasure on flash or WAL under all conditions.
- Unencrypted SQLite contains sensitive OCR. Android sandbox and device encryption are not a substitute for per-index encryption. Biometric authentication, protected albums, encrypted export and Android Keystore integration are P0 release blockers.
- CSV formula escaping for user content. No image fixtures from user library. Synthetic fixtures only.
- Native image/OCR input is untrusted: process isolation, decoder fuzzing, cancellation stress, malformed-image limits and dependency SBOM/vulnerability audit pending. Bitmap maximum side 2400 for indexing, 320 for thumbnails; malicious decompression before scaling requires further review.
- Report vulnerability privately to repository owner. Do not attach photographs, OCR text, tokens or user DB to public issues.
