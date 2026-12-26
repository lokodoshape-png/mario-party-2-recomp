package io.github.marioparty2recompiled.menu;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Random;

/** The menu's clock, its easings, and the coins and sparks that float over the scene. */
final class AnimationManager {
    private static final int COINS = 9, SPARKS = 34;

    private final ThemeManager theme;
    private final Random random = new Random(64);
    private final float[][] coins = new float[COINS][]; // x, y (parts of the screen), size, speed, phase
    private final float[][] sparks = new float[SPARKS][];
    private final RectF to = new RectF();
    private long last = 0;
    float time = 0; // seconds
    float step = 0; // since the last frame

    AnimationManager(ThemeManager theme) {
        this.theme = theme;
        for (int i = 0; i < COINS; i++) {
            coins[i] = new float[] { random.nextFloat(), random.nextFloat(), 26 + random.nextFloat() * 30, 0.025f + random.nextFloat() * 0.035f, random.nextFloat() * 12 };
        }
        for (int i = 0; i < SPARKS; i++) {
            sparks[i] = new float[] { random.nextFloat(), random.nextFloat(), 3 + random.nextFloat() * 7, 0.01f + random.nextFloat() * 0.03f, random.nextFloat() * 6 };
        }
    }

    void tick(long nanos) {
        step = last == 0 ? 0 : Math.min((nanos - last) / 1e9f, 0.05f);
        last = nanos;
        time += step;
    }

    /** Moves `from` towards `target`, all but there after about `seconds`, whatever the frame rate. */
    float approach(float from, float target, float seconds) {
        float moved = target + (from - target) * (float) Math.exp(-4 * step / seconds);
        return Math.abs(moved - target) < 0.001f ? target : moved;
    }

    static float part(float t, float from, float to) {
        return Math.max(0, Math.min(1, (t - from) / (to - from)));
    }

    static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    /** Past the end and back, as something that lands does. */
    static float overshoot(float t) {
        float u = t - 1;
        return 1 + 2.4f * u * u * u + 1.4f * u * u;
    }

    void sparks(Canvas canvas, float w, float h, float alpha) {
        for (float[] s : sparks) {
            float y = s[1] - time * s[3];
            y -= (float) Math.floor(y);
            float glow = 0.5f + 0.5f * (float) Math.sin(time * 2.2f + s[4]);
            theme.spark(canvas, s[0] * w + (float) Math.sin(time * 0.5f + s[4]) * h * 0.02f, y * h, s[2] * h / 720 * (0.6f + 0.6f * glow), alpha * (0.25f + 0.75f * glow));
        }
    }

    void coins(Canvas canvas, float w, float h, float alpha) {
        Paint paint = theme.image(alpha);
        for (float[] c : coins) {
            float y = c[1] + time * c[3];
            y -= (float) Math.floor(y);
            float size = c[2] * h / 720, x = c[0] * w + (float) Math.sin(time * 0.6f + c[4]) * h * 0.03f, top = (y * 1.2f - 0.1f) * h;
            to.set(x - size / 2, top - size / 2, x + size / 2, top + size / 2);
            theme.sprite(canvas, theme.coin, (int) (time * 14 + c[4]), to, paint);
        }
    }
}
