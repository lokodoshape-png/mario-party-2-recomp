package io.github.marioparty2recompiled;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.hardware.input.InputManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Toast;

import io.github.marioparty2recompiled.menu.SettingsManager;
import io.github.marioparty2recompiled.menu.StartupManager;

import org.libsdl.app.SDLActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * The game: SDL's activity with the touch overlay on top, the start menu over both until the game starts, and Android's
 * document picker for its file dialogs.
 */
public class GameActivity extends SDLActivity implements InputManager.InputDeviceListener, StartupManager.Game {
    static final int STATE_MENU = 1;
    static final int STATE_GAME = 2;
    static final int STATE_LAUNCHER = 4; // the native launcher is what is shown: the start menu stands over it
    static final int STATE_ROM = 8;
    static final int STATE_ROM_REFUSED = 16; // for one read after a ROM is refused, and the next for one taken
    static final int STATE_ROM_TAKEN = 32;

    static native void nativePad(int control, float value);
    static native void nativePadWanted(boolean wanted);
    static native void nativePointer(int action, int x, int y);
    static native void nativeScroll(float steps);
    static native void nativeBack();
    static native int nativeState();
    static native void nativeCommand(String command); // android_glue.cpp's mp_android::take_command() says which
    static native void nativePicked(String[] paths);

    private static final String TAG = "MarioParty2";
    private static final int REQUEST_PICK = 4001;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TouchOverlay overlay;
    private StartupManager menu; // null once the game has started
    private boolean settingsOpen = false;
    private int state = 0;
    private boolean picking = false;
    private int ticks = 0;

    @Override
    protected String[] getLibraries() {
        return new String[] { "SDL2", "main" };
    }

    @Override
    protected void onCreate(Bundle state) {
        saveLog(); // the last run's, if it ended in a crash: the native side starts the file over
        File program = new File(getFilesDir(), "program");
        try {
            installAssets(program);
            forgetOldDefaults();
            // RecompFrontend keeps the ROM, the saves, the settings and the mods in APP_FOLDER_PATH's folder.
            Os.setenv("APP_FOLDER_PATH", getFilesDir().getAbsolutePath(), true);
            Os.setenv("MP_PROGRAM_DIR", program.getAbsolutePath(), true);
            Os.setenv("MP_LOG", logFile().getAbsolutePath(), true);
            Os.setenv("MP_LANGUAGE", SettingsManager.language(this), true);
            Os.setenv("MP_HD_PACK", SettingsManager.hd(this) ? "1" : "0", true);
            Os.setenv("HOME", getFilesDir().getAbsolutePath(), true);
        } catch (IOException | ErrnoException e) {
            Log.e(TAG, "Couldn't install the program's files", e);
            Toast.makeText(this, R.string.install_failed, Toast.LENGTH_LONG).show();
        }
        super.onCreate(state);
        if (mBrokenLibraries || mLayout == null) {
            return; // SDL has shown its message
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        getWindow().setAttributes(params);

        overlay = new TouchOverlay(this);
        mLayout.addView(overlay, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        menu = new StartupManager(this, this);
        mLayout.addView(menu, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ((InputManager) getSystemService(Context.INPUT_SERVICE)).registerInputDeviceListener(this, handler);
        lookForGamepads();
        handler.post(readState);
    }

    @Override
    protected void onPause() {
        if (menu != null) {
            menu.inFront(false);
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (menu != null) {
            menu.inFront(true);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        saveLog();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(readState);
        ((InputManager) getSystemService(Context.INPUT_SERVICE)).unregisterInputDeviceListener(this);
        super.onDestroy();
        if (isFinishing()) {
            // The native side starts once in a process, so the next start needs a new one.
            System.exit(0);
        }
    }

    // SDL asks for every orientation for a window that can be resized, as the game's is; the game is played in landscape.
    @Override
    public void setOrientationBis(int w, int h, boolean resizable, String hint) {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) {
            hideBars();
        }
    }

    private void hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    // The menus open and close on the native side.
    private final Runnable readState = new Runnable() {
        @Override
        public void run() {
            state = nativeState();
            overlay.setState(state & (STATE_MENU | STATE_GAME));
            updateMenu();
            // SDL or Android can bring the bars back.
            if (Build.VERSION.SDK_INT >= 30 && ++ticks % 20 == 0 && hasWindowFocus()) {
                WindowInsets insets = getWindow().getDecorView().getRootWindowInsets();
                if (insets != null && insets.isVisible(WindowInsets.Type.systemBars())) {
                    hideBars();
                }
            }
            handler.postDelayed(this, 50);
        }
    };

    private void updateMenu() {
        if (menu == null) {
            return;
        }
        if ((state & (STATE_ROM_REFUSED | STATE_ROM_TAKEN)) != 0) {
            boolean taken = (state & STATE_ROM_TAKEN) != 0;
            Toast.makeText(this, taken ? R.string.rom_loaded : R.string.rom_refused, Toast.LENGTH_LONG).show();
            menu.refresh();
        }
        if ((state & STATE_GAME) != 0 && (state & STATE_MENU) == 0) {
            mLayout.removeView(menu);
            menu = null;
            return;
        }
        // The settings are the native side's: the menu steps aside until they close, which brings the launcher back.
        boolean settings = (state & STATE_MENU) != 0 && (state & STATE_LAUNCHER) == 0;
        if (settings != settingsOpen) {
            settingsOpen = settings;
            menu.setVisibility(settings ? View.GONE : View.VISIBLE);
            menu.refresh();
        }
    }

    private boolean inMenu() {
        return menu != null && !settingsOpen;
    }

    // What the start menu asks.

    @Override
    public boolean isReady() {
        return (state & STATE_LAUNCHER) != 0;
    }

    @Override
    public boolean hasRom() {
        return (state & STATE_ROM) != 0;
    }

    @Override
    public void start() {
        nativeCommand("start");
    }

    @Override
    public void pickRom() {
        nativeCommand("rom");
    }

    @Override
    public void openSettings(String tab) {
        nativeCommand(tab);
    }

    @Override
    public boolean hasHdPack() {
        return new File(getFilesDir(), "program/assets/hd.rtz").exists();
    }

    @Override
    public void setHdPack(boolean on) {
        nativeCommand(on ? "hd on" : "hd off");
    }

    @Override
    public void restart() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(getPackageName());
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        System.exit(0); // the native side starts once in a process
    }

    @Override
    public void exit() {
        finishAndRemoveTask();
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        return inMenu() ? menu.motion(event) : super.dispatchGenericMotionEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (inMenu() && menu.key(event)) {
            return true;
        }
        // Android's back, by its button or gesture: closes a menu, or opens the game's. A gamepad's B can send it too,
        // from the pad itself, and that is SDL's.
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && !event.isFromSource(InputDevice.SOURCE_GAMEPAD)) {
            if (event.getAction() == KeyEvent.ACTION_UP && overlay != null && !overlay.back()) {
                nativeBack();
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private File logFile() {
        return new File(getFilesDir(), "log.txt");
    }

    // The end of what the native side printed since the app started, under the app's version and the phone's model.
    private String logText() {
        String log;
        try (RandomAccessFile file = new RandomAccessFile(logFile(), "r")) {
            long length = Math.min(file.length(), 60000);
            file.seek(file.length() - length);
            byte[] bytes = new byte[(int) length];
            file.readFully(bytes);
            log = new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log = e.toString();
        }
        return BuildConfig.VERSION_NAME + ", " + Build.MANUFACTURER + " " + Build.MODEL + ", Android "
            + Build.VERSION.RELEASE + "\n" + log;
    }

    // The log as a file in Downloads, one that each run writes over: there is no other way to it on a phone.
    private void saveLog() {
        if (Build.VERSION.SDK_INT < 29 || !logFile().exists()) {
            return;
        }
        String name = getString(R.string.log_file);
        ContentResolver resolver = getContentResolver();
        Uri downloads = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        try {
            Uri uri = null;
            try (Cursor cursor = resolver.query(downloads, new String[] { MediaStore.MediaColumns._ID },
                    MediaStore.MediaColumns.DISPLAY_NAME + "=?", new String[] { name }, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    uri = ContentUris.withAppendedId(downloads, cursor.getLong(0));
                }
            }
            if (uri == null) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                values.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
                uri = resolver.insert(downloads, values);
            }
            if (uri == null) {
                return;
            }
            try (OutputStream out = resolver.openOutputStream(uri, "wt")) {
                out.write(logText().getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "Couldn't save the log", e);
        }
    }

    // The log to whoever the player picks.
    @Override
    public void shareLog() {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, logText());
        startActivity(Intent.createChooser(intent, getString(R.string.edit_log)));
    }

    // With a gamepad connected the touch pad goes, and its player with it: the gamepad is player 1's.
    private void lookForGamepads() {
        boolean found = false;
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            if (device != null && !device.isVirtual()
                    && (device.getSources() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
                    && (device.getSources() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) {
                found = true;
            }
        }
        overlay.setPadShown(!found);
        nativePadWanted(!found);
    }

    @Override
    public void onInputDeviceAdded(int id) {
        lookForGamepads();
    }

    @Override
    public void onInputDeviceRemoved(int id) {
        lookForGamepads();
    }

    @Override
    public void onInputDeviceChanged(int id) {
        lookForGamepads();
    }

    // Called by the native side, from a thread of its own, which waits for nativePicked.
    public void pickFiles(final boolean multiple) {
        runOnUiThread(() -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multiple);
            try {
                picking = true;
                startActivityForResult(intent, REQUEST_PICK);
            } catch (RuntimeException e) {
                Log.e(TAG, "No document picker", e);
                picking = false;
                Toast.makeText(this, R.string.no_picker, Toast.LENGTH_LONG).show();
                nativePicked(new String[0]);
            }
        });
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != REQUEST_PICK || !picking) {
            return;
        }
        picking = false;
        final ArrayList<Uri> uris = new ArrayList<>();
        if (result == Activity.RESULT_OK && data != null) {
            ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    uris.add(clip.getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
        }
        new Thread(() -> {
            ArrayList<String> paths = new ArrayList<>();
            File dir = new File(getCacheDir(), "picked");
            dir.mkdirs();
            for (Uri uri : uris) {
                File file = new File(dir, nameOf(uri));
                try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(file)) {
                    copy(in, out);
                    paths.add(file.getAbsolutePath());
                } catch (IOException | RuntimeException e) {
                    Log.e(TAG, "Couldn't read a picked file", e);
                    file.delete();
                    runOnUiThread(() -> Toast.makeText(this, R.string.read_failed, Toast.LENGTH_LONG).show());
                }
            }
            nativePicked(paths.toArray(new String[0]));
        }).start();
    }

    // The document's name, whose extension says what a mod is; never a path.
    private String nameOf(Uri uri) {
        String name = null;
        try (Cursor cursor = getContentResolver().query(uri, new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                name = cursor.getString(0);
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "A picked file has no name", e);
        }
        name = name == null ? "" : new File(name).getName();
        return name.isEmpty() || name.equals(".") || name.equals("..") ? "file" : name;
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        if (in == null) {
            throw new IOException("no stream");
        }
        byte[] buffer = new byte[1 << 16];
        int n;
        while ((n = in.read(buffer)) > 0) {
            out.write(buffer, 0, n);
        }
    }

    // The settings' file holds the defaults of the version that wrote it as if they were chosen. Texture Filtering's was
    // Nearest before the start menu, and Framerate's was the screen's own, 120 on many phones: once each, they go to
    // today's, which is 60 (the pictures shown a second, not the game's speed).
    private void forgetOldDefaults() {
        forgetOldDefault("filter", "\"Nearest\"", "\"Original\"");
        forgetOldDefault("framerate", "\"Display\"", "\"Manual\"");
    }

    private void forgetOldDefault(String upgrade, String old, String now) {
        android.content.SharedPreferences preferences = getSharedPreferences("upgrades", MODE_PRIVATE);
        File file = new File(getFilesDir(), "graphics.json");
        if (preferences.getBoolean(upgrade, false)) {
            return;
        }
        preferences.edit().putBoolean(upgrade, true).apply();
        if (!file.exists()) {
            return;
        }
        try {
            String text = new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            java.nio.file.Files.write(file.toPath(), text.replace(old, now).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Log.w(TAG, "Couldn't change the settings", e);
        }
    }

    // assets/program, out of the APK into the app's files, where the native side reads files by path: at each start of
    // another version of the app.
    private void installAssets(File program) throws IOException {
        File stamp = new File(program, "installed-" + BuildConfig.VERSION_CODE + "-" + getPackageCodePath().hashCode());
        if (stamp.exists()) {
            return;
        }
        delete(program);
        extract(getAssets(), "program", program);
        if (!stamp.createNewFile()) {
            throw new IOException("no stamp");
        }
    }

    private static void extract(AssetManager assets, String from, File to) throws IOException {
        String[] children = assets.list(from);
        if (children != null && children.length > 0) {
            if (!to.isDirectory() && !to.mkdirs()) {
                throw new IOException("no folder " + to);
            }
            for (String child : children) {
                extract(assets, from + "/" + child, new File(to, child));
            }
            return;
        }
        try (InputStream in = assets.open(from); OutputStream out = new FileOutputStream(to)) {
            copy(in, out);
        }
    }

    private static void delete(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                delete(child);
            }
        }
        file.delete();
    }
}
