# SPDX-License-Identifier: GPL-3.0-or-later

# /// script
# requires-python = ">=3.11"
# ///
"""Writes the Styx Desktop picture, a desktop window over the river Styx, in the
forms it is used in:

  app/res/drawable/ic_launcher_foreground.xml   the launcher icon, in colour
  app/res/drawable/ic_launcher_monochrome.xml   one colour for themed icons
  assets/styx-desktop-logo.svg                  the same picture for the web
  assets/styx-desktop-boot.svg                  the boot picture for the web: an
                                                animated SVG (SMIL, no script)

Styx Desktop is a fork of iDroid; this mark is its own, drawn in the Styx colours
(cyan #5EE7FF, violet #A78BFA, deep ink #0B1226). The boot animation in the app
(app/src/dev/darrenlabs/styxdesktop/BootAnimation.java) draws the same window and
wave; change them together.

usage: uv run tools/gen_logo.py      (from anywhere; writes into the repository)
"""
import os

CYAN, VIOLET, INK, WHITE = "#5EE7FF", "#A78BFA", "#0B1226", "#F5F5F7"

# The mark in a 108 x 108 canvas: a rounded desktop window with a title bar and
# two window dots, and the river wave across its lower half.
WINDOW = ("M34,30 L74,30 A6,6 0 0 1 80,36 L80,72 A6,6 0 0 1 74,78 "
          "L34,78 A6,6 0 0 1 28,72 L28,36 A6,6 0 0 1 34,30 Z")
WINDOW_INNER = ("M36,34 L72,34 A2,2 0 0 1 74,36 L74,70 A2,2 0 0 1 72,72 "
                "L36,72 A2,2 0 0 1 34,70 L34,36 A2,2 0 0 1 36,34 Z")
TITLE_BAR = "M28,44 L80,44"
DOTS = ("M35,37 m-2.4,0 a2.4,2.4 0 1,0 4.8,0 a2.4,2.4 0 1,0 -4.8,0 "
        "M44,37 m-2.4,0 a2.4,2.4 0 1,0 4.8,0 a2.4,2.4 0 1,0 -4.8,0")
WAVE = "M36,63 C43,55 49,71 57,63 C63,57 68,61 73,58"


def mark_paths():
    """The mark's closed subpaths, for tests and reuse."""
    return [WINDOW, DOTS]


def _vector(paths, comment):
    body = "\n".join("    " + p for p in paths)
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Written by tools/gen_logo.py: {comment} -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
{body}
</vector>
"""


def foreground_xml():
    return _vector([
        f'<path android:fillColor="{INK}" android:strokeColor="{CYAN}" '
        f'android:strokeWidth="4" android:pathData="{WINDOW}" />',
        f'<path android:strokeColor="{CYAN}" android:strokeWidth="3" '
        f'android:pathData="{TITLE_BAR}" />',
        f'<path android:fillColor="{VIOLET}" android:pathData="{DOTS}" />',
        f'<path android:strokeColor="{VIOLET}" android:strokeWidth="4.5" '
        f'android:strokeLineCap="round" android:pathData="{WAVE}" />',
    ], "the Styx Desktop mark, in its colours.")


def monochrome_xml():
    return _vector([
        f'<path android:fillColor="{WHITE}" android:fillType="evenOdd" '
        f'android:pathData="{WINDOW}{WINDOW_INNER}" />',
        f'<path android:strokeColor="{WHITE}" android:strokeWidth="3" '
        f'android:pathData="{TITLE_BAR}" />',
        f'<path android:fillColor="{WHITE}" android:pathData="{DOTS}" />',
        f'<path android:strokeColor="{WHITE}" android:strokeWidth="4.5" '
        f'android:strokeLineCap="round" android:pathData="{WAVE}" />',
    ], "the Styx Desktop mark, in one colour.")


def _svg_group():
    return (f'<path fill="{INK}" stroke="{CYAN}" stroke-width="4" d="{WINDOW}"/>\n'
            f'<path stroke="{CYAN}" stroke-width="3" fill="none" d="{TITLE_BAR}"/>\n'
            f'<path fill="{VIOLET}" d="{DOTS}"/>\n'
            f'<path stroke="{VIOLET}" stroke-width="4.5" stroke-linecap="round" '
            f'fill="none" d="{WAVE}"/>')


def logo_svg():
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="108" height="108" role="img" aria-label="Styx Desktop: a desktop window over the river Styx">
<!-- Written by tools/gen_logo.py. -->
<title>Styx Desktop: a desktop window over the river Styx</title>
<rect x="0" y="0" width="108" height="108" rx="24" fill="{INK}"/>
{_svg_group()}
</svg>
"""


def boot_svg():
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="108" height="108" role="img" aria-label="Styx Desktop boot picture">
<!-- Written by tools/gen_logo.py. -->
<title>Styx Desktop boot picture</title>
<rect x="0" y="0" width="108" height="108" rx="24" fill="{INK}"/>
<g opacity="0">
<animate attributeName="opacity" values="0;1;1" keyTimes="0;0.35;1" dur="2.4s" repeatCount="indefinite"/>
<animateTransform attributeName="transform" type="scale" values="0.94;1;1" keyTimes="0;0.35;1" dur="2.4s" repeatCount="indefinite"/>
{_svg_group()}
</g>
</svg>
"""


def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    files = {
        "app/res/drawable/ic_launcher_foreground.xml": foreground_xml(),
        "app/res/drawable/ic_launcher_monochrome.xml": monochrome_xml(),
        "assets/styx-desktop-logo.svg": logo_svg(),
        "assets/styx-desktop-boot.svg": boot_svg(),
    }
    for rel, text in files.items():
        path = os.path.join(root, rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as f:
            f.write(text)
        print("wrote", rel)


if __name__ == "__main__":
    main()
