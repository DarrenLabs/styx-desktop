#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
# Styx Desktop first boot: install Claude Code inside the macOS guest and connect
# it to Styx Router running on the same phone. Run in the guest's Terminal:
#
#   sh first-boot-claude-code.sh
#
# The guest shares Android's loopback network, so the router on the phone is at
# 127.0.0.1:20128 from inside macOS. Claude Code appends /v1/messages itself, so
# ANTHROPIC_BASE_URL is the router root with NO /v1 suffix.
#
# Environment (all optional):
#   STYX_ROUTER_TOKEN       router token; prompted for once if unset (never printed)
#   STYX_ROUTER_URL         default http://127.0.0.1:20128
#   ANTHROPIC_MODEL         model/combo name your Styx Router serves
#   ANTHROPIC_SMALL_FAST_MODEL  small/fast model name your Styx Router serves
# Replace the model placeholders below with names your router actually serves
# (check its panel or GET $STYX_ROUTER_URL/v1/models).
set -eu

ROUTER_URL="${STYX_ROUTER_URL:-http://127.0.0.1:20128}"
MODEL="${ANTHROPIC_MODEL:-claude-sonnet-4-5}"
SMALL_MODEL="${ANTHROPIC_SMALL_FAST_MODEL:-claude-haiku-4-5}"
CLAUDE_BIN="$HOME/.local/bin/claude"
SETTINGS="$HOME/.claude/settings.json"

# 1. Claude Code, native Apple Silicon build, no Node.js needed.
if [ -x "$CLAUDE_BIN" ]; then
    echo "Claude Code already installed: $("$CLAUDE_BIN" --version)"
else
    echo "Installing Claude Code (official native installer)..."
    curl -fsSL https://claude.ai/install.sh | bash
fi
case ":$PATH:" in
    *":$HOME/.local/bin:"*) ;;
    *) PATH="$HOME/.local/bin:$PATH"; export PATH ;;
esac

# 2. Router token: from the environment, or one silent prompt. Never hardcoded,
#    never echoed.
TOKEN="${STYX_ROUTER_TOKEN:-}"
if [ -z "$TOKEN" ]; then
    printf 'Styx Router token (input hidden): '
    if [ -t 0 ]; then
        stty -echo
        # shellcheck disable=SC2064
        trap "stty echo" EXIT INT TERM
    fi
    IFS= read -r TOKEN
    if [ -t 0 ]; then
        stty echo
        trap - EXIT INT TERM
        printf '\n'
    fi
fi
if [ -z "$TOKEN" ]; then
    echo "No token given; aborting before writing any settings." >&2
    exit 1
fi

# 3. Write ~/.claude/settings.json (backing up whatever was there first).
mkdir -p "$HOME/.claude"
if [ -f "$SETTINGS" ]; then
    BACKUP="$SETTINGS.bak.$(date +%Y%m%d%H%M%S)"
    cp "$SETTINGS" "$BACKUP"
    echo "Backed up existing settings to $BACKUP"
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
} > "$SETTINGS.tmp"
chmod 600 "$SETTINGS.tmp"
mv "$SETTINGS.tmp" "$SETTINGS"
echo "Wrote $SETTINGS (router $ROUTER_URL, model $MODEL)"

# 4. Verify: binary runs, router answers. A models list alone is not proof the
#    model answers, so the last step is a real message, run by you.
"$CLAUDE_BIN" --version
if curl -fsS -m 10 -H "Authorization: Bearer $TOKEN" "$ROUTER_URL/v1/models" >/dev/null; then
    echo "Styx Router reachable at $ROUTER_URL and token accepted."
else
    echo "WARNING: $ROUTER_URL/v1/models did not answer. Is Styx Router running" >&2
    echo "on the phone (DarrenCode / Styx Router app) and the token right?" >&2
fi
unset TOKEN

echo
echo "Next: run  claude  and send one real message. That first reply, plus one"
echo "tool call (ask it to read a file), is the proof the whole path works."
