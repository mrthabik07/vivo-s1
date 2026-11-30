package com.example.extrapowerkey;

import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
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
    static final String LAST_HOLD = "lastHoldMs";
    private static final long LONG_PRESS_MS = 700;
    private static final long DOUBLE_PRESS_MS = 600;

    /** The running service, or null when it is switched off. */
    static KeyService instance;
    /** True while the app waits for the user to press the button to be used. */
    static boolean learning;

    private long pressedAt;         // when our button went down, 0 if it is not down
    private int learnedDown = -1;   // swallow the release of the button just learned

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean waitingForSecondPress;
    private WaveWake waveWake;

    /** Runs when no second press followed the first one. */
    private final Runnable singlePress = () -> {
        waitingForSecondPress = false;
        lockScreen();
    };

    @Override
    protected void onServiceConnected() {
        instance = this;
        showRunningNotification();
        if (waveWake == null) {
            waveWake = new WaveWake(this);
            waveWake.start();
        }
    }

    /** A permanent notification makes the phone less likely to stop the service. */
    private void showRunningNotification() {
        NotificationChannel channel = new NotificationChannel(
                "running", "Service running", NotificationManager.IMPORTANCE_LOW);
        ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE))
                .createNotificationChannel(channel);
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, "running")
                .setSmallIcon(R.drawable.ic_power)
                .setContentTitle("Extra Power Key is running")
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        startForeground(1, notification);
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(singlePress);
        if (waveWake != null) waveWake.stop();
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

        // The extra button may never report its release, so count presses only.
        if (!isVolumeKey(code)) {
            if (down && event.getRepeatCount() == 0) extraButtonPressed();
            return true;
        }

        // Volume buttons: decide on release, using the time the button was held.
        if (down) {
            if (event.getRepeatCount() == 0) {
                pressedAt = event.getEventTime();
                prefs(this).edit().putLong(LAST_HOLD, -1).apply();
            }
        } else if (pressedAt != 0) {
            long held = event.getEventTime() - pressedAt;
            pressedAt = 0;
            prefs(this).edit().putLong(LAST_HOLD, held).apply();
            if (held < LONG_PRESS_MS) {
                shortPress(code);
            } else {
                lockScreen();
            }
        }
        return true; // stop the button's normal action
    }

    private void extraButtonPressed() {
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (!power.isInteractive()) {
            wakeScreen(this); // only works if the phone delivers the press while dark
        } else if (waitingForSecondPress) {
            handler.removeCallbacks(singlePress);
            waitingForSecondPress = false;
            showPowerMenu();
        } else {
            waitingForSecondPress = true;
            handler.postDelayed(singlePress, DOUBLE_PRESS_MS);
        }
    }

    private void shortPress(int code) {
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (!power.isInteractive()) {
            wakeScreen(this);
        } else {
            // A volume button keeps its normal job on a short press.
            AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            int direction = code == KeyEvent.KEYCODE_VOLUME_UP
                    ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
            audio.adjustSuggestedStreamVolume(direction,
                    AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI);
        }
    }

    @SuppressWarnings("deprecation")
    static void wakeScreen(Context context) {
        PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock lock = power.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "extrapowerkey:wake");
        lock.acquire(3000);
    }

    /** Safe check of waking: locks now and turns the screen on 5 seconds later. */
    void testWake() {
        PowerManager power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        // Keep the processor awake so the delayed wake-up really runs.
        power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "extrapowerkey:test").acquire(7000);
        handler.postDelayed(() -> wakeScreen(this), 5000);
        lockScreen();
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
