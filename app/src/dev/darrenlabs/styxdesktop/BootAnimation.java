// SPDX-License-Identifier: GPL-3.0-or-later

package dev.darrenlabs.styxdesktop;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * What the panel shows while the guest is not there yet: the Styx Desktop mark, a
 * desktop window over the river Styx, in the Styx colours (cyan, violet, deep ink).
 * It fades and settles in, the wave draws itself across the window, and then the
 * window dots breathe while it waits. The launcher icon is this picture
 * (tools/gen_logo.py draws the same window and wave; change them together).
 *
 * Styx Desktop is a fork of iDroid; this mark is its own and replaces the upstream
 * picture, which TRADEMARKS.md reserves to that project.
 *
 * The picture is a function of the time alone and is drawn in its own units: the
 * window is WIDTH wide, its middle at x = 0, y grows downwards.
 */
final class BootAnimation {
    /** Seconds after which the intro has played; from then on the picture only idles. */
    static final float INTRO = 1.6f;
    /** The window's width and how far it reaches above and below the origin. */
    static final float WIDTH = 232, TOP = -92, BOTTOM = 92;

    private static final int CYAN = 0xFF5EE7FF, VIOLET = 0xFFA78BFA, INK = 0xFF0B1226;

    private static final float HALF = 116, WIN_TOP = -92, WIN_BOTTOM = 92, CORNER = 26;
    private static final float BAR_Y = -34, DOT_X = -82, DOT_GAP = 36, DOT = 10;
    private static final float BREATH = 2.8f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wave = new Path();

    BootAnimation() {
        // The river across the window's lower half, as in tools/gen_logo.py.
        wave.moveTo(-72, 34);
        wave.cubicTo(-44, -2, -20, 66, 12, 34);
        wave.cubicTo(36, 10, 56, 26, 76, 14);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
    }

    /** Draws the picture at `t` seconds, its origin at (cx, cy), `unit` pixels to a unit. */
    void draw(Canvas c, float cx, float cy, float unit, float t) {
        c.save();
        c.translate(cx, cy);
        c.scale(unit, unit);
        float in = cubicOut(seg(t, 0, 0.7f));
        float grow = 0.94f + 0.06f * in;
        c.scale(grow, grow);
        int alpha = (int) (255 * in);

        fill.setColor(INK);
        fill.setAlpha(alpha);
        c.drawRoundRect(-HALF, WIN_TOP, HALF, WIN_BOTTOM, CORNER, CORNER, fill);
        stroke.setColor(CYAN);
        stroke.setAlpha(alpha);
        stroke.setStrokeWidth(13);
        c.drawRoundRect(-HALF, WIN_TOP, HALF, WIN_BOTTOM, CORNER, CORNER, stroke);
        stroke.setStrokeWidth(9);
        c.drawLine(-HALF, BAR_Y, HALF, BAR_Y, stroke);

        float breath = t < INTRO ? 1 : 0.75f + 0.25f * (float) Math.sin(2 * Math.PI * (t - INTRO) / BREATH);
        fill.setColor(VIOLET);
        fill.setAlpha((int) (alpha * breath));
        for (int i = 0; i < 2; i++)
            c.drawCircle(DOT_X + i * DOT_GAP, (WIN_TOP + BAR_Y) / 2, DOT, fill);

        // The wave draws itself in, left to right, behind a moving clip.
        float drawn = smooth(seg(t, 0.35f, 1.35f));
        if (drawn > 0) {
            c.save();
            c.clipRect(-HALF, BAR_Y, -HALF + 2 * HALF * drawn, WIN_BOTTOM);
            stroke.setColor(VIOLET);
            stroke.setAlpha(alpha);
            stroke.setStrokeWidth(17);
            c.drawPath(wave, stroke);
            c.restore();
        }
        c.restore();
    }

    private static float seg(float t, float from, float to) {
        return Math.max(0, Math.min(1, (t - from) / (to - from)));
    }

    private static float smooth(float u) {
        return u * u * (3 - 2 * u);
    }

    private static float cubicOut(float u) {
        return 1 - (1 - u) * (1 - u) * (1 - u);
    }
}
