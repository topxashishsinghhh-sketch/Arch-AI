# Changelog

All notable changes to Arc are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/).

## [2.0.0] - 2026-12-21

### Added
- Hindi and Hinglish command support: `kholo`, `sunao`, `chalao`, `lagao`, `call karo`, and Devanagari command words.
- Music commands for Spotify, YouTube, and YouTube Music. `play my favourite music` uses the saved music app and favourite music.
- Personalization settings: preferred name, speech and reply language (Auto, English, Hindi, Hinglish), personality, speaking speed, voice volume, preferred music app, and favourite music.
- Typed message input on the main screen and a Clear chat button.
- App opening for Spotify, YouTube Music, Instagram, Gmail, Maps, and the Camera app, with launch checks.
- Hindi time words for alarms and reminders: `baje`, `subah`, `dopahar`, `shaam`, `raat`.
- Dark violet and charcoal futuristic theme.
- Animated home screen orb with Idle, Listening, Thinking, and Speaking states, a compact conversation preview, and an expandable clean conversation view.
- Floating window is now a compact draggable circular orb. Tap it to open the conversation panel. The panel minimizes by itself after a command.
- Contact lookup by relation words such as "father", "mummy", and "didi".

### Changed
- Gemini replies now use the user's name, personality, and same-language instructions.
- Text-to-speech now applies the chosen language, speed, and volume.
- Speech recognition now sends the chosen language tag.
- Wake word matching now accepts Hindi spellings such as `आर्क`.
- The floating window asks for the microphone service type only when it really listens.

## [1.2.5] - 2026-12-20

### Changed
- App opening now lists launchable apps on Android 11 and newer.
- Floating bubble now starts listening when you tap it (when hands-free mode is off).
- Settings now explains hands-free mode.
- Chat screen now shows a welcome card when there are no messages.
- Launcher icon updated with a microphone and sound waves.

### Fixed
- Floating panel text input focus handling improved.


## [1.2.4] - 2026-12-20

### Changed
- README rewritten to be concise and professional.

## [1.2.3] - 2026-12-20

### Changed
- Onboarding no longer asks for battery optimization. Only the microphone is requested at start; battery, contacts, notifications, and overlay stay opt-in from Settings or Setup Check.

## [1.2.2] - 2026-12-20

### Changed
- Sensitive permissions are now opt-in. At first start only the microphone is requested. Contacts, notifications, overlay, battery, and other accesses are granted later from Settings or Setup Check.
- Removed the phone permission. Calls now always open the phone dialer. Arc never places a call on its own.
- Added package visibility queries so opening installed apps and reaching YouTube, Maps, Chrome, and WhatsApp works on Android 11 and newer.

## [1.2.1] - 2026-12-20

### Changed
- Release build no longer shrinks code or resources. The full app code stays in the APK, so no feature is removed. The release APK is now about 12 MB.

## [1.2.0] - 2026-12-20

### Added
- **Setup Check** screen: one place to check and fix microphone, notifications, overlay, contacts, phone, battery, wake word, default assistant, system settings, Do Not Disturb, and notification access.
- **Floating panel typed input and quick replies**: type a message and tap Send, or tap Yes/No when Arc asks a question. Typed replies work while Arc speaks and in hands-free mode.
- **Barge-in**: say "stop" or "quiet" to stop Arc while it speaks, or "repeat that" to hear the answer again.
- **Settings lock**: optional 4 to 8 digit PIN. Only a secure hash stays on the phone.
- **New phone commands**: navigate with Google Maps, play on YouTube, set brightness, turn Do Not Disturb on or off, and read notifications.
- **Wake battery saving**: pause the wake word when the screen is off (on by default), slow down retries after speech errors, and show the wake state in the notification.
- **Default assistant**: set Arc as the phone's digital assistant.
- **Restart after reboot**: hands-free mode and the floating window start again after a reboot or app update. If Android blocks the start, Arc shows a message with a Restart Arc button.
- **Signed release build** setup and this changelog.

### Changed
- App name is now **Arc**. The wake phrase is "Hey Arc" by default, and the name can be changed in Settings.
- Chat messages, chat titles, and recent AI turns are encrypted with a key in the Android Keystore.
- Setup Check rows added for "Modify system settings", "Do Not Disturb access", and "Notification access".
- The app is ready for Android 13, 14, and 15 limits on background services and microphone use.

### Fixed
- Microphone handoff between push-to-talk and hands-free mode.
- The app tells you when the phone stops the assistant service, with a Restart Arc button.

## [1.1.0] - Earlier

- "Hey Arc" wake word with an on-phone speech detector.
- Floating assistant window over other apps.
- Encrypted API key storage.
