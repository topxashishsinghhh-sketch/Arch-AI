# Arc (Voice Assistant)

An Android voice assistant app built with Kotlin and Jetpack Compose.
Arc listens to your voice, runs phone commands, and answers general questions with the Google Gemini API.

## Features

- **One shared assistant engine** for push-to-talk and hands-free mode. Both modes show the same chat list and keep the same memory.
- **Voice input** with Android `SpeechRecognizer` and a push-to-talk mic button.
- **Spoken replies** with Android Text-to-Speech. The assistant waits for speech to end before it listens again.
- **Audio focus**: music and videos duck while Arc speaks, then return to normal.
- **Hands-free mode** with a wake word in a foreground service. The default name is "Arc", so you say "Hey Arc" or just "Arc". The name is set in Settings. Without a Porcupine key and custom model, the wake word runs on the phone with the Android speech recognizer. With a key and `assets/wake_word.ppn`, Porcupine is used instead.
- **AI answers** from Gemini, streamed live. The answer text shows on screen as it arrives. The assistant remembers earlier questions after you close and reopen the app.
- **Battery-friendly wake word**: the wake listener pauses when the screen is off (on by default, can be changed in Settings). It also slows down retries after speech errors, and the notification shows the wake state in clear words.
- **Floating panel with typed input and quick replies**: tap the bubble to open the panel over other apps. Speak or type a message and tap Send. When Arc asks a yes/no question, tap **Yes** or **No** in the panel. Typed replies also work while Arc is speaking.
- **Clear AI errors** for an invalid key, rate limits, busy servers, timeouts, and no internet.
- **Phone commands** with spoken yes/no confirmation for calls and messages. Missing details trigger one follow-up question, for example the message text or which contact you meant.
- **Alarms, timers, reminders, and next-alarm reading**: "Remind me to call mom at 7 pm" sends a notification at that time.
- **Setup Check**: one screen lists microphone, notifications, overlay, contacts, battery, wake word, and the default assistant. Each row shows OK or Needs fix, with fix and test buttons.
- **Default assistant**: Set Arc as the phone's digital assistant in Setup Check. Then a long press on Home or the power button opens Arc. If hands-free mode is off and the mic is allowed, listening starts at once.
- **Settings**: Gemini API key (encrypted with the Android Keystore, with a Remove API Key button), optional Settings PIN lock, wake word name, wake word sensitivity, follow-up window, earcon, conversation history (encrypted), security and privacy notes, permissions, battery optimization, and "Delete All My Data".
- **Light and dark theme**, TalkBack labels, and strings ready for translation.
- **No API key in the APK.** You enter the Gemini key in Settings. It stays encrypted on the device.
- **Stays on after reboot**: hands-free mode and the floating window start again after a phone restart or an app update. If Android blocks the start, Arc shows a clear message with a **Restart Arc** button, and posts a notification.

## Phone Control Commands

- "Open WhatsApp / YouTube / Chrome" - Launch apps
- "Open example.com" or "Open website wikipedia.org" - Open a web page
- "Call John" or "Call 1234567890" - Asks for confirmation, then opens the dialer (needs contacts permission for names)
- "Send a message to John saying hello" - Asks for confirmation, then opens the SMS app with the message
- "Send a message to John" - Asks what the message should say, then confirms
- If several contacts match, Arc asks which one. You can say "the second one" or the full name.
- "Set an alarm for 7 AM" / "Set a timer for 10 minutes" - Set alarms and timers
- "Remind me to call mom at 7 pm" - Sends a reminder notification at that time
- "What is my next alarm?" - Reads the next alarm
- "Turn flashlight on/off" - Control flashlight
- "Open Wi-Fi/Bluetooth/Settings" - Open settings panels
- "Volume up/down/mute/unmute" - Adjust volume
- "Navigate to Central Park" - Open Google Maps navigation (no extra permission)
- "Play Arijit Singh songs on YouTube" - Open YouTube search results (no extra permission)
- "Set brightness to 50%" - Set screen brightness (needs "Modify system settings" for Arc; Arc explains and opens the settings page if it is off)
- "Turn on/off do not disturb" - Toggle Do Not Disturb (needs "Do Not Disturb access" for Arc; Arc explains and opens the settings page if it is off)
- "Read my notifications" - Read up to 5 recent notifications (needs "Notification access" for Arc; Arc explains and opens the settings page if it is off)
- "What time is it?" / "What's the date?" - Local time and date
- "Search for Android tutorials" - Open a browser search
- Say "stop", "cancel", or "never mind" to cancel a pending question.
- Barge-in: while Arc is speaking, say "stop" or "quiet" to stop the reply at once. Say "repeat that" to hear the reply again. This works in hands-free mode and in tap-to-talk mode, when the microphone permission is on.

## Setup

### Prerequisites

- Android Studio, or a standalone Android SDK with platform 34
- JDK 17 or newer
- A Gemini API key (entered in the app Settings screen)
- A Porcupine/Picovoice access key (for hands-free mode)

### Configuration

1. Create a `local.properties` file in the root of the project (same level as `build.gradle.kts`).
2. Add the SDK path, model name, and Porcupine key:
```ini
sdk.dir=C:/Users/you/AppData/Local/Android/Sdk
MODEL_NAME=gemini-3.5-flash-lite
PORCUPINE_ACCESS_KEY=your_picovoice_access_key_here
```
Use forward slashes in `sdk.dir`.
3. Open the app, go to **Settings**, and paste your **Gemini API key** there. The key is stored encrypted with the Android Keystore and is sent only to the Gemini API.

### Wake word name ("Hey Arc")

1. Open **Settings** and find **Wake word name**. The default is `Arc`.
2. Type any name you like and tap **Save Wake Word**. Then say "Hey Arc" or just "Arc".
3. This works without extra keys or accounts. It uses the Android speech recognizer, so it needs the microphone and a speech recognition service on the phone.

### Optional: Porcupine wake word

1. Go to [Picovoice Console](https://console.picovoice.ai/) and train a wake word, for example "Hey Arc", for Android.
2. Download the `.ppn` file and save it as `app/src/main/assets/wake_word.ppn`.
3. Add `PORCUPINE_ACCESS_KEY` to `local.properties` and rebuild. The app then uses Porcupine with your model.

### Optional: release signing

Create `keystore.properties` in the project root:
```ini
storeFile=path/to/arch-release.jks
storePassword=your_store_password
keyAlias=arch
keyPassword=your_key_password
```
`./gradlew assembleRelease` then signs the release APK. Without this file, the release APK is unsigned but still builds. The release build does not shrink code or resources, so the APK is full size and keeps all features.

### Getting a Porcupine Access Key

1. Go to [Picovoice Console](https://console.picovoice.ai/).
2. Create an account and get a free access key.
3. Add it to `local.properties` as `PORCUPINE_ACCESS_KEY`.

## Architecture

- **AssistantEngine**: One shared assistant for the whole app. It owns speech-to-text, text-to-speech, the command router, the Gemini client, the chat list, and both push-to-talk and hands-free flows. The service and the ViewModel both use it.
- **OnboardingActivity**: Launcher. Shows the privacy notice once, then opens MainActivity.
- **MainActivity**: Compose UI with chat screen, settings screen, and the Setup Check screen (`SetupCheckScreen.kt`). Uses light and dark color schemes, string resources, and TalkBack labels.
- **VoiceViewModel**: Thin bridge between the UI and `AssistantEngine`.
- **AssistantService**: Foreground service for hands-free mode. It keeps the microphone alive and shows the engine status in the notification.
- **BootReceiver**: Starts hands-free mode and the floating window again after a reboot or app update. If the system blocks it, it sets a service issue and posts a notification.
- **AssistantRepository**: Shared settings (saved in SharedPreferences), AI memory, and service state.
- **SecureKeyStore**: Encrypts the Gemini API key with the Android Keystore.
- **ChatCrypto**: Encrypts chat history and recent AI turns with AES-GCM and a key in the Android Keystore. Old plain-text rows are encrypted the next time they load.
- **HistoryStore**: Saves chat messages in the local Room database when history is enabled. Only ciphertext is written to the database.
- **PinHasher**: Hashes the optional Settings PIN with PBKDF2 and a random salt. The PIN itself is not stored.
- **CommandRouter**: Routes commands to handlers. It can ask for guidance with `NeedsInput` and for approval with `NeedsConfirmation`.
- **SpeechWakeWordDetector**: On-device wake word detection for the name in Settings, for example "Arc".
- **WakeWordMatcher**: Matches spoken phrases like "Hey Arc" or "Arc" as whole words.
- **PorcupineWakeWordDetector**: Optional wake word detection with a Porcupine key and `assets/wake_word.ppn`.
- **ArcVoiceInteractionService** and **ArcVoiceInteractionSessionService**: Register Arc as the phone's digital assistant. The session opens MainActivity with the assistant action. **ArcRecognitionService** is a small required placeholder.
- **AudioFocusManager**: Ducks other audio while Arc speaks.
- **SpeechToText**: Wraps Android SpeechRecognizer with a Flow API.
- **AiClient**: Calls the Gemini streaming API, retries once on failure, maps errors to spoken messages, and saves memory turns.
- **TextToSpeechManager**: Wraps Android TextToSpeech, waits for speech to finish, and manages audio focus.

## Hands-Free Mode

1. Grant microphone, notification, and overlay ("Display over other apps") permissions.
2. Enable "Hands-free mode" in Settings. The app also starts the floating window when overlay permission is granted.
3. Allow Arc to ignore battery optimization. The first-run setup and the Setup Check screen both ask for this. It helps hands-free mode and the floating window stay alive.
4. Keep the screen on to use the wake phrase. By default, the wake listener pauses when the screen is off to save battery. You can turn this off in Settings. Say the wake phrase, for example "Hey Arc" or "Arc". The floating panel opens over the current app and listening starts right away. You do not need to tap the bubble.
5. Speak your command, or type it in the floating panel and tap Send. When Arc asks a yes/no question, you can say yes or no, or tap Yes or No in the panel.
6. Arc replies. For confirmations and missing details it listens right away. If follow-up is on, it listens for one more command. Then it returns to wake-word listening.

## Safety

- Calls and messages always ask for spoken confirmation ("Say yes or no").
- Calls open the phone dialer. Arc never places a call on its own.
- The app asks for microphone permission only when needed. Other permissions are requested from Settings.
- Notifications about reminders need notification permission on Android 13 and newer.

## Privacy

See [PRIVACY.md](PRIVACY.md). The API key is encrypted with the Android Keystore. Chat history stays in the local database when you turn it on, stored encrypted with a key in the Android Keystore. You can also set a PIN lock for Settings.

## Release Build

1. Create a release key once and keep it safe. Do not commit it.
2. Add `keystore.properties` in the repo root:

```properties
storeFile=arch-release.jks
storePassword=your-password
keyAlias=arch
keyPassword=your-password
```

3. Build the signed APK or app bundle:

```shell
./gradlew assembleRelease
./gradlew bundleRelease
```

`keystore.properties`, `*.jks`, and `*.keystore` are in `.gitignore`, so they stay on your computer. Without `keystore.properties`, the release build is unsigned. See [CHANGELOG.md](CHANGELOG.md) for changes in each version.

## Testing

```shell
./gradlew testDebugUnitTest
```

The unit tests cover command routing, Gemini response parsing, AI error messages, alarm/timer parsing, reminder parsing, SMS parsing, phone number and URL parsing, contact choice, cancel phrases, yes/no confirmation parsing, wake word matching, wake notification states, wake error backoff, floating panel states, barge-in, encryption, and the Settings PIN.

Continuous integration runs the unit tests and builds the debug APK on every push and pull request through GitHub Actions.

## Notes

- Use a physical device for testing. Emulator microphones are unreliable.
- Flashlight uses the camera torch and needs no camera permission.
- Contacts lookup needs `READ_CONTACTS`.
- Brightness uses `WRITE_SETTINGS`, Do Not Disturb uses `ACCESS_NOTIFICATION_POLICY`, and notification reading uses a notification listener service. These are special accesses that the user turns on in system settings. Setup Check has one row for each.
- Porcupine needs internet for activation, then works offline.
- Disable battery optimization for reliable background operation.
- App ID: `com.arch.assistant`. Version 1.2.2.
- Android 13 and newer need notification permission for reminders and service notices.
- Android 14 and newer limit microphone services that start in the background. If Android blocks the start after a reboot, Arc tells you in the app with a **Restart Arc** button.
