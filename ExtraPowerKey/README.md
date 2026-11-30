# Extra Power Key (Vivo S1)

## What it does
| Action | Result |
|---|---|
| Short press extra button | Screen off (lock) |
| Hold extra button | Power off / restart menu |
| "Screen Off" home icon | Screen off |

## What no app can do
- Switch on a phone that is fully powered off.
- Reliably wake a dark screen from the extra button. Android normally does not
  send button presses to apps while the screen is off. The app tries, but do not rely on it.
  Use fingerprint, double-tap to wake or raise to wake instead.

## Get the APK (on a computer)
Option A, GitHub (nothing to install):
1. Create a new repository on github.com.
2. Unzip this project. Choose "uploading an existing file" and drag in everything
   inside the ExtraPowerKey folder. Commit.
3. Check that `.github/workflows/build.yml` is in the repository. Hidden folders are
   sometimes skipped; if so use "Add file > Create new file", type that path as the
   name, and paste the contents.
4. Open the Actions tab > Build APK > Run workflow (if it has not started).
5. When it shows a green tick, open the run and download "ExtraPowerKey-apk".
6. Unzip it, copy app-debug.apk to the phone, tap it, and allow installation.

Option B, Android Studio: open this folder, wait for sync, then
Build > Build APK(s).

## Set up on the phone
1. In phone Settings, set the Smart Button action to None/off if that choice exists.
2. Open Extra Power Key, tap step 1, and turn the service on.
3. Tap step 2 and press the extra button. A "Button saved" message appears.
4. Allow Autostart / high background power use for the app, so Vivo does not stop it.

## If the button is not detected
- Tap "Open assistant settings" and choose Extra Power Key (Screen Off) as the
  assist app. Whether the Smart Button follows this depends on the phone software.
- Or tap step 2 and press Volume Down: short press still changes volume, holding it
  turns the screen off.
