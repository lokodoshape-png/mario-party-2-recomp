package io.github.marioparty2recompiled.menu;

import android.graphics.Canvas;
import android.graphics.Paint;

import io.github.marioparty2recompiled.R;

/** Play, the modes, the settings, the controls, about and exit, beside the logo and over the island. */
final class MainMenu extends Screen {
    private final Item play;
    private float left = 0;

    MainMenu(StartupManager menu) {
        super(menu);
        play = add(R.string.menu_play, 0, ThemeManager.PLAY, ThemeManager.GOLD, menu::play);
        add(R.string.menu_modes, 0, ThemeManager.MODES, ThemeManager.RED, () -> menu.open(new GameModeSelector(menu)));
        add(R.string.menu_settings, 0, ThemeManager.SETTINGS, ThemeManager.BLUE, () -> menu.open(new SettingsManager(menu)));
        add(R.string.menu_controls, 0, ThemeManager.CONTROLS, ThemeManager.PURPLE, () -> menu.open(new InfoScreen.Controls(menu)));
        add(R.string.menu_about, 0, ThemeManager.ABOUT, ThemeManager.GREEN, () -> menu.open(new InfoScreen.About(menu)));
        add(R.string.menu_exit, 0, ThemeManager.EXIT, ThemeManager.ORANGE, () -> menu.open(new ConfirmationDialog(menu)));
    }

    @Override
    void refresh() {
        play.label = menu.string(menu.game.hasRom() ? R.string.menu_play : R.string.menu_load_rom);
    }

    @Override
    boolean dims() {
        return false;
    }

    @Override
    void layout(float w, float h, float u, float left) {
        this.left = left;
        column(left + 44 * u, 232 * u, 400 * u, 62 * u, 17 * u);
    }

    @Override
    void drawUnder(Canvas canvas, float w, float h, float u, float in) {
        float grow = AnimationManager.overshoot(AnimationManager.part(in, 0, 0.7f));
        float x = left + 244 * u, breathe = 1 + 0.012f * (float) Math.sin(menu.animation.time * 1.8f);
        menu.theme.picture(canvas, menu.theme.logo, x, 98 * u, 190 * u * grow * breathe, 1);
        menu.theme.title(canvas, "ANDROID DEFINITIVE EDITION", x, 212 * u, 24 * u, 0xFFFFFFFF, Paint.Align.CENTER, 400 * u, AnimationManager.part(in, 0.4f, 1));
    }
}
