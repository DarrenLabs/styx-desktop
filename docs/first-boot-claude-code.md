# First boot: Claude Code, pre-connected to Styx Router

Styx Desktop's first-installation promise is automated in the app: paste your
Styx Router token once in Styx Desktop Settings (Apps, "Claude Code + Styx
Router"), boot macOS, and a bundled first-boot agent installs Claude Code in
the Mac and connects it to Styx Router on the same phone. No Terminal, no
Anthropic login, no manual config editing. The settings row shows the agent's
status, from its log in Mac Downloads.

How the automation is wired, using the codebase's existing mechanisms: the
agent script (`guest/firstboot/styx-first-boot.sh`) ships in the APK under
`assets/daemons-mac/`, `GuestFiles` stages it to `/usr/libexec/styx-first-boot`
at every macOS boot, and fwprep registers it as a LaunchDaemon job
(`dev.darrenlabs.styxdesktop.firstboot`, run at load as user `darwin`) in
launchd's cache, like the other guest daemons. The panel passes the token
through Mac Downloads as `.styx-desktop-setup`; the agent reads it, deletes it
after setup succeeds, writes `.styx-first-boot.log` and a
`.styx-first-boot.done` marker beside it, and retries on the next boot if the
network or install failed. Saving a fresh token in Settings re-arms it.

The manual script below remains as the fallback/debug path, with the same
logic.

## Before you start

- Styx Desktop installed, macOS guest set up and booted, signed in at LoginWindow
  as `darwin` / `darwin` (change the password after).
- Styx Router running on the phone (DarrenCode / the Styx Router app), with at
  least one model or combo configured and its token at hand.
- About 65 GB free on the phone for the macOS guest, charger plugged in for the
  first boot.

## Why this works

The macOS guest shares Android's loopback network, so a service listening on the
phone is reachable from inside macOS at `127.0.0.1`. Styx Router listens on port
20128, so from the guest it is `http://127.0.0.1:20128`. Claude Code appends
`/v1/messages` to its base URL itself, so `ANTHROPIC_BASE_URL` is the router
root with **no** `/v1` suffix (clients that want `/v1`, like Hermes, differ).

Claude Code's native macOS installer needs no Node.js and ships an Apple Silicon
build, which runs natively on the phone's arm64 CPU under ikernel, the same way
the rest of macOS user space does.

## Manual fallback: run it yourself

Copy `scripts/first-boot-claude-code.sh` into the guest (for example through the
Mac Downloads folder), then in the guest's Terminal:

```sh
sh first-boot-claude-code.sh
```

It will:

1. Install Claude Code via the official native installer
   (`curl -fsSL https://claude.ai/install.sh | bash`) if `~/.local/bin/claude`
   is missing. Re-running is safe.
2. Ask once for the Styx Router token (input hidden, never printed, never
   hardcoded), or take it from `$STYX_ROUTER_TOKEN`.
3. Back up any existing `~/.claude/settings.json`, then write a fresh one
   (mode 600) with `ANTHROPIC_BASE_URL`, `ANTHROPIC_AUTH_TOKEN`,
   `ANTHROPIC_MODEL`, and `ANTHROPIC_SMALL_FAST_MODEL`.
4. Verify `claude --version` and that the router answers `GET /v1/models`
   with the token.

Set the model names to ones your router actually serves, either by editing the
placeholders in the script or before running it:

```sh
ANTHROPIC_MODEL=<your-combo> ANTHROPIC_SMALL_FAST_MODEL=<your-fast-model> \
  sh first-boot-claude-code.sh
```

`STYX_ROUTER_URL` overrides the router address if it ever runs elsewhere
(a PC on the LAN, a tunnel); the default is the same-phone loopback.

## Proof, not just setup

A version string and a models list do not prove the path works. The acceptance
test, every release:

1. `claude --version` prints a version.
2. `curl` to `$STYX_ROUTER_URL/v1/models` with the token succeeds (the script
   checks this).
3. `claude` starts, one real message gets a real reply through Styx Router.
4. One tool call works (ask Claude Code to read or write a test file, or run a
   shell command) — this exercises subprocesses and the filesystem, not just
   the network.
5. Restart the guest and confirm Claude Code and the router config persist.

## Honest status

This exact combination — Claude Code inside the macOS guest, routed through
Styx Router on the same phone — is the fork's target and acceptance test. Until
step 5 above has passed on a real S23 Ultra, treat it as expected-to-work from
the architecture (native arm64 binary, working Terminal and network, shared
loopback), not as proven. Known risk points if it misbehaves: JavaScriptCore
JIT behaviour under ikernel, PTY handling, and subprocess execution.
