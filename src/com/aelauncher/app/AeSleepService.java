package com.aelauncher.app;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import com.android.launcher3.R;

/**
 * Optional minimal AccessibilityService used solely to lock the screen on double-tap.
 * Does not read window content or observe accessibility events.
 */
public class AeSleepService extends AccessibilityService {

    private static AeSleepService sInstance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        sInstance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        if (sInstance == this) {
            sInstance = null;
        }
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        if (sInstance == this) {
            sInstance = null;
        }
        super.onDestroy();
    }

    public static boolean isRunning() {
        return sInstance != null;
    }

    public static boolean lockScreen(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            Toast.makeText(context, R.string.ae_double_tap_sleep_unsupported, Toast.LENGTH_SHORT).show();
            return false;
        }
        AeSleepService service = sInstance;
        if (service == null) {
            Toast.makeText(context, R.string.ae_double_tap_sleep_enable_prompt, Toast.LENGTH_SHORT).show();
            try {
                context.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) {
            }
            return false;
        }
        return service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }
}
