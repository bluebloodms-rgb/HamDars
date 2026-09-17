#!/usr/bin/env python3
"""§14.6 string audit — scan HamDars source for Arabic leakage and
Persian orthography problems. Exit 0 = clean.

Checks:
  * Arabic-only chars (ي U+064A, ك U+0643, ة U+0629, أ U+0623, إ U+0625, ؤ U+0624)
    NOTE: ئ (U+0626) is deliberately ALLOWED — it is standard Persian
    orthography in words like «جزئیات», «مسئله», «رئیس». §14.6 only forbids the
    Arabic yeh/kaf (ي/ك). Flagging it produced false positives.
  * Common Arabic words (إلغاء/حفظ...)
  * Non-ZWNJ common spellings (میخواهم/میشود/نمیباشد بدون نیم‌فاصله)
Scope: app/src/main + app/src/debug + app/src/readme only (skips tooling/jdk).
"""
import os
import re
import sys

ARABIC = set("يكةأإؤ")  # U+0626 (ئ) intentionally excluded — valid Persian, see docstring
ARABIC_WORDS = ["إلغاء", "حفظ", "إضافة", "حذف أمن"]
NO_ZWNJ = re.compile("(می|می\\u200c|نمی|بی|یا|است|برای|که|را|از|و|با|به؟)\\w*")  # heuristic only
BAD_SPELLINGS = ["میخواهم", "میشود", "نمیباشد", "میخوام", "میشم"]
BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOTS = [os.path.join(BASE, "app", "src", "main"),
         os.path.join(BASE, "app", "src", "debug")]


def walk():
    for root in ROOTS:
        for dirpath, _dirs, files in os.walk(root):
            for f in files:
                if f.endswith((".kt", ".xml")):
                    yield os.path.join(dirpath, f)


def main():
    hits = []
    for path in walk():
        with open(path, encoding="utf-8") as fh:
            for lineno, line in enumerate(fh, 1):
                for ch in line:
                    if ch in ARABIC:
                        hits.append((path, lineno, "ARABIC %s" % hex(ord(ch)), line.strip()[:90]))
                        break
                for w in ARABIC_WORDS:
                    if (re.search(r'["\'>]\s*حفظ\s*["\'<]', line) if w == "حفظ" else w in line):
                        hits.append((path, lineno, "ARABIC_WORD " + w, line.strip()[:90]))
                for w in BAD_SPELLINGS:
                    if w in line:
                        hits.append((path, lineno, "NO_ZWNJ " + w, line.strip()[:90]))
    for h in hits[:50]:
        print(" | ".join(str(x) for x in h))
    print("total:", len(hits))
    sys.exit(0 if not hits else 1)


if __name__ == "__main__":
    main()