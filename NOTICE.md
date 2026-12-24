# Notices and attributions

## This project
Project owner: **Hosameldin**, who published this port under the **GNU General Public License v3.0** (see `LICENSE`) and
tested it on real hardware.
The port code (the contents of `app/`, `compat/`, `overrides/`, `scripts/`, `tests/`, `build.sh` and the documentation) was
written by **Claude**, Anthropic's AI model (Claude Sonnet 5.5), at Hosameldin's direction ("vibe-coded"): no code was written
by hand and none has been audited by a human. See the "How this was made" section of `README.md`.
(Who owns the copyright in AI-written code is a legal grey area; the GPL-3.0 licence above is the owner's chosen terms.)

## Minicraft+ Revived (upstream game)
- Source: https://github.com/MinicraftPlus/minicraft-plus-revived, commit recorded in `UPSTREAM_COMMIT`
- License: GNU General Public License v3.0
- The Android APK contains the upstream game code (modified by `scripts/prepare.py`, `compat/` and `overrides/`) together with
  its artwork, sounds and data files. Authorship and rights of those remain with the Minicraft+ contributors; see the
  upstream repository.
- Modifications made by this project are listed in `docs/BUGFIXES.md`, `docs/ARCHITECTURE.md` and `CHANGELOG.md`, and are
  exactly the contents of this repository (the build applies them to the upstream source).

## Minicraft (original)
Created by Markus "Notch" Persson for Ludum Dare 22. Minicraft+ is an overhaul of that game.

## Third-party components
| Component | Use | License |
|---|---|---|
| [JSON-java](https://github.com/stleary/JSON-java) (tag 20231013) | JSON parsing; fetched at build time and compiled in under the private package `minicraft.json` | Public domain |
| ASM | build time only: converts lambdas (`scripts/Desugar.java`); not part of the APK | BSD-3-Clause |
| Android build tools / API stubs (Debian packages `aapt`, `dalvik-exchange`, `zipalign`, `apksigner`, `libandroid-23-java`) | build time only; not part of the APK | Apache-2.0 |

## Distributing the APK
If you share the APK, the GPL-3.0 requires you to make the corresponding source available to its recipients: link to this
repository (and keep `LICENSE` and this notice), and state that the app is a modified version of Minicraft+.
This is not legal advice.
