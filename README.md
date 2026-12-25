# Bud Icons

Give any earbuds your own icon in Quick Settings and an equalizer that belongs to that pair. Made for Nothing phones. It needs no root and has no internet permission.

This is an independent project. It isn't made, endorsed or supported by Nothing, OPPO or Google.

## What it does

- **Earbuds tile:** shows your picture, the earbuds' name and their battery. Tap it to switch Bluetooth, hold it for Device details.
- **Equalizer:** drag the points to shape the sound. Each pair keeps its own curve, and it comes on by itself when that pair connects.
- **Home screen widget:** shows the connected earbuds with their battery and equalizer curve. Tap **EQ** to switch the equalizer, tap the curve to change it.
- **Rooted phones only:** with LSPosed, it is also meant to change the icon in the phone's own Bluetooth tile.

## Install

You need Android 13 or later.

1. Download [BudIcons.apk](dist/BudIcons.apk), open it on the phone and allow the install. The phone may say it was made for an older Android version. That's on purpose, because newer apps aren't allowed to switch Bluetooth.
2. Open Bud Icons and allow **Nearby devices**.
3. Connect your earbuds, tap them in the list and tap **Get the picture from my phone**. Android asks whether the app may share or record the screen. Say yes, and the app does the rest and stops sharing. You can also choose a shape or your own picture.
4. Tap **Add the Earbuds tile**, then drag it where you like in Quick Settings.
5. For the sound, tap **EQ** next to your earbuds and drag the points.
6. For the widget, tap **Add the widget**. Hold it on the home screen to make it bigger or smaller.

**New earbuds later:** turn on **Offer to get the picture** in the app. When earbuds without a picture connect, you get one notification. Tap it, say yes to Android, and the picture is there.

## Good to know

- Android asks every time before an app may share the screen, so each new pair takes two taps. The [other ways](HOW-IT-WORKS.md#why-not-without-any-tap) cost more than they save.
- The picture comes from the earbuds' Device details page. If your phone shows no picture of the two buds there, choose a shape or your own picture.
- It's a second tile. Without root, the phone's own Bluetooth tile stays as it is.
- Android shows the picture in the tile in shades of one colour.
- The equalizer adds about 42 ms of delay, and boosting one part makes the rest quieter so it doesn't distort. Calls and some games aren't changed.
- Android gives apps one battery level for the pair, not separate ones for left, right and case.
- Set the equalizer in your earbuds' own app to flat, and turn off other equalizer apps.
- No change in the sound? Tap **Try players only** in the equalizer, then pause and restart the music.

**Tested so far:** on a Phone (3), **Get the picture from my phone**, the tile's Bluetooth switch, the battery reading, the equalizer coming on by itself and the widget's **EQ** button all work. The offer for new earbuds was tried on emulators only. The rooted part hasn't been tried on a real phone yet.

## Remove

Uninstall Bud Icons. If you use it with root, turn the module off in LSPosed first and restart. Nothing on the phone is changed for good.

## More

- [How it works](HOW-IT-WORKS.md): the details, the rooted setup, what was tested and how to build it.
- [Credits](CREDITS.md): whose work this builds on.
- [Licence](LICENSE): Apache 2.0, © 2026 BRArjun. A few files used only for building belong to others, see the credits.
