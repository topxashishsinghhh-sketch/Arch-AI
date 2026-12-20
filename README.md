# Arch (Voice Assistant)

An Android voice assistant app built with Kotlin and Jetpack Compose.
Arch listens to your voice, runs phone commands, and answers general questions with the Google Gemini API.

## Features

- **One shared assistant engine** for push-to-talk and hands-free mode. Both modes show the same chat list and keep the same memory.
- **Voice input** with Android `SpeechRecognizer` and a push-to-talk mic button.
- **Spoken replies** with Android Text-to-Speech. The assistant waits for speech to end before it listens again.
- **Audio focus**: music and videos duck while Arch speaks, then return to normal.
- **Hands-free mode** with a wake word in a foreground service. The default name is "Arc", so you say "Hey Arc" or just "Arc". The name is set in Settings. Without a Porcupine key and custom model, the wake word runs on the phone with the Android speech recognizer. With a key and `assets/wake_word.ppn`, Porcupine is used instead.
- **AI answers** from Gemini, streamed live. The answer text shows on screen as it arrives. The assistant remembers earlier questions after you close and reopen the app.
- **Clear AI errors** for an invalid key, rate limits, busy servers, timeouts, and no internet.
- **Phone commands** with spoken yes/no confirmation for calls and messages. Missing details trigger one follow-up question, for example the message text or which contact you meant.
- **Alarms, timers, reminders, and next-alarm reading**: "Remind me to call mom at 7 pm" sends a notification at that time.
- **Settings**: Gemini API key (encrypted with the Android Keystore, with a Remove API Key button), wake word name, wake word sensitivity, follow-up window, earcon, direct calling, conversation history, security and privacy notes, permissions, battery optimization, and "Delete All My Data".
- **Light and dark theme**, TalkBack labels, and strings ready for translation.
- **No API key in the APK.** You enter the Gemini key in Settings. It stays encrypted on the device.

## Phone Control Commands

- "Open WhatsApp / YouTube / Chrome" - Launch apps
- "Open example.com" or "Open website wikipedia.org" - Open a web page
- "Call John" or "Call 1234567890" - Asks for confirmation, then dials (needs contacts permission for names)
- "Send a message to John saying hello" - Asks for confirmation, then opens the SMS app with the message
- "Send a message to John" - Asks what the message should say, then confirms
- If several contacts match, Arch asks which one. You can say "the second one" or the full name.
- "Set an alarm for 7 AM" / "Set a timer for 10 minutes" - Set alarms and timers
- "Remind me to call mom at 7 pm" - Sends a reminder notification at that time
- "What is my next alarm?" - Reads the next alarm
- "Turn flashlight on/off" - Control flashlight
- "Open Wi-Fi/Bluetooth/Settings" - Open settings panels
- "Volume up/down/mute/unmute" - Adjust volume
- "What time is it?" / "What's the date?" - Local time and date
- "Search for Android tutorials" - Open a browser search
- Say "stop", "cancel", or "never mind" to cancel a pending question.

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
`./gradlew assembleRelease` then signs the release APK. Without this file, the release APK is unsigned but still builds with R8 on.

### Getting a Porcupine Access Key

1. Go to [Picovoice Console](https://console.picovoice.ai/).
2. Create an account and get a free access key.
3. Add it to `local.properties` as `PORCUPINE_ACCESS_KEY`.

## Architecture

- **AssistantEngine**: One shared assistant for the whole app. It owns speech-to-text, text-to-speech, the command router, the Gemini client, the chat list, and both push-to-talk and hands-free flows. The service and the ViewModel both use it.
- **OnboardingActivity**: Launcher. Shows the privacy notice once, then opens MainActivity.
- **MainActivity**: Compose UI with chat screen and settings screen. Uses light and dark color schemes, string resources, and TalkBack labels.
- **VoiceViewModel**: Thin bridge between the UI and `AssistantEngine`.
- **AssistantService**: Foreground service for hands-free mode. It keeps the microphone alive and shows the engine status in the notification.
- **AssistantRepository**: Shared settings (saved in SharedPreferences), AI memory, and service state.
- **SecureKeyStore**: Encrypts the Gemini API key with the Android Keystore.
- **HistoryStore**: Saves chat messages in the local Room database when history is enabled.
- **CommandRouter**: Routes commands to handlers. It can ask for guidance with `NeedsInput` and for approval with `NeedsConfirmation`.
- **SpeechWakeWordDetector**: On-device wake word detection for the name in Settings, for example "Arc".
- **WakeWordMatcher**: Matches spoken phrases like "Hey Arc" or "Arc" as whole words.
- **PorcupineWakeWordDetector**: Optional wake word detection with a Porcupine key and `assets/wake_word.ppn`.
- **AudioFocusManager**: Ducks other audio while Arch speaks.
- **SpeechToText**: Wraps Android SpeechRecognizer with a Flow API.
- **AiClient**: Calls the Gemini streaming API, retries once on failure, maps errors to spoken messages, and saves memory turns.
- **TextToSpeechManager**: Wraps Android TextToSpeech, waits for speech to finish, and manages audio focus.

## Hands-Free Mode

1. Grant microphone and notification permissions when you turn hands-free mode on.
2. Enable "Hands-free mode" in Settings.
3. Disable battery optimization for better reliability.
4. Say the wake phrase, for example "Hey Arc" or "Arc".
5. Speak your command.
6. Arch replies. For confirmations and missing details it listens right away. If follow-up is on, it listens for one more command. Then it returns to wake-word listening.

## Safety

- Calls and messages always ask for spoken confirmation ("Say yes or no").
- Direct calling (`ACTION_CALL`) is off by default. If it is on but phone permission is missing, the dialer opens instead.
- The app asks for microphone permission only when needed. Other permissions are requested from Settings.
- Notifications about reminders need notification permission on Android 13 and newer.

## Privacy

See [PRIVACY.md](PRIVACY.md). The API key is encrypted with the Android Keystore. Chat history stays in the local database when you turn it on. The chat database is not encrypted at rest.

## Testing

```shell
./gradlew testDebugUnitTest
```

The unit tests cover command routing, Gemini response parsing, AI error messages, alarm/timer parsing, reminder parsing, SMS parsing, phone number and URL parsing, contact choice, cancel phrases, and yes/no confirmation parsing.

Continuous integration runs the unit tests and builds the debug APK on every push and pull request through GitHub Actions.

## Notes

- Use a physical device for testing. Emulator microphones are unreliable.
- Flashlight uses the camera torch and needs no camera permission.
- Contacts lookup needs `READ_CONTACTS`.
- Porcupine needs internet for activation, then works offline.
- Disable battery optimization for reliable background operation.
- App ID: `com.arch.assistant`. Version 1.1.0.
