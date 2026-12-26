package io.github.marioparty2recompiled.menu;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import io.github.marioparty2recompiled.R;

/** Whether to leave the app. */
final class ConfirmationDialog extends Screen {
    private final RectF box = new RectF();

    ConfirmationDialog(StartupManager menu) {
        super(menu);
        add(R.string.exit_stay, 0, ThemeManager.PLAY, ThemeManager.GREEN, menu::back);
        add(R.string.exit_leave, 0, ThemeManager.EXIT, ThemeManager.RED, () -> menu.game.exit());
    }

    @Override
    void layout(float w, float h, float u, float left) {
        box.set(w / 2 - 380 * u, 200 * u, w / 2 + 380 * u, 520 * u);
        items.get(0).at.set(w / 2 - 345 * u, 396 * u, w / 2 - 12 * u, 480 * u);
        items.get(1).at.set(w / 2 + 12 * u, 396 * u, w / 2 + 345 * u, 480 * u);
    }

    @Override
    void drawUnder(Canvas canvas, float w, float h, float u, float in) {
        ThemeManager theme = menu.theme;
        theme.panel(canvas, box, u);
        theme.picture(canvas, theme.dieBlue, w / 2, box.top - 12 * u, 120 * u, 1);
        theme.title(canvas, menu.string(R.string.exit_question), w / 2, box.top + 118 * u, 46 * u, 0xFFFFD84A, Paint.Align.CENTER, box.width() - 60 * u, 1);
        theme.title(canvas, menu.string(R.string.exit_text), w / 2, box.top + 162 * u, 26 * u, 0xFFFFFFFF, Paint.Align.CENTER, box.width() - 60 * u, 1);
    }
}
