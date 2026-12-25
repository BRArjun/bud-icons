# Which equalizer to build on

Checked on December 25, 2026. Star counts, licences and dates come from each project's GitHub page and repository on that day. "Read in the code" means the project's or Android's source, not a claim from its description.

## The choice

**Bud Icons uses the equalizer engine that is already in Android, called `DynamicsProcessing`.** It adds only the graph, the setting for each device and the switching.

The best-proven open source equalizers aren't engines of their own. Equalizer314 is a screen around `DynamicsProcessing`, and its author says that Wavelet and Poweramp Equalizer use the same one. So using that engine directly gives the tested part without taking over anybody's app.

- **Licence:** nothing is copied from another project, so the app stays yours to license as you like. The engine is part of the phone.
- **Size and permissions:** the app grows by about 20 KB and still has no internet permission. The two new permissions, changing audio settings and running a foreground service, are granted without a question.

## What was compared

| Project | Stars | Last change | Licence | How it changes the sound | Why not |
|---|---|---|---|---|---|
| [RootlessJamesDSP](https://github.com/timschneeb/RootlessJamesDSP) | 1,792 | Dec 4, 2026 | GPL-3.0 | Captures the sound of other apps, processes it and plays it again | Its own page lists Spotify, Chrome and SoundCloud as not working. It asks for screen-capture consent and adds delay |
| [Equalizer314](https://github.com/bearinmindcat/Equalizer314) | 624 | Dec 4, 2026 | GPL-3.0 | `DynamicsProcessing` on all sound | The closest match, but GPL, and a whole Kotlin app rather than a part to plug in. Calls itself beta |
| [AndroidEqualizer](https://github.com/bullheadandplato/AndroidEqualizer) | 253 | Sep 7, 2021, archived | Apache-2.0 | Android's older `Equalizer` for one player | Abandoned, and made for the sound of the app it sits in. The older engine also turns everything down after a small boost, as [a Phone (2) owner measured](https://github.com/GrakovNe/lissen-android/issues/486) |
| [allEQ](https://github.com/omixin/allEQ) | 96 | Oct 27, 2026 | GPL-3.0 | Android's effects on all sound | Needs the Shizuku app started again after each restart |
| [Eigentone](https://github.com/Dragjon/eigentone) | 24 | Dec 24, 2026 | GPL-3.0 | `DynamicsProcessing` on all sound | GPL. Its notes on Android's limits are the best of the group |
| [Paraband](https://github.com/dylenq/paraband) | 4 | Dec 24, 2026 | GPL-3.0 | `DynamicsProcessing` on each player | GPL and very new |
| [SonicLibre](https://github.com/samlin0925/soniclibre) | 2 | Dec 14, 2026 | GPL-3.0 | `DynamicsProcessing` | GPL and very new |
| [MassiveEQ](https://github.com/massiveadam/massiveeq) | 6 | Dec 12, 2026 | MIT | Reroutes all sound through its own engine | The most exact, but needs Shizuku or ADB, and its own estimate is 100 to 600 ms of extra delay |
| [Power EQ](https://github.com/nutthawutkongsopa/power-eq-android) | 2 | Dec 18, 2026 | Apache-2.0 | `DynamicsProcessing` | Its notes say its formulas and presets were read out of the decompiled Poweramp Equalizer. That is a risk to publish on, whatever its licence says |
| [Raptor](https://github.com/huayodogo19-web/raptor-spatial-audio), [OpenEqualizer](https://github.com/nachojd/OpenEqualizer) | 2, 1 | Dec 2026 | MIT | `DynamicsProcessing` on all sound | Free to reuse, but weeks old and hardly used, so not "well tested" |
| [EQ Sweep core](https://github.com/Chronosauros/eq-sweep) | 8 | Nov 12, 2026 | Apache-2.0 | Only the maths for filters | The engine here needs no filter maths |

**About the GPL:** if any of that code went into Bud Icons, the whole app would have to be published under GPL-3.0, source included. That's a fair choice for an open project, but nothing here needs it.

No reusable graph view was worth borrowing. The only separate one found is in AndroidEqualizer, and it needs Android libraries that Bud Icons does without.

## What works without root

**Read in Android 16's source** (LineageOS's copy; Nothing's changed version wasn't available):

- An app may put an effect on the phone's shared output, called session 0, with an ordinary permission. This is the route that Bud Icons takes. Android calls it deprecated, but it is still there and still what most of these apps use.
- It reaches players whether or not they know about equalizers, as long as their sound goes through the usual music output. Games and apps that use a low-delay output are missed.
- While an effect like this is on, Android doesn't hand compressed music to the audio chip. The main processor decodes it instead.

| Question | Answer |
|---|---|
| Spotify, YouTube, YouTube Music | Should be reached, because they play through the usual output. Not confirmed on a Phone (3) |
| Nothing's own EQ | That one is inside Nothing's own earbuds, set from Nothing X. It doesn't touch your OPPO buds |
| The OPPO buds' own EQ | It runs in the buds, so it adds to this one. Set it to Original Sound or flat in HeyMelody |
| Another equalizer app | Only one can be in charge of the shared output. Bud Icons says so when it loses |
| Delay | About 42 ms more. Not noticeable with music, possibly slightly in games |
| Battery | Not measured on a phone. The engine itself took about 0.5% of one processor core on a computer. Nothing runs when no device with an equalizer is connected |
| Phone calls | Not changed |
| ADB, Shizuku or root | Not needed |

**One warning sign:** [a Phone (2) owner reported](https://support.symfonium.app/t/dsp-on-nothing-phone-2-not-working/4808) that Wavelet and a player's own equalizer did nothing with an aptX headset and worked again over SBC. OPPO lists only AAC and SBC for the Enco Buds3 Pro, so this may not apply, but it's the first thing to suspect if you hear no change.

If the phone refuses the shared output, the sheet has **Try players only**. That reaches players that announce themselves to equalizers, which many music apps do. Others never do, and those stay unchanged.
