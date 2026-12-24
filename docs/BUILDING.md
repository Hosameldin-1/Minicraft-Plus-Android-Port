# Building

## Requirements
Ubuntu/Debian (22.04+ / Debian 12+) or Windows with WSL2 + Ubuntu, and internet access (the build downloads the game source).

```bash
sudo apt-get update
sudo apt-get install openjdk-21-jdk-headless libasm-java aapt dalvik-exchange zipalign apksigner \
                     libandroid-23-java libjetbrains-annotations-java python3 git
```
(Any JDK 11+ works; `javac --release 8` is used for the output. Python 3.8+.)

## Build
```bash
./build.sh
```
Output: `out/Minicraft-Plus-Android.apk` (about 1.3 MB). Intermediate files are in `work/` (safe to delete).

## Signing key
Android only lets a new APK **update** an installed one if both are signed with the same key.
- If `keys/minicraft.jks` does not exist, `build.sh` creates one (password `minicraft`, alias `minicraft`).
- **Back this file up and never commit it** (it is in `.gitignore`). If you lose it, people must uninstall (losing their worlds)
  before installing a build signed with a new key.
- To use your own key: put it at `keys/minicraft.jks` with the same password/alias, or edit the `apksigner` line in `build.sh`.

## Changing the version
- Game version: `UPSTREAM_COMMIT` (a commit hash of the Minicraft+ repository). Run `./build.sh`; if a patch no longer matches,
  `scripts/prepare.py` stops with "patch target not found: …" telling you which one to adapt.
- App version: `android:versionCode` / `versionName` in `app/AndroidManifest.xml`. **Increase `versionCode` for every release**, since
  Android refuses to install an APK with a lower number over a higher one, and the app re-unpacks its game files when it changes.

## Installing on a phone
Copy the APK to the phone and open it (allow "install unknown apps"), or with a computer: `adb install -r out/Minicraft-Plus-Android.apk`.
Debug logs: `adb logcat -s Minicraft`.

## Troubleshooting
| Message | Meaning |
|---|---|
| `Missing build tool: …` | install the apt packages above |
| `patch target not found: …` | the upstream source differs from what a patch expects (you changed `UPSTREAM_COMMIT`) |
| `BAD invokespecial of non-private …` | the lambda converter and the compiled code disagree; open an issue with the message |
| `NOT AVAILABLE ON ANDROID: …` | the game now references a Java class Android lacks; it needs a stand-in in `compat/` |
