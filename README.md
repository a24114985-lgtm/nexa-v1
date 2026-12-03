# Nexa - AI assistant that controls your Android phone

Free Android AI assistant powered by Google Gemini (AI Studio API key).

## What it does
- Chat + hands-free **talk mode** (listen -> think -> act -> speak -> listen again)
- Real phone tasks through Gemini function calling: calls, SMS, contacts, open apps, links, maps,
  YouTube, alarms, timers, flashlight, volume, clipboard, email/calendar drafts, phone settings pages
- **Screen control** (Accessibility): read the screen, tap, type, scroll, Back/Home/Recents,
  quick settings, screenshots, WhatsApp messages (opens the chat and presses Send)
- Read notifications (Notification access)
- Every ability has its own ON/OFF switch (Settings -> Permissions & control)
- "Ask before every action" switch (default OFF = fully automatic)
- Activity log of everything it did
- Multiple API keys, encrypted storage, daily usage counter, automatic key switching
- Voice language: English, Urdu, Hindi, Arabic, Spanish, French

## Get the APK (no Android Studio needed)
1. Upload everything in this folder to a GitHub repository (keep the `.github` folder).
2. Actions tab -> wait for "Build Nexa APK" to turn green (5-8 minutes).
3. Releases -> download `Nexa.apk` on your phone and install it.
Updates install over the old version and keep your data (fixed signing key).

## First run
1. Paste your free key from https://aistudio.google.com/apikey
2. Settings -> Permissions & control -> switch on what you want and grant the Android permissions.
3. Android 13+: for Accessibility / Notification access, first open Nexa's App info -> menu (⋮) ->
   "Allow restricted settings".
