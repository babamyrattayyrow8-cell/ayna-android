# Aýna for Android

The installable Android app is a native Kotlin app. The newer Python/Kivy
prototype (`main.py`) is included as source, but is not the APK currently
published. The app has a soft plum-and-rose interface, clear quick actions,
and a chat screen; commands are handled on the phone. Aýna uses a warm,
affectionate Turkmen companion tone while remaining transparent that it is a
digital assistant.

Offline speech recognition does not send audio over the internet. It works
only if the phone's speech services have a Turkmen offline recognition or voice
model installed. The app reports when a local Turkmen text-to-speech voice is
missing; recognition may likewise fail if the device has no Turkmen offline
model.

Local device commands, basic arithmetic, a small set of built-in Turkmen facts,
conversation history, and notes work offline. Conversation history and notes
are stored in the app's private database on the phone and are not synced to a
cloud service. They are removed if the app is uninstalled. It is not a bundled
large language model and cannot answer arbitrary questions from local data.
When online, an unknown question is sent to Google Search after Aýna notifies
the user. The app also checks GitHub releases for updates.

The app accepts an optional **“Aýna”** wake word in text and in recognized
speech. A connected wired headset or a headset play/headset-button press opens
the microphone listener on supported Android devices. The listener always uses
the on-device recognition service and never sends audio to a network service.

Speech output uses Android's selected text-to-speech engine. To use RHVoice,
install its Turkmen voice and choose RHVoice in Android's text-to-speech
settings. Offline speech recognition needs a separate on-device Turkmen model.

## Build and download the Kotlin APK

Every push to `main` builds a debug APK with GitHub Actions. To download it,
open the repository's **Actions** tab, choose the latest **Build Android APK**
run, and download the **Ayna-Android** artifact. Extract the APK and open it on
the Android phone to install. Android may ask you to allow installation from
that browser or file manager. The artifact is retained for 30 days. Pushing a
`v*` tag also publishes the APK as a GitHub Release.

The workflow can also be started manually from the **Actions** tab. For the
Python prototype, a Linux computer with Buildozer and Android build tools can
run `buildozer android debug`; that APK is not the published build. Run
`python3 -m unittest discover -s tests` for its platform-independent command
parser checks.

Use **Bellik et ...** or **Ýatda sakla ...** to add a note, **Bellikler** to
show notes, and **Bellikleri arassala** to delete notes after confirmation.
When connected, unknown questions are sent to Google Search after a notice in
the chat. Aýna checks GitHub Releases for an update once per day and offers the
APK download; Android still requires the user to confirm installation.

## Supported commands

The app can tell the time, open the alarm clock, search contacts, open a call in
the dialer for confirmation, open an SMS draft for confirmation, launch
Mi Video/Mi Music/camera/gallery, send next/previous media keys, report battery
and network state, adjust screen brightness after special permission, and
listen through Android's on-device speech recognizer. It can write a short
Turkmen rhyme locally. SMS is not sent automatically; the user reviews and
sends it in the messaging app.

Mi Video and media controls work only if the corresponding phone app responds
to Android launch intents and media keys. Contact, microphone, and brightness
features require the relevant Android permission. It does not read all
notifications or lock the screen.
