# Arc (Voice Assistant)

Arc is a hands-free Android voice assistant built with Kotlin and Jetpack Compose.
It listens to your voice, runs phone commands, and answers questions with the Google Gemini API.

## Features

- Push-to-talk and hands-free mode share one assistant and one chat history.
- Voice input with Android `SpeechRecognizer` and spoken replies with Text-to-Speech.
- Wake word "Hey Arc" (default). Works on-device; Porcupine is optional.
- English, Hindi, and Hinglish commands.
- AI answers from Gemini, streamed live.
- Phone commands: open apps (Spotify, YouTube Music, YouTube, Instagram, WhatsApp, Chrome, Gmail, Maps, Camera), music search, calls (dialer), SMS, alarms, timers, reminders, flashlight, volume, brightness, Do Not Disturb, navigation, YouTube search.
- Futuristic dark home screen with an animated AI orb and clean conversation view.
- Floating circular orb with an expandable panel, typed input, Yes/No quick replies, and auto-minimize.
- Setup Check screen lists all permissions and accesses with fix and test buttons.
- Settings: encrypted Gemini key, optional PIN lock, wake word name, preferred name, language, personality, voice speed and volume, preferred music app, favourite music, history, and "Delete All My Data".
- Dark violet theme. TalkBack labels. Strings ready for translation.

## Requirements

- Android Studio or Android SDK with platform 34
- JDK 17 or newer
- A Gemini API key (entered in the app Settings)
- Optional: Porcupine key and `assets/wake_word.ppn` for Porcupine wake word

## Setup

1. Create `local.properties` in the project root:

```ini
sdk.dir=C:/Users/you/AppData/Local/Android/Sdk
MODEL_NAME=gemini-3.5-flash-lite
PORCUPINE_ACCESS_KEY=your_picovoice_access_key_here
```

Use forward slashes in `sdk.dir`.

2. Open the app, go to **Settings**, and paste your **Gemini API key**. It is stored encrypted with the Android Keystore.

3. Set the wake word name in Settings (default `Arc`). Say "Hey Arc" or "Arc".

## Build

```shell
./gradlew assembleDebug
./gradlew assembleRelease
```

Release signing: create `keystore.properties` in the project root with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. Without it, the release APK is unsigned.

## Testing

```shell
./gradlew testDebugUnitTest
```

## Safety and Privacy

- Calls and messages always ask for spoken confirmation.
- Calls open the phone dialer. Arc never places a call on its own.
- Only the microphone is requested at first start. Other permissions are opt-in from Settings.
- The API key and chat history stay on the device, encrypted with the Android Keystore.
- See [PRIVACY.md](PRIVACY.md).

## Notes

- Use a physical device for testing. Emulator microphones are unreliable.
- App ID: `com.arch.assistant`. Version 2.0.0.
- Android 13 and newer need notification permission for reminders.
- Android 14 and newer limit background microphone services. If blocked after reboot, Arc shows a "Restart Arc" button.
