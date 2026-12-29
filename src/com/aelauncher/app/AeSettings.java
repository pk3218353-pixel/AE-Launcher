package com.aelauncher.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

import com.android.launcher3.LauncherFiles;

import java.util.HashSet;
import java.util.Set;

/**
 * Centralized SharedPreferences access for AE Launcher settings.
 */
public final class AeSettings {

    public static final String KEY_THEME_MODE = "ae_theme_mode";
    public static final String KEY_DESKTOP_COLUMNS = "ae_desktop_columns";
    public static final String KEY_DESKTOP_ROWS = "ae_desktop_rows";
    public static final String KEY_DRAWER_COLUMNS = "ae_drawer_columns";
    public static final String KEY_DRAWER_ROWS = "ae_drawer_rows";
    public static final String KEY_HOTSEAT_ICONS = "ae_hotseat_icons";
    public static final String KEY_GLASS_ICONS = "ae_glass_icons";
    public static final String KEY_GLASS_STYLE = "ae_glass_style";
    public static final String KEY_HIDDEN_APPS = "ae_hidden_apps";
    public static final String KEY_LOCK_HIDDEN_APPS = "ae_lock_hidden_apps";
    public static final String KEY_RESTART = "ae_restart_launcher";
    public static final String KEY_MANAGE_HIDDEN = "ae_manage_hidden_apps";
    public static final String KEY_ISLAND_CUSTOMIZE = "ae_island_customize";

    public static final String KEY_ISLAND_ENABLED = "ae_island_enabled";
    public static final String KEY_ISLAND_POSITION = "ae_island_position";
    public static final String KEY_ISLAND_MARGIN_TOP = "ae_island_margin_top";
    public static final String KEY_ISLAND_OFFSET_X = "ae_island_offset_x";
    public static final String KEY_ISLAND_WIDTH = "ae_island_width";
    public static final String KEY_ISLAND_HEIGHT = "ae_island_height";
    public static final String KEY_ISLAND_RADIUS = "ae_island_radius";
    public static final String KEY_ISLAND_BATTERY = "ae_island_battery";
    public static final String KEY_ISLAND_MEDIA = "ae_island_media";
    public static final String KEY_ISLAND_CLOCK = "ae_island_clock";
    public static final String KEY_ISLAND_DATE = "ae_island_date";
    public static final String KEY_ISLAND_NOTIFICATIONS = "ae_island_notifications";
    public static final String KEY_ISLAND_WAVE = "ae_island_wave";
    public static final String KEY_ISLAND_HIDE_STATUS_BAR = "ae_island_hide_status_bar";
    public static final String KEY_ISLAND_STYLE = "ae_island_style";
    public static final String KEY_ISLAND_AUTO_HIDE = "ae_island_auto_hide";
    public static final String ISLAND_STYLE_BLACK = "black";
    public static final String ISLAND_STYLE_GLASS = "glass";
    public static final String ISLAND_STYLE_ACCENT = "accent";
    public static final String KEY_SWIPE_DOWN_NOTIFICATIONS = "ae_swipe_down_notifications";
    public static final String KEY_DRAWER_SECTION_HEADERS = "ae_drawer_section_headers";
    public static final String KEY_LOCK_LAYOUT = "ae_lock_layout";
    public static final String KEY_MONOCHROME_ICONS = "ae_monochrome_icons";
    public static final String KEY_GLANCE_CONTEXT = "ae_glance_context";
    public static final String KEY_BADGE_COUNT = "ae_badge_count";
    public static final String KEY_DOUBLE_TAP_SLEEP = "ae_double_tap_sleep";
    public static final String KEY_AUTO_FOCUS_SEARCH = "ae_auto_focus_search";
    public static final String KEY_BACKUP_LAYOUT = "ae_backup_layout";
    public static final String KEY_RESTORE_LAYOUT = "ae_restore_layout";
    public static final String KEY_DRAWER_BLUR = "ae_drawer_blur";
    public static final String KEY_GLANCE_WEATHER = "ae_glance_weather";
    public static final String KEY_GLANCE_CALENDAR = "ae_glance_calendar";
    public static final String KEY_DRAWER_CONTACTS = "ae_drawer_contacts";
    public static final String KEY_CUSTOM_LABELS = "ae_custom_labels";
    public static final String KEY_LOCKED_APPS = "ae_locked_apps";
    public static final String KEY_WEATHER_CACHE_TEXT = "ae_weather_cache_text";
    public static final String KEY_WEATHER_CACHE_TIME = "ae_weather_cache_time";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";
    public static final String THEME_BLACK = "black";

    public static final String EXTRA_OPEN_ISLAND_CALIBRATOR = "ae_open_island_calibrator";

    private AeSettings() {
    }

    public static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(
                LauncherFiles.SHARED_PREFERENCES_KEY, Context.MODE_PRIVATE);
    }

    public static String getThemeMode(Context context) {
        return prefs(context).getString(KEY_THEME_MODE, THEME_SYSTEM);
    }

    public static boolean isDarkMode(Context context) {
        String mode = getThemeMode(context);
        if (THEME_DARK.equals(mode) || THEME_BLACK.equals(mode)) {
            return true;
        }
        if (THEME_LIGHT.equals(mode)) {
            return false;
        }
        int night = context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    public static boolean isBlackTheme(Context context) {
        return THEME_BLACK.equals(getThemeMode(context));
    }

    private static int getIntSetting(Context context, String key, int fallback) {
        String raw = prefs(context).getString(key, "0");
        try {
            int val = Integer.parseInt(raw);
            return val > 0 ? val : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static int getDesktopColumns(Context context, int fallback) {
        return getIntSetting(context, KEY_DESKTOP_COLUMNS, fallback);
    }

    public static int getDesktopRows(Context context, int fallback) {
        return getIntSetting(context, KEY_DESKTOP_ROWS, fallback);
    }

    public static int getDrawerColumns(Context context, int fallback) {
        return getIntSetting(context, KEY_DRAWER_COLUMNS, fallback);
    }

    public static int getDrawerRows(Context context) {
        return getIntSetting(context, KEY_DRAWER_ROWS, 0);
    }

    public static int getHotseatIcons(Context context, int fallback) {
        return getIntSetting(context, KEY_HOTSEAT_ICONS, fallback);
    }

    public static boolean isGlassIconsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_GLASS_ICONS, false);
    }

    public static String getGlassStyle(Context context) {
        return prefs(context).getString(KEY_GLASS_STYLE, "frosted");
    }

    public static boolean isLockHiddenAppsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_LOCK_HIDDEN_APPS, false);
    }

    public static Set<String> getHiddenApps(Context context) {
        return new HashSet<>(prefs(context).getStringSet(KEY_HIDDEN_APPS, new HashSet<String>()));
    }

    public static void setAppHidden(Context context, ComponentName component, boolean hidden) {
        if (component == null) {
            return;
        }
        Set<String> set = getHiddenApps(context);
        String flat = component.flattenToString();
        if (hidden) {
            set.add(flat);
        } else {
            set.remove(flat);
        }
        prefs(context).edit().putStringSet(KEY_HIDDEN_APPS, set).apply();
    }

    public static boolean isAppHidden(Context context, ComponentName component) {
        return component != null && getHiddenApps(context).contains(component.flattenToString());
    }

    // Dynamic Island
    public static boolean isIslandEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ISLAND_ENABLED, true);
    }

    public static void setIslandEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ISLAND_ENABLED, value).apply();
    }

    public static String getIslandPosition(Context context) {
        return prefs(context).getString(KEY_ISLAND_POSITION, "center");
    }

    public static void setIslandPosition(Context context, String value) {
        prefs(context).edit().putString(KEY_ISLAND_POSITION, value).apply();
    }

    public static int getIslandMarginTop(Context context) {
        return prefs(context).getInt(KEY_ISLAND_MARGIN_TOP, 4);
    }

    public static void setIslandMarginTop(Context context, int dp) {
        prefs(context).edit().putInt(KEY_ISLAND_MARGIN_TOP, dp).apply();
    }

    public static int getIslandOffsetX(Context context) {
        return prefs(context).getInt(KEY_ISLAND_OFFSET_X, 0);
    }

    public static void setIslandOffsetX(Context context, int dp) {
        prefs(context).edit().putInt(KEY_ISLAND_OFFSET_X, dp).apply();
    }

    public static int getIslandWidth(Context context) {
        return prefs(context).getInt(KEY_ISLAND_WIDTH, 125);
    }

    public static void setIslandWidth(Context context, int dp) {
        prefs(context).edit().putInt(KEY_ISLAND_WIDTH, dp).apply();
    }

    public static int getIslandHeight(Context context) {
        return prefs(context).getInt(KEY_ISLAND_HEIGHT, 28);
    }

    public static void setIslandHeight(Context context, int dp) {
        prefs(context).edit().putInt(KEY_ISLAND_HEIGHT, dp).apply();
    }

    public static int getIslandRadius(Context context) {
        return prefs(context).getInt(KEY_ISLAND_RADIUS, 16);
    }

    public static void setIslandRadius(Context context, int dp) {
        prefs(context).edit().putInt(KEY_ISLAND_RADIUS, dp).apply();
    }

    public static boolean isIslandBatteryEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ISLAND_BATTERY, true);
    }

    public static void setIslandBatteryEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ISLAND_BATTERY, value).apply();
    }

    public static boolean isIslandMediaEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ISLAND_MEDIA, true);
    }

    public static void setIslandMediaEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ISLAND_MEDIA, value).apply();
    }

    public static boolean isIslandClockEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ISLAND_CLOCK, false);
    }

    public static void setIslandClockEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ISLAND_CLOCK, value).apply();
    }

    public static boolean isIslandDateEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ISLAND_DATE, false);
    }

    public static void setIslandDateEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ISLAND_DATE, value).apply();
    }

    public static boolean isIslandNotificationsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ISLAND_NOTIFICATIONS, true);
    }

    public static void setIslandNotificationsEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ISLAND_NOTIFICATIONS, value).apply();
    }

    public static boolean isIslandWaveEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ISLAND_WAVE, true);
    }

    public static void setIslandWaveEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ISLAND_WAVE, value).apply();
    }

    public static boolean isIslandHideStatusBar(Context context) {
        return isIslandEnabled(context) && prefs(context).getBoolean(KEY_ISLAND_HIDE_STATUS_BAR, true);
    }

    public static void setIslandHideStatusBar(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ISLAND_HIDE_STATUS_BAR, value).apply();
    }

    public static String getIslandStyle(Context context) {
        return prefs(context).getString(KEY_ISLAND_STYLE, ISLAND_STYLE_BLACK);
    }

    public static void setIslandStyle(Context context, String style) {
        prefs(context).edit().putString(KEY_ISLAND_STYLE, style).apply();
    }

    public static boolean isIslandAutoHideEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ISLAND_AUTO_HIDE, false);
    }

    public static void setIslandAutoHideEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ISLAND_AUTO_HIDE, value).apply();
    }

    public static boolean isSwipeDownNotificationsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_SWIPE_DOWN_NOTIFICATIONS, true);
    }

    public static boolean isDrawerSectionHeadersEnabled(Context context) {
        return prefs(context).getBoolean(KEY_DRAWER_SECTION_HEADERS, true);
    }

    public static boolean isLayoutLocked(Context context) {
        return prefs(context).getBoolean(KEY_LOCK_LAYOUT, false);
    }

    public static boolean isMonochromeIconsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_MONOCHROME_ICONS, false);
    }

    public static boolean isGlanceContextEnabled(Context context) {
        return prefs(context).getBoolean(KEY_GLANCE_CONTEXT, true);
    }

    public static boolean isBadgeCountEnabled(Context context) {
        return prefs(context).getBoolean(KEY_BADGE_COUNT, true);
    }

    public static boolean isDoubleTapSleepEnabled(Context context) {
        return prefs(context).getBoolean(KEY_DOUBLE_TAP_SLEEP, false);
    }

    public static boolean isAutoFocusSearchEnabled(Context context) {
        return prefs(context).getBoolean(KEY_AUTO_FOCUS_SEARCH, false);
    }

    public static boolean isDrawerBlurEnabled(Context context) {
        return prefs(context).getBoolean(KEY_DRAWER_BLUR, true);
    }

    public static boolean isGlanceWeatherEnabled(Context context) {
        return prefs(context).getBoolean(KEY_GLANCE_WEATHER, false);
    }

    public static boolean isGlanceCalendarEnabled(Context context) {
        return prefs(context).getBoolean(KEY_GLANCE_CALENDAR, false);
    }

    public static boolean isDrawerContactsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_DRAWER_CONTACTS, false);
    }

    public static String getCachedWeatherText(Context context) {
        return prefs(context).getString(KEY_WEATHER_CACHE_TEXT, null);
    }

    public static long getCachedWeatherTime(Context context) {
        return prefs(context).getLong(KEY_WEATHER_CACHE_TIME, 0L);
    }

    public static void setCachedWeather(Context context, String text, long timeMs) {
        prefs(context).edit()
                .putString(KEY_WEATHER_CACHE_TEXT, text)
                .putLong(KEY_WEATHER_CACHE_TIME, timeMs)
                .apply();
    }

    private static volatile java.util.Map<String, String> sCustomLabelsCache = null;

    private static java.util.Map<String, String> ensureCustomLabelsCache(Context context) {
        java.util.Map<String, String> cache = sCustomLabelsCache;
        if (cache != null) {
            return cache;
        }
        cache = new java.util.HashMap<>();
        String raw = prefs(context).getString(KEY_CUSTOM_LABELS, null);
        if (raw != null && !raw.isEmpty()) {
            try {
                org.json.JSONObject obj = new org.json.JSONObject(raw);
                java.util.Iterator<String> keys = obj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    String val = obj.optString(k, null);
                    if (val != null && !val.trim().isEmpty()) {
                        cache.put(k, val.trim());
                    }
                }
            } catch (Exception ignored) {
            }
        }
        sCustomLabelsCache = cache;
        return cache;
    }

    public static String getCustomLabel(Context context, ComponentName component) {
        if (context == null || component == null) {
            return null;
        }
        return ensureCustomLabelsCache(context).get(component.flattenToString());
    }

    public static void setCustomLabel(Context context, ComponentName component, String label) {
        if (context == null || component == null) {
            return;
        }
        java.util.Map<String, String> cache = new java.util.HashMap<>(ensureCustomLabelsCache(context));
        String key = component.flattenToString();
        String trimmed = label != null ? label.trim() : "";
        if (trimmed.isEmpty()) {
            cache.remove(key);
        } else {
            cache.put(key, trimmed);
        }
        sCustomLabelsCache = cache;
        try {
            org.json.JSONObject obj = new org.json.JSONObject(cache);
            prefs(context).edit().putString(KEY_CUSTOM_LABELS, obj.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static Set<String> getLockedApps(Context context) {
        return new HashSet<>(prefs(context).getStringSet(KEY_LOCKED_APPS, new HashSet<String>()));
    }

    public static boolean isAppLocked(Context context, ComponentName component) {
        return component != null && getLockedApps(context).contains(component.flattenToString());
    }

    public static void setAppLocked(Context context, ComponentName component, boolean locked) {
        if (component == null) {
            return;
        }
        Set<String> set = getLockedApps(context);
        String flat = component.flattenToString();
        if (locked) {
            set.add(flat);
        } else {
            set.remove(flat);
        }
        prefs(context).edit().putStringSet(KEY_LOCKED_APPS, set).apply();
    }
}
