# How Bud Icons works

For version 1.9.1. The [readme](README.md) has the short version.

## The tile

Android lets any app add its own Quick Settings tile. That's the route here, because an ordinary app can't change the phone's own Bluetooth tile.

- **Picture:** Android paints every app's tile icon in one colour but keeps its transparency. Bud Icons makes dark parts solid and light parts see-through, which looks like a grey photo.
- **Taking it from the phone:** the Device details page can show pictures of your earbuds, but Android lets only system apps read them. So the app opens that page, looks at the screen while it is shared, cuts out the two buds and closes the page. [More below](#getting-the-picture).
- **From a screenshot:** this still works when the automatic way doesn't. Use the original screenshot, because chat apps change the picture when they send it.
- **Tap and hold:** an app's tile gets one tap for the whole tile, plus a hold.
- **Switching Bluetooth:** Android allows it only for apps built for Android 12L or older, so the app declares that. If the phone still refuses, a tap opens the Bluetooth page.
- **Nothing connected:** the tile shows the Bluetooth sign. Until version 1.7 it showed earbuds then too, and the smallest tile has no text to tell the two apart. With something connected and no picture chosen, it shows the same shape as the widget, so a speaker looks like a speaker.
- **Battery:** the tile shows the one level that Android has for the pair. The widget [asks the earbuds](#separate-battery-levels) for more.

## Getting the picture

1. You tap **Get the picture from my phone**, or the notification for a new pair.
2. Android asks whether Bud Icons may share or record the screen. It asks every time, and no app can answer for you.
3. The app opens Device details and waits until both buds are drawn and the page stands still. It saves the cut-outs of the buds, and of the case if the page shows it, ends the share and closes the page. That takes a few seconds, and after 20 seconds it gives up.

- **What it sees:** the whole screen for those few seconds, kept in memory only. Just the pictures of the buds and the case are saved. The app has no internet permission.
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

- **Cells:** left bud, right bud, case and equalizer. The slice behind an icon is its battery, from the top clockwise.
- **Faded icon with a slice:** the part didn't tell its level in the last answer, so this is the last one it told, up to a day old. The case is silent while it's closed.
- **Only outlines, with nothing behind them:** nothing is connected. The old levels are gone then. The app draws the outline from the picture or the drawing itself, so it fits any pair and looks the same for dark and white earbuds.
- **One icon for both buds:** the separate levels can't be had, so the slice is the one level that Android has for the pair. The widget never shows a level that nobody told.
- **Headphones, speakers and cars:** one icon with one slice, or no slice when the device tells no level. Bluetooth says which device is a speaker, but not whether something you wear is headphones or earbuds. There the app goes by the name, such as "Headphones", and otherwise draws earbuds. Choose the shape in the app once if it's wrong.
- **When it updates:** Android wakes it when earbuds connect, disconnect or report their battery, after a restart, and when you change something in the app. While earbuds are connected it also asks them about every 15 minutes.
- **Sizes:** two by two cells is the size it was drawn for. Long ones put everything in a row, small ones leave out the equalizer, and the smallest shows one icon with the lower of the two buds' levels.
- **Colours:** light or dark, as the phone is.
- **The three dots:** switch the equalizer. Filled is on, hollow is off. On a flat curve they open it instead, because switching that on changes nothing.

### With pictures

**Earbuds, with pictures** is a second widget with the same cells, levels and sizes.

- **The pictures** are the ones the app got from your phone or a screenshot. None come with the app.
- **The case** is kept since version 1.9. For a pair from an earlier version, the widget takes the old picture of both buds apart and draws the case until you get the picture again.
- **No picture:** a pair with a chosen shape shows the drawings. A picture that can't be taken apart into two buds stays whole, with the lower of their levels.
- **The disc:** behind a picture there is always a whole disc, with the battery slice in a stronger tone, because dark earbuds would vanish on a dark card.

### Separate battery levels

Android keeps separate levels for system apps only, so Bud Icons asks the earbuds. It needs no more than the Nearby devices permission, only reads, and closes the connection right after the answer, usually within a second or two.

1. **OPPO, OnePlus and realme:** the earbuds list a Bluetooth service for their own app, `0000079a-d102-11e1-9b23-00025b00a5a5`. Bud Icons greets it and sends the battery question, `0x0106`. The answer holds a level for each part.
2. **Google Fast Pair:** earbuds with its [message stream](https://developers.google.com/nearby/fast-pair/specifications/extensions/messagestream) tell their levels as soon as something connects. Bud Icons uses this when the first way isn't there or gives no answer.

With no answer it tries again after 15 seconds, one minute and five minutes, and then every 15 minutes. The usual reason is that another app holds the earbuds, such as HeyMelody.

## Wired headphones

A tile and a widget. Both light up while something is plugged in.

- **The tile** lights up while something is plugged in, by the round plug or by USB-C. Android wakes it each time Quick Settings opens and tells it about the plug while they are open, so it's always right when you see it. A tap does nothing, and holding it opens the sound settings.
- **USB-C:** a headset says that it is one. Many adapters only say that they are a USB sound device, so that counts too. An adapter can look plugged in with no headphones in it, and so does a USB speaker.
- **The widget** fades while nothing is plugged in. Android tells only running apps about the plug, so the app keeps a small service running while a wired widget is on the home screen. It sleeps until Android calls it and has no timer.
- **Its notification:** Android demands one for such a service. Hold it to switch it off, which hides it and leaves the widget working. **Stop watching** in it, or **Widget follows the plug** in the app, ends the service, and the widget then always looks the same.
- **After a restart** it starts again by itself. If the phone ends it, it comes back the next time the app opens or a Bluetooth device connects.
- **Its circles** are only decoration, because wired headphones have no battery to show.
- **Sizes:** square ones show the whole cable, long ones put it in one row, and the smallest shows the tile's icon.

## Rooted phones

The same app is also an LSPosed module that is meant to put your icon into the phone's own Bluetooth tile and the media output chip. It hasn't been tried on a rooted Phone (3). Don't unlock a phone just for this: that wipes it, and banking apps may stop working.

1. Install the app and allow Nearby devices.
2. In LSPosed, turn on **Bud Icons** and tick System UI and Settings.
3. Restart, then open Quick Settings once with the earbuds connected.
4. Open Bud Icons. The last line should say **Linked**.

If the icon doesn't change, look for `BudIcons` in the LSPosed log. It says which parts of System UI were found.

## What was tested

- **On a Phone (3):** **Get the picture from my phone**, the tile's Bluetooth switch, its Bluetooth sign when nothing is connected, the battery reading, the separate levels for left, right and case, the case's picture, the equalizer, its coming on by itself when the earbuds connect, the **EQ** button of the widget before 1.6, the picture widget changing when the earbuds connect, and the wired tile and widget lighting up when something is plugged in were tried and work.
- **On emulators with Android 13 and 16, with a stand-in for Bluetooth:** the equalizer popup, its switch, reset and **Turn off**, one curve per device, and stopping by itself. The widget's sizes, its button, a battery change and a restart worked on both. Dark mode, resizing on a home screen and the update from 1.3 were tried on Android 13. The recorded sound matched the drawn curve within 0.3 dB on Android 13. On Android 16 only the total level could be measured, and it matched.
- **On a computer, against Android 17's graphics code, for version 1.2:** 45 checks of cutting the buds out of a real screenshot, the icons, and what a tap and a hold do.
- **For version 1.5, on emulators with a stand-in for the earbuds and for their page:** getting the picture worked from start to end on Android 13 and 16. On Android 13 so did the offer for a new pair, a page without pictures, saying no, going back half way, and opening and closing the real Settings app. Emulators are slow, so the 20-second limit was made longer there.
- **For versions 1.6 and 1.7, on an Android 13 emulator with stand-in earbuds that speak real Bluetooth to it:** both ways of getting separate levels, new levels arriving by themselves, a silent case, no answer and the recovery from it, disconnecting, dark mode, the three dots, the update from 1.5 with its widget in place, a restart of the phone, and the icons of a speaker and of headphones. On Android 16 only the drawing of nine sizes in both modes was tried, because Bluetooth didn't start in that emulator. The stand-in was made with [Bumble](https://github.com/google/bumble).
- **For version 1.8, on emulators:** on Android 13 the wired tile followed the plug at once for the round plug and USB-C, and the Earbuds tile changed between the Bluetooth sign and earbuds as a stand-in pair came and went. The wired widget was drawn at nine sizes in light and dark. On Android 16 the smallest tile size was looked at with something plugged in and without, and with Bluetooth on, off and in use. Bluetooth itself was imitated there.
- **For version 1.9, on an Android 13 emulator:** the wired widget followed the plug with the app closed, with its notification hidden, after an update, and after being placed from the home screen's own list, and it came back after a restart. With the switch off it stayed still. Getting the pictures ran from start to end with a stand-in for the Device details page, and the picture widget showed both buds and the case with their levels, faded when they disconnected, and took an old picture of both buds apart. On an Android 16 emulator, placing the wired widget and plugging in and out worked the same way.
- **For version 1.9.1, on an Android 13 emulator with stand-in earbuds:** both earbuds widgets changed to outlines when the earbuds left and when Bluetooth was switched off, and back when they returned, each time with the app closed.
- **Not confirmed on a real phone:** the offer to get the picture of a new pair, how closely the sound follows the drawn curve, particular music players, battery use, and the rooted part.

## Build

`build.sh` lists what it needs. The Android tools come from Google.
