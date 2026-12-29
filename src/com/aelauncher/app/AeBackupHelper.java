package com.aelauncher.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.util.Log;

import com.android.launcher3.LauncherAppState;
import com.android.launcher3.LauncherFiles;
import com.android.launcher3.LauncherSettings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/**
 * Exports and imports AE Launcher preferences and workspace shortcuts via SAF JSON files.
 * Uses zero storage permissions.
 */
public final class AeBackupHelper {

    private static final String TAG = "AeBackupHelper";
    private static final int BACKUP_VERSION = 1;

    private AeBackupHelper() {
    }

    public static String exportToUri(Context context, Uri uri) throws Exception {
        JSONObject root = new JSONObject();
        root.put("version", BACKUP_VERSION);
        root.put("app", "AE Launcher");
        root.put("timestamp", System.currentTimeMillis());

        // 1. Export AE Launcher SharedPreferences
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(
                LauncherFiles.SHARED_PREFERENCES_KEY, Context.MODE_PRIVATE);
        JSONObject prefsJson = new JSONObject();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (value == null) {
                continue;
            }
            if (key.startsWith("ae_") || key.startsWith("pref_")) {
                JSONObject typed = new JSONObject();
                if (value instanceof Boolean) {
                    typed.put("type", "bool");
                    typed.put("value", value);
                } else if (value instanceof Integer) {
                    typed.put("type", "int");
                    typed.put("value", value);
                } else if (value instanceof Long) {
                    typed.put("type", "long");
                    typed.put("value", value);
                } else if (value instanceof Float) {
                    typed.put("type", "float");
                    typed.put("value", ((Float) value).doubleValue());
                } else if (value instanceof String) {
                    typed.put("type", "string");
                    typed.put("value", value);
                } else if (value instanceof Set) {
                    typed.put("type", "stringset");
                    JSONArray arr = new JSONArray();
                    for (Object s : (Set<?>) value) {
                        if (s != null) {
                            arr.put(s.toString());
                        }
                    }
                    typed.put("value", arr);
                } else {
                    continue;
                }
                prefsJson.put(key, typed);
            }
        }
        root.put("prefs", prefsJson);

        // 2. Export workspace screens & favorites (apps/folders; widgets are host-ID bound)
        ContentResolver cr = context.getContentResolver();
        JSONArray favoritesArr = new JSONArray();
        String[] favCols = {
                LauncherSettings.Favorites._ID,
                LauncherSettings.Favorites.TITLE,
                LauncherSettings.Favorites.INTENT,
                LauncherSettings.Favorites.CONTAINER,
                LauncherSettings.Favorites.SCREEN,
                LauncherSettings.Favorites.CELLX,
                LauncherSettings.Favorites.CELLY,
                LauncherSettings.Favorites.SPANX,
                LauncherSettings.Favorites.SPANY,
                LauncherSettings.Favorites.ITEM_TYPE,
                LauncherSettings.Favorites.RANK
        };
        try (Cursor c = cr.query(LauncherSettings.Favorites.CONTENT_URI, favCols, null, null, null)) {
            if (c != null) {
                while (c.moveToNext()) {
                    int itemType = c.getInt(9);
                    if (itemType == LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET
                            || itemType == LauncherSettings.Favorites.ITEM_TYPE_CUSTOM_APPWIDGET) {
                        continue;
                    }
                    JSONObject row = new JSONObject();
                    row.put("id", c.getLong(0));
                    row.put("title", c.isNull(1) ? JSONObject.NULL : c.getString(1));
                    row.put("intent", c.isNull(2) ? JSONObject.NULL : c.getString(2));
                    row.put("container", c.getLong(3));
                    row.put("screen", c.getLong(4));
                    row.put("cellX", c.getInt(5));
                    row.put("cellY", c.getInt(6));
                    row.put("spanX", c.getInt(7));
                    row.put("spanY", c.getInt(8));
                    row.put("itemType", itemType);
                    row.put("rank", c.getInt(10));
                    favoritesArr.put(row);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Skipping favorites export: " + e.getMessage());
        }
        root.put("favorites", favoritesArr);

        try (OutputStream out = cr.openOutputStream(uri)) {
            if (out == null) {
                throw new IllegalStateException("Could not open output file");
            }
            out.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
            out.flush();
        }
        return "Saved " + prefsJson.length() + " settings and " + favoritesArr.length() + " items";
    }

    public static String importFromUri(Context context, Uri uri) throws Exception {
        ContentResolver cr = context.getContentResolver();
        StringBuilder sb = new StringBuilder();
        try (InputStream in = cr.openInputStream(uri)) {
            if (in == null) {
                throw new IllegalStateException("Could not open backup file");
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
        }

        JSONObject root = new JSONObject(sb.toString());
        int restoredPrefs = 0;
        JSONObject prefsJson = root.optJSONObject("prefs");
        if (prefsJson != null) {
            SharedPreferences.Editor editor = context.getApplicationContext()
                    .getSharedPreferences(LauncherFiles.SHARED_PREFERENCES_KEY, Context.MODE_PRIVATE)
                    .edit();
            Iterator<String> keys = prefsJson.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (!key.startsWith("ae_") && !key.startsWith("pref_")) {
                    continue;
                }
                JSONObject typed = prefsJson.optJSONObject(key);
                if (typed == null) {
                    continue;
                }
                String type = typed.optString("type", "");
                switch (type) {
                    case "bool":
                        editor.putBoolean(key, typed.optBoolean("value"));
                        restoredPrefs++;
                        break;
                    case "int":
                        editor.putInt(key, typed.optInt("value"));
                        restoredPrefs++;
                        break;
                    case "long":
                        editor.putLong(key, typed.optLong("value"));
                        restoredPrefs++;
                        break;
                    case "float":
                        editor.putFloat(key, (float) typed.optDouble("value"));
                        restoredPrefs++;
                        break;
                    case "string":
                        editor.putString(key, typed.optString("value"));
                        restoredPrefs++;
                        break;
                    case "stringset":
                        JSONArray arr = typed.optJSONArray("value");
                        Set<String> set = new HashSet<>();
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                set.add(arr.optString(i));
                            }
                        }
                        editor.putStringSet(key, set);
                        restoredPrefs++;
                        break;
                }
            }
            editor.apply();
        }

        int restoredItems = 0;
        JSONArray favoritesArr = root.optJSONArray("favorites");
        if (favoritesArr != null && favoritesArr.length() > 0) {
            try {
                // Keep existing widgets untouched; replace only backed-up app/folder rows.
                String where = LauncherSettings.Favorites.ITEM_TYPE + " NOT IN (?, ?)";
                String[] args = {
                        String.valueOf(LauncherSettings.Favorites.ITEM_TYPE_APPWIDGET),
                        String.valueOf(LauncherSettings.Favorites.ITEM_TYPE_CUSTOM_APPWIDGET)
                };
                cr.delete(LauncherSettings.Favorites.CONTENT_URI, where, args);

                for (int i = 0; i < favoritesArr.length(); i++) {
                    JSONObject row = favoritesArr.optJSONObject(i);
                    if (row == null) {
                        continue;
                    }
                    ContentValues cv = new ContentValues();
                    cv.put(LauncherSettings.Favorites._ID, row.getLong("id"));
                    if (!row.isNull("title")) {
                        cv.put(LauncherSettings.Favorites.TITLE, row.getString("title"));
                    }
                    if (!row.isNull("intent")) {
                        cv.put(LauncherSettings.Favorites.INTENT, row.getString("intent"));
                    }
                    cv.put(LauncherSettings.Favorites.CONTAINER, row.getLong("container"));
                    cv.put(LauncherSettings.Favorites.SCREEN, row.getLong("screen"));
                    cv.put(LauncherSettings.Favorites.CELLX, row.getInt("cellX"));
                    cv.put(LauncherSettings.Favorites.CELLY, row.getInt("cellY"));
                    cv.put(LauncherSettings.Favorites.SPANX, row.getInt("spanX"));
                    cv.put(LauncherSettings.Favorites.SPANY, row.getInt("spanY"));
                    cv.put(LauncherSettings.Favorites.ITEM_TYPE, row.getInt("itemType"));
                    cv.put(LauncherSettings.Favorites.RANK, row.getInt("rank"));
                    if (cr.insert(LauncherSettings.Favorites.CONTENT_URI, cv) != null) {
                        restoredItems++;
                    }
                }
                LauncherAppState.getInstance(context).getModel().forceReload();
            } catch (Exception e) {
                Log.w(TAG, "Favorites restore warning: " + e.getMessage());
            }
        }

        return "Restored " + restoredPrefs + " settings and " + restoredItems + " items";
    }
}
