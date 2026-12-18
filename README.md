# Horizon Planner

A planner for Android that keeps three horizons in view: **Today**, **this Month** and **this Year**.
Write a task the way you would say it ("gym kal 6 baje", "is mahine passport renew", "bill pay urgent 28 dec")
and the app works out the date, the time, the goal and how urgent it is.

## What it does

| Area | Features |
|---|---|
| Planning | Today / Month / Year views, late tasks on top, tick to finish, swipe to delete with Undo |
| Calendar | Month grid where every date can be tapped to see and add its tasks; year view of 12 months |
| Smart add | Offline parser for English, Hinglish and Hindi: dates, times, "subah/shaam", weekdays, "is mahine", "is saal", repeats, urgency |
| Reminders | Real notifications before the time (your choice: on time, 5 min … 2 h before), with **Done** and **Snooze 10 min**; a morning briefing; reminders come back after a restart |
| Widget | Home-screen widget: today's list with ticks, this week's dates (tap any date), quick add, Month and Year counts |
| Half-screen popup | Tapping the widget, a reminder or a shortcut opens a bottom sheet over any screen; also a share target ("Add to Horizon") |
| AI (optional) | Claude reads long notes into several tasks, plans your day/month/year, and splits a goal into dated steps |
| Data | Stored on the phone (Room database), included in Android backup, export/restore as a JSON file |
| Look | Material 3, light and dark, adaptive icon, app shortcuts |

## Get the app

Every push to `main` is tested and built on GitHub Actions. The newest build is on the
[Releases page](../../releases): install the `.apk` on any Android 8.0+ phone (allow "install unknown apps" once).
The `.aab` file is for Google Play.

## Project layout

```
app/src/main/java/com/bapanghosh/horizonplanner/
  data/        Room database, settings, backup
  domain/      Today/Month/Year logic, smart parser, planner, repeats
  reminders/   Alarms, notifications, boot handling
  widget/      Glance home-screen widget
  ai/          Client for the AI server
  ui/          Compose screens: home, calendar, editor, plan, settings, popup
backend/       Cloudflare Worker that talks to the Claude API (keeps the API key off the phone)
```

## Build on your PC

1. Open the folder in Android Studio (Ladybug or newer) and press Run, or run `./gradlew assembleDebug`.
2. Unit tests: `./gradlew testDebugUnitTest`.

Optional settings go in `local.properties` (never commit it):

```
horizon.aiBaseUrl=https://horizon-planner-ai.<your-subdomain>.workers.dev
horizon.aiAppKey=<the APP_KEY you set on the server>
```

## Turn on AI

AI is optional; without it the offline helper still reads dates and times. To turn it on, add four secrets in GitHub
(**Settings → Secrets and variables → Actions → New repository secret**), then run the workflow again
(**Actions → Build Android app → Run workflow**). It works from a phone browser too.

| Secret | Where to get it |
|---|---|
| `ANTHROPIC_API_KEY` | console.anthropic.com → API keys (add a little credit first) |
| `CLOUDFLARE_API_TOKEN` | dash.cloudflare.com (free account) → My Profile → API Tokens → Create token → template **Edit Cloudflare Workers** |
| `CLOUDFLARE_ACCOUNT_ID` | dash.cloudflare.com → Workers & Pages: the Account ID on the right. Open Workers & Pages once so the account gets its workers.dev address |
| `AI_APP_KEY` | Any long random text you make up (for example a UUID from uuidgenerator.net). The app and the server share it |

The workflow then puts the AI server from `backend/` live on Cloudflare, gives its address to the app, and builds an APK
with AI on. Each AI request costs a little on your Claude API bill; the server allows each phone 40 requests a day
(change `DAILY_LIMIT` in `backend/wrangler.toml`). To deploy by hand instead, see [backend/README.md](backend/README.md).

## Publish on Google Play

See [PLAY_STORE.md](PLAY_STORE.md) for the full checklist, store listing text and the privacy policy.
