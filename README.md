<p align="center">
  <img src="assets/styx-desktop-logo.svg" alt="Styx Desktop" width="96" height="96">
</p>

<h1 align="center">Styx Desktop</h1>

<p align="center">
  Native macOS on your Android phone, by Darren Labs.<br>
  Claude Code ready on first boot, already connected to Styx Router.
</p>

Styx Desktop runs a real Mac desktop inside an ordinary Android app. No flashing,
no root, no CPU emulation: macOS code runs directly on your phone's arm64 CPU,
the same architecture Apple Silicon Macs use. Plug into a USB-C monitor and the
Mac takes the big screen while your phone becomes the trackpad.

The point is a working desktop in your pocket, with your coding agent already
on it. Paste your [Styx Router](https://github.com/DarthSandD/styx-router) token
once in the app's Settings, boot macOS, and a bundled first-boot agent installs
Claude Code in the Mac and connects it to the router running on the same phone.
Open Terminal, type `claude`, start working. No setup script, no Anthropic
login dance.

## What you get

- **Native macOS** (27.2.1, presented as a MacBook Air M1): Finder, Dock,
  System Settings and Terminal, at native CPU speed.
- **Claude Code on first installation, automated.** Token once in
  **Settings → Apps → Claude Code + Styx Router**; the rest happens by itself
  on the next macOS boot. Details in
  [docs/first-boot-claude-code.md](docs/first-boot-claude-code.md).
- **Install Mac apps from DMGs.** Download one inside macOS or copy it to the
  Mac Downloads folder, open it in Finder, drag the app to Applications.
  Apple Silicon and universal apps are the target.
- **Hardware-accelerated graphics.** Metal runs on your phone's GPU through
  Vulkan, frames presented without a copy.
- **Your Android stays your Android.** Styx Desktop is an app. Switching away
  keeps the Mac running in the background; uninstalling removes it cleanly.
- **Internet through the phone.** The Mac shares Android's connection, and
  reaches services on the phone itself over loopback, which is how Claude Code
  talks to Styx Router at `127.0.0.1:20128`.

Other Apple systems (iOS, iPadOS, watchOS, tvOS, visionOS) ride along in the
same engine and can be added in **Settings → Device**, but the Mac desktop is
the product. That is where the defaults, testing and first-boot automation
point.

## Requirements

The in-app setup guide checks your device automatically. See
[KNOWN-ISSUES.md](KNOWN-ISSUES.md) for current device and GPU compatibility.

| Requirement | Details |
| --- | --- |
| **Phone** | arm64 with LSE atomics; developed and targeted first at the Samsung Galaxy S23 Ultra |
| **Kernel** | Linux 4.19+ without pointer authentication. With it, Linux 5.13+ or a kernel with PAC key control backported (e.g. Android 5.10 GKI) |
| **Memory** | 8 GB RAM recommended for macOS |
| **Free storage** | 65 GB free for macOS (about 14 GB of that is the firmware download) |
| **GPU** | Android 11 or later and a supported GPU ([KNOWN-ISSUES.md](KNOWN-ISSUES.md#gpu)). CPU rendering exists as a slow fallback |
| **Firmware** | macOS 27.2.1, downloaded from Apple's servers during setup. This repo and the app contain no Apple software; the firmware is Apple's, under Apple's license |

## Getting started

1. Download the latest `StyxDesktop-*.apk` from
   [Releases](https://github.com/DarthSandD/styx-desktop/releases/latest),
   install it, and open it.
2. Paste your Styx Router token in
   **Settings → Apps → Claude Code + Styx Router**. You can do this before or
   after macOS setup; either way it is picked up on the next Mac boot.
3. Choose macOS and follow the first-run setup guide:
   - **Check device:** processor, kernel, memory, storage and GPU.
   - **Allow processes:** lifts Android's child-process ("phantom process")
     limit and allows background running. The Mac is many processes inside one
     app, so this step is not optional.
   - **Get firmware:** downloads macOS (about 14 GB, resumable) from Apple's
     servers, or takes a firmware file already on your phone.
   - **Prepare:** unpacks and prepares the firmware on the phone.
4. **Boot.** macOS starts at its login window: sign in as `darwin` with the
   password `darwin`. The first boot runs the Claude Code setup in the
   background; give it a minute, then open Terminal and run `claude`.
5. **Go big screen** (optional): connect a USB-C monitor. macOS moves to the
   display and the phone becomes the trackpad.

## How it works

Android phones and Apple Silicon Macs share the arm64 architecture, so Styx
Desktop replaces only the kernel:

- **`ikernel` plays XNU.** Every system call macOS makes is intercepted via
  `seccomp` and answered by `ikernel`: BSD syscalls, Mach IPC, IOKit,
  kqueue, workqueues, the lot. It is an XNU personality in user space, not an
  emulator and not a virtual machine.
- **Real processes.** Each Mac process is a Linux process inside the app's
  sandbox, sharing kernel state through a shared memory arena. `launchd` is
  guest PID 1, exactly as on a real Mac.
- **Metal on your GPU.** The guest Metal driver forwards to a host process
  that translates Metal to Vulkan. On Adreno, a bundled Mesa Turnip driver
  fills the gaps in Qualcomm's Vulkan stack, no root needed.
- **Hardware described, not emulated.** Display, touch, keys, speaker,
  sensors and battery are exposed to macOS as its own devices through a fake
  IOKit registry built from the Apple device tree.
- **Firmware prepared on-device.** `tools/fwprep` downloads only the needed
  pieces of the IPSW, unpacks them, rebases the dyld shared cache, and
  fabricates a restored Data volume with Setup Assistant already finished.

For the deep version, see [docs/architecture.md](docs/architecture.md) and
[gpu/README.md](gpu/README.md).

## Honest limits

- macOS here is **experimental**. Some system services and apps do not run
  yet, and a phone's thermals and shared RAM are real limits unless docked.
- **Apple Silicon and universal apps** are the ones that run. Intel-only apps
  need Rosetta 2, which has no substrate here. Kernel extensions, Docker
  Desktop, Parallels and other virtualization tools are hard walls, as are
  Touch ID, Apple Pay and anything Secure Enclave backed.
- **No Mac App Store or iCloud sign-in** to count on: Apple Account
  verification fails in this environment. Bluetooth stays off in macOS.
- **Windows apps are a later phase**, through a Wine-style compatibility
  track. Native Windows OS is not promised and cannot come from this
  codebase: Windows runs on the NT kernel, not XNU.

## Development

Styx Desktop is maintained by Darren Labs with a daily improvement lane:
upstream changes are compared and ported every day, merged only when CI is
green, and the APK is rebuilt from the result.

| Document | Contents |
| --- | --- |
| [docs/building.md](docs/building.md) | Building from source and deploying from a computer |
| [docs/development.md](docs/development.md) | Tests, `ikernel` options and debugging |
| [docs/architecture.md](docs/architecture.md) | System internals and repository layout |
| [docs/first-boot-claude-code.md](docs/first-boot-claude-code.md) | The automated Claude Code + Styx Router first boot |
| [gpu/README.md](gpu/README.md) | Hardware rendering and the GPU build |
| [KNOWN-ISSUES.md](KNOWN-ISSUES.md) | Known issues, device requirements and GPU status |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Licensing rules, DCO sign-off and clean-room policy |

## Attribution and license

Styx Desktop is based on [iDroid](https://github.com/tiann/iDroid) by tiann,
whose `ikernel` engine makes running Apple's systems on Android possible.
This is an independent Darren Labs product with its own name, icon and
package (`dev.darrenlabs.styxdesktop`); it is not affiliated with or endorsed
by the iDroid project, Apple or Google. macOS, Mac and Apple Silicon are
trademarks of Apple Inc. Android is a trademark of Google LLC.

Free software under the GNU General Public License, version 3 or later
([LICENSE](LICENSE)). Each source file names its license on its first line.
The license grants no rights under trademark law to the name "iDroid" or that
project's picture ([TRADEMARKS.md](TRADEMARKS.md)). Other people's work in
the tree stays under its own license: `gpu/patches/` and `gpu/bundle/compat/`
are GPL-2.0-or-later OR LGPL-3.0-or-later, `tools/fwprep/aea/` is MIT.
