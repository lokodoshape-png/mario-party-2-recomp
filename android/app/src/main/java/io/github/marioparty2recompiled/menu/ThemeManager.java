package io.github.marioparty2recompiled.menu;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import io.github.marioparty2recompiled.R;

/**
 * How the menu looks: its pictures (rendered for the project from shapes of its own, nothing of the game's), its font,
 * and the pieces every screen is drawn from. Sizes are in 720ths of the screen's height.
 */
final class ThemeManager {
    static final int GOLD = 0xFFFFB400, BLUE = 0xFF1E7BFF, RED = 0xFFF0284A, GREEN = 0xFF1DB954, PURPLE = 0xFF8A3FFC,
        ORANGE = 0xFFFF7A1A, TEAL = 0xFF12B5C9;
    private static final int INK = 0xFF2A1160;

    static final int COIN_FRAMES = 12, STAR_FRAMES = 16;
    private static final int[] PICTURES = {
        R.drawable.menu_clouds, R.drawable.menu_far, R.drawable.menu_main, R.drawable.menu_logo, R.drawable.menu_coin, R.drawable.menu_star,
        R.drawable.menu_die_red, R.drawable.menu_die_blue, R.drawable.icon_play, R.drawable.icon_modes, R.drawable.icon_settings,
        R.drawable.icon_controls, R.drawable.icon_about, R.drawable.icon_exit, R.drawable.icon_rom, R.drawable.icon_mods, R.drawable.icon_lang,
    };

    Bitmap clouds, far, main, logo, coin, star, dieRed, dieBlue;
    private final Bitmap[] icons = new Bitmap[9];
    static final int PLAY = 0, MODES = 1, SETTINGS = 2, CONTROLS = 3, ABOUT = 4, EXIT = 5, ROM = 6, MODS = 7, LANGUAGE = 8;

    volatile int loaded = 0; // of PICTURES
    static final int TOTAL = PICTURES.length;

    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blur = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sparkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Rect from = new Rect();
    private final RectF box = new RectF();
    private Shader sky;
    private float skyHeight = 0;

    ThemeManager(Context context) {
        Typeface font = context.getResources().getFont(R.font.lilita_one);
        text.setTypeface(font);
        sparkPaint.setShader(new RadialGradient(0, 0, 1, new int[] { 0xFFFFFFFF, 0xB0FFE9A8, 0x00FFD060 }, new float[] { 0, 0.25f, 1 }, Shader.TileMode.CLAMP));
        blur.setMaskFilter(new BlurMaskFilter(18, BlurMaskFilter.Blur.NORMAL));
    }

    /** Decodes the pictures, counting them in `loaded`: off the UI thread. */
    void load(Resources resources) {
        Bitmap[] all = new Bitmap[TOTAL];
        for (int i = 0; i < TOTAL; i++) {
            all[i] = BitmapFactory.decodeResource(resources, PICTURES[i]);
            if (i == TOTAL - 1) {
                clouds = all[0]; far = all[1]; main = all[2]; logo = all[3]; coin = all[4]; star = all[5]; dieRed = all[6]; dieBlue = all[7];
                System.arraycopy(all, 8, icons, 0, icons.length);
            }
            loaded = i + 1;
        }
    }

    Paint image(float alpha) {
        image.setAlpha(Math.round(255 * Math.max(0, Math.min(1, alpha))));
        return image;
    }

    Bitmap icon(int which) {
        return icons[which];
    }

    /** Frame `n` of a strip of square frames. */
    void sprite(Canvas canvas, Bitmap strip, int n, RectF to, Paint paint) {
        int size = strip.getHeight(), frames = strip.getWidth() / size;
        int x = Math.floorMod(n, frames) * size;
        from.set(x, 0, x + size, size);
        canvas.drawBitmap(strip, from, to, paint);
    }

    void picture(Canvas canvas, Bitmap bitmap, float cx, float cy, float height, float alpha) {
        float w = height * bitmap.getWidth() / bitmap.getHeight();
        box.set(cx - w / 2, cy - height / 2, cx + w / 2, cy + height / 2);
        canvas.drawBitmap(bitmap, null, box, image(alpha));
    }

    void spark(Canvas canvas, float x, float y, float r, float alpha) {
        sparkPaint.setAlpha(Math.round(255 * Math.max(0, Math.min(1, alpha))));
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(r, r);
        canvas.drawCircle(0, 0, 1, sparkPaint);
        canvas.restore();
    }

    void sky(Canvas canvas, float w, float h) {
        if (sky == null || skyHeight != h) {
            skyHeight = h;
            sky = new LinearGradient(0, 0, 0, h, new int[] { 0xFF1D1270, 0xFF5B2C9E, 0xFFD8569C, 0xFFFFA58F }, new float[] { 0, 0.4f, 0.78f, 1 }, Shader.TileMode.CLAMP);
        }
        fill.setShader(sky);
        fill.setAlpha(255);
        canvas.drawRect(0, 0, w, h, fill);
        fill.setShader(null);
    }

    static int mix(int a, int b, float t) {
        return Color.argb(Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t), Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
            Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    /** A thick, glossy button. `chosen` lights it and `pressed` pushes it into its own depth, both 0 to 1. */
    void button(Canvas canvas, RectF r, int color, float chosen, float pressed, float u) {
        float round = Math.min(r.height() / 2, 26 * u), depth = 9 * u, down = depth * pressed;
        if (chosen > 0.01f) {
            blur.setColor(0xFFFFE27A);
            blur.setAlpha(Math.round(200 * chosen));
            box.set(r.left - 5 * u, r.top - 3 * u, r.right + 5 * u, r.bottom + depth + 4 * u);
            canvas.drawRoundRect(box, round, round, blur);
        }
        fill.setColor(mix(color, 0xFF12053A, 0.55f));
        box.set(r.left, r.top + depth, r.right, r.bottom + depth);
        canvas.drawRoundRect(box, round, round, fill);
        box.set(r.left, r.top + down, r.right, r.bottom + down);
        fill.setColor(mix(0xFFFFFFFF, 0xFFFFE27A, chosen));
        canvas.drawRoundRect(box, round, round, fill);
        float edge = 4 * u;
        box.inset(edge, edge);
        fill.setShader(new LinearGradient(0, box.top, 0, box.bottom, mix(color, 0xFFFFFFFF, 0.24f + 0.12f * chosen), mix(color, 0xFF12053A, 0.12f), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(box, round - edge, round - edge, fill);
        fill.setShader(null);
        fill.setColor(0x4CFFFFFF);
        box.set(box.left + 10 * u, box.top + 4 * u, box.right - 10 * u, box.top + box.height() * 0.4f);
        canvas.drawRoundRect(box, round * 0.6f, round * 0.6f, fill);
    }

    /** The sheet a screen's text stands on. */
    void panel(Canvas canvas, RectF r, float u) {
        float round = 34 * u;
        fill.setColor(0x661A0A4A);
        box.set(r.left, r.top + 10 * u, r.right, r.bottom + 10 * u);
        canvas.drawRoundRect(box, round, round, fill);
        fill.setColor(0xFFFFFFFF);
        canvas.drawRoundRect(r, round, round, fill);
        box.set(r);
        box.inset(6 * u, 6 * u);
        fill.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xF23B1C8F, 0xF2241063, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(box, round - 6 * u, round - 6 * u, fill);
        fill.setShader(null);
    }

    void bar(Canvas canvas, RectF r, float part, float u) {
        float round = r.height() / 2;
        fill.setColor(0xFFFFFFFF);
        canvas.drawRoundRect(r, round, round, fill);
        box.set(r);
        box.inset(4 * u, 4 * u);
        fill.setColor(INK);
        canvas.drawRoundRect(box, round, round, fill);
        box.right = box.left + Math.max(box.height(), box.width() * part);
        fill.setShader(new LinearGradient(0, box.top, 0, box.bottom, 0xFFFFE066, 0xFFFF9500, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(box, round, round, fill);
        fill.setShader(null);
    }

    void shade(Canvas canvas, float w, float h, int color, float alpha) {
        fill.setColor(color);
        fill.setAlpha(Math.round(255 * Math.max(0, Math.min(1, alpha))));
        canvas.drawRect(0, 0, w, h, fill);
        fill.setAlpha(255);
    }

    float width(String s, float size) {
        text.setTextSize(size);
        return text.measureText(s);
    }

    /** One line with a dark outline, its baseline at y, made smaller if it is wider than `most`. */
    void title(Canvas canvas, String s, float x, float y, float size, int color, Paint.Align align, float most, float alpha) {
        text.setTextSize(size);
        float w = text.measureText(s);
        if (w > most) {
            size *= most / w;
            text.setTextSize(size);
        }
        text.setTextAlign(align);
        text.setStyle(Paint.Style.STROKE);
        text.setStrokeJoin(Paint.Join.ROUND);
        text.setStrokeWidth(size * 0.2f);
        text.setColor(INK);
        text.setAlpha(Math.round(255 * alpha));
        canvas.drawText(s, x, y + size * 0.04f, text);
        text.setStyle(Paint.Style.FILL);
        text.setColor(color);
        text.setAlpha(Math.round(255 * alpha));
        canvas.drawText(s, x, y, text);
    }

    StaticLayout paragraph(String s, float size, float width, int color) {
        TextPaint paint = new TextPaint(text);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(size);
        paint.setColor(color);
        return StaticLayout.Builder.obtain(s, 0, s.length(), paint, Math.max(1, Math.round(width))).setLineSpacing(0, 1.12f)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
    }
}
