package com.aelauncher.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.RemoteViews;

import com.android.launcher3.R;

import java.util.Date;
import java.util.Locale;

/**
 * Native movable, resizable Date + Day Glance widget.
 * Displays localized date and an optional next-alarm or battery context line.
 * Tapping opens Calendar.
 */
public class AeGlanceWidgetProvider extends AppWidgetProvider {

    public static final String PREF_AUTO_PLACED = "ae_glance_widget_placed_v2";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateWidgets(context, appWidgetManager, appWidgetIds);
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

        PendingIntent clickPi = buildCalendarPendingIntent(context);

        for (int id : ids) {
            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.ae_glance_widget);
            rv.setTextViewText(R.id.ae_glance_date, dateStr);
            if (!TextUtils.isEmpty(contextLine)) {
                rv.setTextViewText(R.id.ae_glance_context, contextLine);
                rv.setViewVisibility(R.id.ae_glance_context, View.VISIBLE);
            } else {
                rv.setViewVisibility(R.id.ae_glance_context, View.GONE);
            }
            if (clickPi != null) {
                rv.setOnClickPendingIntent(R.id.ae_glance_widget_root, clickPi);
            }
            mgr.updateAppWidget(id, rv);
        }
    }

    private static String buildContextLine(Context ctx) {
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
}
