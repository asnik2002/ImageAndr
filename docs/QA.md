# QA report — 0.1.0-candidate

Actual local host tests (not Android):
```
PASS RU normalization
PASS RU inflection and year
PASS English query
PASS amount 10000
PASS amount 2025 not year
PASS literal Cyrillic
PASS exact contract ID
PASS negative
PASS FTS prefix
PASS FTS injection tokenization
PASS edit distance
PASS fuzzy match
PASS contract classification
PASS equipment passport classification
PASS engineering classification
PASS field extraction
PASS receipt amount
PASS SHA256
PASS Hamming
PASS CSV formula injection
PASS CSV quotes
TOTAL PASS=21 FAIL=0
Inserted 100000 synthetic rows in 1.272 s
PASS "договор*": 100, 1.11 ms
PASS "договор*" AND "123*": 100, 0.12 ms
PASS "обычное*": 99900, 6.40 ms
PASS "missing*": 0, 0.09 ms
PASS hybrid candidate SQL
PASS single-language rus: 'ДОГОВОР № 123/25'
PASS single-language eng: 'CONTRACT 2025'
Mixed RU/EN: 'ДОГОВОР № 123/25\nСОМТВАСТ 2025'
FAIL mixed-script exact words; numeric identifiers recovered: True
```

Mixed RU/EN model misrecognized CONTRACT as Cyrillic СОМТВАСТ. Separate RU and EN fixtures passed; single-language choice now implemented in settings, but mixed-script exact OCR remains FAIL and needs per-line language selection. Android compilation, lint, emulator, hardware, battery and 100k photo indexing were not run: SDK/Gradle/ADB unavailable. GitHub returned 404; installed-repo search returned no match; repository creation is not supported by the available GitHub connector. No APK/AAB or CI run exists. Release Gate remains BLOCKED.
