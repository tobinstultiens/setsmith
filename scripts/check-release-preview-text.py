#!/usr/bin/env python3
"""Fails when sample text of a preview is in the dex of a release APK (issue #91).

Previews live in the `debug` source set of their module (see "Previews" in docs/architecture.md). This script takes
every string literal of the files with a `@Preview` in the `src/debug/kotlin` folders and searches the dex files of the APK for it.
A literal also written somewhere in a `main` source file is ignored, because it is real app text then.

Usage (from the project root, after `./gradlew assembleRelease`):

    python3 -I scripts/check-release-preview-text.py [APK]

The APK defaults to app/build/outputs/apk/release/app-release-unsigned.apk. Exit code 0: none found, 1: found.
Fragments shorter than MIN_LENGTH characters are not searched; they would match library strings by chance.
"""

import glob
import os
import re
import sys
import zipfile

MIN_LENGTH = 5
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LITERAL = re.compile(r'"((?:[^"\\\n]|\\.)*)"')
TEMPLATE = re.compile(r'\$\{[^}]*\}|\$\w+')


def fragments(source):
    """The constant pieces of every one-line string literal in `source`."""
    for literal in LITERAL.findall(source):
        for piece in TEMPLATE.split(literal):
            piece = piece.encode().decode("unicode_escape", errors="ignore") if "\\" in piece else piece
            if len(piece.strip()) >= MIN_LENGTH:
                yield piece


def read(path):
    with open(path, encoding="utf-8") as handle:
        return handle.read()


def main():
    apk = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
        ROOT, "app/build/outputs/apk/release/app-release-unsigned.apk")
    preview_files = sorted(
        path for path in glob.glob(os.path.join(ROOT, "**/src/debug/kotlin/**/*.kt"), recursive=True)
        if "@Preview" in read(path))  # other debug-only code (core/data BuildEndpoint.kt) is not preview text
    main_text = "\n".join(
        read(path) for path in glob.glob(os.path.join(ROOT, "**/src/main/**/*.kt"), recursive=True))
    wanted = {}
    for path in preview_files:
        for piece in fragments(read(path)):
            if piece not in main_text:
                wanted.setdefault(piece, os.path.relpath(path, ROOT))
    with zipfile.ZipFile(apk) as archive:
        dex = b"".join(archive.read(n) for n in archive.namelist() if re.fullmatch(r"classes\d*\.dex", n))
    found = {piece: where for piece, where in wanted.items() if piece.encode() in dex}
    print(f"{len(preview_files)} preview files, {len(wanted)} preview strings searched, {len(found)} found in {apk}")
    for piece, where in sorted(found.items()):
        print(f"  found: {piece!r} ({where})")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
