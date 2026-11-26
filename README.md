# Quest APK Dumper

Installable Android app for Meta Quest 3S (and other Quest headsets). Opens as a
normal 2D window/panel in VR. Big center button dumps the APK (+ split APKs and
OBB) of the game you were last inside of into headset storage.

`QuestApkDumper.apk` is the signed, ready-to-install build.

## Install

1. Copy `QuestApkDumper.apk` to the Quest (Mobile VR Station file browser, or adb).
2. In Mobile VR Station, open the APK and install it. If prompted, enable
   unknown sources for Mobile VR Station.
3. Launch `APK Dumper` from Mobile VR Station or the library's Unknown Sources.

## First run

1. Tap **USAGE ACCESS** and enable usage access for `APK Dumper`. This is what
   lets the app see which game you were last in. Without it, use **PICK APP**.
2. Tap **ALL FILES ACCESS** and enable "Allow access to all files" for
   `APK Dumper`. This is needed to copy OBB data and write a clean folder into
   `Download/APKDump`. Without it, APK parts still land in Downloads through
   MediaStore, but OBB is skipped.
3. Open the game you want, then come back to `APK Dumper`. The target line and
   the chips show the recently used apps; tap a chip to change the target.
4. Press **EXTRACT APK**.

## Output

With all files access:

```
/sdcard/Download/APKDump/<Game Label>_<package>/
    base.apk
    split_*.apk          (if the game uses split APKs)
    main.<ver>.<pkg>.obb (if present)
    patch.<ver>.<pkg>.obb
    manifest.txt
```

Without all files access, APK parts are written individually to
`/sdcard/Download/APKDump/` via MediaStore and OBB is skipped.

## Build from source

`build.ps1` uses a local Android SDK command-line install (platform 34,
build-tools 34.0.0) and a JDK. Edit the `$sdk` and `$jdk` paths at the top,
then run:

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

It compiles the manifest with aapt2, Java sources with javac, dexes with d8,
aligns with zipalign, signs with a generated self-signed key, and verifies the
result with apksigner.
