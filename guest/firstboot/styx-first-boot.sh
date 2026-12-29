#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
# Styx Desktop first-boot agent. Bundled in the APK (assets/daemons-mac/), staged
# to /usr/libexec/styx-first-boot at every macOS boot by GuestFiles, and run at
# load as user darwin by a LaunchDaemon job fwprep registers in launchd's cache
# (dev.darrenlabs.styxdesktop.firstboot, tools/fwprep/launchd.go).
#
# What it does, once: installs Claude Code (official native installer) and
# connects it to Styx Router on the same phone (the guest shares Android's
# loopback, so the router is 127.0.0.1:20128; Claude Code appends /v1/messages
# itself, so the base URL has no /v1 suffix).
#
# The router token is entered once in the Styx Desktop app on Android. The panel
# writes it to ~/Downloads/.styx-desktop-setup (key=value lines: token, model,
# small_model, optional url); this agent reads that file, and deletes it only
# after setup succeeds. Nothing here hardcodes or logs the token.
#
# State the panel can surface, in ~/Downloads (shared with Android):
#   .styx-first-boot.log    what happened, newest last
#   .styx-first-boot.done   setup finished; the agent exits immediately after
# No setup file yet, or a failed install/network: exit and retry next boot
# (a failed install also retries this boot via launchd KeepAlive + throttle).
set -u

HOME="${HOME:-/Users/darwin}"
DOWNLOADS="$HOME/Downloads"
SETUP="$DOWNLOADS/.styx-desktop-setup"
LOG="$DOWNLOADS/.styx-first-boot.log"
DONE="$DOWNLOADS/.styx-first-boot.done"
CLAUDE_BIN="$HOME/.local/bin/claude"
SETTINGS="$HOME/.claude/settings.json"

mkdir -p "$DOWNLOADS" 2>/dev/null || true
log() {
    printf '%s %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$*" >> "$LOG" 2>/dev/null || true
}

[ -f "$DONE" ] && exit 0

if [ ! -f "$SETUP" ]; then
    log "waiting: no Styx Router token yet (enter it in the Styx Desktop app)"
    exit 0
fi

TOKEN="" MODEL="" SMALL_MODEL="" ROUTER_URL=""
while IFS='=' read -r key value; do
    case "$key" in
        token) TOKEN="$value" ;;
        model) MODEL="$value" ;;
        small_model) SMALL_MODEL="$value" ;;
        url) ROUTER_URL="$value" ;;
    esac
done < "$SETUP"
ROUTER_URL="${ROUTER_URL:-http://127.0.0.1:20128}"
MODEL="${MODEL:-claude-sonnet-4-5}"
SMALL_MODEL="${SMALL_MODEL:-claude-haiku-4-5}"
if [ -z "$TOKEN" ]; then
    log "waiting: setup file has no token"
    exit 0
fi

# Network may lag the desktop session; give DNS/loopback a short window.
i=0
while [ $i -lt 30 ]; do
    curl -fsS -m 5 -o /dev/null "https://claude.ai/install.sh" 2>/dev/null && break
    i=$((i + 1)); sleep 2
done

if [ -x "$CLAUDE_BIN" ]; then
    log "Claude Code already installed: $("$CLAUDE_BIN" --version 2>/dev/null)"
else
    log "installing Claude Code (official native installer)"
    if ! curl -fsSL https://claude.ai/install.sh | bash >> "$LOG" 2>&1; then
        log "install failed; will retry"
        exit 1
    fi
fi
if [ ! -x "$CLAUDE_BIN" ]; then
    log "install finished but $CLAUDE_BIN is missing; will retry"
    exit 1
fi

mkdir -p "$HOME/.claude"
if [ -f "$SETTINGS" ]; then
    cp "$SETTINGS" "$SETTINGS.bak.$(date +%Y%m%d%H%M%S)"
fi
json_escape() {
    printf '%s' "$1" | sed 's/\\/\\\\/g; s/"/\\"/g'
}
{
    printf '{\n  "env": {\n'
    printf '    "ANTHROPIC_BASE_URL": "%s",\n' "$(json_escape "$ROUTER_URL")"
    printf '    "ANTHROPIC_AUTH_TOKEN": "%s",\n' "$(json_escape "$TOKEN")"
    printf '    "ANTHROPIC_MODEL": "%s",\n' "$(json_escape "$MODEL")"
    printf '    "ANTHROPIC_SMALL_FAST_MODEL": "%s"\n' "$(json_escape "$SMALL_MODEL")"
    printf '  }\n}\n'
} > "$SETTINGS.tmp" && chmod 600 "$SETTINGS.tmp" && mv "$SETTINGS.tmp" "$SETTINGS"
log "wrote $SETTINGS (router $ROUTER_URL, model $MODEL)"

if curl -fsS -m 10 -H "Authorization: Bearer $TOKEN" "$ROUTER_URL/v1/models" >/dev/null 2>&1; then
    log "Styx Router reachable and token accepted"
else
    log "WARNING: router $ROUTER_URL/v1/models did not answer; settings kept, check Styx Router is running on the phone"
fi
unset TOKEN

rm -f "$SETUP"
printf 'done %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" > "$DONE"
log "done: run 'claude' in Terminal and send one real message to prove it"
exit 0
