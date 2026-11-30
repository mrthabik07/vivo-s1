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
 * uncovering it quickly (a hand wave) turns the screen on.
 */
class WaveWake extends BroadcastReceiver implements SensorEventListener {

    /** A longer cover (pocket, face down on a table) is ignored. */
    private static final long MAX_COVER_NANOS = 1_500_000_000L;

    private final Context context;
    private final SensorManager sensors;
    private final Sensor proximity;
    private long coveredAt; // 0 while the sensor is clear

    WaveWake(Context context) {
        this.context = context;
        sensors = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        proximity = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY);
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
        sensors.unregisterListener(this);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
            listen();
        } else {
            sensors.unregisterListener(this); // save battery while the screen is on
        }
    }

    private void listen() {
        coveredAt = 0;
        sensors.unregisterListener(this);
        if (proximity != null) {
            sensors.registerListener(this, proximity, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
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
