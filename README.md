# pizza_katze (Android)

A lo-fi pixel beat sketcher. The whole app is one web page
(`app/src/main/assets/www/index.html`) shown full screen in a WebView,
locked to landscape. No libraries, no internet needed: the fonts are bundled.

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
- **Floppy**: keeps the beat in the in-app library and opens Android's
  "save as" dialog for a `.json` file (cancel it to keep it in the library only).
- **Folder**: shows the library, plus "open .json" (Android file picker),
  "copy json" and "new beat".
- Back button closes the picker/library first, then exits.
- Playback stops when the app goes to the background.

## Beat file format
```json
{
  "app": "pizza_katze",
  "version": 1,
  "name": "basic rock",
  "bpm": 96,
  "bars": 2,
  "steps": [["C","[H]","K"], ["[H]"], ...16 entries...]
}
```
Instruments: `H` open hi-hat, `[H]` closed hi-hat, `K` kick, `S` snare,
`C` crash/cymbal, `T` tom.

## Changing things
Edit `app/src/main/assets/www/index.html` and rebuild. The Java side
(`MainActivity.java`) only handles full screen, the file dialogs and the back button.

Fonts: VT323 and Press Start 2P, SIL Open Font License (see `www/fonts/`).
