# How Bud Icons works

For version 1.3. The [readme](README.md) has the short version.

## The tile

Android lets any app add its own Quick Settings tile. That's the route here, because an ordinary app can't change the phone's own Bluetooth tile.

- **Picture:** Android paints every app's tile icon in one colour but keeps its transparency. Bud Icons makes dark parts solid and light parts see-through, which looks like a grey photo.
- **Taking it from a screenshot:** the Device details page can show pictures of your earbuds, but Android lets only system apps read them. So the app finds the two buds in your screenshot and cuts them out. It has to be the original screenshot, because chat apps change the picture when they send it.
- **Tap and hold:** an app's tile gets one tap for the whole tile, plus a hold.
- **Switching Bluetooth:** Android allows it only for apps built for Android 12L or older, so the app declares that. If the phone still refuses, a tap opens the Bluetooth page.
- **Battery:** Android gives an app one level for the pair. Separate levels for left, right and case are for system apps only.

## The equalizer

Android has an equalizer engine built in, called `DynamicsProcessing`. Bud Icons draws the curve, hands it to that engine in 64 narrow bands, and puts the engine on the phone's shared sound output only while music goes to your earbuds. No code from another equalizer app is used.

- It runs only while a pair with its equalizer on is connected. A notification shows then, with a **Turn off** button.
- The highest boost ends where the music was, so it can't distort. Everything else gets quieter instead.
- Android calls the shared output outdated, and a phone maker can block it. **Try players only** uses the players that announce themselves instead, which are fewer.
- Games and apps that use a low-delay output are missed, and calls aren't changed.
- An equalizer inside the earbuds adds to this one, so set that one to flat.

## Rooted phones

The same app is also an LSPosed module that is meant to put your icon into the phone's own Bluetooth tile and the media output chip. It hasn't been tried on a rooted Phone (3). Don't unlock a phone just for this: that wipes it, and banking apps may stop working.

1. Install the app and allow Nearby devices.
2. In LSPosed, turn on **Bud Icons** and tick System UI and Settings.
3. Restart, then open Quick Settings once with the earbuds connected.
4. Open Bud Icons. The last line should say **Linked**.

If the icon doesn't change, look for `BudIcons` in the LSPosed log. It says which parts of System UI were found.

## What was tested

- **On a Phone (3):** the equalizer was tried and works.
- **On emulators with Android 13 and 16, with a stand-in for Bluetooth:** the equalizer popup, its switch, reset and **Turn off**, one curve per device, and stopping by itself. The recorded sound matched the drawn curve within 0.3 dB on Android 13. On Android 16 only the total level could be measured, and it matched.
- **On a computer, against Android 17's graphics code:** 45 checks of cutting the buds out of a real screenshot, the icons, and what a tap and a hold do.
- **Not confirmed on a real phone:** the Bluetooth switch, the battery reading, the equalizer coming on by itself, particular music players, battery use, and the rooted part.

## Build

`build.sh` lists what it needs. The Android tools come from Google.
