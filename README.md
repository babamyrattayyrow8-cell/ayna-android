# Aýna for Android

The Android app is implemented in Python with Kivy (`main.py`) and packaged
with Buildozer. The refreshed interface uses a dark violet theme, rounded
message cards, quick-command buttons, and a dedicated voice status area. It
handles Turkmen text commands locally, and offers on-device speech recognition
when Android provides an offline model.

Voice features do not request internet access. Offline Turkmen speech works
only if the phone's speech services have a Turkmen offline recognition or voice
model installed. The app reports when a local Turkmen text-to-speech voice is
missing; recognition may likewise fail if the device has no Turkmen offline
model.

Speech output uses Android's selected text-to-speech engine. To use RHVoice,
install its Turkmen voice and choose RHVoice in Android's text-to-speech
settings. Offline speech recognition needs a separate on-device Turkmen model.

## Build

On a Linux computer with Buildozer and Android build tools installed, run
`buildozer android debug`. The APK is created under `bin/`. To test the
platform-independent command parser, run `python3 -m unittest discover -s
tests`.

## Supported commands

The app can tell the time, open the alarm clock, search contacts, open a call
in the dialer for confirmation, open an SMS draft for confirmation, launch Mi
Video/Mi Music/camera/gallery, send next/previous media keys, report battery
and network state, adjust screen brightness after special permission, and
listen through Android's on-device speech recognizer. SMS is never sent
automatically. It does not request internet access.

Mi Video and media controls work only if the corresponding phone app responds
to Android launch intents and media keys. Contact, microphone, and brightness
features require the relevant Android permission. It does not read all
notifications or lock the screen.
