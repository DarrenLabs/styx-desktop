// SPDX-License-Identifier: GPL-3.0-or-later

package dev.darrenlabs.styxdesktop;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Styx Desktop's first-boot promise, panel side: Darren pastes his Styx Router
 * token once here, and the guest agent (guest/firstboot/styx-first-boot.sh, run
 * at macOS load by a LaunchDaemon job fwprep registers) installs Claude Code and
 * connects it to the router on this phone. The token travels through Mac
 * Downloads, the folder both sides already share, as .styx-desktop-setup; the
 * agent deletes that file after setup succeeds and reports through
 * .styx-first-boot.log / .styx-first-boot.done in the same folder.
 *
 * Storage is app-private SharedPreferences: this codebase has no AndroidX, so no
 * EncryptedSharedPreferences. TODO: wrap the token with an Android Keystore key
 * before this ships beyond Darren's own phone. The token is never logged.
 */
final class StyxFirstBoot {
    private static final String PREFS = "styx-first-boot";
    private static final String KEY_TOKEN = "router_token";
    private static final String KEY_MODEL = "model";
    private static final String KEY_SMALL_MODEL = "small_model";
    private static final String KEY_PROMPT_DISMISSED = "prompt_dismissed_at";
    static final String SETUP_FILE = ".styx-desktop-setup";
    static final String LOG_FILE = ".styx-first-boot.log";
    static final String DONE_FILE = ".styx-first-boot.done";

    private StyxFirstBoot() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static boolean hasToken(Context c) {
        return !prefs(c).getString(KEY_TOKEN, "").isEmpty();
    }

    private static boolean isDone(Context c) {
        File downloads = IosFiles.macDownloads(c);
        return downloads != null && new File(downloads, DONE_FILE).isFile();
    }

    /**
     * One line for the settings row, always saying what to do next: paste the
     * token, boot macOS, or nothing (done). A failed agent run shows its reason.
     */
    static String status(Context c) {
        File downloads = IosFiles.macDownloads(c);
        if (downloads != null && new File(downloads, DONE_FILE).isFile())
            return c.getString(R.string.styx_first_boot_done);
        String last = downloads != null ? lastLogLine(new File(downloads, LOG_FILE)) : null;
        if (!hasToken(c)) {
            if (last != null && last.contains("installed, waiting for token"))
                return c.getString(R.string.styx_first_boot_installed_waiting);
            return c.getString(R.string.styx_first_boot_no_token);
        }
        if (downloads == null)
            return c.getString(R.string.styx_first_boot_no_mac);
        if (last != null && (last.contains("failed") || last.contains("did not answer")))
            return c.getString(R.string.styx_first_boot_failed, last);
        return c.getString(R.string.styx_first_boot_waiting);
    }

    /**
     * First-run surfacing: while no token is saved, offer setup on launch, at
     * most once a day after Later. The settings row stays reachable always;
     * this only makes sure nobody has to go looking for it.
     */
    static void maybePromptOnLaunch(Activity a) {
        if (a.isFinishing() || a.isDestroyed()) return;
        long dismissed = prefs(a).getLong(KEY_PROMPT_DISMISSED, 0);
        if (!FirstBootPromptPolicy.shouldPrompt(hasToken(a), isDone(a), dismissed,
                System.currentTimeMillis())) return;
        boolean macInstalled = Device.MAC.installed(a);
        Dialogs.builder(a)
                .setTitle(R.string.styx_first_boot_title)
                .setMessage(macInstalled
                        ? R.string.styx_first_boot_prompt_body_mac
                        : R.string.styx_first_boot_prompt_body)
                .setPositiveButton(R.string.styx_first_boot_prompt_paste,
                        (d, w) -> prompt(a, () -> { }))
                .setNegativeButton(R.string.styx_first_boot_prompt_later,
                        (d, w) -> prefs(a).edit()
                                .putLong(KEY_PROMPT_DISMISSED, System.currentTimeMillis())
                                .apply())
                .setOnCancelListener(d -> prefs(a).edit()
                        .putLong(KEY_PROMPT_DISMISSED, System.currentTimeMillis())
                        .apply())
                .show();
    }

    private static String lastLogLine(File log) {
        try {
            byte[] bytes = Files.readAllBytes(log.toPath());
            String text = new String(bytes, StandardCharsets.UTF_8).trim();
            int cut = text.lastIndexOf('\n');
            String last = cut >= 0 ? text.substring(cut + 1) : text;
            return last.isEmpty() ? null : last;
        } catch (IOException e) {
            return null;
        }
    }

    /** Writes the setup file the guest agent reads; false when macOS is not set up yet. */
    static boolean writeSetupFile(Context c) {
        File downloads = IosFiles.macDownloads(c);
        if (downloads == null || new File(downloads, DONE_FILE).isFile()) return false;
        SharedPreferences p = prefs(c);
        if (p.getString(KEY_TOKEN, "").isEmpty()) return false;
        String body = "token=" + p.getString(KEY_TOKEN, "") + "\n"
                + "model=" + p.getString(KEY_MODEL, "") + "\n"
                + "small_model=" + p.getString(KEY_SMALL_MODEL, "") + "\n";
        File tmp = new File(downloads, SETUP_FILE + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(body.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            return false;
        }
        tmp.setReadable(false, false);
        tmp.setReadable(true, true);
        tmp.setWritable(false, false);
        tmp.setWritable(true, true);
        return tmp.renameTo(new File(downloads, SETUP_FILE));
    }

    /** The one-time token/model form. Saving re-arms the agent on the next Mac boot. */
    static void prompt(Activity a, Runnable onSaved) {
        SharedPreferences p = prefs(a);
        LinearLayout form = new LinearLayout(a);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(a, 24);
        form.setPadding(pad, dp(a, 8), pad, dp(a, 4));

        TextView note = new TextView(a);
        note.setText(R.string.styx_first_boot_note);
        note.setTextColor(0xFF8E8E93);
        note.setTextSize(13);
        form.addView(note);

        EditText token = field(a, R.string.styx_first_boot_token, p.getString(KEY_TOKEN, ""));
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(token, topMargin(a, 12));
        EditText model = field(a, R.string.styx_first_boot_model, p.getString(KEY_MODEL, ""));
        form.addView(model, topMargin(a, 8));
        EditText small = field(a, R.string.styx_first_boot_small_model,
                p.getString(KEY_SMALL_MODEL, ""));
        form.addView(small, topMargin(a, 8));

        Dialogs.builder(a)
                .setTitle(R.string.styx_first_boot_title)
                .setView(form)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    p.edit()
                            .putString(KEY_TOKEN, token.getText().toString().trim())
                            .putString(KEY_MODEL, model.getText().toString().trim())
                            .putString(KEY_SMALL_MODEL, small.getText().toString().trim())
                            .apply();
                    // A fresh token re-arms setup even if a previous run finished.
                    File downloads = IosFiles.macDownloads(a);
                    if (downloads != null) new File(downloads, DONE_FILE).delete();
                    boolean written = writeSetupFile(a);
                    Toast.makeText(a, written
                            ? R.string.styx_first_boot_saved
                            : R.string.styx_first_boot_no_mac, Toast.LENGTH_LONG).show();
                    onSaved.run();
                })
                .show();
    }

    private static EditText field(Activity a, int hint, String value) {
        EditText input = new EditText(a);
        input.setHint(hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(0xFF8E8E93);
        input.setText(value);
        input.setBackgroundResource(R.drawable.dialog_input_bg);
        int pad = dp(a, 14);
        input.setPadding(pad, dp(a, 12), pad, dp(a, 12));
        return input;
    }

    private static LinearLayout.LayoutParams topMargin(Activity a, int topDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(a, topDp);
        return params;
    }

    private static int dp(Activity a, int value) {
        return Math.round(value * a.getResources().getDisplayMetrics().density);
    }
}
