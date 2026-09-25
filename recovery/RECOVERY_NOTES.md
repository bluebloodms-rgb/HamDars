# Recovery notes — cold-start, new machine (2026-09-25)

## Device
- Model: SM-A546E (Galaxy A54), device RZCW405PT1B, USB
- Android 16 (release), SDK 36
- App: com.hamdars.app, versionCode 1, versionName 1.0
- Code path: /data/app/~~bqehsSDii5m25xQfIOXUtw==/com.hamdars.app-8KmhIDYyrtIxxF6X4DkvyA==

## Artifacts pulled (local only, NOT committed — user data + large binaries)
- recovery/apk/hamdars-base.apk (45 MB, pulled 2026-09-25)
- recovery/backup/hamdars-backup-2026-09-25.json (3.0 KB, exported THROUGH the app:
  More -> Backup -> "ذخیره در دانلودها", on-screen confirm
  "ذخیره شد در دانلودها: HamDars/hamdars-backup-2026-09-25.json"). GOLD ARTIFACT,
  backup version 6, counts match DB exactly.
- recovery/databases/hamdars.db (192 KB) + hamdars.db-wal (512 KB) via run-as
  (build IS debuggable). -shm ignored. PRAGMA quick_check = ok.
- recovery/shared_prefs/: hamdars_onboarding.xml, hamdars_webremote.xml
  (EncryptedSharedPreferences — keysets + ciphertext only, Keystore-backed,
  will NOT survive uninstall), android.app.ActivityThread.IDS.xml
- files/models/ on device is EMPTY (total 0) — no local LLM model to pull;
  local AI would need a fresh ~1.6 GB download.

## DB ground truth (opened on host, read-only copy)
- PRAGMA user_version = 6 (REBUILD.md documents v4 — schema moved on).
- 23 tables incl. vocab_cards, vocab_decks, vocab_review_logs => vocab/SRS module SHIPPED.
- ai_* tables present => AI module SHIPPED (mode NONE).
- Row counts: courses 2, sessions 4, tasks 1, fixed_blocks 0, habits 0,
  habit_checks 0, plan_chunks 0, study_logs 0, growth_habits 0, chellehs 0,
  daily_bites 0, vocab_decks 2, vocab_cards 0, vocab_review_logs 0,
  ai_history 0, ai_suggestions 0.
- Courses: id3 «الکترونیک ۱» 3cr, sessions Sun+Tue 16:30-18:00 LECTURE;
  id4 «سیستم های تصویرگر» 3cr, sessions Sun+Tue 7:30-9:00 LECTURE
  (dayOfWeek 1=Sun,3=Tue — matches 3cr (day+2)%7 auto-pair rule).
- Task: id7 «خواندن مباحث الک ۱» ASSIGNMENT TODO due 2026-09-27T16:00
  (matches Today screen «۲ روز مونده»).
- Vocab decks: id2 «انگلیسی», id3 «انگلیسی» (duplicate names, 0 cards each).
- ai_settings: mode NONE, consentVersion 0; ai_local_model NOT_INSTALLED;
  ai_remote_config blank (baseUrl/model empty). More screen shows
  «هوش مصنوعی (خاموش)».
- Onboarding prefs: carousel seen, all coach flags true (incl. coach_calendar),
  changelog v1. Bottom tabs on device: امروز / برنامه هفتگی / تسک‌ها / تقویم / بیشتر
  (calendar tab shipped). More screen rows: درس‌ها و کلاس‌ها، کارهای ثابت،
  عادت‌ها، گزارش هفتگی، پومودورو، واژگان، تنظیمات، هوش مصنوعی،
  کار با مرورگر رایانه، پشتیبان‌گیری و بازیابی، درباره برنامه.

## Environment (this machine)
- JDK: Temurin 17.0.20.1+1 (system), `java -version` ok.
- ANDROID_HOME=/home/alireza/opt/android-sdk; adb 37.0.1 (platform-tools);
  build-tools 34.0.0 + 35.0.0; cmdline-tools latest; licenses accepted
  (android-sdk-license etc. present); sdkmanager remote fetch WORKS (network ok).
- GAPS vs repo: gradle.properties org.gradle.java.home points at old machine
  (/home/mohammad/Desktop/HamDars/tooling/jdk-17.0.20.1+1) — must be repointed
  before any Gradle run. platforms/ has android-35 ONLY; compileSdk/targetSdk 34
  needs platforms;android-34 (install via sdkmanager, network available).
- Repo mirrors (Aliyun/Tencent) already in settings.gradle.kts — untouched.

## Data-secured gate
- PASSED 2026-09-25: R0.3 JSON export + R0.4 run-as DB pull both succeeded
  and agree. Install/uninstall/clear/connectedTest are UNBLOCKED only after
  this note is committed (they remain forbidden before that point).
