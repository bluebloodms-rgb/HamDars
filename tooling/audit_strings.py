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
NO_ZWNJ = re.compile("(می|می\u200c|نمی|بی|یا|است|برای|که|را|از|و|با|به؟)\\w*")  # heuristic only
BAD_SPELLINGS = ["میخواهم", "میشود", "نمیباشد", "میخوام", "میشم"]

# --- SPEC A vocabulary terminology (README "Persian UI terminology") -----------
# Transliterations and English jargon that must never reach a user-facing
# string. Matched against Kotlin/XML string literals only, so route names,
# SQL and identifiers are unaffected. Each entry: (label, regex, why).
BANNED_JARGON = [
    ("flashcard", re.compile(r"فلش(?:\u200c|\s)?ک?ا?ر?ت|کارت فلش"), "use «کارت»"),
    ("review-loan", re.compile(r"ریویو|ری\u200cویو"), "use «مرور»"),
    ("learn-loan", re.compile(r"لرن|لرنینگ"), "plain Persian only"),
    ("quiz", re.compile(r"کوییز|کویز"), "plain Persian only"),
    # «دک» is banned as a word but «دکمه» (button) is the common shipped form.
    ("deck-loan", re.compile(r"(?<![\w\u200c])دک(?!مه)"), "use «دسته»"),
    ("again-arabic", re.compile(r"مجدد"), "use «دوباره»"),
]

# Canonical terms that must remain present somewhere in app/src/main, so a
# rename cannot silently drop a concept from the UI.
REQUIRED_TERMS = ["دسته", "کارت", "مرور", "دوباره", "سخت", "خوب", "آسان", "لغت"]

# The four rating labels, pinned to the one file that produces them. A blanket
# ban on «متوسط» was tried and reverted: it is the correct Persian word for
# task priority (بالا/متوسط/کم) and flagged two unrelated, correct screens.
# If this file is ever renamed or split, update the path here.
RATING_FILE = os.path.join("ui", "screens", "vocab", "VocabReviewScreen.kt")
REQUIRED_IN_FILE = {RATING_FILE: ["دوباره", "سخت", "خوب", "آسان"]}

# Quoted string literals in Kotlin/XML. Used so terminology checks never fire
# on code, comments, route names or SQL.
LITERAL = re.compile(r'"((?:[^"\\\n]|\\.)*)"')
# Literals that are plainly not prose: SQL, routes, table/column names.
NOT_PROSE = re.compile(r"^\s*(SELECT|INSERT|UPDATE|DELETE|CREATE|WHERE|FROM)\b|"
                       r"^(vocab|hamdars_|design-gallery|webremote)")

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOTS = [os.path.join(BASE, "app", "src", "main"),
         os.path.join(BASE, "app", "src", "debug")]


def walk():
    for root in ROOTS:
        for dirpath, _dirs, files in os.walk(root):
            for f in files:
                if f.endswith((".kt", ".xml")):
                    yield os.path.join(dirpath, f)


def prose_literals(line):
    """User-facing string literals on one source line."""
    for s in LITERAL.findall(line):
        if NOT_PROSE.match(s):
            continue
        if not re.search(r"[\u0600-\u06FF]", s):
            continue
        yield s



def main():
    hits = []
    seen_text = []
    for path in walk():
        rel = os.path.relpath(path, BASE)
        with open(path, encoding="utf-8") as fh:
            for lineno, line in enumerate(fh, 1):
                for ch in line:
                    if ch in ARABIC:
                        hits.append((rel, lineno, "ARABIC %s" % hex(ord(ch)), line.strip()[:90]))
                        break
                for w in ARABIC_WORDS:
                    if (re.search(r'["\'>]\s*حفظ\s*["\'<]', line) if w == "حفظ" else w in line):
                        hits.append((rel, lineno, "ARABIC_WORD " + w, line.strip()[:90]))
                for w in BAD_SPELLINGS:
                    if w in line:
                        hits.append((rel, lineno, "NO_ZWNJ " + w, line.strip()[:90]))
                for s in prose_literals(line):
                    seen_text.append(s)
                    for label, rx, why in BANNED_JARGON:
                        if rx.search(s):
                            hits.append((rel, lineno, "JARGON %s (%s)" % (label, why), s[:90]))

    corpus = "\n".join(seen_text)
    for term in REQUIRED_TERMS:
        if term not in corpus:
            hits.append(("<corpus>", 0, "TERMINOLOGY_MISSING", term))

    for rel_parts, terms in REQUIRED_IN_FILE.items():
        path = os.path.join(BASE, "app", "src", "main", "java", "com", "hamdars", "app", rel_parts)
        rel = os.path.relpath(path, BASE)
        if not os.path.exists(path):
            hits.append((rel, 0, "TERMINOLOGY_FILE_MISSING",
                         "update RATING_FILE in audit_strings.py"))
            continue
        text = open(path, encoding="utf-8").read()
        for term in terms:
            if term not in text:
                hits.append((rel, 0, "RATING_LABEL_MISSING", term))

    for h in hits[:50]:
        print(" | ".join(str(x) for x in h))
    print("total:", len(hits))
    sys.exit(0 if not hits else 1)


if __name__ == "__main__":
    main()