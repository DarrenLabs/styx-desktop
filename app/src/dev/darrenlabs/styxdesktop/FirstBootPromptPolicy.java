// SPDX-License-Identifier: GPL-3.0-or-later

package dev.darrenlabs.styxdesktop;

/**
 * When the Claude Code + Styx Router setup prompt may appear on launch: only
 * while no router token is saved and setup is not done, and at most once a
 * day after the person taps Later. Pure logic, so it is unit-tested on the
 * host (app/tests/FirstBootPromptPolicyTest.java).
 */
final class FirstBootPromptPolicy {
    static final long DAY_MS = 24L * 60 * 60 * 1000;

    private FirstBootPromptPolicy() { }

    static boolean shouldPrompt(boolean hasToken, boolean done, long dismissedAtMs, long nowMs) {
        if (hasToken || done) return false;
        if (dismissedAtMs <= 0) return true;
        return nowMs - dismissedAtMs >= DAY_MS;
    }
}
