# pizza_katze (Android)

A lo-fi pixel beat sketcher. The whole app is one web page
(`app/src/main/assets/www/index.html`) shown full screen in a WebView,
locked to landscape. No libraries, no internet needed: the fonts are bundled.

## Linux desktop version
`desktop/` wraps the same page in its own window (Electron). Every push builds it
on GitHub: open **Actions → build linux**, download **pizza_katze-linux**, unzip.

- **AppImage** (any distro): `chmod +x pizza_katze-*.AppImage` and run it.
  If it doesn't start, install FUSE 2 (`sudo apt install libfuse2t64`, older
  Ubuntu/Debian: `libfuse2`). On Ubuntu 24.04+ it may also need
  `./pizza_katze-*.AppImage --no-sandbox`, or use the .deb instead.
- **.deb** (Ubuntu/Debian): `sudo apt install ./pizza_katze-*.deb`, then start
  pizza_katze from the app menu.

Beats and songs work like on Android: pick a beats folder and a songs folder on
the first save of each; the list shows the `.json` files in it; deleting moves the
file to the trash. F11 = fullscreen,
space = play/stop.

Run from source: `cd desktop && npm ci && npm start`.

## Get the APK

### Option A: let GitHub build it (nothing to install)
1. Create a new repository on github.com (private is fine).
2. Push this folder to it, for example:
   ```
   cd pizza_katze_android
   git init && git add . && git commit -m "pizza_katze"
   git branch -M main
   git remote add origin https://github.com/<you>/pizza_katze.git
   git push -u origin main
   ```
   (If you upload through the website instead, make sure the hidden
   `.github/workflows/build-apk.yml` file comes along.)
3. Open the repo's **Actions** tab, then the "build apk" run. When it's green
   (about 3-5 minutes), download **pizza_katze-apk** at the bottom of the run page.
   It's a zip holding `app-debug.apk`.

### Option B: Android Studio
Open this folder in Android Studio, let it sync, then
**Build > Build App Bundle(s) / APK(s) > Build APK(s)**.
The file lands in `app/build/outputs/apk/debug/app-debug.apk`.

Command line with the Android SDK installed: `./gradlew assembleDebug`.

## Install on the phone
Copy `app-debug.apk` to the phone (USB, cloud drive, mail to yourself),
tap it, and allow "install unknown apps" for the app you opened it from
when Android asks.

## How save / load work in the app
- **Floppy**: saves the beat as a `.json` file in your beats folder (you pick the
  folder the first time you save). An untitled beat asks for a name first.
  Saving a beat you loaded from the folder overwrites its file; after renaming
  it, it is saved as a new file.
- **Folder**: lists exactly the `.json` files in the beats folder. Tap one to load it,
  × twice to delete the file. "open .json" opens any beat file from elsewhere,
  "folder" switches to another beats folder.
- Loading or starting a new beat while the current one has unsaved changes asks
  whether to save it first.
- Playback keeps going with the app in the background or the screen off
  (a small "playing" notification shows while it plays).
- Back button closes dialogs first, then exits.

## Songs
Setup (the "4/4" / "song" pad) switches between **beat** and **song** mode.
A song is 16 tiles; each tile is a saved beat played ×1–16 times, or a **:||**
repeat sign that plays the beats before it again (back to the previous :||).
Empty tiles are skipped; after the last tile the song loops. One tempo per song.
Songs live in their own **songs folder** (picked on the first song save) and
point to beat files in the beats folder by file name: edit a beat and every song
using it changes too. A tile whose beat file is gone shows "missing".

Song file:
```json
{
  "app": "pizza_katze",
  "version": 2,
  "type": "song",
  "name": "subway song",
  "bpm": 96,
  "parts": [
    {"beat":"intro.json","name":"intro","times":2},
    {"beat":"groove.json","name":"groove","times":4},
    {"type":"repeat","parts":2,"times":2},
    null,
    ...16 entries in total...
  ]
}
```

## Beat file format
```json
{
  "app": "pizza_katze",
  "version": 2,
  "name": "rock + fill",
  "bpm": 96,
  "meter": "4/4",
  "sixteenths": false,
  "bars": 2,
  "bar1": [
    [["C>","K"],["[H]"]],
    [["[H]","S"],["[H]","(S)"]],
    ...one line per beat...
  ],
  "bar2": [ ... ]
}
```
- `meter`: `4/4`, `3/4`, `5/4`, `6/8` (3+3) or `7/8` (2+2+3).
- `sixteenths`: `true` splits every 8th in two (one bar only, counted "1 e + a",
  or "1 + 2 + 3 +" in 6/8 and 7/8).
- Each bar is a list of beat groups; each group is a list of slots
  (8ths, or 16ths when `sixteenths` is on). In x/4 measures a group with 3 slots
  is a triplet.
- Instruments: `C` crash, `R` ride, `H` open hi-hat, `[H]` closed hi-hat,
  `T` tom, `F` floor tom, `S` snare, `K` kick.
- `K>` = accent, `(S)` = ghost note.
- Version 1 files (`"steps"`: 16 straight 8ths) still load, as 4/4.

## Changing things
Edit `app/src/main/assets/www/index.html` and rebuild. The Java side
(`MainActivity.java`) only handles full screen, the file dialogs and the back button.

Fonts: VT323 and Press Start 2P, SIL Open Font License (see `www/fonts/`).
