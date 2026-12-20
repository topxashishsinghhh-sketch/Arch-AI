# Changelog

All notable changes to Arc are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/).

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
