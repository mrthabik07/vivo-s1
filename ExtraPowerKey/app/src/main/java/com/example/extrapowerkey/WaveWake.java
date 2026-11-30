package com.example.extrapowerkey;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.PowerManager;

/**
 * While the screen is off, watches the proximity sensor. Covering it and
 * uncovering it quickly (a hand wave) turns the screen on. If "shake to wake"
 * is switched on, two firm shakes turn it on too.
 */
class WaveWake extends BroadcastReceiver implements SensorEventListener {

    /** A longer cover (pocket, face down on a table) is ignored. */
    private static final long MAX_COVER_NANOS = 1_500_000_000L;

    private final Context context;
    private final SensorManager sensors;
    private final Sensor proximity;
    private long coveredAt; // 0 while the sensor is clear

    static final String SHAKE = "shakeToWake";
    private static final float SHAKE_G = 2.2f;
    private final Sensor motion;
    private final PowerManager.WakeLock awake;
    private long firstShakeAt; // 0 until the first shake is seen

    WaveWake(Context context) {
        this.context = context;
        sensors = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        proximity = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY);
        motion = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        awake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "extrapowerkey:shake");
        awake.setReferenceCounted(false);
    }

    void start() {
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        context.registerReceiver(this, filter);
        PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (!power.isInteractive()) listen();
    }

    void stop() {
        context.unregisterReceiver(this);
        stopListening();
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
            listen();
        } else {
            stopListening(); // save battery while the screen is on
        }
    }

    private void listen() {
        stopListening();
        coveredAt = 0;
        firstShakeAt = 0;
        if (proximity != null) {
            sensors.registerListener(this, proximity, SensorManager.SENSOR_DELAY_NORMAL);
        }
        if (motion != null && KeyService.prefs(context).getBoolean(SHAKE, false)) {
            // The motion sensor only reports while the processor is awake (uses battery).
            awake.acquire();
            sensors.registerListener(this, motion, SensorManager.SENSOR_DELAY_UI);
        }
    }

    private void stopListening() {
        sensors.unregisterListener(this);
        if (awake.isHeld()) awake.release();
    }

    /** Two hard movements, 0.15 to 1 second apart, count as a shake. */
    private void onMotion(SensorEvent event) {
        float x = event.values[0], y = event.values[1], z = event.values[2];
        double g = Math.sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH;
        if (g < SHAKE_G) return;
        long gap = event.timestamp - firstShakeAt;
        if (firstShakeAt == 0 || gap > 1_000_000_000L) {
            firstShakeAt = event.timestamp;
        } else if (gap > 150_000_000L) {
            firstShakeAt = 0;
            KeyService.wakeScreen(context);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            onMotion(event);
            return;
        }
        float far = proximity.getMaximumRange();
        boolean near = event.values[0] < Math.min(far, 5f);
        if (near) {
            if (coveredAt == 0) coveredAt = event.timestamp;
        } else if (coveredAt != 0) {
            boolean wave = event.timestamp - coveredAt <= MAX_COVER_NANOS;
            coveredAt = 0;
            if (wave) KeyService.wakeScreen(context);
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) { }
}
