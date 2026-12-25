# How Bud Icons works

For version 1.5. The [readme](README.md) has the short version.

## The tile

Android lets any app add its own Quick Settings tile. That's the route here, because an ordinary app can't change the phone's own Bluetooth tile.

- **Picture:** Android paints every app's tile icon in one colour but keeps its transparency. Bud Icons makes dark parts solid and light parts see-through, which looks like a grey photo.
- **Taking it from the phone:** the Device details page can show pictures of your earbuds, but Android lets only system apps read them. So the app opens that page, looks at the screen while it is shared, cuts out the two buds and closes the page. [More below](#getting-the-picture).
- **From a screenshot:** this still works when the automatic way doesn't. Use the original screenshot, because chat apps change the picture when they send it.
- **Tap and hold:** an app's tile gets one tap for the whole tile, plus a hold.
- **Switching Bluetooth:** Android allows it only for apps built for Android 12L or older, so the app declares that. If the phone still refuses, a tap opens the Bluetooth page.
- **Battery:** Android gives an app one level for the pair. Separate levels for left, right and case are for system apps only.

## Getting the picture

1. You tap **Get the picture from my phone**, or the notification for a new pair.
2. Android asks whether Bud Icons may share or record the screen. It asks every time, and no app can answer for you.
3. The app opens Device details and waits until both buds are drawn and the page stands still. It saves the two cut-outs, ends the share and closes the page. That takes a few seconds, and after 20 seconds it gives up.

- **What it sees:** the whole screen for those few seconds, kept in memory only. Just the picture of the buds is saved. The app has no internet permission.
- **What it needs:** the earbuds connected, because Android shows the two buds separately only then. Over-ear headphones have one picture, so the automatic way doesn't work for them.
- **New pairs:** the offer is off until you turn it on. Each pair is offered once, never for a speaker or a car, and never when you have already chosen something for that pair.

### Why not without any tap?

These other ways were checked in Android's public source:

| Way | Why not |
|---|---|
| Reading the picture from the Bluetooth records | Needs a permission that only system apps get |
| An accessibility service | It would need no tap for a new pair, but only while it stays on. It can read every screen all the time, Android blocks its switch for an app installed from a downloaded file until you lift that in App info, and some banking apps, such as [HSBC India](https://www.hsbc.bank.in/help/faqs/rasp/) and [Wise](https://wise.com/help/articles/2VY1UipwbdHKjqRdXzq2t6/the-wise-app-does-not-work-due-to-an-accessibility-setting-what-can-i-do), refuse to run until it is off |
| Access to your photos | You would still open the page and take the screenshot yourself, and the app could see all your photos |
| Access to notifications | The app could read all of them, and the one from pairing isn't there again later |
| A setup step from a computer | Its shell may read the records, but these hold only a link to the picture. The picture itself belongs to another app |
| Settings' own list for other apps | It holds a small picture, but Settings turns down requests from other apps on purpose, so Bud Icons respects that |

## The equalizer

Android has an equalizer engine built in, called `DynamicsProcessing`. Bud Icons draws the curve, hands it to that engine in 64 narrow bands, and puts the engine on the phone's shared sound output only while music goes to your earbuds. No code from another equalizer app is used.

- It runs only while a pair with its equalizer on is connected. A notification shows then, with a **Turn off** button.
- The highest boost ends where the music was, so it can't distort. Everything else gets quieter instead.
- Android calls the shared output outdated, and a phone maker can block it. **Try players only** uses the players that announce themselves instead, which are fewer.
- Games and apps that use a low-delay output are missed, and calls aren't changed.
- An equalizer inside the earbuds adds to this one, so set that one to flat.

## The widget

- **No timer:** Android wakes the widget when earbuds connect, disconnect or report their battery, after a restart, and when you change something in the app. In between it does nothing.
- **What it shows:** the connected pair. With none connected it keeps the last pair, faded, and says **Not connected** instead of an old battery level.
- **Battery:** the ring and the number are the one level that Android gives. If there is none, the ring stays empty and the text says **Connected**.
- **Sizes:** from one cell up. Small sizes leave out the curve, then the button and the text.
- **Sharper picture:** version 1.4 also saves a larger copy of a picture for the widget. For one chosen before, choose it once more.
- **EQ on a flat curve:** opens the equalizer, because switching on a flat curve changes nothing.

## Rooted phones

The same app is also an LSPosed module that is meant to put your icon into the phone's own Bluetooth tile and the media output chip. It hasn't been tried on a rooted Phone (3). Don't unlock a phone just for this: that wipes it, and banking apps may stop working.

1. Install the app and allow Nearby devices.
2. In LSPosed, turn on **Bud Icons** and tick System UI and Settings.
3. Restart, then open Quick Settings once with the earbuds connected.
4. Open Bud Icons. The last line should say **Linked**.

If the icon doesn't change, look for `BudIcons` in the LSPosed log. It says which parts of System UI were found.

## What was tested

- **On a Phone (3):** **Get the picture from my phone**, the tile's Bluetooth switch, the battery reading, the equalizer, its coming on by itself when the earbuds connect, and the widget's **EQ** button were tried and work.
- **On emulators with Android 13 and 16, with a stand-in for Bluetooth:** the equalizer popup, its switch, reset and **Turn off**, one curve per device, and stopping by itself. The widget's sizes, its button, a battery change and a restart worked on both. Dark mode, resizing on a home screen and the update from 1.3 were tried on Android 13. The recorded sound matched the drawn curve within 0.3 dB on Android 13. On Android 16 only the total level could be measured, and it matched.
- **On a computer, against Android 17's graphics code, for version 1.2:** 45 checks of cutting the buds out of a real screenshot, the icons, and what a tap and a hold do.
- **For version 1.5, on emulators with a stand-in for the earbuds and for their page:** getting the picture worked from start to end on Android 13 and 16. On Android 13 so did the offer for a new pair, a page without pictures, saying no, going back half way, and opening and closing the real Settings app. Emulators are slow, so the 20-second limit was made longer there.
- **Not confirmed on a real phone:** the offer to get the picture of a new pair, the rest of the widget, how closely the sound follows the drawn curve, particular music players, battery use, and the rooted part.

## Build

`build.sh` lists what it needs. The Android tools come from Google.
