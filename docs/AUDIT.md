# Arc 2.0 Audit and Development Plan

This audit was made on the `1.2.5` code (commit `018b8b5`). A backup branch, `backup-1.2.5`, keeps that version safe.
New work is done on the branch `feat/arc-2.0`.

## 1. What works

- One shared assistant engine for the chat screen, hands-free mode, and the floating window.
- Voice input with Android `SpeechRecognizer`; spoken replies with Android Text-to-Speech (TTS).
- Streaming Gemini answers over SSE with a 45-second timeout and one retry for general questions.
- API key is stored encrypted with the Android Keystore. Chat text and saved AI turns are also encrypted.
- Local commands: time and date, web search, open URL, open app, call dialer, SMS, alarms, timers, reminders, flashlight, volume, brightness, Do Not Disturb, navigation, YouTube search, notification reading.
- Opt-in permissions: only the microphone is requested at first start. Contacts, notifications, overlay, battery, Write Settings, Do Not Disturb access, and Notification access are granted from Settings or Setup Check.
- `CALL_PHONE` is not requested. Calls always open the dialer.
- Release signing works. The signed 1.2.5 APK is on GitHub Releases.

## 2. What works inconsistently

- **Wake word "Hey Arc"**: the fallback detector uses continuous `SpeechRecognizer` sessions. Android speech services stop on silence and need a restart, so detection has gaps. It also did not set a language, so an Indian accent or a Hindi speech model can miss the name. Porcupine is offline and reliable, but the repo has no key and no `assets/wake_word.ppn`, so it is not active.
- **App opening**: `OpenAppCommand` only mapped WhatsApp, YouTube, and Chrome, then searched app labels. It did not cover Spotify, YouTube Music, Instagram, Gmail, Maps, or the Camera app. It said "Opened" after `startActivity` without checking that the intent could resolve. Hindi "kholo" was not understood.
- **Speech recognition language**: `SpeechToText` did not set `EXTRA_LANGUAGE` or a language preference. Hindi and Hinglish input depended only on the phone default.
- **Text-to-speech**: language was fixed to the device locale at start. No Hindi or Hinglish choice, no speech rate, no volume setting.
- **Command parsing**: only English command words were matched. Hindi and Hinglish verbs ("kholo", "sunao", "chalao", "lagao", "call karo") failed, even when speech recognition returned them correctly.
- **Music requests**: only "play X on YouTube" existed. "Play X on Spotify", YouTube Music, "play my favourite music", and a saved music app preference were missing.
- **Floating window**: it is a 320dp rectangular panel, not a compact orb. It does not minimize after a command. It also declares the microphone foreground-service type even when used only as an overlay, which can fail on Android 14 without microphone permission.
- **Conversation screen**: no typed input (only the floating panel had it), no clear-chat control, no stop control beside the mic state, and no streaming partial card in a clean layout.
- **Alarm time parsing**: "6 baje", "subah", "shaam", and "raat" were not parsed.

## 3. What is broken

- Hindi and Hinglish commands never reach the right command class. They fall through to Gemini, which cannot control the phone.
- "YouTube kholo" falls through to Gemini. It does not open YouTube.
- "Open Spotify", "open Instagram", "open Gmail", "open Maps", and "open camera" fail unless the app label happens to match and the label query is allowed.
- `OpenAppCommand` reports success without verifying that the launch intent can resolve.
- `FloatingAssistantService` can fail to start on Android 14 when only overlay permission is granted, because it always starts as a microphone service.
- TTS ignores the chosen language and speech speed because these settings do not exist yet.
- Wake-word matcher only accepts English letters. A Hindi recognizer returns "आर्क" and the match fails.

## 4. Missing implementations

- Personalization: preferred name, personality, language, voice speed, voice volume, preferred music app, favourite music.
- Music command for Spotify, YouTube Music, and saved preferences.
- Structured command normalizer for Hindi and Hinglish.
- Conversation deletion control and typed input on the main screen.
- Futuristic visual identity: deep black/charcoal theme, violet accents, animated AI orb, state-based listening/thinking/speaking animation.
- Compact draggable floating orb with expandable conversation panel and auto-minimize.
- Tests for multilingual parsing, music requests, and language mapping.
- Adaptive memory use for personal preferences (Room tables exist but only history uses Room; settings use SharedPreferences).

## 5. Permission and Android compatibility issues

- `FOREGROUND_SERVICE_MICROPHONE` plus `FOREGROUND_SERVICE_SPECIAL_USE` are declared. `FloatingAssistantService` must use the microphone type only when it really listens.
- Android 14+ blocks microphone foreground services started from the background. The code catches this and shows "Restart Arc". Boot restart is still best-effort.
- Android 11+ package visibility: the manifest has a `MAIN`/`LAUNCHER` query, which is good. Add explicit packages for Spotify, YouTube Music, Instagram, and Gmail for reliable deep links.
- Only the microphone is requested at start, which is correct. Language and personalization controls do not need new permissions.
- No Accessibility Service is used, which is correct. App control uses PackageManager and public intents only.
- Overlay permission is required only for the floating orb.

## 6. Performance and battery problems

- Continuous `SpeechRecognizer` restarts while waiting for the wake word cost battery and network. `pauseWakeWhenScreenOff` (default on) helps. Porcupine remains the best offline option when a key and `wake_word.ppn` are added.
- Wake retries use exponential backoff (`WakeBackoff`), which is good.
- Gemini calls are async and cancellable; simple commands stay local. Good.
- Floating orb animation must be light (one scale/alpha animation) to avoid battery cost.
- No measured startup or latency numbers exist yet. Add simple timings later instead of claiming speedups.

## 7. Security weaknesses

- API key handling is sound: Android Keystore, no key in Git, logs, or APK, encrypted history, backups off.
- `ChatCrypto` falls back safely when decryption fails.
- Gemini never gets direct device control. Commands run only through the local router.
- Remaining risk: contact lookup by relation ("father") is not mapped to contact relation labels. It needs a contact name match. Keep the clarification flow.
- Onboarding privacy text is hardcoded English. Move it to strings later.

## 8. UI/UX problems

- Default Material light theme with purple buttons does not match the futuristic direction.
- No AI orb, no state animation, no visual identity beyond an emoji mic.
- Floating window is a large rectangle with many controls.
- Conversation area uses full-width cards and no typed input on the main screen.
- Settings is one long scroll without grouping chips/selectors.

## 9. Implementation plan

| Phase | Work | Status |
| --- | --- | --- |
| 1 | Audit, backup branch `backup-1.2.5`, work branch `feat/arc-2.0` | Done |
| 2 | Technical fixes: language prefs, multilingual normalizer, wake-word fixes, app launch verification, music app control, foreground type fix | This step |
| 3 | Wake-word reliability: language-aware wake detector, Hindi name matching, clear limitations, optional Porcupine guide | This step |
| 4 | Speech recognition and TTS: language selection, speed, volume, English/Hindi/Hinglish | This step |
| 5 | Command engine: music, apps, alarms with Hindi time, structured results | This step |
| 6 | Futuristic Compose UI: dark violet theme, animated orb, home screen, conversation screen | Next step |
| 7 | Floating orb redesign: compact draggable orb, expandable panel, auto-minimize, animations | Next step |
| 8 | Gemini improvements: personality, preferred name, same-language replies | This step |
| 9 | Personalization UI and saved preferences | Partial (storage + settings controls) |
| 10 | Tests, measurement, release build | This step (tests/build); full device test needs the phone |

## 10. Manual setup notes

- No new dangerous permission is added in this step.
- For speech recognition in Hindi, the phone needs a Hindi speech pack from Google speech services. If it is missing, Android shows a download prompt or falls back.
- For text-to-speech in Hindi, install a Hindi voice in Android Text-to-Speech settings.
- Porcupine remains optional. Put `PORCUPINE_ACCESS_KEY` in `local.properties` and `wake_word.ppn` in `app/src/main/assets/`.
- For offline reliability, turn off "Pause wake word when the screen is off" only if the battery cost is acceptable.
