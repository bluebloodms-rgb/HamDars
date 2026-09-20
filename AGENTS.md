Canonical spec: REBUILD.md. Read STATUS_FOR_REVIEW.md before starting any task.
AppClock is the only source of now() (run the grep check before every commit).
Task creation only via TaskService.createTask; vocab cards only via VocabService.
Every phase/fix: green build + green tests + ADB install on the real device +evidence in test-evidence/ + a separate commit.
ALWAYS run `bash tooling/pretest_backup.sh backup` before connectedAndroidTest and `bash tooling/pretest_backup.sh restore-if-wiped <dir>` afterward — it uninstalls the app and has wiped real user data twice.
UI: only values from the token files; RTL/Persian/Jalali/Persian digits always;follow the TERMINOLOGY table in README.
Deploy: real device over ADB; uiautomator dump before every tap (never hardcodecoordinates); Persian text input only via ADBKeyboard or instrumented tests.
If any document contradicts the actual code, report it — never decide silently.

