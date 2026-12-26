package io.github.marioparty2recompiled.menu;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import java.util.ArrayDeque;
import java.util.Locale;

import io.github.marioparty2recompiled.R;

/**
 * The app's start: the intro, then a menu, over the game's window until the game starts. The engine loads under it as it
 * always has, and its own launcher is there unseen; what the menu does it asks of Game, which GameActivity is.
 *
 * It keeps the screens in a stack, draws the scene they stand on in layers that move by how far they are, and gives
 * them the fingers' and the gamepad's moves.
 */
@SuppressLint("ViewConstructor")
public final class StartupManager extends View implements ControllerManager.Listener {
    /** What the menu can ask of the app. */
    public interface Game {
        boolean isReady();
        boolean hasRom();
        void start();
        void pickRom();
        void openSettings(String tab);
        boolean hasHdPack();
        void setHdPack(boolean on);
        void shareLog();
        void restart();
        void exit();
    }

    // The intro, in seconds: dark, the stars, the logo's fall, its name, and the bar until everything is loaded.
    private static final float LOGO = 0.7f, NAME = 1.9f, BAR = 2.3f, LEAST = 3.6f;

    final Game game;
    final ThemeManager theme;
    final AudioManager audio = new AudioManager();
    final AnimationManager animation;
    private final ControllerManager controller = new ControllerManager(this);
    private final Resources words;

    private final ArrayDeque<Screen> screens = new ArrayDeque<>();
    private Screen leaving = null;
    private float in = 0, out = 1, dim = 0, sway = 0;
    private float intro = 0, bar = 0, fade = 0;
    private boolean introduced = false, skip = false, chimed = false, starting = false, laidOut = false;
    private final RectF box = new RectF();

    public StartupManager(Context context, Game game) {
        super(context);
        this.game = game;
        Configuration configuration = new Configuration(context.getResources().getConfiguration());
        configuration.setLocale(new Locale(SettingsManager.language(context)));
        words = context.createConfigurationContext(configuration).getResources();
        theme = new ThemeManager(context);
        animation = new AnimationManager(theme);
        audio.enabled = SettingsManager.sounds(context);
        audio.musicOn(SettingsManager.music(context));
        setFocusable(false);
        new Thread(() -> {
            audio.load();
            theme.load(getResources());
        }, "menu").start();
    }

    String string(int id) {
        return words.getString(id);
    }

    // What the screens ask.

    void play() {
        if (!game.hasRom()) {
            game.pickRom();
            return;
        }
        if (!starting) {
            starting = true;
            audio.play(AudioManager.Sound.STAR);
        }
    }

    void settings(String tab) {
        game.openSettings(tab);
    }

    void open(Screen screen) {
        leaving = screens.peek();
        out = 0;
        screens.push(screen);
        show();
    }

    private void show() {
        in = 0;
        laidOut = false;
        controller.release();
        screens.element().refresh();
    }

    @Override
    public void back() {
        if (!introduced) {
            skip = true;
        } else if (!starting) {
            audio.play(AudioManager.Sound.BACK);
            if (screens.size() > 1) {
                leaving = screens.pop();
                out = 0;
                show();
            } else {
                open(new ConfirmationDialog(this));
            }
        }
    }

    // The moves.

    @Override
    public void move(int x, int y) {
        if (introduced && !starting) {
            screens.element().move(x, y);
        }
    }

    @Override
    public void accept() {
        if (!introduced) {
            skip = true;
        } else if (!starting && in > 0.3f) {
            Screen screen = screens.element();
            press(screen, screen.items.get(screen.chosen));
        }
    }

    private void press(Screen screen, Screen.Item item) {
        item.pressed = 1;
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        audio.play(AudioManager.Sound.SELECT);
        item.action.run();
    }

    public boolean key(KeyEvent event) {
        return controller.key(event);
    }

    public boolean motion(MotionEvent event) {
        return controller.motion(event);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!introduced) {
            skip |= event.getActionMasked() == MotionEvent.ACTION_DOWN;
            return true;
        }
        Screen screen = screens.element();
        Screen.Item under = null;
        float slack = 8 * getHeight() / 720f;
        for (int i = 0; i < screen.items.size(); i++) {
            Screen.Item item = screen.items.get(i);
            box.set(item.at);
            box.inset(-slack, -slack);
            if (box.contains(event.getX(), event.getY())) {
                under = item;
            }
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (starting || in < 0.3f) {
                    break;
                }
                screen.held = under;
                if (under != null) {
                    screen.choose(screen.items.indexOf(under));
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (screen.held != under) {
                    screen.held = null;
                }
                break;
            case MotionEvent.ACTION_UP:
                Screen.Item held = screen.held;
                screen.held = null;
                if (held != null && held == under && !starting) {
                    press(screen, held);
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                screen.held = null;
                break;
        }
        return true;
    }

    /** Whether the app is in front: its music stops while it isn't. */
    public void inFront(boolean value) {
        audio.inFront(value);
    }

    /** The game's state may have changed while the settings or the document picker were over the menu. */
    public void refresh() {
        if (!screens.isEmpty()) {
            screens.element().refresh();
        }
    }

    // The picture.

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        laidOut = false;
    }

    @Override
    protected void onVisibilityChanged(View view, int visibility) {
        super.onVisibilityChanged(view, visibility);
        controller.release();
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        audio.release();
    }

    private float cutout() {
        WindowInsets insets = getRootWindowInsets();
        if (insets == null || Build.VERSION.SDK_INT < 28 || insets.getDisplayCutout() == null) {
            return 0;
        }
        return Math.max(insets.getDisplayCutout().getSafeInsetLeft(), insets.getDisplayCutout().getSafeInsetRight());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        frame(canvas, System.nanoTime());
        if (isShown()) {
            postInvalidateOnAnimation();
        }
    }

    void frame(Canvas canvas, long nanos) {
        animation.tick(nanos);
        controller.tick(animation.step);
        float w = getWidth(), h = getHeight(), u = h / 720;
        if (!introduced) {
            intro(canvas, w, h, u);
            return;
        }
        Screen screen = screens.element();
        if (!laidOut) {
            laidOut = true;
            screen.layout(w, h, u, cutout());
        }
        in = Math.min(1, in + animation.step / 0.6f);
        out = Math.min(1, out + animation.step / 0.2f);
        dim = animation.approach(dim, screen.dims() ? 1 : 0, 0.3f);
        sway = animation.approach(sway, screen.items.isEmpty() ? 0 : screen.chosen - screen.items.size() / 2f, 0.5f);
        scene(canvas, w, h, u, 1);
        theme.shade(canvas, w, h, 0xFF1A0A4A, 0.55f * dim);
        if (leaving != null && out < 1) {
            canvas.save();
            canvas.translate(-w * out * out, 0);
            leaving.draw(canvas, w, h, u, 1);
            canvas.restore();
        } else {
            leaving = null;
        }
        screen.draw(canvas, w, h, u, in);
        if (starting) {
            start(canvas, w, h);
        }
    }

    // The farther a layer, the less it moves with time and with the choice.
    private void scene(Canvas canvas, float w, float h, float u, float alpha) {
        float t = animation.time;
        theme.sky(canvas, w, h);
        animation.sparks(canvas, w, h * 0.75f, 0.9f * alpha);
        float farHeight = Math.max(h, w * theme.far.getHeight() / theme.far.getWidth());
        theme.picture(canvas, theme.far, w / 2 - sway * 3 * u, h * 0.46f + (float) Math.sin(t * 0.5f) * 8 * u, farHeight, alpha);
        float cloudWidth = Math.max(w * 1.15f, 1600 * u), cloudHeight = cloudWidth * theme.clouds.getHeight() / theme.clouds.getWidth();
        theme.picture(canvas, theme.clouds, w / 2 + (float) Math.sin(t * 0.13f) * w * 0.05f - sway * 5 * u, h - cloudHeight * 0.22f, cloudHeight, alpha);
        float size = Math.min(760 * u, (w - 440 * u) * 0.98f * theme.main.getHeight() / theme.main.getWidth());
        theme.picture(canvas, theme.main, w - size * 0.53f - 6 * u - sway * 9 * u, h * 0.5f + (float) Math.sin(t * 0.8f) * 10 * u, size, alpha);
        animation.coins(canvas, w, h, alpha);
    }

    private void intro(Canvas canvas, float w, float h, float u) {
        intro += animation.step;
        canvas.drawColor(0xFF0B0530);
        boolean pictures = theme.loaded == ThemeManager.TOTAL;
        float real = 0.75f * theme.loaded / ThemeManager.TOTAL + (game.isReady() ? 0.25f : 0);
        bar = animation.approach(bar, skip ? real : Math.min(real, AnimationManager.part(intro, BAR, LEAST - 0.2f)), 0.25f);
        animation.sparks(canvas, w, h, AnimationManager.part(intro, 0.1f, 1));
        if (pictures) {
            float land = AnimationManager.part(intro, LOGO, LOGO + 0.7f), size = 330 * u * (1 + 2.2f * (1 - AnimationManager.overshoot(land)));
            float glow = AnimationManager.part(intro, LOGO + 0.4f, LOGO + 1);
            if (land > 0) {
                theme.spark(canvas, w / 2, 290 * u, 520 * u * glow, 0.45f * glow);
                canvas.save();
                canvas.rotate((1 - AnimationManager.smooth(land)) * -14, w / 2, 290 * u);
                theme.picture(canvas, theme.logo, w / 2, 290 * u, size, AnimationManager.part(land, 0, 0.3f));
                canvas.restore();
                if (land >= 1 && !chimed) {
                    chimed = true;
                    audio.play(AudioManager.Sound.STAR);
                }
            }
            // Stars leave the logo as it lands.
            float burst = AnimationManager.part(intro, LOGO + 0.55f, LOGO + 1.5f);
            for (int i = 0; i < 10 && burst > 0 && burst < 1; i++) {
                double angle = Math.PI * 2 * i / 10 + 0.3;
                float away = (1 - (1 - burst) * (1 - burst)) * 470 * u, r = 34 * u * (1 - burst * 0.5f);
                float x = w / 2 + (float) Math.cos(angle) * away, y = 290 * u + (float) Math.sin(angle) * away * 0.7f;
                box.set(x - r, y - r, x + r, y + r);
                theme.sprite(canvas, theme.star, (int) (animation.time * 20) + i * 3, box, theme.image(1 - burst));
            }
            theme.title(canvas, "ANDROID DEFINITIVE EDITION", w / 2, 520 * u, 44 * u, 0xFFFFFFFF, Paint.Align.CENTER, w * 0.8f, AnimationManager.part(intro, NAME, NAME + 0.4f));
        }
        float shown = AnimationManager.part(intro, BAR - 0.2f, BAR + 0.2f);
        if (shown > 0) {
            box.set(w / 2 - 260 * u, 590 * u, w / 2 + 260 * u, 622 * u);
            theme.bar(canvas, box, bar, u);
            theme.title(canvas, string(R.string.loading), w / 2, 660 * u, 24 * u, 0xFFFFF0B8, Paint.Align.CENTER, w, shown);
        }
        // Over when all of it is loaded, whatever a tap says: what a tap skips is the wait for the show.
        if (pictures && game.isReady() && (skip || (intro > LEAST && bar > 0.98f))) {
            fade += animation.step / 0.3f;
            theme.shade(canvas, w, h, 0xFFFFFFFF, fade);
            if (fade >= 1) {
                introduced = true;
                fade = 0;
                audio.startMusic(getContext());
                screens.push(new MainMenu(this));
                show();
            }
        }
    }

    // The screen closes on the chosen button in a dark circle, and the game starts behind it.
    private void start(Canvas canvas, float w, float h) {
        float before = fade;
        fade = Math.min(1.2f, fade + animation.step / 0.7f);
        audio.fadeMusic(1 - Math.min(1, fade));
        theme.shade(canvas, w, h, 0xFF000000, AnimationManager.smooth(Math.min(1, fade)));
        if (before < 1 && fade >= 1) {
            game.start();
        }
    }
}
