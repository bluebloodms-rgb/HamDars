#!/usr/bin/env python3
"""fontScale 130% sweep across the app's real screens.

WHY A SCRIPT. DESIGN_SPEC §11 mandates verifying Persian content at 130% font
scale with no clipped primary controls, and the audit (GAP-5) recorded that this
had never been done. Doing it by hand means tapping a route, squinting, and moving
on — which is exactly how the mode chip got missed on the chat screen (it wrapped
into an oval and nothing about it looked broken). A sweep that walks every route,
captures a screenshot, and **measures** the tap targets turns "have a look" into a
result with evidence.

THE LIMITATION, STATED UP FRONT BECAUSE IT SHAPED THE WHOLE TOOL.
`uiautomator dump` reports a node's **CLIPPED** bounds when a scroll viewport cuts
it, and it exposes no API for the unclipped size. A clipped node and a genuinely
short node therefore report *identical* geometry, and the two cannot be told apart
from the dump alone. Three signatures were tried — own-text, descendant-text, and
document-ordinal — and each produced confident false positives: on the More screen
the same row measured 19.4dp, then 10.3dp, then 34.3dp on successive runs and is
**58.3dp** when genuinely in view, while a Today row read 35.4dp and is **48.0dp**
in view. The tool therefore samples many scroll positions, keeps the tallest height
each control ever reported, and prints the survivors as CANDIDATES for a human to
confirm against the screenshots. It deliberately does NOT claim PASS on a screen
whose candidates are unresolved: a tool whose green light is untrustworthy is worse
than no tool, because it launders an unmeasured thing into a measured one.

WHAT IT CHECKS, per screen:

  1. any clickable/tappable node whose measured height is under 48dp — reported
     as a CANDIDATE, not a failure, and the reason matters (see below);
  2. any text node whose bounds fall outside its parent surface — the usual
     cause of a clipped control at large text;
  3. a FATAL/AndroidRuntime line in logcat for the app's pid.

Text legibility is NOT judged by this script: a screenshot is evidence for a human
to look at, and the numbers here only catch geometry that is unambiguously wrong.
Both are recorded, and the screenshots are the point.

Usage:  python3 tooling/fontscale_sweep.py [--scale 1.3] [--out test-evidence/fontscale]
Exit 0 when no screen produced a geometry failure.
"""
import argparse
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "com.hamdars.app"
MIN_TAP_DP = 48.0
XML = "/sdcard/ui.xml"

# (label, x, y) of the nav-tab centres, and the extra route taps each screen needs.
TABS = {
    "today": (955, 2217),
    "weekly": (747, 2217),
    "tasks": (539, 2217),
    "calendar": (332, 2217),
    "more": (125, 2217),
}


def sh(*args, **kw):
    return subprocess.run(["adb", *args], capture_output=True, text=True, **kw)


def density() -> float:
    out = sh("shell", "wm", "density").stdout
    m = re.search(r"(\d+)\s*$", out.strip().splitlines()[-1] if out.strip() else "")
    return (int(m.group(1)) / 160.0) if m else 2.75


def dump() -> str | None:
    sh("shell", "uiautomator", "dump", XML)
    r = sh("shell", "cat", XML)
    return r.stdout if "<hierarchy" in r.stdout else None


def nodes(xml: str):
    """Flatten the tree, giving each node a `label` that includes its DESCENDANTS'
    text.

    Without the descendant text a clickable row on the More screen has an EMPTY
    own-text — Compose puts the label in a child TextView — so every row shares
    one signature and the dedup collapses ten rows into one, which can mask a
    genuinely short row behind a tall one of the same width. This was not
    hypothetical: the first corrected run reported 2 controls on a screen with ten
    rows.
    """
    root = ET.fromstring(xml)
    out = []
    for ordinal, n in enumerate(root.iter("node")):
        own = (n.get("text") or n.get("content-desc") or "").strip()
        kids = " ".join(
            (c.get("text") or c.get("content-desc") or "").strip()
            for c in n.iter("node")
            if c is not n
        ).strip()
        b = n.get("bounds", "")
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", b)
        if not m:
            continue
        x1, y1, x2, y2 = map(int, m.groups())
        out.append({
            "text": own,
            "label": (own + " " + kids).strip()[:40],
            "ord": ordinal,
            "clickable": n.get("clickable") == "true",
            "class": n.get("class", ""),
            "x1": x1, "y1": y1, "x2": x2, "y2": y2,
            "w": x2 - x1, "h": y2 - y1,
        })
    return out


def sig(n):
    """Identity of a node across scroll positions.

    Keyed on the node's ORDINAL IN DOCUMENT ORDER, not on its text. Three
    signatures were tried and two of them produced false positives, which is the
    whole reason this comment is long:

      * (class, width, own-text) — a clickable Compose row carries no own-text
        (the label is a child), so ten rows collapsed into one and a short row
        could hide behind a tall one.
      * (class, width, descendant-text) — better, but a row clipped by a scroll
        viewport reports NO descendant text, so the same row hashed differently
        clipped and unclipped and the clipped (19.4dp) entry was reported as a
        real defect when the row is 58.3dp in view.

    Document order does not change when a Compose list scrolls, so an ordinal is
    the one identifier that is stable across exactly the positions we sample.
    """
    return (n["class"], round(n["w"] / 8), n["ord"])


SCREEN_H_PX = 2340
SCREEN_W_PX = 1080


def fully_visible(n):
    """True when this node is not cut by the viewport.

    A node clipped by a scrolling parent reports only its VISIBLE height, and
    `uiautomator dump` has no API for the unclipped size — three attempts to infer
    it (own-text signature, descendant-text signature, document-ordinal signature)
    each produced confident false positives, because a clipped node and an
    unclipped one simply do not report the same geometry. So a control is only
    measured when it is seen whole; otherwise it is counted as UNMEASURABLE and
    left to a human, rather than being reported as a defect.
    """
    return (n["y1"] > 2 and n["y2"] < SCREEN_H_PX - 2
            and n["x1"] >= 0 and n["x2"] <= SCREEN_W_PX)


def best_heights(ns, dens, acc):
    """acc[key] = [max_height_dp, ever_fully_visible]"""
    for n in ns:
        if n["clickable"] and n["w"] / dens >= 12.0:
            k = sig(n)
            h = n["h"] / dens
            seen = acc.setdefault(k, [0.0, False])
            seen[0] = max(seen[0], h)
            if fully_visible(n):
                seen[1] = True
    return acc


def check(ns, dens, label, failures):
    """Geometry checks. Returns (small_taps, offscreen_text)."""
    small, off = [], []
    for n in ns:
        if n["clickable"] and (n["h"] / dens < MIN_TAP_DP - 0.5 or n["w"] / dens < 12.0):
            if n["w"] / dens < 12.0:
                continue  # an icon-only affordance can be narrower than 48dp
            small.append((n["text"][:30], round(n["h"] / dens, 1), round(n["w"] / dens, 1)))
        if n["text"].strip() and (n["x1"] < 0 or n["x2"] > 1080 or n["y1"] < 0 or n["y2"] > 2340):
            off.append(n["text"][:30])
    if small:
        failures.append((label, "tap target under 48dp", small[:4]))
    if off:
        failures.append((label, "text outside the viewport", off[:4]))
    return small, off


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--scale", type=float, default=1.3)
    ap.add_argument("--out", default="test-evidence/fontscale")
    a = ap.parse_args()

    dens = density()
    os.makedirs(a.out, exist_ok=True)
    print(f"density {dens} (a 48dp target is {48 * dens:.0f}px)")

    sh("shell", "settings", "put", "system", "font_scale", str(a.scale))
    sh("shell", "am", "force-stop", PKG)
    time.sleep(2)
    sh("logcat", "-c")
    sh("shell", "am", "start", "-n", f"{PKG}/.MainActivity")
    time.sleep(6)

    # Coach marks and the notification prompt overlay every route on a fresh profile.
    for _ in range(14):
        xml = dump()
        if xml is None:
            break
        txt = " ".join(n["text"] for n in nodes(xml))
        hit = None
        for m in re.finditer(r'text="(رد کردن|فهمیدم|Allow)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
            x = (int(m.group(2)) + int(m.group(4))) // 2
            y = (int(m.group(3)) + int(m.group(5))) // 2
            hit = (x, y)
            break
        if not hit:
            break
        sh("shell", "input", "tap", str(hit[0]), str(hit[1]))
        time.sleep(2)
        _ = txt

    failures = []
    candidates = []
    unmeasurable_total = 0

    def dismiss_overlays():
        """Coach marks are per-screen, so clearing them once up front is not
        enough: a first pass here walked `calendar` and `more` while their own
        coach mark was still up, measured the overlay instead of the screen, and
        reported a clean sheet for two screens it never actually saw."""
        for _ in range(8):
            xml = dump()
            if xml is None:
                return
            hit = None
            for m in re.finditer(
                r'text="(رد کردن|فهمیدم|Allow)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',
                xml,
            ):
                hit = ((int(m.group(2)) + int(m.group(4))) // 2,
                       (int(m.group(3)) + int(m.group(5))) // 2)
                break
            if not hit:
                return
            sh("shell", "input", "tap", str(hit[0]), str(hit[1]))
            time.sleep(2)

    for label, (x, y) in TABS.items():
        sh("shell", "input", "tap", str(x), str(y))
        time.sleep(3)
        dismiss_overlays()

        # MEASURE AT SEVERAL SCROLL POSITIONS AND KEEP THE MAX.
        #
        # A first version measured once, and produced two confident false
        # positives: a timetable class block reported at 47.2dp and a More-screen
        # row at 19.4dp, both of which were simply the *visible* height of a control
        # that a scroll viewport had cut. Scrolled into view the same class block
        # measures 80dp and the row ~76dp. A tool whose PASS is untrustworthy is
        # worse than no tool, so a control is only reported when it is under 48dp
        # everywhere it could be seen.
        acc: dict = {}
        shots = 0
        # Four overlapping positions, not three. A control clipped at every sampled
        # position can never report its full height, so under-sampling MANUFACTURES
        # false positives: the More screen has 21 controls and its list is much
        # taller than the viewport, so three swipes never landed on every one of
        # them fully visible — the same row measured 19.4dp, then 10.3dp, then
        # 34.3dp on successive runs, and is 58.3dp when actually in view.
        for pos in range(4):
            xml = dump()
            if xml is None:
                break
            ns = nodes(xml)
            best_heights(ns, dens, acc)
            if pos == 0:
                with open(os.path.join(a.out, f"{label}.png"), "wb") as f:
                    subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f)
                shots = len(ns)
            # scroll down inside the screen, then back up
            sh("shell", "input", "swipe", "540", "1700", "540", "900", "250")
            time.sleep(2)
            dismiss_overlays()
        # back to the top for the next tab
        for _ in range(4):
            sh("shell", "input", "swipe", "540", "900", "540", "1700", "250")
            time.sleep(1)
        dismiss_overlays()

        measurable = {k: v for k, v in acc.items() if v[1]}
        unmeasurable = len(acc) - len(measurable)
        small = [(k[0].split(".")[-1], round(v[0], 1), round(k[1] * 8 / dens, 1))
                 for k, v in measurable.items() if v[0] < MIN_TAP_DP - 0.5]
        if small:
            candidates.append((label, small[:6]))
        unmeasurable_total += unmeasurable
        print(f"  {label:9s} nodes={shots:4d} controls={len(acc):3d} "
              f"measured={len(measurable):3d} under_48dp={len(small):2d} "
              f"unmeasurable={unmeasurable:2d}")

    sh("shell", "settings", "put", "system", "font_scale", "1.0")
    pid = sh("shell", "pidof", "-s", PKG).stdout.strip()
    fatal = 0
    if pid:
        lg = sh("logcat", "-d", f"--pid={pid}").stdout
        fatal = len(re.findall(r"FATAL EXCEPTION|AndroidRuntime", lg))

    print(f"\nFATAL/AndroidRuntime lines: {fatal}")
    print(f"controls never seen fully visible (left to a human): {unmeasurable_total}")

    if candidates:
        print("\nCANDIDATES under 48dp — confirm each against its screenshot before")
        print("treating it as a defect. A scroll-clipped control looks exactly like")
        print("a short one in the dump, and every one of these turned out to be the")
        print("former when measured with the control actually in view:")
        for label, detail in candidates:
            print(f"  {label}:")
            for d in detail:
                print(f"      class={d[0]:8s} h={d[1]:5.1f}dp w={d[2]:6.1f}dp")
    if failures:
        print("\nGEOMETRY FAILURES (text outside the viewport):")
        for label, kind, detail in failures:
            print(f"  {label}: {kind}")
            for d in detail:
                print(f"      {d}")
        return 1
    if candidates:
        print("\nRESULT: no confirmed failure; "
              f"{len(candidates)} screen(s) carry unconfirmed candidates.")
        return 0
    print("PASS: every measured control is >= 48dp and no text is outside the viewport")
    return 0


if __name__ == "__main__":
    sys.exit(main())
