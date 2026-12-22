<div align="center">

# Pagewell

**A reader that treats a book like a book.**

An open-source Android reader for textbooks and ebooks — with a physics-based page curl, a converter
that reflows fixed-layout PDFs on your phone, and a reading atmosphere you set once and keep.

Built foldable-first: one page folded, a two-page spread unfolded.

[![Platform](https://img.shields.io/badge/platform-Android%2010%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](#)
[![Language](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](#)
[![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square)](#)
[![License](https://img.shields.io/badge/license-MIT-blue?style=flat-square)](LICENSE)
[![No trackers](https://img.shields.io/badge/trackers-none-success?style=flat-square)](#privacy)

<img src="docs/screenshots/dynamic-flow-before-after.webp" width="92%" alt="The same two pages of a textbook, as a PDF and reflowed by Fit text to screen" />

<br><br>

<img src="docs/screenshots/library.webp" width="30%" alt="The library" />
<img src="docs/screenshots/reading.webp" width="30%" alt="A page turning in a two-page spread" />
<img src="docs/screenshots/atmosphere.webp" width="30%" alt="Choosing a reading atmosphere" />

</div>

---

## Why another reader

Most readers treat a PDF as a picture of a page and an EPUB as a web page. Pagewell does neither.
It knows the difference between **a page you look at** and **text you read**, and it will turn the
first into the second — on the phone, with nothing leaving it.

| | |
|---|---|
| 📖 **Pages that turn** | A real 3D curl, two at a time unfolded. Slide and scroll are there if you prefer. |
| 🔄 **Fit text to screen** | A textbook PDF whose type is too small reflows to fit your screen. Figures, tables, equations, footnotes and page numbers all survive. The original stays exactly as it is. |
| 🎚️ **Flick through it** | Drag the book on the bottom bar to flick pages, with chapters and your bookmarks marked along the edge. Hold it to set a return point and come straight back. |
| ✍️ **Mark it up** | Nine highlight colours, notes, bookmarks, and **voice notes** — say what you were thinking instead of typing it. |
| 🔊 **Read aloud** | Reads aloud with your phone's own voices (Google's where installed, online or offline), highlights the sentence and the word being said, and turns the pages as it goes. Nothing to download. |
| 📚 **Words, search and languages** | In-book phrase search across PDF and Fit text to screen views, a bundled English dictionary (Wiktionary + WordNet 3.1 + Wikipedia), and on-device translation. |
| 🌧️ **Reading Atmosphere** | Page and sound together: rain, a fire, a quiet café, a file of your own, or any stream address. |
| 🎯 **A reading habit** | Goals by day, week or month, with the days that count and when to be reminded. |
| 🎨 **Yours** | Four themes including true black, seven reading fonts or the book's own, page colours, margins, turn styles and sounds. |

---

## See it

<div align="center">

| Fit text to screen | Marking up | Voice note |
|:---:|:---:|:---:|
| <img src="docs/screenshots/flow.webp" width="250" alt="Fit text to screen settings" /> | <img src="docs/screenshots/marking.webp" width="250" alt="The highlight menu" /> | <img src="docs/screenshots/voice.webp" width="250" alt="Recording a voice note" /> |
| A PDF reflowed on your phone, the original kept | Nine colours, notes, share, copy | A spoken note, kept with the passage |

| Page slider | Dictionary | Reading goal |
|:---:|:---:|:---:|
| <img src="docs/screenshots/riffle.webp" width="250" alt="The riffle scrubber" /> | <img src="docs/screenshots/words.webp" width="250" alt="Looking a word up" /> | <img src="docs/screenshots/goal.webp" width="250" alt="Setting a reading goal" /> |
| Flick through with chapters marked | Wiktionary, entirely offline | A day, a week or a month |

</div>

---

## Privacy

Pagewell has **no accounts, no analytics and no trackers.** Your library never leaves the phone.

Three things reach the network, each off or on demand, and none of them identifies you:

| What | When | What is sent |
|---|---|---|
| Book details | Only if you turn on "Look up book details online" | An ISBN, or a title and author |
| Translation models | The first time you translate into a language | Which language model to download (~30 MB), by Google ML Kit |
| Updates & stream audio | When you check for updates, or play a stream address you typed | A request to the releases page, or to the address you gave |

Everything else — reading, reflowing a PDF, the dictionary, highlights, voice notes — happens on the
device. The dictionary is bundled; conversion runs on your phone, not a server.

---

## Install

Pagewell is distributed on **GitHub Releases**, not the Play Store.

1. Download the `.apk` from [Releases](https://github.com/anshuly315/My-Reader/releases).
2. Open it; Android will ask before installing.

Once installed, **Settings → Updates** checks for newer builds and can fetch them for you. Android
still asks before it installs anything — no app can install silently, and Pagewell does not try to.

**Requires Android 10 (API 29) or newer.**

---

## Build it yourself

Prerequisites: JDK 21, Android SDK (API 37), and a Python 3 on `PATH` (the build embeds yt-dlp).

```bash
git clone https://github.com/anshuly315/My-Reader.git && cd My-Reader/android
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

```bash
./gradlew testDebugUnitTest                 # JVM and Robolectric tests
./gradlew spotlessCheck detekt lintDebug    # formatting, static analysis, Android lint
```

---

## How it is put together

| Path | What |
|---|---|
| `android/app` | The single activity, navigation and app shell |
| `android/core/reflow`, `core/epub` | The EPUB pagination engine and parser (ADR-0019, ADR-0020) |
| `android/core/pdf` | PDFium through our own JNI bridge (ADR-0010) |
| `android/core/voice` | Speech text for the narrator, pack downloads, and OCR's bridge to ONNX Runtime (ADR-0059) |
| `android/core/conversion` | PDF → EPUB, a plain JVM module that runs on the phone (ADR-0044) |
| `android/core/extract` | yt-dlp on an embedded Python, for stream audio (ADR-0048) |
| `android/core/designsystem` | Every token, effect, component and glyph |
| `android/feature/reader`, `feature/library` | The reader (curl, riffle, annotations) and the library |
| `docs/adr` | Every decision, with its alternatives and consequences |
| `docs/conversion-spec.md` | The converter's output contract |

Kotlin 2.4, Jetpack Compose with Material 3, Hilt, Room, single activity, MVVM. No GPL code
anywhere, because everything ships inside the app ([licence matrix](docs/licenses.md)).

---

## Contributing

Issues and pull requests are welcome — [CONTRIBUTING.md](CONTRIBUTING.md) has the build, the checks CI will run,
and how decisions get recorded. Security reports go [here](SECURITY.md) instead, privately.

A good place to start reading is [`docs/adr/`](docs/adr): every significant decision, with the alternatives that
lost and the consequences accepted.

## Licence

Pagewell is based on [FlowFolio](https://github.com/mgmourad/FlowFolio) by The FlowFolio Authors, used and changed
under the [MIT licence](LICENSE). PDFium, Fraunces, Instrument Sans, JetBrains Mono, yt-dlp and the bundled Wiktionary
data keep their own licences — all of them permissive, all listed in
[docs/licenses.md](docs/licenses.md).
