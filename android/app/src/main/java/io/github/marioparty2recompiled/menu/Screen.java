package io.github.marioparty2recompiled.menu;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;

/** One of the menu's screens: its buttons, which one is chosen, and what it draws around them. */
abstract class Screen {
    static final class Item {
        String label, detail;
        final int icon, color;
        final Runnable action;
        final RectF at = new RectF();
        float chosen = 0, pressed = 0;

        Item(String label, String detail, int icon, int color, Runnable action) {
            this.label = label;
            this.detail = detail;
            this.icon = icon;
            this.color = color;
            this.action = action;
        }
    }

    final StartupManager menu;
    final List<Item> items = new ArrayList<>();
    int chosen = 0;
    Item held = null;

    Screen(StartupManager menu) {
        this.menu = menu;
    }

    Item add(int label, int detail, int icon, int color, Runnable action) {
        Item item = new Item(menu.string(label), detail == 0 ? null : menu.string(detail), icon, color, action);
        items.add(item);
        return item;
    }

    /** Places the items: w and h are the screen's size, u a 720th of its height, `left` where the cutout ends. */
    abstract void layout(float w, float h, float u, float left);

    /** What is under the buttons. `in` goes from 0 to 1 as the screen comes in. */
    void drawUnder(Canvas canvas, float w, float h, float u, float in) {}

    /** Whether the scene behind is dimmed, for a screen with things to read. */
    boolean dims() {
        return true;
    }

    void refresh() {}

    void draw(Canvas canvas, float w, float h, float u, float in) {
        AnimationManager animation = menu.animation;
        drawUnder(canvas, w, h, u, in);
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            item.chosen = animation.approach(item.chosen, i == chosen ? 1 : 0, 0.16f);
            item.pressed = animation.approach(item.pressed, item == held ? 1 : 0, 0.07f);
            float t = AnimationManager.part(in, 0.05f * i, 0.05f * i + 0.6f);
            float slide = (1 - AnimationManager.overshoot(t)) * -260 * u;
            canvas.save();
            canvas.translate(slide, 0);
            drawItem(canvas, item, u);
            canvas.restore();
        }
    }

    void drawItem(Canvas canvas, Item item, float u) {
        ThemeManager theme = menu.theme;
        RectF r = item.at;
        canvas.save();
        float scale = 1 + 0.045f * item.chosen;
        canvas.scale(scale, scale, r.centerX(), r.centerY());
        theme.button(canvas, r, item.color, item.chosen, item.pressed, u);
        float down = 9 * u * item.pressed, x = r.left + 26 * u;
        if (item.icon >= 0) {
            float size = Math.min(r.height() * 1.12f, 104 * u), wobble = (float) Math.sin(menu.animation.time * 5) * 7 * item.chosen;
            float cx = r.left + 14 * u + size / 2, cy = r.centerY() + down;
            canvas.save();
            canvas.rotate(wobble, cx, cy);
            theme.picture(canvas, theme.icon(item.icon), cx, cy, size * (1 + 0.1f * item.chosen), 1);
            canvas.restore();
            x = r.left + 26 * u + size;
        }
        float most = r.right - x - 22 * u, size = Math.min(36 * u, r.height() * 0.46f);
        if (item.detail == null) {
            theme.title(canvas, item.label, x, r.centerY() + down + size * 0.35f, size, 0xFFFFFFFF, Paint.Align.LEFT, most, 1);
        } else {
            size = Math.min(31 * u, r.height() * 0.36f);
            theme.title(canvas, item.label, x, r.centerY() + down - 3 * u, size, 0xFFFFFFFF, Paint.Align.LEFT, most, 1);
            theme.title(canvas, item.detail, x, r.centerY() + down + size * 0.95f, size * 0.68f, 0xFFFFF0B8, Paint.Align.LEFT, most, 1);
        }
        canvas.restore();
    }

    /** The nearest item on that side of the chosen one, or the one it started from around the other end. */
    void move(int dx, int dy) {
        if (items.isEmpty()) {
            return;
        }
        RectF from = items.get(chosen).at;
        int best = -1, far = chosen;
        float least = Float.MAX_VALUE, most = 0;
        for (int i = 0; i < items.size(); i++) {
            RectF at = items.get(i).at;
            float ahead = (at.centerX() - from.centerX()) * dx + (at.centerY() - from.centerY()) * dy;
            float aside = Math.abs((at.centerX() - from.centerX()) * dy) + Math.abs((at.centerY() - from.centerY()) * dx);
            if (ahead > 2 && ahead + aside * 2.5f < least) {
                least = ahead + aside * 2.5f;
                best = i;
            }
            if (-ahead > 2 && aside < at.width() / 2 && -ahead > most) {
                most = -ahead;
                far = i;
            }
        }
        choose(best >= 0 ? best : far);
    }

    void choose(int i) {
        if (i != chosen) {
            chosen = i;
            menu.audio.play(AudioManager.Sound.MOVE);
        }
    }

    void column(float left, float top, float width, float height, float gap) {
        for (int i = 0; i < items.size(); i++) {
            items.get(i).at.set(left, top + i * (height + gap), left + width, top + i * (height + gap) + height);
        }
    }

    void grid(int columns, float left, float top, float width, float height, float gap) {
        for (int i = 0; i < items.size(); i++) {
            float x = left + (i % columns) * (width + gap), y = top + (i / columns) * (height + gap);
            items.get(i).at.set(x, y, x + width, y + height);
        }
    }

    void heading(Canvas canvas, int label, float w, float u, float in) {
        float drop = (1 - AnimationManager.overshoot(AnimationManager.part(in, 0, 0.6f))) * -120 * u;
        menu.theme.title(canvas, menu.string(label), w / 2, 82 * u + drop, 58 * u, 0xFFFFD84A, Paint.Align.CENTER, w * 0.8f, 1);
    }
}
