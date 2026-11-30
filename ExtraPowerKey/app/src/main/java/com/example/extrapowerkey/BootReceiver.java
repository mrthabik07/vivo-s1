package com.example.extrapowerkey;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Does nothing itself: Android restarts the accessibility service after a reboot.
 * Declaring it lets autostart managers recognise the app.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) { }
}
