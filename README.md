# Quiet Home

A plain, text-only home screen for Android that makes the phone less tempting. It replaces the home screen, the app list and the notification panel with one calm design: no icon grid, no badges, no colour.

**Developed with [Claude](https://claude.com/claude-code).** Touseeb had the idea, sketched it, chose the features and reviewed each version. Claude wrote and tested the code. See [How it was made](#how-it-was-made).

| Home | Apps | Hold an app | Pause |
|---|---|---|---|
| ![Home screen with the year as dots and days left](docs/images/home.png) | ![Text list of apps](docs/images/apps.png) | ![Menu for one app with its shortcuts and options](docs/images/hold.png) | ![Pause page asking What did you plan to do?](docs/images/pause.png) |

| Panel | Lock screen | App switcher | Set up |
|---|---|---|---|
| ![Quiet Home's notification panel](docs/images/panel.png) | ![Lock screen with year dots under the clock](docs/images/lock.png) | ![App switcher on a plain background](docs/images/switcher.png) | ![Setup page with on and off states](docs/images/setup.png) |

Screenshots are from an emulator with made-up messages.

## What it does

- **Home:** the year as dots, the days left (in the year, or to a date you choose), and four shortcuts. The top line has the time, waiting important messages, Wi-Fi, mobile signal and battery. Double tap an empty part to lock the screen, or hold it for the settings.
- **Apps:** swipe up for a text list that follows your finger. Important apps are bright and open at once. The rest are dimmed. Drag along the right edge to jump by letter. Work apps, and pages a browser adds to the home screen, are in the same list.
- **Hold an app:** its own shortcuts, Add to Important, Hide from the list, App info and Uninstall.
- **Search:** names that start with your letters come first, accents do not matter, and Enter opens the top one. Hidden apps show up only here.
- **Pause:** opening a distracting app first asks "What did you plan to do?". Go back works immediately, Continue after 3 seconds.
- **Notification panel:** swipe down in any app. Important apps come first and the rest are folded into one line. Opening a distracting app from here asks the same question. It also has Internet, Bluetooth, Flashlight and Do not disturb.
- **Plain background:** a plain colour behind the app switcher, and the year as dots on the lock screen, with one more lit each day.
- **Set up:** one page showing what is on and off, with links to Android's own dark mode and grey screen settings.
- **Also:** screen time per app, adjustable colours, text and spacing, and a backup of the app's settings, inside the app or as a file you keep.

## How it works

The app is plain Java using only Android's own APIs. There are no third-party libraries, and the screens are built in code. The source is in [`app/src/main/java/app/quiet/home`](app/src/main/java/app/quiet/home).

| Part | Files |
|---|---|
| Home and the sliding app list | `HomeActivity` |
| The list of apps and the search order | `Apps`, `Search` |
| "Add to home screen" from other apps | `PinActivity` |
| The pause page | `PauseActivity` |
| Shared look, status line and base screen | `Look`, `TopLine`, `QuietActivity` |
| Notification panel and the drag that opens it | `Panel`, `Pull` |
| Swipe down over other apps | `PanelService` |
| Reading notifications | `NoticeService` |
| Plain background and putting the old one back | `PlainWallpaper`, `WallpaperBackup` |
| Setup, screen time and appearance | `SettingsActivity`, `AppearanceActivity` |
| Settings backup | `BackupStore`, `RecoveryActivity` |

**The swipe.** Android does not let an app replace its notification panel. Instead, an accessibility service places an invisible strip over the status bar. A downward drag on the strip unrolls Quiet Home's panel under the finger. If Android opens its own panel first, the service closes it again. The strip is removed while the phone is locked, so nothing can be pulled down over the lock screen.

**The notifications.** A notification listener supplies the list. The panel decides what counts as important from your chosen apps, plus calls and alarms.

## Privacy

Quiet Home has **no internet permission**, so it cannot send anything anywhere. Its settings stay in the app's private storage, unless you save them to a file yourself.

| Access | Why | Needed? |
|---|---|---|
| Home app | To be the home screen | Yes |
| Notifications | To list them in the panel. This includes private texts and login codes | For the panel |
| Accessibility | To catch the swipe down in other apps, and to lock the screen after a double tap. The service asks for no events and no window content, so it cannot read the screen | For the swipe in other apps and the double tap |
| Usage access | To show screen time | Optional |
| Wallpaper | To set the plain background, only when you ask | Optional |
| Uninstall | To open Android's own question when you choose Uninstall. Nothing is removed without your answer there | Optional |

Everything can be switched off again in Android's settings.

## Build and install

You need JDK 17 or later and Android SDK 35. The app runs on Android 8.0 or later.

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then open **Quiet Home** and follow **Set up**. Android may block the notification and accessibility switches for apps installed from a file. If so, open the app's App info page, tap the three dots and choose **Allow restricted settings**.

To leave, choose another home app in Android's settings. If you turned on the plain background, put your old one back first under **Set up > Plain background**.

The signing key is private and not in this repository. Your build is signed with your own debug key, so it cannot update a copy signed with another key.

## Known limits

- **Tested mostly on an emulator** with Android 15, and briefly on a Samsung Galaxy A34 with Android 16 and One UI 8.5. No other phone has been tried.
- With Android's three-button navigation, the open panel covers the buttons. Drag the panel up to close it.
- Pop-up alerts, app switcher cards, the lock screen clock, and the volume and power menus stay the phone's own.
- After you let go in the app switcher, the emulator shows a system grey instead of the plain background.
- While a pop-up alert shows, Android draws its own top line over Quiet Home's for a few seconds.
- In full-screen apps, taps on the very top edge do not reach the app.
- Samsung's Secure Folder is not listed.
- Android cannot tell an app which wallpaper is in use. You choose a copy of your current picture so it can be put back; otherwise only the phone's standard one can be restored.
- Some banking apps may object to an accessibility service being on.

See the [test report](docs/testing.md) for what was and was not checked.

## How it was made

Quiet Home was made by describing what was wanted, trying it, and asking for changes.

1. **Idea and sketches.** Touseeb wanted a phone that is less addictive but still pleasant to use, and drew the first screens.
2. **Prototypes.** Early AI-assisted versions added the dots, countdown, app list, pause, screen time and appearance settings.
3. **Redesign, with Claude.** The home page, app list and pause were redesigned.
4. **The whole interface, with Claude.** Touseeb tried it and found that the notification panel and app switcher background still looked like stock Android. Claude proposed a plan, Touseeb approved it, and Claude built the panel, plain background, setup page and matching motion.
5. **A complete home app, with Claude.** Claude checked what was still missing, compared it with Android's guidelines and with what people ask of similar apps, and added it: the menu for each app, better search, the letter index, "Add to home screen", work apps, the signal signs and a settings file.

Testing in the emulator turned up real bugs, which were fixed. Android won quick swipes in full-screen apps, and the swipe stopped working after the first unlock.

**Tools:** Claude Code with Claude Opus, Java 17, Gradle, the Android SDK, `adb` and the Android emulator.

## License

No license has been selected yet.
