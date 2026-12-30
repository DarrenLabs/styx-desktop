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
# Install does not wait for the token: Claude Code is installed on the first
# boot that has network, token or not. The router token is entered once in the
# Styx Desktop app on Android; the panel writes it to
# ~/Downloads/.styx-desktop-setup (key=value lines: token, model, small_model,
# optional url), and this agent writes the settings and verifies the router
# when the token arrives. The setup file is deleted only after setup succeeds.
# Nothing here hardcodes or logs the token.
#
# State the panel can surface, in ~/Downloads (shared with Android):
#   .styx-first-boot.log    what happened, newest last
#   .styx-first-boot.done   installed, settings written and router verified;
#                           the agent exits immediately after
# Installed but no token, or a failed install/network/router check: exit and
# retry next boot (a failure also retries this boot via launchd KeepAlive +
# throttle). Done is written only when all three steps have succeeded.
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

# Step 1: install Claude Code, token or not. Network may lag the desktop
# session; give DNS/loopback a short window.
if [ ! -x "$CLAUDE_BIN" ]; then
    i=0
    while [ $i -lt 30 ]; do
        curl -fsS -m 5 -o /dev/null "https://claude.ai/install.sh" 2>/dev/null && break
        i=$((i + 1)); sleep 2
    done
    log "installing Claude Code (official native installer)"
    if ! curl -fsSL https://claude.ai/install.sh | bash >> "$LOG" 2>&1; then
        log "install failed; will retry"
        exit 1
    fi
    if [ ! -x "$CLAUDE_BIN" ]; then
        log "install finished but $CLAUDE_BIN is missing; will retry"
        exit 1
    fi
    log "Claude Code installed: $("$CLAUDE_BIN" --version 2>/dev/null)"
fi

# Step 2: settings, once the token arrives from the panel.
TOKEN="" MODEL="" SMALL_MODEL="" ROUTER_URL=""
if [ -f "$SETUP" ]; then
    while IFS='=' read -r key value; do
        case "$key" in
            token) TOKEN="$value" ;;
            model) MODEL="$value" ;;
            small_model) SMALL_MODEL="$value" ;;
            url) ROUTER_URL="$value" ;;
        esac
    done < "$SETUP"
fi
if [ -z "$TOKEN" ]; then
    log "installed, waiting for token: enter your Styx Router token in the Styx Desktop app (Settings, Apps)"
    exit 0
fi
ROUTER_URL="${ROUTER_URL:-http://127.0.0.1:20128}"
MODEL="${MODEL:-claude-sonnet-4-5}"
SMALL_MODEL="${SMALL_MODEL:-claude-haiku-4-5}"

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

# Step 3: done only when the router actually answers with this token.
if ! curl -fsS -m 10 -H "Authorization: Bearer $TOKEN" "$ROUTER_URL/v1/models" >/dev/null 2>&1; then
    log "router check failed: $ROUTER_URL/v1/models did not answer; settings kept, will retry (check Styx Router is running on the phone)"
    unset TOKEN
    exit 1
fi
log "Styx Router reachable and token accepted"
unset TOKEN

rm -f "$SETUP"
printf 'done %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" > "$DONE"
log "done: run 'claude' in Terminal and send one real message to prove it"
exit 0
