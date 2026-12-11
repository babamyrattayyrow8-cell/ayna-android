# Aýna for Android

A small native Android starter app with a Turkmen chat screen. It can tell the
current time, open the system alarm screen with a requested time, open a phone
number in the dialer for the user to confirm, and request on-device speech
recognition and text-to-speech.

Voice features do not request internet access. Offline Turkmen speech works
only if the phone's speech services have a Turkmen offline recognition or voice
model installed. The app reports when a local Turkmen text-to-speech voice is
missing; recognition may likewise fail if the device has no Turkmen offline
model.

If RHVoice is installed and includes a Turkmen voice, the app automatically
detects an RHVoice text-to-speech engine and prefers it when both RHVoice and
another Turkmen voice are available. RHVoice still needs the Turkmen voice and
language files installed from within RHVoice.

## Build

Open this directory in Android Studio and sync the Gradle project. Build and
install the `app` configuration on an Android device (Android 8.0 or newer).

## Current limits

This app uses Android system permissions and dialogs for contacts, calls, SMS,
alarms, microphone access, camera access, brightness, and notifications.
Android restrictions prevent an app from freely locking the screen or reading
every notification without an additional user-enabled service/permission.
Calls use the Android dialer and require confirmation. The Turkmen speech
experience depends on the RHVoice voice or another Turkmen speech model installed
on the device.
