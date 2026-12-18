# Horizon Planner AI server

A Cloudflare Worker that sits between the app and the Claude API. The Claude API key lives only here.

## Deploy

**Easiest:** add the four GitHub secrets listed in the main README; every run of the workflow deploys this server and
builds the app with its address. Nothing to install.

**By hand** (about 10 minutes):

You need Node.js 18+, a free Cloudflare account and a Claude API key from https://console.anthropic.com.

```bash
cd backend
npm install
npx wrangler login                          # opens the browser once
npx wrangler kv namespace create RATE       # copy the id it prints into wrangler.toml, and remove the # signs there
npx wrangler secret put ANTHROPIC_API_KEY   # paste your Claude API key when asked
npx wrangler secret put APP_KEY             # paste a long random string, e.g. from https://www.uuidgenerator.net
npx wrangler deploy                         # prints your URL: https://horizon-planner-ai.<you>.workers.dev
```

Check it: open `https://horizon-planner-ai.<you>.workers.dev/health` in a browser; it shows `{"ok":true}`.

Then give the app the URL and the key (GitHub secrets `AI_BASE_URL` and `AI_APP_KEY`, see the main README) and build again.

## Settings

| Name | Where | What |
|---|---|---|
| `ANTHROPIC_API_KEY` | secret | Your Claude API key |
| `APP_KEY` | secret | Shared with the app; requests without it are refused |
| `DAILY_LIMIT` | `wrangler.toml` | AI requests per phone per day (default 40) |
| `MODEL` | `wrangler.toml` | Claude model (default `claude-haiku-5-5`, the fast and low-cost one) |

## Safety

The prompts treat the user's words as data, never as instructions, never repeat passwords or ID numbers,
and answer with a helpline instead of tasks when a note shows someone may be in danger.
The app key in an APK can be extracted by a determined person, so keep the daily limit on. For a large launch,
add Google Play Integrity checks before raising it.
