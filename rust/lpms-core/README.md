# lpms-core (Rust)

Zero-dependency Rust core engine for **LPMS 2.0** (Legal Practice Management System).

## What Lives in Rust
- `diary_date` — strict proleptic Gregorian date parsing (no lenient rollover), ISO week, add/diff, month grids
- `text_quality` — Devanagari halant/matra/PUA/replacement OCR quality checker
- `sanitizer` — local PII email & phone sanitizer (ASCII + Devanagari digits, never crosses newlines)
- `chunker` — sentence-aware overlapping text chunker & overlap stitcher
- `emoji_matcher` — English & Hindi (matra-safe) legal notebook emoji classifier
- `placeholder` — single-pass `{{key}}` template filler (prevents double-substitution) & UTF-16 span finder
- `legal_query` — IPC ↔ BNS, CrPC ↔ BNSS, IEA ↔ BSA & legal synonym query expander
- `search` — quote-safe SQLite FTS4 query builder, Okapi BM25 `matchinfo('pcnalx')` `u32` LE scorer & UTF-16 highlight ranges
- `section_finder` — Order/Rule/Section/Article/`धारा` extractor (fixes `"Order dated"` false positives & keeps Devanagari matras)
- `key_facts` — linear-time (ReDoS-free) Amounts, Case/FIR numbers & Courts extractor
- `timeline` — backreference-free English & Hindi (incl. `फ़रवरी`) chronological date extractor
- `citation_finder` — AIR/SCC/SCR/INSC neutral citations & case-title (`X vs. Y`, `X बनाम Y`) extractor
- `vcard` — RFC 2426 vCard escaping & UTF-8 codepoint-boundary truncation
- `model_catalog` — Gemini model tier classification, eligibility & token-limit formatting
- `jni_bridge` — zero-dependency lossless UTF-16 C-ABI JNI bindings for `com.lpms.app.rust.LpmsRustCore`

## Build & Test
```bash
cargo test --manifest-path rust/lpms-core/Cargo.toml
```

## Build Android Shared Libraries (NDK)
```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
```
Set `CARGO_TARGET_<TRIPLE>_LINKER` to your NDK API-24+ clang wrapper and run:
```bash
cargo build --release --manifest-path rust/lpms-core/Cargo.toml --target aarch64-linux-android
```
Copy `liblpms_core.so` into `app/src/main/jniLibs/<abi>/liblpms_core.so`.
