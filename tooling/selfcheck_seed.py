#!/usr/bin/env python3
"""Seed a sentinel into each human-owned section of a scratch STATUS file.

Used only by ``gen_status.sh --self-check``. Kept in its own file so the shell
script needs no nested heredoc: a nested ``<<PY`` inside a heredoc-delimited
edit is exactly the kind of quoting accident that produces a file which parses
in one shell and not another.

Each sentinel goes in the BODY of its section, not on the header line, so it
cannot be mistaken for a heading or swallowed by a range that stops at the next
``## ``. A section that is missing is a hard failure rather than a skip: if the
generator ever renames or drops a heading, the self-check must notice instead of
quietly testing two sections out of three.
"""
import re
import sys

SECTIONS = (
    (3, "Unverified items"),
    (4, "Open decisions needing human judgment"),
    (6, "Session log"),
)


def main() -> int:
    if len(sys.argv) != 2:
        print("usage: selfcheck_seed.py <status-file>", file=sys.stderr)
        return 2
    path = sys.argv[1]
    text = open(path, encoding="utf-8").read()

    for number, title in SECTIONS:
        marker = f"SENTINEL-SECTION-{number}-KEEP"
        pattern = re.compile(
            r"^(## " + re.escape(str(number)) + r"\. " + re.escape(title) + r"\s*$)",
            re.M,
        )
        if not pattern.search(text):
            print(
                f"selfcheck_seed: section {number} ({title}) not found in {path}",
                file=sys.stderr,
            )
            return 1
        text = pattern.sub(r"\1\n\n" + marker + "\n", text, count=1)

    open(path, "w", encoding="utf-8").write(text)
    print("  seeded sentinels into sections 3, 4 and 6")
    return 0


if __name__ == "__main__":
    sys.exit(main())
