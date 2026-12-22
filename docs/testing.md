# Quiet Home test report

22 December 2026, Android emulator at the Galaxy A34's screen size and text settings. Not tested on the A34 or on One UI.

## Passed
- Swipe down opens the panel over other apps and in full-screen apps (flicks of 60 to 400 ms).
- Back, back gesture, swipe up, Home and an incoming call close it. A tap or sideways swipe on the edge does nothing.
- Removed while locked, back after unlocking (4 times).
- Swipe to dismiss, Show/Hide, Clear all, Flashlight, link to Android's panel.
- A distracting notification pauses first; Continue opens it. Login codes show.
- Plain background applied, redrawn on a new day, and the chosen picture restored.
- App list follows the finger; Home and swipe down return to the overview.
- Sideways screen; panel from Home with swipe access off. No crashes.

## Known limits
- After letting go in the app switcher, the emulator shows a system grey instead of the plain background.
- Taps on the very top strip of full-screen apps do not reach the app.
- Pop-up alerts, app cards, lock clock, volume and power menus stay the phone's own.

## Not checked
- Samsung: swipe capture, dot position on its lock screen, setup page names.
- Bluetooth, Internet and Do not disturb buttons, Skip in the picture dialog, light palette, TalkBack.
