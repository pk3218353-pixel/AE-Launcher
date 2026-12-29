package com.aelauncher.app;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.RemoteViews;

import androidx.core.content.ContextCompat;

import com.android.launcher3.R;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Native movable, resizable Date + Day Glance widget.
 * Supports optional Open-Meteo weather (free, no API key), optional next Calendar event,
 * alarm/battery context, and split tap zones (date → Calendar, context → Clock).
 */
public class AeGlanceWidgetProvider extends AppWidgetProvider {

    public static final String PREF_AUTO_PLACED = "ae_glance_widget_placed_v2";
    private static final long WEATHER_TTL_MS = 30L * 60L * 1000L;
    private static final ExecutorService WEATHER_EXECUTOR = Executors.newSingleThreadExecutor();
    private static volatile boolean sWeatherFetchInFlight = false;

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateWidgets(context, appWidgetManager, appWidgetIds);
        maybeRefreshWeatherAsync(context.getApplicationContext());
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent == null || intent.getAction() == null) {
            return;
        }
        String action = intent.getAction();
        if (Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED.equals(action)
                || Intent.ACTION_POWER_CONNECTED.equals(action)
                || Intent.ACTION_POWER_DISCONNECTED.equals(action)) {
            refreshAll(context);
        }
    }

    public static void refreshAll(Context context) {
        if (context == null) {
            return;
        }
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            ComponentName cn = new ComponentName(context, AeGlanceWidgetProvider.class);
            int[] ids = mgr.getAppWidgetIds(cn);
            if (ids != null && ids.length > 0) {
                updateWidgets(context, mgr, ids);
                maybeRefreshWeatherAsync(context.getApplicationContext());
            }
        } catch (Exception ignored) {
        }
    }

    public static boolean hasAnyInstance(Context context) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            ComponentName cn = new ComponentName(context, AeGlanceWidgetProvider.class);
            int[] ids = mgr.getAppWidgetIds(cn);
            return ids != null && ids.length > 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static void updateWidgets(Context context, AppWidgetManager mgr, int[] ids) {
        String pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEE, d MMM");
        CharSequence dateStr = DateFormat.format(pattern, new Date());
        String contextLine = AeSettings.isGlanceContextEnabled(context)
                ? buildContextLine(context) : null;

        PendingIntent calendarPi = buildCalendarPendingIntent(context);
        PendingIntent clockPi = buildClockPendingIntent(context);

        for (int id : ids) {
            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.ae_glance_widget);
            rv.setTextViewText(R.id.ae_glance_date, dateStr);
            if (!TextUtils.isEmpty(contextLine)) {
                rv.setTextViewText(R.id.ae_glance_context, contextLine);
                rv.setViewVisibility(R.id.ae_glance_context, View.VISIBLE);
            } else {
                rv.setViewVisibility(R.id.ae_glance_context, View.GONE);
            }
            if (calendarPi != null) {
                rv.setOnClickPendingIntent(R.id.ae_glance_date, calendarPi);
                rv.setOnClickPendingIntent(R.id.ae_glance_widget_root, calendarPi);
            }
            if (clockPi != null) {
                rv.setOnClickPendingIntent(R.id.ae_glance_context, clockPi);
            }
            mgr.updateAppWidget(id, rv);
        }
    }

    private static String buildContextLine(Context ctx) {
        String weather = AeSettings.isGlanceWeatherEnabled(ctx)
                ? AeSettings.getCachedWeatherText(ctx) : null;
        String detail = AeSettings.isGlanceCalendarEnabled(ctx) ? queryNextCalendarEvent(ctx) : null;
        if (TextUtils.isEmpty(detail)) {
            detail = buildAlarmOrBattery(ctx);
        }
        if (!TextUtils.isEmpty(weather) && !TextUtils.isEmpty(detail)) {
            return weather + " · " + detail;
        }
        return !TextUtils.isEmpty(weather) ? weather : detail;
    }

    private static String queryNextCalendarEvent(Context ctx) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) {
            return null;
        }
        long now = System.currentTimeMillis();
        long end = now + 24L * 60L * 60L * 1000L;
        Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(builder, now);
        ContentUris.appendId(builder, end);
        String[] projection = {
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.ALL_DAY
        };
        Cursor cursor = null;
        try {
            cursor = ctx.getContentResolver().query(
                    builder.build(), projection,
                    CalendarContract.Instances.VISIBLE + "=1",
                    null,
                    CalendarContract.Instances.BEGIN + " ASC");
            if (cursor != null && cursor.moveToFirst()) {
                String title = cursor.getString(0);
                long begin = cursor.getLong(1);
                boolean allDay = cursor.getInt(2) != 0;
                if (!TextUtils.isEmpty(title)) {
                    String clipped = title.length() > 18 ? title.substring(0, 17) + "…" : title;
                    if (allDay) {
                        return clipped;
                    }
                    String tp = DateFormat.is24HourFormat(ctx) ? "HH:mm" : "h:mm a";
                    return clipped + " (" + DateFormat.format(tp, begin) + ")";
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return null;
    }

    private static String buildAlarmOrBattery(Context ctx) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am != null) {
                AlarmManager.AlarmClockInfo alarm = am.getNextAlarmClock();
                if (alarm != null) {
                    String timePattern = DateFormat.is24HourFormat(ctx) ? "EEE HH:mm" : "EEE h:mm a";
                    return "Alarm " + DateFormat.format(timePattern, alarm.getTriggerTime());
                }
            }
        } catch (Exception ignored) {
        }
        try {
            Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                int level = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                int status = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                        || status == BatteryManager.BATTERY_STATUS_FULL;
                if (level >= 0 && scale > 0) {
                    int pct = Math.round((level * 100f) / scale);
                    return charging ? ("Charging · " + pct + "%") : (pct + "% battery");
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static void maybeRefreshWeatherAsync(final Context appCtx) {
        if (!AeSettings.isGlanceWeatherEnabled(appCtx) || sWeatherFetchInFlight) {
            return;
        }
        if (ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - AeSettings.getCachedWeatherTime(appCtx) < WEATHER_TTL_MS
                && !TextUtils.isEmpty(AeSettings.getCachedWeatherText(appCtx))) {
            return;
        }
        sWeatherFetchInFlight = true;
        WEATHER_EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            try {
                LocationManager lm = (LocationManager) appCtx.getSystemService(Context.LOCATION_SERVICE);
                if (lm == null) {
                    return;
                }
                Location loc = null;
                try {
                    loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                } catch (SecurityException ignored) {
                }
                if (loc == null) {
                    try {
                        loc = lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER);
                    } catch (SecurityException ignored) {
                    }
                }
                if (loc == null) {
                    return;
                }
                String urlStr = String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code",
                        loc.getLatitude(), loc.getLongitude());
                conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                if (conn.getResponseCode() == 200) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line);
                    }
                    br.close();
                    JSONObject current = new JSONObject(sb.toString()).optJSONObject("current");
                    if (current != null && current.has("temperature_2m")) {
                        int temp = (int) Math.round(current.optDouble("temperature_2m"));
                        int code = current.optInt("weather_code", 0);
                        String text = weatherIconForWmo(code) + " " + temp + "°C";
                        AeSettings.setCachedWeather(appCtx, text, System.currentTimeMillis());
                        AppWidgetManager mgr = AppWidgetManager.getInstance(appCtx);
                        int[] ids = mgr.getAppWidgetIds(new ComponentName(appCtx, AeGlanceWidgetProvider.class));
                        if (ids != null && ids.length > 0) {
                            updateWidgets(appCtx, mgr, ids);
                        }
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
                sWeatherFetchInFlight = false;
            }
        });
    }

    private static String weatherIconForWmo(int code) {
        if (code == 0) return "☀";
        if (code <= 3) return "⛅";
        if (code <= 48) return "🌫";
        if (code <= 67) return "🌧";
        if (code <= 77) return "❄";
        if (code <= 82) return "🌦";
        if (code <= 99) return "⛈";
        return "🌡";
    }

    private static PendingIntent buildCalendarPendingIntent(Context context) {
        try {
            Uri.Builder builder = CalendarContract.CONTENT_URI.buildUpon();
            builder.appendPath("time");
            builder.appendPath(Long.toString(System.currentTimeMillis()));
            Intent intent = new Intent(Intent.ACTION_VIEW, builder.build());
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            return PendingIntent.getActivity(context, 4201, intent, flags);
        } catch (Exception e) {
            return null;
        }
    }

    private static PendingIntent buildClockPendingIntent(Context context) {
        try {
            Intent intent = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            return PendingIntent.getActivity(context, 4202, intent, flags);
        } catch (Exception e) {
            return null;
        }
    }
}
