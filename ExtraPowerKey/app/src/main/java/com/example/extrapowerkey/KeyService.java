package com.example.extrapowerkey;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

/** Listens for the chosen hardware button. */
public class KeyService extends AccessibilityService {

    static final String PREFS = "settings";
    static final String KEY_CODE = "keyCode";
    static final String KEY_SCAN = "scanCode";
    private static final long LONG_PRESS_MS = 600;

    /** The running service, or null when it is switched off. */
    static KeyService instance;
    /** True while the app waits for the user to press the button to be used. */
    static boolean learning;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean tracking;       // our button is currently held down
    private boolean longPressDone;
    private int learnedDown = -1;   // swallow the release of the button just learned
    private int heldCode;

    private final Runnable longPress = () -> {
        longPressDone = true;
        if (isVolumeKey(heldCode)) {
            lockScreen();
        } else {
            showPowerMenu();
        }
    };

    @Override
    protected void onServiceConnected() {
        instance = this;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(longPress);
        instance = null;
        learning = false;
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) { }

    @Override
    public void onInterrupt() { }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        int scan = event.getScanCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        int id = identity(code, scan);

        if (!down && id == learnedDown) {
            learnedDown = -1;
            return true;
        }

        if (learning) {
            if (!down || isReserved(code)) return false;
            prefs(this).edit().putInt(KEY_CODE, code).putInt(KEY_SCAN, scan).apply();
            learning = false;
            learnedDown = id;
            toast("Button saved: " + describe(code, scan));
            return true;
        }

        if (!matches(code, scan)) return false;

        if (down) {
            if (event.getRepeatCount() == 0) {
                tracking = true;
                longPressDone = false;
                heldCode = code;
                handler.postDelayed(longPress, LONG_PRESS_MS);
            }
        } else if (tracking) {
            tracking = false;
            handler.removeCallbacks(longPress);
            if (!longPressDone && !event.isCanceled()) shortPress(code);
        }
        return true; // stop the button's normal action
    }

    private void shortPress(int code) {
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (!power.isInteractive()) {
            wakeScreen(power);
        } else if (isVolumeKey(code)) {
            // A volume button keeps its normal job on a short press.
            AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            int direction = code == KeyEvent.KEYCODE_VOLUME_UP
                    ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
            audio.adjustSuggestedStreamVolume(direction,
                    AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI);
        } else {
            lockScreen();
        }
    }

    @SuppressWarnings("deprecation")
    private void wakeScreen(PowerManager power) {
        PowerManager.WakeLock lock = power.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "extrapowerkey:wake");
        lock.acquire(3000);
    }

    void lockScreen() {
        if (!performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)) toast("Could not lock the screen");
    }

    void showPowerMenu() {
        if (!performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)) toast("Could not open the power menu");
    }

    private boolean matches(int code, int scan) {
        SharedPreferences p = prefs(this);
        if (!p.contains(KEY_CODE)) return false;
        return identity(code, scan) == identity(p.getInt(KEY_CODE, 0), p.getInt(KEY_SCAN, 0));
    }

    /** Some extra buttons report no key code, so fall back to the hardware scan code. */
    private static int identity(int code, int scan) {
        return code != KeyEvent.KEYCODE_UNKNOWN ? code : 100000 + scan;
    }

    /** Buttons that must never be taken over. */
    private static boolean isReserved(int code) {
        return code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_HOME
                || code == KeyEvent.KEYCODE_APP_SWITCH || code == KeyEvent.KEYCODE_POWER;
    }

    static boolean isVolumeKey(int code) {
        return code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN;
    }

    static String describe(int code, int scan) {
        return KeyEvent.keyCodeToString(code) + " (scan " + scan + ")";
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
