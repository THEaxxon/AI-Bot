# LinguaBot 🤖

A cute talking robot for Android that teaches you languages by voice.
Tap the robot → talk → it answers out loud and shows the phrase, how to pronounce it, and what it means.

![Preview of the app screens](docs/preview.png)

```
 ☰
        ( ▯   ▯ )        ← tap the robot to start / stop listening

   ┌──────────────┐
   │  こんにちは   │      ← tap to hear it again, slowly
   └──────────────┘
      konnichiwa
        Hello
```

Courses right now: **English → Japanese** and **Deutsch → Japanisch** (more can be added in `Languages.kt`).

## What it costs

Nothing.
- Hearing you and speaking out loud use the phone's built-in Android voice features (free).
- The "brain" is Google Gemini on its **free tier**. You need a free API key (no credit card).
  Note: on the free tier Google may use the conversations to improve its products. Don't tell the robot secrets.

## Install it on your phone

1. Every time code is pushed to `main`, GitHub builds the app automatically (tab **Actions**).
2. On your phone, open this repository on github.com (logged in) → **Releases** → newest one → tap **LinguaBot.apk**.
3. Open the downloaded file. Android will ask to allow installing from your browser / files app: allow it.
4. Updates install over the old version, your settings are kept.

To give it to friends: send them the `LinguaBot.apk` file (e.g. via WhatsApp / Telegram / Drive).
Each person enters their own free Gemini key (or yours, if you want to share it).

## First start

1. Get a free key: <https://aistudio.google.com/apikey> → **Create API key** → copy it.
2. In the app, the menu ☰ opens automatically → paste the key → **Save**.
3. Tap the robot, allow the microphone, and say "Hi!" or "How do I say thank you?".
4. Use the **I speak:** switch below the robot when you want to answer in Japanese
   (so the phone listens for Japanese instead of English/German).

If the robot can't speak Japanese: Android **Settings → Text-to-speech → Google → install voice data → Japanese**.

## Add another language course

Open `app/src/main/java/com/axxon/linguabot/Languages.kt` and add one more entry to `LANG_PAIRS`,
for example German → Turkish (`targetTag = "tr-TR"`, `romanize = false`).
