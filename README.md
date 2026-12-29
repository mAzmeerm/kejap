<div align="center">

<img src=".github/icon.svg" width="88" alt="">

# Kejap

**Write the idea before it's gone. Sort it later.**

A private notes, to-do and meeting app for Android. No account, no internet, in Malay and English.

`v0.9`

<img src=".github/screens.png" alt="Three Kejap screens with sample data: today's to-dos with one of three done, an idea being written with Today, Tomorrow and Date buttons below it, and a whiteboard sketch of a shelf">

<sub>Sample data, not my real notes.</sub>

</div>

## Why it exists

Ideas come in the shower or on a walk, and they are gone by the time I unlock my phone and open the right app. So Kejap puts a card on the lock screen. Tap it and write, without a PIN.

*Kejap* is Malay for "a moment", and also for a blink. That is why the bulb is winking.

## Capture first, sort later

```
  write or speak        →  saved on every letter
  Today, Tomorrow, Date →  a to-do
  Save as note          →  a note
  nothing at all        →  waits in Unsorted
```

There is no save button to forget. Leave the page, close the app or run out of battery, and the idea is still there when you come back.

## What you can do

| | |
|---|---|
| 💡 **Write from the lock screen** | One card, one tap, or speak instead. From there, the bottom bar takes you to your to-dos, notes and meetings, which stay hidden until you unlock. If you let today's to-dos show, the bulb sleeps, winks or smiles with them. There is a widget and a Quick Settings tile too. |
| ✅ **Keep a small to-do list** | Today, Tomorrow, Later. What you miss moves to today, with no red and no overdue count. |
| 🔁 **Repeat the boring stuff** | Every Tuesday, or every 31st. Miss three weeks and it is still one to-do, not three. |
| 🎨 **Draw it instead** | A whiteboard you can move and zoom, saved with your notes. |
| 🎙️ **Record a meeting** | It keeps recording with the screen off, then writes a transcript on the phone. Tap a line to hear it, or turn it into a to-do. |
| 🔎 **Find it again** | One search across notes, to-dos and meetings. |
| ✍️ **Pick your handwriting** | Five fonts for the writing page. |

## Your data stays yours

Kejap does not ask Android for internet permission, so it cannot send your data anywhere itself. That has two consequences:

- **Uninstalling the app or losing the phone deletes everything.** Make a backup under *Settings* and keep it outside the phone.
- **The backup file is not encrypted.** Keep it somewhere private.

## Still being tested

- **Transcripts make mistakes.** About 15% of words were wrong on clear public audio, and it cannot be relied on in a moving car. The audio is always kept so you can check.
- **Long recordings.** Six minutes with the screen off works on my Xiaomi. An hour is not proven yet.

<details>
<summary><b>For developers</b></summary>

<br>

Needs JDK 17 or newer and the Android SDK. Run these inside `wap/`:

```
./gradlew testDebugUnitTest   # dates, repeats, backup, drawing and audio checks
./gradlew assembleDebug
```

Kotlin, Jetpack Compose and Room, for Android 10 and up. Transcripts use sherpa-onnx with Tiny-Malaysian-STT v6; most of the model ships as `wap/kejap-transcript.zip`, added once from the Meeting page. The app was first called Wap, so the folder and the app id still say `wap`.

| File in `wap/app/src/main/java/dev/wap/` | Holds |
|---|---|
| `Data.kt` | The database, and one queue for every write |
| `Tarikh.kt` | All the date and repeat rules |
| `Skrin.kt` | Capture, To-do and Notes |
| `SkrinPapan.kt`, `Lukis.kt` | The whiteboard, and the maths behind it |
| `Kad.kt` | The lock screen card |
| `Rakam.kt` | Recording with the screen off |
| `Backup.kt` | Backup and restore |

The design notes, in Malay, are in [`docs/wap-design.md`](docs/wap-design.md).

</details>

<details>
<summary><b>What changed in each version</b></summary>

<br>

**0.9** The Capture page you open from the notification now has the bottom bar, so you can go straight to your to-dos.

**0.8** The bulb moves into the app: it keeps empty pages company, shows how much of today is done, and winks when you tick something. Icons replace the underlined links.

**0.7** A new lock screen card: the bulb has three faces that follow today's to-dos, with Write and Speak buttons.

**0.6** An unfinished idea stays on the Capture page until you sort it. Whiteboards. Smaller writing, with five fonts to choose from.

**0.5** The first version in this repository: lock screen card, to-dos, notes, repeats, meetings, transcripts and backup.

</details>

<div align="center">

Made by [mAzmeerm](https://github.com/mAzmeerm), who kept forgetting ideas on the way to the phone.

</div>
