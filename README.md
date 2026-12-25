# Bud Icons

Give any earbuds your own icon in Quick Settings and an equalizer that belongs to that pair. Made for Nothing phones. It needs no root and has no internet permission.

This is an independent project. It isn't made, endorsed or supported by Nothing, OPPO or Google.

## What it does

- **Earbuds tile:** shows your picture, the earbuds' name and their battery. Tap it to switch Bluetooth, hold it for Device details.
- **Equalizer:** drag the points to shape the sound. Each pair keeps its own curve, made to come on when that pair connects.
- **Rooted phones only:** with LSPosed, it is also meant to change the icon in the phone's own Bluetooth tile.

## Install

You need Android 13 or later.

1. Download [BudIcons.apk](dist/BudIcons.apk), open it on the phone and allow the install. The phone may say it was made for an older Android version. That's on purpose, because newer apps aren't allowed to switch Bluetooth.
2. Open Bud Icons and allow **Nearby devices**.
3. Tap your earbuds and choose a shape or a picture. To use the picture your phone already has, take a screenshot of the earbuds' Device details page and choose that.
4. Tap **Add the Earbuds tile**, then drag it where you like in Quick Settings.
5. For the sound, tap **EQ** next to your earbuds and drag the points.

## Good to know

- It's a second tile. Without root, the phone's own Bluetooth tile stays as it is.
- Android shows the picture in the tile in shades of one colour.
- The equalizer adds about 42 ms of delay, and boosting one part makes the rest quieter so it doesn't distort. Calls and some games aren't changed.
- Set the equalizer in your earbuds' own app to flat, and turn off other equalizer apps.
- No change in the sound? Tap **Try players only** in the equalizer, then pause and restart the music.

**Tested so far:** the equalizer works on a Phone (3). The tile's Bluetooth switch, its battery reading, the equalizer coming on by itself and the rooted part haven't been confirmed on a real phone yet.

## Remove

Uninstall Bud Icons. If you use it with root, turn the module off in LSPosed first and restart. Nothing on the phone is changed for good.

## More

- [How it works](HOW-IT-WORKS.md): the details, the rooted setup, what was tested and how to build it.
- [Credits](CREDITS.md): whose work this builds on.
- [Licence](LICENSE): Apache 2.0, © 2026 BRArjun. A few files used only for building belong to others, see the credits.
