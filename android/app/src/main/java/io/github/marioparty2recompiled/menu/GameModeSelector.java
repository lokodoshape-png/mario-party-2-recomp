package io.github.marioparty2recompiled.menu;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.text.StaticLayout;

import io.github.marioparty2recompiled.R;

/**
 * What there is to play, and a button that starts the game. The mode itself is chosen inside the game, which has no way
 * to be started in one, so the cards tell about them and say so.
 */
final class GameModeSelector extends Screen {
    private static final int[][] MODES = {
        { R.string.mode_boards, R.string.mode_boards_text, 0 }, { R.string.mode_minigames, R.string.mode_minigames_text, 1 },
        { R.string.mode_friends, R.string.mode_friends_text, 2 },
    };
    private final StaticLayout[] texts = new StaticLayout[MODES.length];
    private final RectF[] cards = { new RectF(), new RectF(), new RectF() };
    private StaticLayout note;

    GameModeSelector(StartupManager menu) {
        super(menu);
        add(R.string.menu_play, 0, ThemeManager.PLAY, ThemeManager.GOLD, menu::play);
        add(R.string.menu_back, 0, -1, ThemeManager.PURPLE, menu::back);
    }

    @Override
    void layout(float w, float h, float u, float left) {
        float gap = 26 * u, width = Math.min(370 * u, (w - left * 2 - 60 * u - gap * 2) / 3), x = (w - width * 3 - gap * 2) / 2;
        for (int i = 0; i < cards.length; i++) {
            cards[i].set(x + i * (width + gap), 118 * u, x + i * (width + gap) + width, 500 * u);
            texts[i] = menu.theme.paragraph(menu.string(MODES[i][1]), 24 * u, width - 52 * u, 0xFFF3E9FF);
        }
        note = menu.theme.paragraph(menu.string(R.string.modes_note), 22 * u, width * 3 + gap * 2, 0xFFFFF0B8);
        items.get(0).at.set(w / 2 - 330 * u, 600 * u, w / 2 + 50 * u, 676 * u);
        items.get(1).at.set(w / 2 + 80 * u, 600 * u, w / 2 + 330 * u, 676 * u);
    }

    @Override
    void drawUnder(Canvas canvas, float w, float h, float u, float in) {
        ThemeManager theme = menu.theme;
        heading(canvas, R.string.menu_modes, w, u, in);
        for (int i = 0; i < cards.length; i++) {
            RectF r = cards[i];
            float up = (1 - AnimationManager.overshoot(AnimationManager.part(in, 0.1f * i, 0.1f * i + 0.6f))) * h;
            canvas.save();
            canvas.translate(0, up);
            theme.panel(canvas, r, u);
            float bob = (float) Math.sin(menu.animation.time * 2 + i) * 5 * u;
            android.graphics.Bitmap art = i == 0 ? theme.dieRed : i == 1 ? theme.icon(ThemeManager.PLAY) : theme.icon(ThemeManager.CONTROLS);
            theme.picture(canvas, art, r.centerX(), r.top + 84 * u + bob, 132 * u, 1);
            theme.title(canvas, menu.string(MODES[i][0]), r.centerX(), r.top + 190 * u, 33 * u, 0xFFFFFFFF, android.graphics.Paint.Align.CENTER, r.width() - 40 * u, 1);
            canvas.translate(r.left + 26 * u, r.top + 212 * u);
            texts[i].draw(canvas);
            canvas.restore();
        }
        canvas.save();
        canvas.translate(cards[0].left, 528 * u);
        note.draw(canvas);
        canvas.restore();
    }
}
