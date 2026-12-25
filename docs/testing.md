# Quiet Home test report

24 December 2026, Android 15 emulator at the Galaxy A34's screen size and text settings. 25 December 2026, on a Galaxy A34 itself (Android 16, One UI 8.5, gesture navigation).

## Faults in the previous version, fixed here
- Holding an app opened it. It now shows its shortcuts and options.
- Holding Home did nothing, and Android's own settings had no link to Quiet Home's.
- No Wi-Fi or mobile signal on the top line.
- Enter in search did nothing, and matches were in alphabetical order only.
- "Add to home screen" in other apps was missing.
- A new app did not appear while the list was open. Work and dual apps were missing.
- Home was rebuilt on every return. The main thread now needs about 7 ms instead of 30, and the page appears in about 55 ms instead of 96 (emulator, busy PC, middle values).

## Faults found on the A34, fixed in 1.2.1
- Dragging along the right edge of the app list went Home instead of moving the letters. On that phone the whole edge belongs to the letters, not only their handle.
- "Samsung panel" broke over two lines at the bottom of the panel.

## Passed on the A34
- Installing over the previous version: Home, the service and notification access stay on.
- List: letters from the top and from the middle of the edge, pull down to go Home.
- Panel by swipe from Home and from another app, flashlight, Internet, Samsung panel link, Back. Appearance and Backup & restore pages.
- No crash of Quiet Home in the phone's log.

## Passed in the emulator
- List, letters, hold menus, hide and show, app info, uninstall question, app shortcuts through the pause.
- Search order, accents, Enter. Coming Home starts fresh, Go back keeps the search.
- Add to home screen and remove. Work apps open, and disappear with their profile.
- Panel by swipe with the switch on and off, all its buttons, back, Home. Double tap locks.
- Save to a file and restore. A damaged file changes nothing.
- Plain background with Skip and with Choose picture, the lock screen with and without notifications, and putting the old one back.
- Dark and light colours, normal and largest text, sideways settings and panel, keyboard open.
- Every control has a name for a screen reader and is large enough to tap.
- Restart of the phone: Home, panel and list work at once.
- 2,100 random touches: no crash. Eight rounds through every page leave nothing open.
- Installing over the previous build keeps the settings.

## Faults still open
- With three buttons at the bottom instead of gestures, the open panel covers them and they cannot be tapped. Dragging the panel up closes it.
- While the flashlight is on, its light field touches the words "Do not disturb".

## Known limits
- While a pop-up notification or the microphone or camera sign shows, Android draws its own top line over Quiet Home's for a few seconds. Apps are not told about it.
- At the largest text size "Do not disturb" and the four icon names are shortened.
- Taps on the very top strip of full-screen apps do not reach the app.
- Pop-up alerts, app switcher, lock clock, volume and power menus stay the phone's own.
- Samsung's Secure Folder is not listed. Samsung keeps it closed to other home apps.

## Not checked
- On the A34: double tap to lock, Do not disturb, clearing notifications, the dots on the lock screen, Dual Messenger.
- A full session with TalkBack switched on.
