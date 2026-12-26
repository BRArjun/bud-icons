# Credits

Bud Icons is an independent project by [BRArjun](https://github.com/BRArjun), written with help from Claude, Anthropic's AI.

It isn't made, endorsed or supported by any company or person named here, and nobody listed here has a partnership with it or gave it special permission.

Bud Icons' own code is © 2026 BRArjun, under the [Apache License 2.0](LICENSE). That licence doesn't cover the other people's work, names or pictures below.

## Used in this repository

| What | By | Licence | How it's used |
|---|---|---|---|
| [Xposed API](https://github.com/rovo89/XposedBridge) | © 2013 rovo89, Tungstwenty | [Apache 2.0](LICENSE) | The files in `stubs/de` are shortened versions of its classes. They are needed to build the app and aren't inside it |
| [Android](https://source.android.com) | © The Android Open Source Project | [Apache 2.0](LICENSE) | The files in `stubs/android` are shortened versions of its classes, for building only. The equalizer engine is Android's own, already on the phone |

## Tools that build it

None of these is in this repository or inside the app.

- **aapt2, apksig and layoutlib** by Google and the Android Open Source Project, Apache 2.0
- **D8, part of R8,** by Google, BSD 3-Clause, with parts under other open licences
- **Android SDK platform** by Google, under the Android SDK licence
- **OpenJDK,** GPL 2.0 with Classpath Exception
- **[Bumble](https://github.com/google/bumble)** by Google, Apache 2.0, for the stand-in earbuds in tests only

## Works together with

- **[LSPosed](https://github.com/LSPosed/LSPosed),** GPL 3.0. Rooted phones need it for the optional module. It's a separate program and none of its code is here.

## Learned from

No code from these projects is in Bud Icons.

- **[Equalizer314](https://github.com/bearinmindcat/Equalizer314)** by bearinmindcat, GPL 3.0. Its readme shows that Android's built-in engine works for all sound.
- **[Eigentone](https://github.com/Dragjon/eigentone)** by Dragjon, GPL 3.0. Its notes explain limits of that engine.
- **[NothingTweaks](https://github.com/RevealedSoulEven/NothingTweaks)** by RevealedSoulEven, no licence stated, and **[Nothing2Something](https://github.com/Dr-Essence/Nothing2Something)** by Dr.Essence, CC BY-NC-SA 4.0. They helped to understand how Nothing OS builds its tiles, for the optional module.
- **[LineageOS](https://github.com/LineageOS)** and the Android Open Source Project, Apache 2.0. Their public source shows how Android behaves, including the ways an app can and can't get the earbuds' picture.
- **How earbuds tell their battery:** the documents of [QuickBuds](https://github.com/spizganed/QuickBuds) by spizganed, GPL 3.0, whose code wasn't opened; [melodyctl](https://github.com/chiragverma11/melodyctl) by Chirag Verma and [EncoFree4 Control](https://github.com/uninner/EncoFree4-Control) by its contributors, both MIT; [EncoBudsTray](https://github.com/bharathvsnair/EncoBudsTray) by bharathvsnair, Apache 2.0, which itself names Gadgetbridge, AGPL 3.0, as its source. Bud Icons took the facts, such as the service's number and the order of the bytes, and has its own code.
- **[Fast Pair specification](https://developers.google.com/nearby/fast-pair/specifications/extensions/deviceinformation)** by Google, which is public.
- **F. N. Fritsch, R. E. Carlson and J. Butland,** for the published maths behind the smooth line through the equalizer points.

## The widget

The idea of a widget came from [Widget of the Week: Nothing X](https://www.androidfaithful.com/widget-of-the-week-nothing-x/) by Ron Richards on Android Faithful, July 22, 2024. No picture, icon, text or code from the article or from Nothing X is in it.

The design since version 1.6 follows a picture that BRArjun supplied, by an unknown designer: a dark card with four cells and slices for the battery. Its icons and code were made for Bud Icons, and nothing was copied from the picture's file.

## Names and pictures

Nothing, Nothing OS, Phone (3) and Nothing X are names of Nothing Technology Limited. OPPO and Enco are names of OPPO. Android and Google are names of Google LLC. Bluetooth is a name of Bluetooth SIG, Inc. Other names belong to their owners too. They are used here only to say what the app works with.

The app contains no logos, fonts, sounds or product pictures of these companies, apart from the usual Bluetooth sign on its tile, which says that Bluetooth is on. Its shapes and its own icon were drawn for it. A picture you add stays on your phone, and it still belongs to whoever made it.

## Something missing or wrong?

Please [open an issue](https://github.com/BRArjun/bud-icons/issues).
