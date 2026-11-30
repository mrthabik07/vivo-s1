package com.example.extrapowerkey;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/** Turns the screen off at once. Used by the "Screen Off" icon and the assistant button. */
public class LockActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (KeyService.instance != null) {
            KeyService.instance.lockScreen();
        } else {
            Toast.makeText(this, "First turn on Extra Power Key in Accessibility",
                    Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        finish();
    }
}
