package io.github.marioparty2recompiled.menu;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;

import java.util.Locale;

import io.github.marioparty2recompiled.R;

/**
 * The doors to the game's own settings, each a tab of RecompFrontend's, where every option acts on the engine, and the
 * settings that are this app's: its language, this menu's music and sounds and, in an app built with one, the HD texture pack.
 */
public final class SettingsManager extends Screen {
    private static final String PREFERENCES = "menu", LANGUAGE = "language", SOUNDS = "sounds", MUSIC = "music", HD = "hd";

    private final Item sounds, music;
    private Item hd = null;

    SettingsManager(StartupManager menu) {
        super(menu);
        add(R.string.settings_graphics, R.string.settings_graphics_text, ThemeManager.SETTINGS, ThemeManager.BLUE, () -> menu.settings("graphics"));
        add(R.string.settings_general, R.string.settings_general_text, ThemeManager.MODES, ThemeManager.RED, () -> menu.settings("general"));
        add(R.string.settings_sound, R.string.settings_sound_text, ThemeManager.PLAY, ThemeManager.GOLD, () -> menu.settings("sound"));
        add(R.string.settings_controls, R.string.settings_controls_text, ThemeManager.CONTROLS, ThemeManager.PURPLE, () -> menu.settings("controls"));
        add(R.string.settings_mods, R.string.settings_mods_text, ThemeManager.MODS, ThemeManager.TEAL, () -> menu.settings("mods"));
        if (menu.game.hasHdPack()) {
            hd = add(R.string.settings_hd, 0, ThemeManager.PLAY, ThemeManager.TEAL, this::toggleHd);
        }
        add(R.string.settings_language, R.string.settings_language_text, ThemeManager.LANGUAGE, ThemeManager.GREEN, this::nextLanguage);
        music = add(R.string.settings_menu_music, 0, ThemeManager.PLAY, ThemeManager.PURPLE, this::toggleMusic);
        sounds = add(R.string.settings_menu_sounds, 0, ThemeManager.ABOUT, ThemeManager.ORANGE, this::toggleSounds);
        add(R.string.menu_back, 0, ThemeManager.EXIT, ThemeManager.PURPLE, menu::back);
        refresh();
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    /** "pt" or "en": what the player chose, or else the phone's language. */
    public static String language(Context context) {
        String phone = Locale.getDefault().getLanguage().equals("pt") ? "pt" : "en";
        return preferences(context).getString(LANGUAGE, phone);
    }

    static boolean sounds(Context context) {
        return preferences(context).getBoolean(SOUNDS, true);
    }

    static boolean music(Context context) {
        return preferences(context).getBoolean(MUSIC, true);
    }

    private void nextLanguage() {
        String next = language(menu.getContext()).equals("pt") ? "en" : "pt";
        // The native menus and the game read it as they start, so the app starts again.
        preferences(menu.getContext()).edit().putString(LANGUAGE, next).commit();
        menu.game.restart();
    }

    /** Whether the pack in the app, if there is one, is on. */
    public static boolean hd(Context context) {
        return preferences(context).getBoolean(HD, true);
    }

    private void toggleHd() {
        preferences(menu.getContext()).edit().putBoolean(HD, !hd(menu.getContext())).commit();
        menu.game.setHdPack(hd(menu.getContext()));
        refresh();
    }

    private void toggleMusic() {
        menu.audio.musicOn(!menu.audio.musicOn());
        preferences(menu.getContext()).edit().putBoolean(MUSIC, menu.audio.musicOn()).apply();
        refresh();
    }

    private void toggleSounds() {
        menu.audio.enabled = !menu.audio.enabled;
        preferences(menu.getContext()).edit().putBoolean(SOUNDS, menu.audio.enabled).apply();
        refresh();
    }

    @Override
    void refresh() {
        if (hd != null) {
            hd.detail = menu.string(hd(menu.getContext()) ? R.string.on : R.string.off);
        }
        music.detail = menu.string(menu.audio.musicOn() ? R.string.on : R.string.off);
        sounds.detail = menu.string(menu.audio.enabled ? R.string.on : R.string.off);
    }

    @Override
    void layout(float w, float h, float u, float left) {
        float gap = 24 * u, width = Math.min(560 * u, (w - left * 2 - 80 * u - gap) / 2);
        grid(2, (w - width * 2 - gap) / 2, 128 * u, width, (items.size() > 8 ? 92 : 112) * u, gap);
    }

    @Override
    void drawUnder(Canvas canvas, float w, float h, float u, float in) {
        heading(canvas, R.string.menu_settings, w, u, in);
    }
}
