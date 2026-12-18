#!/usr/bin/env bash
# Deploys backend/ (the AI server) to Cloudflare Workers when its four GitHub secrets are set,
# and hands its address to the app build. With any secret missing it does nothing.
set -euo pipefail
out() { echo "$1" >> "${GITHUB_OUTPUT:-/dev/null}"; }

if [ -z "${CLOUDFLARE_API_TOKEN:-}" ] || [ -z "${CLOUDFLARE_ACCOUNT_ID:-}" ] || [ -z "${ANTHROPIC_API_KEY:-}" ] || [ -z "${AI_APP_KEY:-}" ]; then
  echo "AI server not set up: add the secrets CLOUDFLARE_API_TOKEN, CLOUDFLARE_ACCOUNT_ID, ANTHROPIC_API_KEY and AI_APP_KEY to turn it on."
  out "url="
  exit 0
fi

API="https://api.cloudflare.com/client/v4/accounts/$CLOUDFLARE_ACCOUNT_ID"
cf() { curl -fsS -H "Authorization: Bearer $CLOUDFLARE_API_TOKEN" -H "Content-Type: application/json" "$@"; }

# The store for the per-phone daily limit: reuse it, or make it once.
KV=$(cf "$API/storage/kv/namespaces?per_page=100" | python3 -c '
import json, sys
data = json.load(sys.stdin).get("result") or []
print(next((n["id"] for n in data if n.get("title") == "horizon-planner-rate"), ""))')
if [ -z "$KV" ]; then
  KV=$(cf -X POST "$API/storage/kv/namespaces" -d '{"title":"horizon-planner-rate"}' | python3 -c 'import json, sys; print(json.load(sys.stdin)["result"]["id"])')
fi

SUB=$(cf "$API/workers/subdomain" | python3 -c 'import json, sys; print((json.load(sys.stdin).get("result") or {}).get("subdomain") or "")')
if [ -z "$SUB" ]; then
  echo "::error title=AI server::This Cloudflare account has no workers.dev address yet. Open Workers & Pages in the Cloudflare dashboard once, then run this again."
  exit 1
fi

cd backend
cp wrangler.toml wrangler.deploy.toml
printf '\n[[kv_namespaces]]\nbinding = "RATE"\nid = "%s"\n' "$KV" >> wrangler.deploy.toml
npm install --no-audit --no-fund > /dev/null
npx wrangler deploy --config wrangler.deploy.toml
printf '%s' "$ANTHROPIC_API_KEY" | npx wrangler secret put ANTHROPIC_API_KEY --config wrangler.deploy.toml
printf '%s' "$AI_APP_KEY" | npx wrangler secret put APP_KEY --config wrangler.deploy.toml

URL="https://horizon-planner-ai.$SUB.workers.dev"
for i in 1 2 3 4 5 6; do
  if curl -fsS "$URL/health" > /dev/null 2>&1; then break; fi
  sleep 5
done
curl -fsS "$URL/health" > /dev/null || { echo "::error title=AI server::Deployed, but $URL/health does not answer yet. Run the workflow again in a minute."; exit 1; }
echo "::notice title=AI server::Live at $URL"
out "url=$URL"
