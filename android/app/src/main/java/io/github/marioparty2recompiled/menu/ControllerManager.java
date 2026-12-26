package io.github.marioparty2recompiled.menu;

import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

/** A gamepad's or a keyboard's buttons, its D-pad and its stick as the menu's moves. A move held repeats. */
final class ControllerManager {
    interface Listener {
        void move(int x, int y);
        void accept();
        void back();
    }

    private static final float FIRST_REPEAT = 0.42f, NEXT_REPEAT = 0.13f;

    private final Listener listener;
    private int x = 0, y = 0;
    private float wait = 0;

    ControllerManager(Listener listener) {
        this.listener = listener;
    }

    /** False for a key the menu has no use for: the volume's. */
    boolean key(KeyEvent event) {
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        boolean first = down && event.getRepeatCount() == 0;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_UP: direction(0, down ? -1 : 0, first); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: direction(0, down ? 1 : 0, first); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: direction(down ? -1 : 0, 0, first); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: direction(down ? 1 : 0, 0, first); return true;
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_BUTTON_START: case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_SPACE:
                if (first) {
                    listener.accept();
                }
                return true;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_BUTTON_SELECT: case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_BACK:
                if (first) {
                    listener.back();
                }
                return true;
            default:
                return KeyEvent.isGamepadButton(event.getKeyCode());
        }
    }

    private void direction(int newX, int newY, boolean first) {
        if (first || (newX == 0 && newY == 0)) {
            hold(newX, newY);
        }
    }

    boolean motion(MotionEvent event) {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.getAction() != MotionEvent.ACTION_MOVE) {
            return false;
        }
        float h = event.getAxisValue(MotionEvent.AXIS_HAT_X), v = event.getAxisValue(MotionEvent.AXIS_HAT_Y);
        if (h == 0 && v == 0) {
            h = event.getAxisValue(MotionEvent.AXIS_X);
            v = event.getAxisValue(MotionEvent.AXIS_Y);
        }
        // A push has to come further than a hold has to stay, so a stick near the edge moves once.
        float edge = x != 0 || y != 0 ? 0.35f : 0.6f;
        if (Math.abs(h) > Math.abs(v)) {
            v = 0;
        } else {
            h = 0;
        }
        hold(Math.abs(h) > edge ? (int) Math.signum(h) : 0, Math.abs(v) > edge ? (int) Math.signum(v) : 0);
        return true;
    }

    private void hold(int newX, int newY) {
        if (newX == x && newY == y) {
            return;
        }
        x = newX;
        y = newY;
        wait = FIRST_REPEAT;
        if (x != 0 || y != 0) {
            listener.move(x, y);
        }
    }

    void tick(float step) {
        if (x == 0 && y == 0) {
            return;
        }
        wait -= step;
        if (wait <= 0) {
            wait = NEXT_REPEAT;
            listener.move(x, y);
        }
    }

    void release() {
        x = y = 0;
    }
}
