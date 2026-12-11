# Aýna for Android

The installable Android app is a native Kotlin app. The newer Python/Kivy
prototype (`main.py`) is included as source, but is not the APK currently
published. The app has a soft plum-and-rose interface, clear quick actions,
and a chat screen; commands are handled on the phone. Aýna uses a warm,
affectionate Turkmen companion tone while remaining transparent that it is a
digital assistant.

Voice features do not request internet access. Offline Turkmen speech works
only if the phone's speech services have a Turkmen offline recognition or voice
model installed. The app reports when a local Turkmen text-to-speech voice is
missing; recognition may likewise fail if the device has no Turkmen offline
model.

The app does not request the Android `INTERNET` permission. Local device
commands, basic arithmetic, and a small set of built-in Turkmen facts and
conversation replies work offline. It is not a bundled large language model:
it cannot answer arbitrary questions or retrieve current web information.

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
run, and download the **Ayna-Android-1.4** artifact. Extract the APK and open
it on the Android phone to install. Android may ask you to allow installation
from that browser or file manager. The artifact is retained for 30 days.

The workflow can also be started manually from the **Actions** tab. For the
Python prototype, a Linux computer with Buildozer and Android build tools can
run `buildozer android debug`; that APK is not the published build. Run
`python3 -m unittest discover -s tests` for its platform-independent command
parser checks.

## Supported commands

The app can tell the time, open the alarm clock, search contacts, open a call in
the dialer for confirmation, open an SMS draft for confirmation, launch
Mi Video/Mi Music/camera/gallery, send next/previous media keys, report battery
and network state, adjust screen brightness after special permission, and
listen through Android's on-device speech recognizer. It can write a short
Turkmen rhyme locally. SMS is not sent automatically; the user reviews and
sends it in the messaging app. The app does not request internet access.

Mi Video and media controls work only if the corresponding phone app responds
to Android launch intents and media keys. Contact, microphone, and brightness
features require the relevant Android permission. It does not read all
notifications or lock the screen.
