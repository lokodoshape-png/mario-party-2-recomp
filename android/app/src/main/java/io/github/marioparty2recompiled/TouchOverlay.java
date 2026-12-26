package io.github.marioparty2recompiled;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.widget.OverScroller;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything a finger does. It covers the game's surface and has two ways of working:
 *
 * In a menu (the launcher, the settings) it draws only a back button, and turns a finger into what RmlUi knows: a tap
 * is a click, a finger moving up or down scrolls the list under it and flings it on, one moving sideways drags what is
 * under it (a slider).
 *
 * In the game it draws an N64 pad: a stick that starts wherever the left thumb lands, the buttons under the right one,
 * which a finger can slide between, and a menu button. Holding that opens the editor, where each control is dragged to
 * its place and sized. The places are kept as parts of the screen, so they hold on another one.
 */
@SuppressLint("ViewConstructor")
class TouchOverlay extends View {
    // SDL_GameControllerButton and, past 100, SDL_GameControllerAxis (android/native/android_glue.cpp), as
    // RecompFrontend maps a controller to the N64's by default.
    private static final int PAD_A = 0, PAD_C_RIGHT = 1, PAD_B = 2, PAD_C_LEFT = 3, PAD_START = 6, PAD_C_UP = 8, PAD_L = 9,
        PAD_C_DOWN = 10, PAD_UP = 11, PAD_DOWN = 12, PAD_LEFT = 13, PAD_RIGHT = 14;
    private static final int AXIS_X = 100, AXIS_Y = 101, AXIS_Z = 104, AXIS_R = 105;

    private enum Kind { STICK, DPAD, BUTTON, MENU }

    private static final class Control {
        final String id, label;
        final Kind kind;
        final int pad, color;
        final boolean wide;
        final float defaultX, defaultY, radius; // parts of the screen's width and height, and dp
        float x, y, scale = 1;
        boolean pressed;

        Control(String id, String label, Kind kind, int pad, int color, boolean wide, float x, float y, float radius) {
            this.id = id;
            this.label = label;
            this.kind = kind;
            this.pad = pad;
            this.color = color;
            this.wide = wide;
            this.defaultX = this.x = x;
            this.defaultY = this.y = y;
            this.radius = radius;
        }
    }

    private static final int BLUE = 0xFF2F6FED, GREEN = 0xFF2FA84F, YELLOW = 0xFFE8B400, GREY = 0xFF8A8F98, RED = 0xFFD64545;

    private final List<Control> controls = new ArrayList<>();
    private final Control stick;
    private final Control menu;

    private final float dp;
    private final float slop;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final SharedPreferences prefs;
    private float opacity;

    private int state = GameActivity.STATE_MENU;
    private boolean padShown = true;
    private boolean editing = false;

    // The fingers in the game, by pointer id.
    private static final int MAX_FINGERS = 12;
    private final Control[] held = new Control[MAX_FINGERS];
    private int stickFinger = -1;
    private float stickX, stickY, knobX, knobY;
    private int dpadHeld = 0;

    // The finger in a menu.
    private enum Gesture { NONE, UNDECIDED, SCROLL, DRAG, BACK }
    private Gesture gesture = Gesture.NONE;
    private int menuFinger = -1;
    private float downX, downY, lastY;
    private VelocityTracker velocity;
    private final OverScroller fling;
    private int flingY;

    // The editor.
    private Control selected;
    private float grabX, grabY;
    private final RectF[] editorButtons = new RectF[7];
    private final int[] editorLabels = { R.string.edit_smaller, R.string.edit_larger, R.string.edit_fainter,
        R.string.edit_stronger, R.string.edit_reset, R.string.edit_done, R.string.edit_log };

    TouchOverlay(Context context) {
        super(context);
        dp = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        fling = new OverScroller(context);
        prefs = context.getSharedPreferences("touch", Context.MODE_PRIVATE);
        opacity = prefs.getFloat("opacity", 0.55f);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2 * dp);
        for (int i = 0; i < editorButtons.length; i++) {
            editorButtons[i] = new RectF();
        }

        stick = add("stick", "", Kind.STICK, 0, GREY, false, 0.12f, 0.56f, 58);
        add("dpad", "", Kind.DPAD, 0, GREY, false, 0.085f, 0.88f, 34);
        add("a", "A", Kind.BUTTON, PAD_A, BLUE, false, 0.93f, 0.80f, 36);
        add("b", "B", Kind.BUTTON, PAD_B, GREEN, false, 0.845f, 0.66f, 30);
        add("cu", "C▲", Kind.BUTTON, PAD_C_UP, YELLOW, false, 0.93f, 0.25f, 20);
        add("cd", "C▼", Kind.BUTTON, PAD_C_DOWN, YELLOW, false, 0.93f, 0.49f, 20);
        add("cl", "C◀", Kind.BUTTON, PAD_C_LEFT, YELLOW, false, 0.885f, 0.37f, 20);
        add("cr", "C▶", Kind.BUTTON, PAD_C_RIGHT, YELLOW, false, 0.975f, 0.37f, 20);
        add("z", "Z", Kind.BUTTON, AXIS_Z, GREY, true, 0.055f, 0.27f, 24);
        add("l", "L", Kind.BUTTON, PAD_L, GREY, true, 0.055f, 0.09f, 22);
        add("r", "R", Kind.BUTTON, AXIS_R, GREY, true, 0.945f, 0.08f, 22);
        add("start", "START", Kind.BUTTON, PAD_START, RED, true, 0.80f, 0.08f, 18);
        menu = add("menu", "☰", Kind.MENU, 0, GREY, false, 0.50f, 0.07f, 18);
    }

    private Control add(String id, String label, Kind kind, int pad, int color, boolean wide, float x, float y, float radius) {
        Control c = new Control(id, label, kind, pad, color, wide, x, y, radius);
        c.x = prefs.getFloat(id + ".x", x);
        c.y = prefs.getFloat(id + ".y", y);
        c.scale = prefs.getFloat(id + ".scale", 1);
        controls.add(c);
        return c;
    }

    private void save() {
        SharedPreferences.Editor editor = prefs.edit().putFloat("opacity", opacity);
        for (Control c : controls) {
            editor.putFloat(c.id + ".x", c.x).putFloat(c.id + ".y", c.y).putFloat(c.id + ".scale", c.scale);
        }
        editor.apply();
    }

    private boolean inMenu() {
        return (state & GameActivity.STATE_MENU) != 0;
    }

    void setState(int newState) {
        if (newState == state) {
            return;
        }
        boolean wasMenu = inMenu();
        state = newState;
        if (wasMenu != inMenu()) {
            // A finger down through the change belongs to neither side.
            releaseAll();
            endMenuTouch();
            fling.abortAnimation();
            if (inMenu() && editing) {
                closeEditor();
            }
        }
        invalidate();
    }

    void setPadShown(boolean shown) {
        if (padShown != shown) {
            releaseAll();
            padShown = shown;
            if (!shown && editing) {
                closeEditor();
            }
            invalidate();
        }
    }

    /** Android's back: true if it was for the overlay. */
    boolean back() {
        if (editing) {
            closeEditor();
            return true;
        }
        return false;
    }

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent event) {
        if (event.isFromSource(android.view.InputDevice.SOURCE_MOUSE)) {
            return false; // a real mouse is SDL's
        }
        if (inMenu()) {
            menuTouch(event);
        } else if (editing) {
            editorTouch(event);
        } else {
            gameTouch(event);
        }
        return true;
    }

    // The menus.

    private void menuTouch(MotionEvent event) {
        int index = event.getActionIndex();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                boolean flinging = !fling.isFinished();
                fling.abortAnimation();
                menuFinger = event.getPointerId(0);
                downX = event.getX();
                downY = lastY = event.getY();
                velocity = VelocityTracker.obtain();
                velocity.addMovement(event);
                backBounds(rect);
                if (backShown() && rect.contains(downX, downY)) {
                    gesture = Gesture.BACK;
                } else {
                    gesture = flinging ? Gesture.SCROLL : Gesture.UNDECIDED; // a touch that stops a list isn't a tap
                    GameActivity.nativePointer(0, (int) downX, (int) downY);
                }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                int i = event.findPointerIndex(menuFinger);
                if (i < 0 || gesture == Gesture.NONE) {
                    break;
                }
                velocity.addMovement(event);
                float x = event.getX(i), y = event.getY(i);
                if (gesture == Gesture.UNDECIDED && Math.hypot(x - downX, y - downY) > slop) {
                    if (Math.abs(x - downX) > Math.abs(y - downY)) {
                        gesture = Gesture.DRAG;
                        GameActivity.nativePointer(1, (int) downX, (int) downY);
                    } else {
                        gesture = Gesture.SCROLL;
                        lastY = y;
                    }
                }
                if (gesture == Gesture.DRAG) {
                    GameActivity.nativePointer(0, (int) x, (int) y);
                } else if (gesture == Gesture.SCROLL) {
                    scroll(y - lastY);
                    lastY = y;
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(index) != menuFinger) {
                    break;
                }
                // fallthrough
            case MotionEvent.ACTION_UP: {
                float x = event.getX(index), y = event.getY(index);
                if (gesture == Gesture.UNDECIDED) {
                    GameActivity.nativePointer(1, (int) downX, (int) downY);
                    GameActivity.nativePointer(2, (int) downX, (int) downY);
                    performClick();
                } else if (gesture == Gesture.DRAG) {
                    GameActivity.nativePointer(2, (int) x, (int) y);
                } else if (gesture == Gesture.SCROLL) {
                    velocity.computeCurrentVelocity(1000);
                    flingY = 0;
                    fling.fling(0, 0, 0, (int) velocity.getYVelocity(menuFinger), 0, 0, -100000, 100000);
                    postInvalidateOnAnimation();
                } else if (gesture == Gesture.BACK) {
                    backBounds(rect);
                    if (rect.contains(x, y)) {
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        GameActivity.nativeBack();
                    }
                }
                gesture = Gesture.NONE;
                endMenuTouch();
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                endMenuTouch();
                break;
        }
    }

    private void endMenuTouch() {
        if (gesture == Gesture.DRAG) {
            GameActivity.nativePointer(2, (int) downX, (int) downY);
        }
        gesture = Gesture.NONE;
        menuFinger = -1;
        if (velocity != null) {
            velocity.recycle();
            velocity = null;
        }
    }

    // A wheel's step is 80 of RmlUi's dp, of which the window is 1080 high (ui_state.cpp): the list follows the finger.
    private void scroll(float pixels) {
        if (pixels != 0 && getHeight() > 0) {
            GameActivity.nativeScroll(pixels / (80f * getHeight() / 1080f));
        }
    }

    @Override
    public void computeScroll() {
        if (inMenu() && fling.computeScrollOffset()) {
            int y = fling.getCurrY();
            scroll(y - flingY);
            flingY = y;
            postInvalidateOnAnimation();
        }
    }

    // The launcher is where the menus end, so there is nothing to go back to there but from the settings over it, which
    // the menus' own back closes too.
    private boolean backShown() {
        return inMenu() && (state & GameActivity.STATE_GAME) != 0;
    }

    private void backBounds(RectF out) {
        float size = 48 * dp, margin = 10 * dp;
        out.set(insetLeft + margin, margin, insetLeft + margin + size, margin + size);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    // The game.

    private float cx(Control c) {
        return insetLeft + c.x * (getWidth() - insetLeft - insetRight);
    }

    private float cy(Control c) {
        return c.y * getHeight();
    }

    private float radius(Control c) {
        return c.radius * c.scale * dp;
    }

    private Control controlAt(float x, float y, float margin) {
        Control best = null;
        float bestDistance = Float.MAX_VALUE;
        for (Control c : controls) {
            float dx = Math.abs(x - cx(c)), dy = Math.abs(y - cy(c));
            float r = radius(c);
            if (c.wide) {
                dx = Math.max(0, dx - 0.6f * r);
            }
            float distance = (float) Math.hypot(dx, dy) / r;
            if (distance < margin && distance < bestDistance) {
                best = c;
                bestDistance = distance;
            }
        }
        return best;
    }

    private final Runnable openEditor = () -> {
        releaseAll();
        editing = true;
        selected = null;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        invalidate();
    };

    private void gameTouch(MotionEvent event) {
        int index = event.getActionIndex();
        int id = event.getPointerId(index);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (id < MAX_FINGERS) {
                    fingerDown(id, event.getX(index), event.getY(index));
                }
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < event.getPointerCount(); i++) {
                    if (event.getPointerId(i) < MAX_FINGERS) {
                        fingerMoved(event.getPointerId(i), event.getX(i), event.getY(i));
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (id < MAX_FINGERS) {
                    fingerUp(id);
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                releaseAll();
                break;
        }
        invalidate();
    }

    private void fingerDown(int id, float x, float y) {
        Control c = controlAt(x, y, 1.25f);
        if (!padShown && c != menu) {
            return;
        }
        if (c == menu) {
            hold(id, c);
            postDelayed(openEditor, 700);
            return;
        }
        // The stick starts under the thumb, anywhere on the lower left that isn't another control's.
        if (c == stick || (c == null && stickFinger < 0 && x < getWidth() * 0.42f && y > getHeight() * 0.35f)) {
            if (stickFinger < 0) {
                stickFinger = id;
                stickX = knobX = x;
                stickY = knobY = y;
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            }
            return;
        }
        if (c != null) {
            hold(id, c);
            if (c.kind == Kind.DPAD) {
                moveDpad(c, x, y);
            }
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }
    }

    private void fingerMoved(int id, float x, float y) {
        if (id == stickFinger) {
            float range = radius(stick);
            float dx = x - stickX, dy = y - stickY;
            float length = (float) Math.hypot(dx, dy);
            // A thumb gone further drags the stick's middle after it, so turning back answers at once.
            if (length > range * 1.6f) {
                float over = length - range * 1.6f;
                stickX += dx / length * over;
                stickY += dy / length * over;
                dx = x - stickX;
                dy = y - stickY;
                length = (float) Math.hypot(dx, dy);
            }
            float scale = length > range ? range / length : 1;
            knobX = stickX + dx * scale;
            knobY = stickY + dy * scale;
            GameActivity.nativePad(AXIS_X, dx * scale / range);
            GameActivity.nativePad(AXIS_Y, dy * scale / range);
            return;
        }
        Control c = held[id];
        if (c == null) {
            return;
        }
        if (c.kind == Kind.DPAD) {
            moveDpad(c, x, y);
        } else if (c.kind == Kind.BUTTON) {
            Control over = controlAt(x, y, 1.0f);
            if (over != null && over != c && over.kind == Kind.BUTTON) {
                letGo(id);
                hold(id, over);
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            }
        }
    }

    private void fingerUp(int id) {
        if (id == stickFinger) {
            releaseStick();
            return;
        }
        Control c = held[id];
        if (c == menu) {
            removeCallbacks(openEditor);
            letGo(id);
            GameActivity.nativeBack(); // which opens the menu
            return;
        }
        letGo(id);
    }

    private void hold(int id, Control c) {
        held[id] = c;
        boolean was = c.pressed;
        c.pressed = true;
        if (c.kind == Kind.BUTTON && !was) {
            GameActivity.nativePad(c.pad, 1);
        }
    }

    private void letGo(int id) {
        Control c = held[id];
        held[id] = null;
        if (c == null) {
            return;
        }
        for (Control other : held) {
            if (other == c) {
                return; // another finger is still on it
            }
        }
        c.pressed = false;
        if (c.kind == Kind.BUTTON) {
            GameActivity.nativePad(c.pad, c.pad >= AXIS_X ? -1 : 0); // a trigger rests at the bottom of its axis
        } else if (c.kind == Kind.DPAD) {
            setDpad(0);
        }
    }

    private void moveDpad(Control c, float x, float y) {
        float dx = x - cx(c), dy = y - cy(c), dead = radius(c) * 0.25f;
        int bits = 0;
        if (Math.hypot(dx, dy) > dead) {
            // Eight ways, 45 degrees each.
            int way = (int) Math.round(Math.atan2(dy, dx) / (Math.PI / 4)) & 7;
            int right = 1, down = 2, left = 4, up = 8;
            bits = new int[] { right, right | down, down, down | left, left, left | up, up, up | right }[way];
        }
        setDpad(bits);
    }

    private void setDpad(int bits) {
        int[] pads = { PAD_RIGHT, PAD_DOWN, PAD_LEFT, PAD_UP };
        for (int i = 0; i < 4; i++) {
            if (((bits ^ dpadHeld) >> i & 1) != 0) {
                GameActivity.nativePad(pads[i], bits >> i & 1);
            }
        }
        dpadHeld = bits;
    }

    private void releaseStick() {
        stickFinger = -1;
        GameActivity.nativePad(AXIS_X, 0);
        GameActivity.nativePad(AXIS_Y, 0);
    }

    private void releaseAll() {
        removeCallbacks(openEditor);
        for (int i = 0; i < MAX_FINGERS; i++) {
            letGo(i);
        }
        if (stickFinger >= 0) {
            releaseStick();
        }
    }

    // The editor.

    private void closeEditor() {
        editing = false;
        selected = null;
        save();
        invalidate();
    }

    private void editorTouch(MotionEvent event) {
        float x = event.getX(), y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                for (int i = 0; i < editorButtons.length; i++) {
                    if (editorButtons[i].contains(x, y)) {
                        editorButton(i);
                        invalidate();
                        return;
                    }
                }
                selected = controlAt(x, y, 1.25f);
                if (selected != null) {
                    grabX = cx(selected) - x;
                    grabY = cy(selected) - y;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (selected != null) {
                    selected.x = clamp((x + grabX - insetLeft) / (getWidth() - insetLeft - insetRight), 0.03f, 0.97f);
                    selected.y = clamp((y + grabY) / getHeight(), 0.05f, 0.95f);
                }
                break;
        }
        invalidate();
    }

    private void editorButton(int button) {
        grabX = grabY = 0;
        switch (button) {
            case 0:
            case 1:
                for (Control c : controls) {
                    if (selected == null || selected == c) {
                        c.scale = clamp(c.scale + (button == 0 ? -0.1f : 0.1f), 0.6f, 2f);
                    }
                }
                break;
            case 2:
            case 3:
                opacity = clamp(opacity + (button == 2 ? -0.1f : 0.1f), 0.15f, 1f);
                break;
            case 4:
                opacity = 0.55f;
                for (Control c : controls) {
                    c.x = c.defaultX;
                    c.y = c.defaultY;
                    c.scale = 1;
                }
                break;
            case 5:
                closeEditor();
                break;
            case 6:
                ((GameActivity) getContext()).shareLog();
                break;
        }
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    // Drawing.

    private int insetLeft = 0, insetRight = 0;

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
            insetLeft = insets.getDisplayCutout().getSafeInsetLeft();
            insetRight = insets.getDisplayCutout().getSafeInsetRight();
        } else {
            insetLeft = insetRight = 0;
        }
        invalidate();
        return super.onApplyWindowInsets(insets);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (inMenu()) {
            if (backShown()) {
                drawBack(canvas);
            }
            return;
        }
        if (editing) {
            canvas.drawColor(0x99000000);
        }
        for (Control c : controls) {
            if (padShown || c == menu) {
                draw(canvas, c);
            }
        }
        if (editing) {
            drawEditor(canvas);
        }
    }

    private int faded(int color, float alpha) {
        return Color.argb((int) (255 * clamp(alpha, 0, 1)), Color.red(color), Color.green(color), Color.blue(color));
    }

    private void draw(Canvas canvas, Control c) {
        float x = cx(c), y = cy(c), r = radius(c);
        float alpha = editing ? 0.9f : c == menu ? opacity * 0.7f : opacity;
        line.setColor(faded(editing && selected == c ? 0xFFB98CFF : Color.WHITE, alpha));
        fill.setColor(faded(c.pressed ? c.color : 0xFF20222A, c.pressed ? Math.min(1, alpha + 0.3f) : alpha * 0.6f));

        if (c.kind == Kind.STICK) {
            boolean moved = stickFinger >= 0;
            float mx = moved ? stickX : x, my = moved ? stickY : y;
            canvas.drawCircle(mx, my, r, fill);
            canvas.drawCircle(mx, my, r, line);
            fill.setColor(faded(0xFFC9CCD3, moved ? Math.min(1, alpha + 0.2f) : alpha));
            canvas.drawCircle(moved ? knobX : x, moved ? knobY : y, r * 0.42f, fill);
            return;
        }
        if (c.kind == Kind.DPAD) {
            float a = r * 0.34f;
            path.rewind();
            path.moveTo(x - a, y - r);
            path.lineTo(x + a, y - r);
            path.lineTo(x + a, y - a);
            path.lineTo(x + r, y - a);
            path.lineTo(x + r, y + a);
            path.lineTo(x + a, y + a);
            path.lineTo(x + a, y + r);
            path.lineTo(x - a, y + r);
            path.lineTo(x - a, y + a);
            path.lineTo(x - r, y + a);
            path.lineTo(x - r, y - a);
            path.lineTo(x - a, y - a);
            path.close();
            canvas.drawPath(path, fill);
            canvas.drawPath(path, line);
            return;
        }
        if (c.kind == Kind.BUTTON && !c.pressed) {
            line.setColor(faded(editing && selected == c ? 0xFFB98CFF : c.color, Math.min(1, alpha + 0.15f)));
        }
        if (c.wide) {
            rect.set(x - r * 1.6f, y - r * 0.8f, x + r * 1.6f, y + r * 0.8f);
            canvas.drawRoundRect(rect, r * 0.8f, r * 0.8f, fill);
            canvas.drawRoundRect(rect, r * 0.8f, r * 0.8f, line);
        } else {
            canvas.drawCircle(x, y, r, fill);
            canvas.drawCircle(x, y, r, line);
        }
        text.setColor(faded(Color.WHITE, Math.min(1, alpha + 0.25f)));
        text.setTextSize(r * (c.label.length() > 2 ? 0.7f : 0.8f));
        canvas.drawText(c.label, x, y - (text.ascent() + text.descent()) / 2, text);
    }

    private void drawBack(Canvas canvas) {
        backBounds(rect);
        fill.setColor(0xB020222A);
        line.setColor(0xCCFFFFFF);
        canvas.drawRoundRect(rect, 14 * dp, 14 * dp, fill);
        canvas.drawRoundRect(rect, 14 * dp, 14 * dp, line);
        float x = rect.centerX(), y = rect.centerY(), a = 8 * dp;
        path.rewind();
        path.moveTo(x + a * 0.5f, y - a);
        path.lineTo(x - a * 0.5f, y);
        path.lineTo(x + a * 0.5f, y + a);
        canvas.drawPath(path, line);
    }

    private void drawEditor(Canvas canvas) {
        float margin = 8 * dp, width = Math.min(getWidth() * 0.5f, 520 * dp), h = 44 * dp;
        float w = (width - 2 * margin) / 3, left = (getWidth() - width) / 2, top = getHeight() * 0.3f;
        text.setColor(Color.WHITE);
        text.setTextSize(15 * dp);
        canvas.drawText(getResources().getString(R.string.edit_help), getWidth() / 2f, top - 14 * dp, text);
        text.setTextSize(14 * dp);
        for (int i = 0; i < editorButtons.length; i++) {
            float x = left + (i % 3) * (w + margin), y = top + (i / 3) * (h + margin);
            editorButtons[i].set(x, y, i == 6 ? left + 3 * w + 2 * margin : x + w, y + h); // the last has a row of its own
            fill.setColor(i == 5 ? 0xFF6B3FD4 : 0xFF2B2D38);
            canvas.drawRoundRect(editorButtons[i], 10 * dp, 10 * dp, fill);
            canvas.drawText(getResources().getString(editorLabels[i]), editorButtons[i].centerX(), y + h / 2 - (text.ascent() + text.descent()) / 2, text);
        }
    }
}
