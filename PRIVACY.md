# Arc Privacy Policy

Arc is an Android voice assistant. This policy explains what the app does with your data.

## What the app uses

- **Microphone:** Used only for voice commands and the optional wake word. Audio is sent to the Android speech recognizer, not stored by the app.
- **Transcripts:** Text of your commands. Saved only when "Save conversation history" is on. History stays in the app's local database on your phone.
- **AI questions:** When you ask a general question, the app sends your text to the Google Gemini API. Google's own privacy policy applies to that request.
- **API keys:** Your Gemini API key is stored encrypted with the Android Keystore. It is hidden on screen and is sent only to the Gemini API. The app does not write keys to logs, and keys are not stored in the source code or the APK. You can remove the key in Settings.
- **Wake word:** The wake word runs on your phone. The spoken name is checked by the Android speech recognizer and is not saved.
- **Contacts and phone:** Used only when you ask the assistant to call or message someone. Contacts are read on the phone and are not uploaded.

## What the app does not do

- It does not store voice recordings.
- It does not use analytics, ads, or tracking.
- It does not sell or share your data with advertisers.

## Your choices

- Turn conversation history on or off in Settings.
- Lock Settings with a PIN.
- Use "Delete All My Data" in Settings to remove all chats, settings, and the stored API key.
- Remove the API key with "Remove API Key" in Settings.
- Revoke any permission in the Android system settings.

## Data storage

Conversation history and recent AI turns are stored on your device. Message text, conversation titles, and AI history are encrypted with AES-GCM, using a key that stays in the Android Keystore. The API key is encrypted the same way. You can also set a PIN lock for Settings. Only a salted PBKDF2 hash of the PIN is stored, not the PIN itself. Android backups are off for this app, so app data is not copied to cloud backups. Use "Delete All My Data" before you give away or reset your phone.

## Contact

For questions, open an issue on the project's GitHub page.
