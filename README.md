<div align="center">

<img src="docs/assets/banner.svg" alt="SincronIA: real alarms for Google Calendar and Google Tasks, plus habits, goals and levels. Built with Claude." width="100%">

**An Android calendar with real alarms, in two-way sync with Google Calendar and Google Tasks.**

[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-1565C0)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-0277BD)

🌐 **English** · [中文](README.zh-CN.md) · [हिन्दी](README.hi.md) · [Español](README.es.md) · [العربية](README.ar.md) · [Português](README.pt-BR.md)

</div>

---

Google Calendar reminders are easy to miss: a notification sound, a vibration, and it's gone. SincronIA turns your events and tasks into **alarms that actually wake you up**: full screen over the lock screen, ringing even in silent mode and Do Not Disturb, with Snooze and Dismiss. Everything you create or edit in the app goes back to Google, and everything you change on Google shows up in the app.

> **Note:** the app is available in **Brazilian Portuguese and English** and follows your phone's language (on Android 13+ you can also pick it per app). Translations into other languages are a welcome contribution!

## Features

- **Three modes, one tap apart:** **Agenda** (blue), **Habits** (green) and **Goals** (yellow). Tap or swipe the title to switch.
- **Two languages:** Brazilian Portuguese and English, dates included ("Tuesday, December 15" / "terça-feira, 15 de dezembro").
- **Today** screen: greeting, your level, overdue tasks, all-day items, a timeline with a "now" line, and tasks completed today.
- **Agenda** as a month calendar with a colored dot per account, and **Tasks** (all your Google Tasks lists, with subtasks).
- **Create, edit, delete** events and tasks, with two-way sync to Google. Up to **3 Google accounts**, each with its own color.
- **Important days:** mark an event as important and its day gets a golden ring on the calendar.
- **Real alarms**: full screen when the phone is locked, a notification with Snooze/Dismiss when it's in use, sound in silent mode; alarms survive reboots, app updates and time zone changes.
- Turn off the alarm of a **whole recurring series** at once.
- **Habits:** a GitHub-style month calendar where each day gets darker as you complete more habits. Perfect days get a golden ring, and streaks are linked.
- **Goals:** "work out 12 times this month" or "read 30 times", with one or more habits attached; monthly or with no deadline.
- **XP and levels:** habits, perfect days, streaks, goals and tasks give XP. Every 10 levels a **prestige** unlocks one of 11 visual themes (Nature, Retro, Space, Ocean…), with their own animations and sounds. Going up a level lights a glow that comes from the top-right corner of the screen, in the colors of the theme.
- **Daily XP roulette:** once a day, spin for a multiplier from 0.5x to 2x, or decline it and grow a small semester bonus.
- **Home screen widget** with two tabs: today's agenda (complete tasks right there) and today's habits (tick them off).
- **Offline first**: changes wait in a queue and go up by themselves when the internet is back.
- Settings: default alarm for new events, snooze length, alarm sound, daily reminder of untimed tasks, sync interval, permission shortcuts and a privacy-safe diagnostics export.

## Screenshots

<div align="center">

| **Today** | **Agenda** | **Habits** |
|:---:|:---:|:---:|
| <img src="docs/assets/screens/en/hoje.png" width="220" alt="Today"> | <img src="docs/assets/screens/en/agenda.png" width="220" alt="Agenda"> | <img src="docs/assets/screens/en/habitos.png" width="220" alt="Habits"> |
| **Goals** | **Profile and level** | **Daily roulette** |
| <img src="docs/assets/screens/en/metas.png" width="220" alt="Goals"> | <img src="docs/assets/screens/en/perfil.png" width="220" alt="Profile and level"> | <img src="docs/assets/screens/en/roleta.png" width="220" alt="Daily roulette"> |

**Em português:**

<img src="docs/assets/screens/pt-BR/hoje.png" width="160" alt="Em português 1"> <img src="docs/assets/screens/pt-BR/habitos.png" width="160" alt="Em português 2"> <img src="docs/assets/screens/pt-BR/roleta.png" width="160" alt="Em português 3">

<sub>Demo mode, with sample data.</sub>

</div>

## Privacy

- **No backend.** The app talks directly to the Google Calendar and Google Tasks APIs; there is no SincronIA server.
- Only two scopes: `calendar.events` and `tasks`. No API key, no client secret.
- Your data stays on your phone (Room + DataStore). Android backup is turned off, and logs never contain tokens, e-mails or event titles.
- Habits, goals, XP and the roulette stay **only on your phone** and never go to Google. Levels are tied to the account's Google ID, never to the e-mail.
- "Disconnect" revokes the access, cancels alarms and wipes the local data.

## Coming soon to Google Play

> 🚀 We're planning to release SincronIA on Google Play, free for everyone. Until then, you can build it yourself (see below).

## How to use

1. Open the app and **sign in with your Google account**, allowing access to Calendar and Tasks.
2. Allow **notifications** and **full-screen alarms** when the app asks. If something is missing, a banner on **Today** shows the shortcut.
3. Your events and tasks show up on **Today**, **Agenda** and **Tasks**. Pull down on Today to sync right away.
4. Tap **+** to create an event or a task and choose when the alarm rings: at the start or some minutes before (for tasks, a time).
5. When the alarm rings, tap **Snooze** or **Dismiss**. In **Profile** (the avatar in the top corner) you change the default alarm, snooze length, sound and sync interval.

> 💡 For alarms and sync never to be delayed, set the app's battery usage to **Unrestricted** in your phone's settings.

## Build it yourself

Requirements: Android Studio (or JDK 17+) and the Android SDK (compileSdk 37). The app runs on Android 8.0 (API 26) or newer.

```bash
git clone https://github.com/GustavoHRX/sincronia.git
cd sincronia
./gradlew assembleDebug test lint
```

- **Demo mode (no Google account needed):** install the debug build and tap **"Entrar em modo demonstração"**. The app fills itself with sample events and tasks.
- **Sign in with Google:** create your own OAuth clients in Google Cloud (an *Android* client with your debug SHA-1 and a *Web* client), enable the Calendar and Tasks APIs, and put the Web client ID in `local.properties`:

  ```properties
  GOOGLE_WEB_CLIENT_ID=123456789-abc.apps.googleusercontent.com
  ```

  The step-by-step guide is in section 3.2 of [`docs/ESPECIFICACAO.md`](docs/ESPECIFICACAO.md). Get your SHA-1 with `./gradlew signingReport`.
- **Release build:** create a `key.properties` at the project root pointing to your own keystore (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Without it, `assembleRelease` produces an unsigned APK.

> Never commit `local.properties`, `key.properties`, keystores, `google-services.json` or `client_secret*.json`. The `.gitignore` already blocks them.

## Tech stack

Kotlin · Jetpack Compose + Material 3 · Hilt · Room · DataStore · WorkManager · Retrofit + OkHttp + kotlinx.serialization · Credential Manager + `AuthorizationClient` · `AlarmManager.setAlarmClock()` · Jetpack Glance

```
app/src/main/java/com/sincronia/app/
├── alarm/       alarm receivers, foreground service, full-screen activity, notifications
├── core/        auth, database (Room), network (Google APIs), alarm planning, logging
├── data/        repositories, sync pipeline (outbox + download), settings, demo data
├── navigation/  app navigation
├── ui/          Today, Agenda, Tasks, Habits, Goals, levels and themes, daily roulette, editor, profile, onboarding
└── widget/      home screen widget (Glance)
```

## Documentation (in Portuguese)

| File | What it is |
|---|---|
| [`docs/ESPECIFICACAO.md`](docs/ESPECIFICACAO.md) | Full specification: architecture, sync rules, alarms |
| [`docs/DECISOES.md`](docs/DECISOES.md) | Decisions and deviations from the spec, with dates and reasons |

## Contributing

Issues and pull requests are welcome. See [`CONTRIBUTING.md`](CONTRIBUTING.md).

## License

[MIT](LICENSE) © GustavoHRX
