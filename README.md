# DayGate (Android Prototype — Kotlin + Jetpack Compose)

A Morning Gate & Accountability Pod tracker built in Kotlin with local JSON/SharedPreferences persistence (no remote database required yet) and **Alarmy-first** priority integration.

## Run on Your Tablet
1. Unzip this folder and open `DayGate` in **Android Studio** (Koala / Ladybug or newer).
2. Let Gradle sync (uses Gradle 8.7, AGP 8.5.2, Kotlin 1.9.24, Compile SDK 34).
3. Connect your Android tablet via USB Debugging (or Wireless Debugging) and click **Run**.

## Prototype Highlights
- **Artificial Login**: Sign in with any email + password (4+ chars) or tap **Fill Demo Account**.
- **Permissions Onboarding**: Guided setup for *Display Over Other Apps*, *Usage Access*, *Notifications*, *Microphone*, and *Battery Optimization*.
- **Alarmy-Second Integration**: Automatically detects if **Alarmy** (`droom.sleepIfUCan`) is installed. Alarmy always keeps front focus when ringing; once you dismiss Alarmy and leave it, DayGate pops its Morning Gate immediately. If Alarmy isn't installed, it falls back to your System Clock + `AlarmManager`.
- **Morning Gate (2-Step Flow)**:
  - **Gate 1 (Yesterday's Swipe Deck)**: Swipe Right (*Done*), Left (*Carry Over*), or Down (*Missed* + 1-tap reason chip).
  - **Gate 2 (Today's Tasks)**: Add 1–5 tasks via keyboard or **Voice Dump**, toggle **Private**, or use your weekly **15-min Emergency Snooze**.
- **Instant Testing**: Tap **Simulate Morning Gate** on the Today tab anytime to test the full Gate overlay without waiting until tomorrow morning.
