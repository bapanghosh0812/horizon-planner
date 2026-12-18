# Launch on Google Play — checklist

## 1. Before you start

- [ ] Google Play Console developer account (one-time US$25): https://play.google.com/console
- [ ] **New personal accounts must run a closed test with at least 12 testers, opted in for 14 days in a row, before production.** Line up 15+ friends now (classmates, family) with Gmail addresses.
- [ ] A public page for the privacy policy: copy `PRIVACY.md` (add your support email) to your website, e.g. a page on your Netlify portfolio.
- [ ] The app already targets Android 16 (API 36), which Google Play requires for new apps.

## 2. Upload key (once, keep it forever)

On your PC (Android Studio's JDK has `keytool`):

```bash
keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

Keep `upload.jks` and its passwords safe (two copies, offline). Then in GitHub → Settings → Secrets → Actions add:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | the file as base64 (`base64 -w0 upload.jks` on Linux/WSL, or `certutil -encode` on Windows and remove the header lines) |
| `KEYSTORE_PASSWORD` | the store password |
| `KEY_ALIAS` | `upload` |
| `KEY_PASSWORD` | the key password |

The next build signs the `.aab` with it. Enrol in **Play App Signing** when you create the app (default).

## 3. Create the app in Play Console

- App name: **Horizon Planner** · Default language: English (India) · App · Free
- Upload `HorizonPlanner-1.0.N.aab` from the newest GitHub release to **Testing → Closed testing**
- Add your testers' emails, share the opt-in link, and keep them opted in for 14 days

## 4. Store listing

**Short description (80 chars max)**
Plan today, this month and this year. Hinglish reminders, widget and AI help.

**Full description**
Horizon Planner keeps three horizons in view: Today, this Month and this Year.

Write tasks the way you speak — "gym kal 6 baje", "is mahine passport renew", "bill pay urgent 28 dec" — and Horizon fills in the date, time, goal and urgency for you. It understands English, Hinglish and Hindi, and works offline.

• Today, Month and Year at a glance, with late tasks on top
• Tap any date in the calendar to see and plan that day
• Reminders before the time you choose, with Done and Snooze right in the notification
• A morning briefing of your day
• Home-screen widget: tick tasks, tap a date, add in one tap
• Half-screen quick add from the widget, a shortcut, or by sharing text from any app
• Repeating tasks: every day, week, month or year
• AI help: turn a long note into several tasks, plan your day, split a big goal into steps
• Light and dark theme, backup and restore
• No account, no ads, your tasks stay on your phone

**Category:** Productivity · **Tags:** planner, to-do, reminders, calendar, goals

**Graphics:** ready in the `store/` folder: `icon-512.png`, `feature-graphic-1024x500.png` and phone screenshots (1080×1920) taken from the app on an Android 14 emulator.

## 5. App content forms

- **Privacy policy:** your public URL from step 1
- **Ads:** No ads
- **App access:** All features available without special access
- **Content rating:** questionnaire → Utility/Productivity, no objectionable content → Everyone
- **Target audience:** 13+ (not designed for children)
- **Data safety:**
  - Data collected: *App activity → Other user-generated content* (only when AI features are used), processed ephemerally, not shared, encrypted in transit, not required for the app to work
  - No location, contacts, financial or health data
  - Users can delete data: yes (uninstall / clear data)
- **Exact alarms:** the app uses `SCHEDULE_EXACT_ALARM` (asked from the user in Settings), which fits reminder apps

## 6. Production

After 14 days with 12+ testers: Dashboard → Apply for production access → answer the questions about your test →
once approved, promote the release to Production.

## 7. Earning later

- **Freemium:** keep planning free; sell "Horizon Pro" (AI features, more widgets, themes) with Google Play Billing, e.g. ₹49/month or ₹399/year.
- The AI server already has per-phone limits, so Pro can simply raise the daily limit.
- Do not add ads inside a planner's reminders; a small banner on the Year screen is the most it should take.
