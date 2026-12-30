// SPDX-License-Identifier: GPL-3.0-or-later
package dev.darrenlabs.styxdesktop;

public class FirstBootPromptPolicyTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) {
        long now = 1_800_000_000_000L;
        long day = FirstBootPromptPolicy.DAY_MS;
        // No token, never dismissed: prompt.
        check(FirstBootPromptPolicy.shouldPrompt(false, false, 0, now));
        // Token saved or setup done: never prompt.
        check(!FirstBootPromptPolicy.shouldPrompt(true, false, 0, now));
        check(!FirstBootPromptPolicy.shouldPrompt(false, true, 0, now));
        check(!FirstBootPromptPolicy.shouldPrompt(true, true, now - 2 * day, now));
        // Dismissed: quiet for a day, then prompt again.
        check(!FirstBootPromptPolicy.shouldPrompt(false, false, now, now));
        check(!FirstBootPromptPolicy.shouldPrompt(false, false, now - day + 1, now));
        check(FirstBootPromptPolicy.shouldPrompt(false, false, now - day, now));
        check(FirstBootPromptPolicy.shouldPrompt(false, false, now - 2 * day, now));
        System.out.println("FirstBootPromptPolicyTest passed");
    }
}
