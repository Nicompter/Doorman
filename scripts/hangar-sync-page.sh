#!/usr/bin/env bash
# Updates the main page of the Hangar project from docs/modrinth/description.md.
# Needs HANGAR_API_TOKEN (API key with the edit_page permission); HANGAR_PROJECT defaults to Doorman.
set -euo pipefail

api="https://hangar.papermc.io/api/v1"
project="${HANGAR_PROJECT:-Doorman}"
root="$(cd "$(dirname "$0")/.." && pwd)"

content="$(cat "$root/docs/modrinth/description.md")

## Made with AI assistance

Doorman was developed with the help of an AI assistant (Claude)."

jwt="$(curl -fsS -X POST "$api/authenticate?apiKey=$HANGAR_API_TOKEN" | jq -r .token)"
if [ -z "$jwt" ] || [ "$jwt" = "null" ]; then
  echo "Hangar did not return a token; check HANGAR_API_TOKEN." >&2
  exit 1
fi

status="$(jq -n --arg c "$content" '{content: $c}' | curl -sS -o /tmp/hangar-page-response -w '%{http_code}' \
  -X PATCH "$api/pages/editmain/$project" \
  -H "Authorization: HangarAuth $jwt" \
  -H 'Content-Type: application/json' \
  --data @-)"
if [ "$status" != "200" ]; then
  echo "Hangar refused the page update (HTTP $status):" >&2
  cat /tmp/hangar-page-response >&2; echo >&2
  echo "The API key needs the edit_page permission for $project." >&2
  exit 1
fi
echo "Updated the main page of $project on Hangar."
