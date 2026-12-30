# Robin reading app

Read faster and remember more, on a phone, a computer or in a Meta Quest headset.

- **Add your own reading:** PDF, EPUB, text files, or pasted text (Markdown symbols from AI replies are removed).
- **Four ways to read:** page, a moving highlighter, one word at a time, and skim.
- **Bionic text** at three strengths, with a test that compares it with plain text for you.
- **Word help:** press and hold any word for its meaning, save it, and review it on a spaced schedule. Hard words are underlined. The dictionary works offline.
- **A quiz after each section.** Your pace rises only when your answers stay right.
- **Stats:** time, speed, understanding, best speed range, mode and time of day, with a copy-to-spreadsheet button.
- **In the headset:** a floating reading screen, three places to sit, passthrough reading, and a measure of how still your head stays.
- **Works offline** after the first visit. Everything is stored on your own device.

## Put it online

In this repository: **Settings > Pages > Deploy from a branch > main > / (root) > Save.**

## Headset controls

| Control | What it does |
|---|---|
| Trigger or pinch | Press what you point at |
| A or X | Start and pause |
| B or Y | Recenter the screen |
| Stick left / right | Repeat or skip a sentence, or turn the page |
| Stick up / down | Pace up or down by 10 |

## Android floating button

`android/` is a small Android app (Android 8 or newer). A button floats over your other apps. Tap it and the text on your screen opens in the reader, with pacing and bionic text. It also adds "Read in Robin" to the text selection and share menus.

It reads the screen only when tapped, skips password and typing boxes, saves none of the text, and has no internet permission. Build it with `android/build.sh`. Keep the signing key safe: an update must be signed with the same key.

## Files

- `index.html`: the app, the library, scoring and the shared reading engine
- `vr.js`: the headset view
- `sw.js`: offline support
- `vendor/`: three.js, pdf.js and JSZip, with their licenses
- `vendor/words.json`: meanings from [WordNet 3.1](https://wordnet.princeton.edu/) (Princeton University). How common each word is comes from [wordfreq](https://github.com/rspeer/wordfreq) (data under CC BY-SA 4.0). Rebuild it with `tools/build_words.py`

To run it on a computer: `python3 -m http.server`, then open `http://localhost:8000`.
