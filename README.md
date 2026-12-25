# Bud Icons for Nothing OS

One small app that gives any earbuds the icon you choose in Quick Settings, and an equalizer of their own. It has no internet permission.

- **Without root:** it adds its own "Earbuds" tile with your icon, the buds' name and their battery. A picture shows there in shades of one colour.
- **With root and LSPosed:** it also changes the icon in Nothing's own Bluetooth tile and in the media output chip. A picture shows there in its own colours.
- **Equalizer, no root needed:** each pair keeps its own curve, and it comes on by itself when that pair connects.

New in 1.3: an equalizer for each pair.

New in 1.2: a tap on the tile switches Bluetooth, and holding it opens Device details.

New in 1.1: the app uses the pictures that the phone already shows on the Device details screen.

## How Nothing OS picks the icon

**Read in Nothing's code** (Nothing X 3.6.1, which contains the library Nothing shares between its apps, `com.nothing.xservicesdk` and `com.nothing.xservicecore`):

1. `isNothingDevice()` rejects phones, computers and cameras. Then it compares the start of the Bluetooth address with a list. Two prefixes are built in, `2C:BE:EB` and `3C:B0:ED`. The rest come from a service on the phone (`getNothingOUIs()`).
2. That service is `com.nothing.xservicecore.XService`. It sits inside the system app `com.android.companiondevicemanager` and is asked for with Nothing's own permission, `ACCESS_XSERVICE`.
3. For a match, `getXDeviceForBT()` returns an `XDevice` with pictures: left, right, case and whole set, each also in a small version, and one for the volume panel.
4. AirPods are a separate case. They are recognised by a service ID they announce, behind the setting `nt_airpods_switch`.
5. An older route, Nothing X's `DeviceControlService` handing over a bitmap per model, returns nothing on Nothing OS from Android 14 on.

**Reported by other developers** (NothingTweaks and Nothing2Something, both open source): System UI has its own check, `NTBluetoothUtils.isNothingDeviceFromCache()`. Up to Nothing OS 4.1 the Bluetooth tile is Nothing's view `BluetoothTileViewImpl`. In Nothing OS 5 the tiles are drawn with Compose.

**Inferred, not read:** that the tile in System UI uses this same library, and that everything failing the check gets the stock earbud shape. The Phone (3) firmware could not be downloaded in the build environment, so its System UI was not read.

## Why the phone has pictures of other earbuds and still shows a stock shape

**Read in Android 17's source** (LineageOS's copy; Nothing's changed version was not available):

- The pictures on Device details are recorded per device in Android's Bluetooth records: main, left, right and case. Google Fast Pair usually fills them in. The Settings app looks them up with `getMetadata()`.
- Android's own Bluetooth tile and media chip never use those pictures. They draw a generic symbol, even when a picture is there. Nothing added pictures for its own buds next to that, through the separate route above. So the pictures and the tile are two unconnected paths, and the screenshots fit that.
- An ordinary app can't read these records. `getMetadata()` needs `BLUETOOTH_PRIVILEGED`, which only system apps get. ADB's shell user has it too, but the record is only an address. The picture behind it belongs to another app, usually Google Play services, which decides who may open it. Whether it lets the shell in could not be checked, so the app has no ADB or Shizuku route.
- Android paints every app's tile icon in one colour but keeps its transparency. Bud Icons uses that: dark parts of a picture become solid, light parts see-through, which looks like a grey photo on the light circle.

So there is no list of supported brands to add OPPO to. The test is who made the Bluetooth address, which you can't change on the buds.

## Ways to change it

| Way | Needs | Cost |
|---|---|---|
| Own tile (this app) | Nothing extra | A second tile. Nothing's own tile keeps its stock icon |
| Change Nothing's tile (this app as a module) | Unlocked bootloader, root, LSPosed | Unlocking wipes the phone. Banking and UPI apps may stop working |
| Write a picture into Android's Bluetooth records over ADB | A computer | Not built. Pointless: the picture is already there, and the tile ignores it |
| Patch System UI itself | Root | Breaks with each update. Not worth it |

If the phone isn't rooted already, use the tile. An icon isn't worth a wipe.

## Install without root

1. Open `BudIcons.apk` on the phone and allow the install.
2. Open Bud Icons and allow Nearby devices.
3. Tap your earbuds, then **Use the Device details pictures**, and choose a screenshot of that screen with both buds showing. The app finds the buds in it and cuts them out. It has to be the original screenshot, not a copy sent through a chat app. You can also share the screenshot to Bud Icons, pick a shape, or use any other picture.
4. Tap **Add the Earbuds tile**.
5. In Quick Settings, tap the pencil and drag the new tile where you want it.

**Tap** the tile to switch Bluetooth off or on. **Hold** it to open Device details of the connected earbuds, or the Bluetooth page when none are connected. The tile is lit while Bluetooth is on.

A separate tap on the icon and on the text isn't possible here. Android's code gives only its own tiles two tap areas (`handlesSecondaryClick`), and an app's tile gets one tap for the whole tile plus a hold. On a rooted phone, Nothing's own tile keeps its own taps and only gets the new icon.

Android lets an app switch Bluetooth only if it is built for Android 12L or older, so since 1.2 the app declares that. The phone may point out on install that the app was made for an older Android version. If the phone refuses the switch, a tap opens the Bluetooth page instead.

## Equalizer

1. Open Bud Icons and tap **EQ** next to your earbuds. The equalizer slides up from the bottom.
2. Drag the points up or down. The first drag switches it on, and the curve is saved as you go. If Android asks about notifications, allow them, because the notification has the **Turn off** button. It works without them too.
3. **Reset to flat** puts every point back to 0. The switch turns the equalizer off and keeps your curve.

From then on it starts when those earbuds connect and stops when they disconnect. Other earbuds and the phone's speaker are left alone.

**Quick check:** play a song on the earbuds, drag the three points on the left (31, 62 and 125) all the way up, then flip the switch off and on. With it on, the bass should be much stronger against the rest, and everything else quieter.

Good to know:

- **Other equalizers add up.** Set the one in the earbuds' own app (HeyMelody for OPPO) to flat. Only one equalizer app on the phone can be in charge, so turn off Wavelet, Poweramp Equalizer and the like.
- **Boosts make the rest quieter.** The highest boost ends where the music was, so it can't distort. Turn the volume up if you need to.
- **It adds about 42 ms of delay.** You won't notice it with music. In games you might.
- **It doesn't reach everything.** Some games and apps with low-delay sound skip it, and calls aren't changed.
- **If you hear no change,** tap **Try players only**, then pause and restart the music. That reaches fewer apps but doesn't depend on the shared output, which Android calls outdated and a phone maker can block.

How it works: Android has an equalizer engine built in, `DynamicsProcessing`, which Wavelet, Poweramp Equalizer and the open source Equalizer314 use too. Bud Icons draws the curve, hands it to that engine in 64 narrow bands and puts the engine on the phone's shared output only while music goes to your earbuds. [EQ-COMPARISON.md](EQ-COMPARISON.md) says why it uses that instead of code from another equalizer.

## If the phone is already rooted

1. Do steps 1 to 3 above.
2. In LSPosed, turn on **Bud Icons** and tick System UI and Settings. Settings is there only to pass on the Device details pictures.
3. Restart the phone, then open Quick Settings once with the earbuds connected.
4. Open Bud Icons. The last line should say **Linked**.

Here the module fetches the phone's pictures by itself, for every pair that has them, so step 3 above isn't needed. **Stock shape** switches that off for a pair.

If the icon doesn't change, search the LSPosed log for `BudIcons`. The lines starting `ready:` and `not on this version:` show which parts of System UI were found.

## Undo

Uninstall Bud Icons. With root, turn the module off first and restart. Nothing on the phone is modified permanently.

## Quick check of the logic on your phone

With a computer and USB debugging, no root:

    adb shell dumpsys package com.android.companiondevicemanager | grep -i xservice

Lines that name `com.nothing.xservicecore.XService` confirm step 2 above.

## What was tested

**The equalizer, new in 1.3**, ran on emulators with the real Android 13 and Android 16, with a stand-in for the Bluetooth connection:

- **Sound:** five test tones were played through Android and its output was recorded. On Android 13 all five came out within 0.3 dB of the drawn curve. On Android 16 the total level matched for three different curves. The emulator was too slow there to play cleanly, so single tones weren't measured.
- **Each device its own curve:** switching from one device to another switched the curve. On the phone's speaker, after a switch-off and after a disconnect, the sound was unchanged. The service stopped by itself.
- **Screens:** the popup, dragging, the switch, reset, pulling it closed and **Turn off** in the notification work. Version 1.3 installs over 1.2.
- **Accuracy:** Android's engine was also run on its own. Everyday curves are played within 0.5 dB. Very sharp jumps between neighbouring points in the bass can be off by 5 dB or so.
- **Clipping:** a very loud test track never went over full scale, with 60 random curves and with strong bass, treble and overall boosts.

**From version 1.2:** 45 automated checks on a computer against Android 17's own graphics code. They cover finding and cutting out both buds in a real Phone (3) screenshot, the one-colour and full-colour looks, icons saved by version 1.0, who may read or deliver icons, and what a tap and a hold do. That code hasn't changed.

**On a Phone (3):** the equalizer was tried and works.

**Not confirmed on a Phone (3) or with real Bluetooth:** for the equalizer, coming on by itself when earbuds connect, how closely the sound follows the drawn curve, battery use, and particular players such as Spotify or YouTube. For the rest, the Bluetooth switch, the battery reading, the module inside Nothing's System UI, and whether Settings or System UI lets the module open the phone's pictures.

## Build

`build.sh` lists what it needs. Everything comes from Google.
