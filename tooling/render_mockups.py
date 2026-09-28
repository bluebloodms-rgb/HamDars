#!/usr/bin/env python3
"""Render the design package's mockups into docs/design/reference/ as PNGs.

WHY A SCRIPT AND NOT A LOOP I TYPED. The reference set is the thing every
implementation loop compares against, so it has to be regenerable: a screenshot
someone produced once, by hand, at the wrong height, is worse than none — it looks
authoritative and silently crops the part you were about to miss. The 19-ai-settings
mockup is exactly that case: it stacks its two frames vertically, so a fixed window
height cut off the «رفتار» group entirely and the first render looked fine.

Each mockup is a "gallery" of phone frames, and different files lay those frames out
differently — some side by side, some stacked — so a single fixed height cannot serve
all of them. This renders each at a generous height and then **trims the uniform
background**, which crops to the real content whatever the layout was. The frame
labels are part of the content, so they survive the trim.

Both themes come out in one PNG per file, because every mockup already shows its
light and dark frames together. The AGENTS.md rule asks for both themes; that is
satisfied by one file per mockup rather than two.

Usage:  python3 tooling/render_mockups.py [--src DIR] [--out DIR] [--scale N]
Exit 0 only when every mockup produced a non-empty PNG.
"""
import argparse
import os
import shutil
import subprocess
import sys

# A tall enough canvas for the stacked layouts, generously.
RENDER_W = 1400
RENDER_H = 5200


def find_chrome() -> str:
    for c in ("google-chrome", "google-chrome-stable", "chromium", "chromium-browser"):
        p = shutil.which(c)
        if p:
            return p
    return ""


def render(chrome: str, src: str, out_png: str, scale: int) -> bool:
    cmd = [
        chrome, "--headless=new", "--disable-gpu", "--no-sandbox",
        "--hide-scrollbars", "--virtual-time-budget=6000",
        f"--force-device-scale-factor={scale}",
        f"--window-size={RENDER_W},{RENDER_H}",
        f"--screenshot={out_png}",
        f"file://{os.path.abspath(src)}",
    ]
    try:
        subprocess.run(cmd, capture_output=True, timeout=180)
    except subprocess.TimeoutExpired:
        return False
    return os.path.exists(out_png) and os.path.getsize(out_png) > 0


def trim(path: str, pad: int = 24) -> tuple:
    """Crop to the non-background content. Returns (width, height) or None."""
    try:
        from PIL import Image
    except ImportError:
        return None
    im = Image.open(path).convert("RGB")
    w, h = im.size
    # The gallery background is a flat page colour; sample the top-left corner.
    bg = im.getpixel((2, 2))
    # Bounding box of everything that differs from the background.
    import PIL.ImageChops as Chops
    diff = Chops.difference(im, Image.new("RGB", im.size, bg))
    box = diff.getbbox()
    if not box:
        return None
    l, t, r, b = box
    l = max(0, l - pad); t = max(0, t - pad)
    r = min(w, r + pad); b = min(h, b + pad)
    im.crop((l, t, r, b)).save(path)
    return r - l, b - t


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", default="docs/design/HamDars_Hashiynevis_Design_Package/mockups")
    ap.add_argument("--out", default="docs/design/reference")
    ap.add_argument("--scale", type=int, default=2)
    a = ap.parse_args()

    chrome = find_chrome()
    if not chrome:
        print("no headless browser found; cannot produce the reference set", file=sys.stderr)
        return 2
    if not os.path.isdir(a.src):
        print(f"mockup dir not found: {a.src}", file=sys.stderr)
        return 2
    os.makedirs(a.out, exist_ok=True)

    files = sorted(f for f in os.listdir(a.src) if f.endswith(".html"))
    ok = 0
    bad = []
    for f in files:
        name = os.path.splitext(f)[0]
        out_png = os.path.join(a.out, name + ".png")
        if not render(chrome, os.path.join(a.src, f), out_png, a.scale):
            bad.append(name)
            continue
        dims = trim(out_png)
        size = f"{dims[0]}x{dims[1]}" if dims else "untrimmed"
        print(f"  {name}.png  {size}")
        ok += 1

    print(f"\n{ok}/{len(files)} mockups rendered into {a.out}/")
    if bad:
        print("FAILED: " + ", ".join(bad), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
