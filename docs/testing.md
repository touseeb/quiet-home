# Emulator check

Touseeb guided the manual emulator review and chose the scenarios to check. The current source was built and exercised on an Android emulator; the physical Galaxy A34 has not been tested.

## Checked

- Home screen, installed-app list, and app search
- Date countdown and removal of the temporary test date
- Pause prompts for all non-important apps and selected-only mode
- Important-app bypass
- Appearance changes, shortcut assignment, and restoration from the settings snapshot
- Usage Access and the displayed screen-time summary
- Quiet Home's notification page and links to Android notification, Internet, and Bluetooth settings
- Wallpaper preview and image picker

## Findings

- The settings activity can be difficult to reopen after Quiet Home becomes the default launcher.
- Android still owns system Recents, the notification shade, and quick settings.
- Progress dots update on redraw. The app does not yet schedule a refresh at midnight.
- The wallpaper apply action requires a user-selected original image; the flow was not used to change the emulator wallpaper during this check.
