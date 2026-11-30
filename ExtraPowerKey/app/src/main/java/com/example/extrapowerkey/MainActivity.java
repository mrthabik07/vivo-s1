package com.example.extrapowerkey;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    private TextView status;
    private LinearLayout layout;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);

        status = new TextView(this);
        status.setTextSize(16);
        layout.addView(status);

        addButton("1. Turn on the service (Accessibility)",
                () -> open(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        addButton("2. Set the extra button", () -> {
            if (ready()) {
                KeyService.learning = true;
                refresh();
            }
        });
        addButton("Test: turn screen off", () -> {
            if (ready()) KeyService.instance.lockScreen();
        });
        addButton("Test: screen off, then on after 5 seconds", () -> {
            if (ready()) KeyService.instance.testWake();
        });
        addButton("Shake to wake: on / off", () -> {
            SharedPreferences p = KeyService.prefs(this);
            p.edit().putBoolean(WaveWake.SHAKE, !p.getBoolean(WaveWake.SHAKE, false)).apply();
            refresh();
        });
        addButton("Test: power off / restart menu", () -> {
            if (ready()) KeyService.instance.showPowerMenu();
        });
        addButton("Remove saved button", () -> {
            KeyService.learning = false;
            KeyService.prefs(this).edit().remove(KeyService.KEY_CODE)
                    .remove(KeyService.KEY_SCAN).remove(KeyService.LAST_HOLD).apply();
            refresh();
        });
        addButton("Button not detected? Open assistant settings",
                () -> open(Settings.ACTION_VOICE_INPUT_SETTINGS));

        TextView help = new TextView(this);
        help.setText("\nExtra button: press once = screen off, press twice = power menu.\n\n"
                + "Screen on: move your hand over the top of the phone and away, or turn on "
                + "shake to wake and shake firmly twice.\n\n"
                + "Volume button: short press = volume, hold = screen off.\n\n"
                + "If the extra button is not detected, set Extra Power Key as the "
                + "assistant app, or use the Screen Off icon on your home screen.");
        layout.addView(help);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(layout);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        KeyService.prefs(this).registerOnSharedPreferenceChangeListener(this);
        refresh();
    }

    @Override
    protected void onPause() {
        KeyService.prefs(this).unregisterOnSharedPreferenceChangeListener(this);
        KeyService.learning = false; // never keep capturing outside this screen
        super.onPause();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        refresh();
    }

    private void refresh() {
        SharedPreferences p = KeyService.prefs(this);
        String service = KeyService.instance != null ? "ON" : "OFF";
        String button = p.contains(KeyService.KEY_CODE)
                ? KeyService.describe(p.getInt(KeyService.KEY_CODE, 0),
                        p.getInt(KeyService.KEY_SCAN, 0))
                : "not set";
        String text = "Service: " + service + "\nSaved button: " + button + "\n";
        if (p.contains(KeyService.LAST_HOLD)) {
            long held = p.getLong(KeyService.LAST_HOLD, -1);
            text += "Last press: " + (held < 0 ? "release not received" : held + " ms") + "\n";
        }
        text += "Shake to wake: "
                + (p.getBoolean(WaveWake.SHAKE, false) ? "ON" : "OFF") + "\n";
        if (KeyService.learning) text += "\nNOW PRESS THE EXTRA BUTTON...\n";
        status.setText(text);
    }

    private boolean ready() {
        if (KeyService.instance != null) return true;
        Toast.makeText(this, "Do step 1 first", Toast.LENGTH_LONG).show();
        return false;
    }

    private void open(String action) {
        try {
            startActivity(new Intent(action));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Open this from the phone Settings app", Toast.LENGTH_LONG).show();
        }
    }

    private void addButton(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        layout.addView(b);
    }
}
