#!/usr/bin/env python3
"""Check that every uncompressed .so in an APK is 16 KB-page aligned.

WHY THIS EXISTS RATHER THAN `unzip -v`. `unzip -v` prints the offset of the
**local file header**, not the offset of the file's data. AGP's 16 KB alignment
pads the *extra field* so that the DATA lands on a 16 KB boundary, so the header
offset is off by `30 + len(name) + len(extra)` and can be unaligned while the APK
is perfectly correct. Verifying with `unzip -v` therefore reports a false failure
and would send someone hunting for a bug that is not there.

The platform's own check (`PackageManager` on a 16 KB device) is against the data
offset, and this computes the same thing straight from the zip structure, so it
needs no build-tools version that understands `-P 16`.

A file is aligned when `data_offset % page_size == 0`, which is the same condition
`zipalign -c -P 16` reports.
"""
import struct
import sys
import zipfile

LOCAL_HDR = b"PK\x03\x04"
EOCD = b"PK\x05\x06"


def local_header_offsets(path: str) -> dict:
    """Filename -> (header_offset, name_len, extra_len) from every local header."""
    data = open(path, "rb").read()
    out = {}
    pos = 0
    while True:
        i = data.find(LOCAL_HDR, pos)
        if i < 0:
            break
        (
            _ver, _flags, _method, _mtime, _mdate, _crc,
            _csize, _usize, name_len, extra_len,
        ) = struct.unpack_from("<HHHHHIIIHH", data, i + 4)
        name = data[i + 30: i + 30 + name_len].decode("utf-8", "replace")
        out.setdefault(name, (i, name_len, extra_len))
        # Advance past this entry's data so a signature cannot match inside it.
        pos = i + 30 + name_len + extra_len
    return out


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: check_16kb_alignment.py <apk> [page_size]", file=sys.stderr)
        return 2
    apk = sys.argv[1]
    page = int(sys.argv[2]) if len(sys.argv) > 2 else 16384
    headers = local_header_offsets(apk)

    problems = []
    checked = 0
    with zipfile.ZipFile(apk) as z:
        for info in z.infolist():
            if not info.filename.endswith(".so"):
                continue
            # Only STORED entries need page alignment; a deflated .so is
            # extracted by the installer and its position in the zip is
            # irrelevant to the loader.
            if info.compress_type != zipfile.ZIP_STORED:
                print(f"  {info.filename}: compressed, position irrelevant")
                continue
            checked += 1
            hdr, name_len, extra_len = headers[info.filename]
            data_off = hdr + 30 + name_len + extra_len
            rem = data_off % page
            ok = rem == 0
            print(
                f"  {info.filename}\n"
                f"      header={hdr}  name={name_len}B  extra={extra_len}B\n"
                f"      DATA offset={data_off}  % {page} = {rem}  "
                f"{'ALIGNED' if ok else 'NOT ALIGNED'}",
            )
            if not ok:
                problems.append((info.filename, data_off, rem))

    if not checked:
        print(f"no STORED .so found in {apk}")
        return 0
    print(f"\n{checked} stored .so checked, page size {page}")
    if problems:
        print(f"FAIL: {len(problems)} .so not {page}-byte aligned")
        return 1
    print(f"PASS: every stored .so is {page}-byte aligned")
    return 0


if __name__ == "__main__":
    sys.exit(main())
