package com.aelauncher.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Tracks local app launch counts to power the Most Used row in the app drawer.
 */
public final class AppLaunchTracker {

    private static final String PREF_NAME = "ae_app_launch_stats";

    private AppLaunchTracker() {
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static void recordLaunch(Context context, String packageName) {
        if (context == null || packageName == null || packageName.isEmpty()) {
            return;
        }
        SharedPreferences prefs = getPrefs(context);
        prefs.edit().putInt(packageName, prefs.getInt(packageName, 0) + 1).apply();
    }

    public static List<String> getTopPackages(Context context, int limit) {
        List<String> result = new ArrayList<>();
        if (context == null || limit <= 0) {
            return result;
        }
        Map<String, ?> all = getPrefs(context).getAll();
        if (all == null || all.isEmpty()) {
            return result;
        }
        List<Map.Entry<String, ?>> entries = new ArrayList<>(all.entrySet());
        Collections.sort(entries, new Comparator<Map.Entry<String, ?>>() {
            @Override
            public int compare(Map.Entry<String, ?> a, Map.Entry<String, ?> b) {
                int ca = a.getValue() instanceof Integer ? (Integer) a.getValue() : 0;
                int cb = b.getValue() instanceof Integer ? (Integer) b.getValue() : 0;
                return Integer.compare(cb, ca);
            }
        });
        for (int i = 0; i < entries.size() && result.size() < limit; i++) {
            Map.Entry<String, ?> e = entries.get(i);
            int count = e.getValue() instanceof Integer ? (Integer) e.getValue() : 0;
            if (count > 0) {
                result.add(e.getKey());
            }
        }
        return result;
    }
}
