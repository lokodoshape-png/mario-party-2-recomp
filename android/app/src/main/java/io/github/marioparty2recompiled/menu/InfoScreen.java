package io.github.marioparty2recompiled.menu;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.text.StaticLayout;

import io.github.marioparty2recompiled.BuildConfig;
import io.github.marioparty2recompiled.R;

/** A sheet of text with buttons under it: the controls, and about. */
abstract class InfoScreen extends Screen {
    private final int heading;
    private final String[] texts;
    private final RectF sheet = new RectF();
    private final StaticLayout[] columns;
    private float inner = 0;

    InfoScreen(StartupManager menu, int heading, String... texts) {
        super(menu);
        this.heading = heading;
        this.texts = texts;
        columns = new StaticLayout[texts.length];
    }

    static final class Controls extends InfoScreen {
        Controls(StartupManager menu) {
            super(menu, R.string.menu_controls, menu.string(R.string.controls_touch), menu.string(R.string.controls_pad));
            add(R.string.controls_change, 0, ThemeManager.CONTROLS, ThemeManager.BLUE, () -> menu.settings("controls"));
            add(R.string.menu_back, 0, -1, ThemeManager.PURPLE, menu::back);
        }
    }

    static final class About extends InfoScreen {
        About(StartupManager menu) {
            super(menu, R.string.menu_about, menu.string(R.string.about_text).replace("%s", BuildConfig.VERSION_NAME), menu.string(R.string.about_credits));
            add(R.string.about_log, 0, ThemeManager.ABOUT, ThemeManager.GREEN, () -> menu.game.shareLog());
            add(R.string.menu_back, 0, -1, ThemeManager.PURPLE, menu::back);
        }
    }

    @Override
    void layout(float w, float h, float u, float left) {
        float width = Math.min(1160 * u, w - left * 2 - 70 * u);
        sheet.set((w - width) / 2, 112 * u, (w + width) / 2, 572 * u);
        inner = (width - 40 * u * (texts.length + 1)) / texts.length;
        for (int i = 0; i < texts.length; i++) {
            float size = 25 * u;
            do {
                columns[i] = menu.theme.paragraph(texts[i], size, inner, 0xFFF3E9FF);
                size -= u;
            } while (columns[i].getHeight() > sheet.height() - 60 * u && size > 14 * u);
        }
        items.get(0).at.set(w / 2 - 360 * u, 606 * u, w / 2 + 70 * u, 682 * u);
        items.get(1).at.set(w / 2 + 100 * u, 606 * u, w / 2 + 360 * u, 682 * u);
    }

    @Override
    void drawUnder(Canvas canvas, float w, float h, float u, float in) {
        heading(canvas, heading, w, u, in);
        canvas.save();
        canvas.translate(0, (1 - AnimationManager.overshoot(AnimationManager.part(in, 0, 0.7f))) * h);
        menu.theme.panel(canvas, sheet, u);
        for (int i = 0; i < columns.length; i++) {
            canvas.save();
            canvas.translate(sheet.left + 40 * u + i * (inner + 40 * u), sheet.top + 32 * u);
            columns[i].draw(canvas);
            canvas.restore();
        }
        canvas.restore();
    }
}
