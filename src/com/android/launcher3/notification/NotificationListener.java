/*
 * Copyright (C) 2017 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.launcher3.notification;

import android.annotation.TargetApi;
import android.app.Notification;
import android.app.NotificationChannel;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import androidx.annotation.Nullable;
import android.text.TextUtils;
import android.util.ArraySet;
import android.util.Log;
import android.util.Pair;

import com.android.launcher3.LauncherModel;
import com.android.launcher3.util.PackageUserKey;
import com.android.launcher3.util.SettingsObserver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static com.android.launcher3.SettingsActivity.NOTIFICATION_BADGING;

/**
 * A {@link NotificationListenerService} that sends updates to its
 * {@link NotificationsChangedListener} when notifications are posted or canceled,
 * as well and when this service first connects. An instance of NotificationListener,
 * and its methods for getting notifications, can be obtained via {@link #getInstanceIfConnected()}.
 */
@TargetApi(Build.VERSION_CODES.O)
public class NotificationListener extends NotificationListenerService {

    public static final String TAG = "NotificationListener";

    private static final int MSG_NOTIFICATION_POSTED = 1;
    private static final int MSG_NOTIFICATION_REMOVED = 2;
    private static final int MSG_NOTIFICATION_FULL_REFRESH = 3;

    private static NotificationListener sNotificationListenerInstance = null;
    private static NotificationsChangedListener sNotificationsChangedListener;
    private static final List<Runnable> sUpdateCallbacks = new ArrayList<>();
    private static boolean sIsConnected;
    private static boolean sIsCreated;

    public static volatile long sLatestTickerSeq = 0L;
    public static volatile String sLatestTickerKey = null;
    public static volatile String sLatestTickerTitle = null;
    public static volatile String sLatestTickerText = null;
    public static volatile String sLatestTickerPkg = null;
    public static volatile android.app.PendingIntent sLatestTickerIntent = null;

    public static void clearLatestTicker() {
        sLatestTickerKey = null;
        sLatestTickerTitle = null;
        sLatestTickerText = null;
        sLatestTickerPkg = null;
        sLatestTickerIntent = null;
    }

    // Live Call & Timer/Stopwatch state for Dynamic Island
    public static volatile boolean sActiveCallPresent = false;
    public static volatile long sActiveCallBaseMs = 0L;
    public static volatile String sActiveCallLabel = null;
    public static volatile android.app.PendingIntent sActiveCallIntent = null;

    public static volatile boolean sActiveTimerPresent = false;
    public static volatile long sActiveTimerBaseMs = 0L;
    public static volatile boolean sActiveTimerCountDown = false;
    public static volatile String sActiveTimerLabel = null;
    public static volatile android.app.PendingIntent sActiveTimerIntent = null;

    public static final class NotifPeek {
        public final String pkg;
        public final String title;
        public final String text;
        public final android.app.PendingIntent intent;

        public NotifPeek(String pkg, String title, String text, android.app.PendingIntent intent) {
            this.pkg = pkg;
            this.title = title;
            this.text = text;
            this.intent = intent;
        }
    }

    public static volatile List<NotifPeek> sRecentPeeks = Collections.emptyList();

    public void refreshIslandExtras() {
        if (!sIsConnected) {
            sActiveCallPresent = false;
            sActiveTimerPresent = false;
            sRecentPeeks = Collections.emptyList();
            clearLatestTicker();
            return;
        }
        try {
            StatusBarNotification[] all = getActiveNotifications();
            boolean callFound = false;
            boolean timerFound = false;
            String activeTickerKey = sLatestTickerKey;
            boolean tickerStillActive = false;
            List<NotifPeek> peeks = new ArrayList<>(2);
            if (all != null) {
                Arrays.sort(all, (a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
                for (StatusBarNotification sbn : all) {
                    if (sbn == null) continue;
                    if (activeTickerKey != null && activeTickerKey.equals(sbn.getKey())) {
                        tickerStillActive = true;
                    }
                    Notification n = sbn.getNotification();
                    if (n == null || n.extras == null) continue;
                    CharSequence titleCs = n.extras.getCharSequence(Notification.EXTRA_TITLE);
                    CharSequence textCs = n.extras.getCharSequence(Notification.EXTRA_TEXT);
                    String title = titleCs != null ? titleCs.toString().trim() : "";
                    String text = textCs != null ? textCs.toString().trim() : "";
                    String pkg = sbn.getPackageName() != null ? sbn.getPackageName() : "";
                    boolean usesChrono = n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false);
                    boolean countDown = n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false);
                    String cat = n.category != null ? n.category : "";

                    if (!callFound && sbn.isOngoing()
                            && (Notification.CATEGORY_CALL.equals(cat)
                            || (usesChrono && pkg.contains("dialer")))) {
                        callFound = true;
                        sActiveCallBaseMs = n.when > 0 ? n.when : sbn.getPostTime();
                        sActiveCallLabel = !TextUtils.isEmpty(title) ? title : "Call";
                        sActiveCallIntent = n.contentIntent;
                    } else if (!timerFound && sbn.isOngoing() && usesChrono
                            && (pkg.contains("deskclock") || pkg.contains("clock")
                            || Notification.CATEGORY_ALARM.equals(cat)
                            || Notification.CATEGORY_PROGRESS.equals(cat))) {
                        timerFound = true;
                        sActiveTimerBaseMs = n.when > 0 ? n.when : sbn.getPostTime();
                        sActiveTimerCountDown = countDown;
                        sActiveTimerLabel = !TextUtils.isEmpty(title) ? title : (countDown ? "Timer" : "Stopwatch");
                        sActiveTimerIntent = n.contentIntent;
                    } else if (!sbn.isOngoing()
                            && (n.flags & Notification.FLAG_GROUP_SUMMARY) == 0
                            && peeks.size() < 2
                            && (!TextUtils.isEmpty(title) || !TextUtils.isEmpty(text))) {
                        peeks.add(new NotifPeek(pkg, title, text, n.contentIntent));
                    }
                }
            }
            sActiveCallPresent = callFound;
            sActiveTimerPresent = timerFound;
            sRecentPeeks = peeks;
            if (activeTickerKey != null && !tickerStillActive) {
                clearLatestTicker();
            }
        } catch (Throwable ignored) {
        }
    }

    public static void addNotificationUpdateCallback(Runnable callback) {
        if (callback != null && !sUpdateCallbacks.contains(callback)) {
            sUpdateCallbacks.add(callback);
        }
    }

    public static void removeNotificationUpdateCallback(Runnable callback) {
        sUpdateCallbacks.remove(callback);
    }

    private static void notifyUpdateCallbacks() {
        for (int i = 0; i < sUpdateCallbacks.size(); i++) {
            sUpdateCallbacks.get(i).run();
        }
    }

    private final Handler mWorkerHandler;
    private final Handler mUiHandler;
    private final Ranking mTempRanking = new Ranking();

    private SettingsObserver mNotificationBadgingObserver;

    private final Handler.Callback mWorkerCallback = new Handler.Callback() {
        @Override
        public boolean handleMessage(Message message) {
            switch (message.what) {
                case MSG_NOTIFICATION_POSTED:
                    mUiHandler.obtainMessage(message.what, message.obj).sendToTarget();
                    break;
                case MSG_NOTIFICATION_REMOVED:
                    mUiHandler.obtainMessage(message.what, message.obj).sendToTarget();
                    break;
                case MSG_NOTIFICATION_FULL_REFRESH:
                    List<StatusBarNotification> activeNotifications;
                    if (sIsConnected) {
                        try {
                            activeNotifications = filterNotifications(getActiveNotifications());
                        } catch (SecurityException ex) {
                            Log.e(TAG, "SecurityException: failed to fetch notifications");
                            activeNotifications = new ArrayList<StatusBarNotification>();

                        }
                    } else {
                        activeNotifications = new ArrayList<StatusBarNotification>();
                    }

                    mUiHandler.obtainMessage(message.what, activeNotifications).sendToTarget();
                    break;
            }
            return true;
        }
    };

    private final Handler.Callback mUiCallback = new Handler.Callback() {
        @Override
        public boolean handleMessage(Message message) {
            switch (message.what) {
                case MSG_NOTIFICATION_POSTED:
                    if (sNotificationsChangedListener != null) {
                        NotificationPostedMsg msg = (NotificationPostedMsg) message.obj;
                        sNotificationsChangedListener.onNotificationPosted(msg.packageUserKey,
                                msg.notificationKey, msg.shouldBeFilteredOut);
                    }
                    notifyUpdateCallbacks();
                    break;
                case MSG_NOTIFICATION_REMOVED:
                    if (sNotificationsChangedListener != null) {
                        Pair<PackageUserKey, NotificationKeyData> pair
                                = (Pair<PackageUserKey, NotificationKeyData>) message.obj;
                        sNotificationsChangedListener.onNotificationRemoved(pair.first, pair.second);
                    }
                    notifyUpdateCallbacks();
                    break;
                case MSG_NOTIFICATION_FULL_REFRESH:
                    if (sNotificationsChangedListener != null) {
                        sNotificationsChangedListener.onNotificationFullRefresh(
                                (List<StatusBarNotification>) message.obj);
                    }
                    notifyUpdateCallbacks();
                    break;
            }
            return true;
        }
    };

    public NotificationListener() {
        super();
        mWorkerHandler = new Handler(LauncherModel.getWorkerLooper(), mWorkerCallback);
        mUiHandler = new Handler(Looper.getMainLooper(), mUiCallback);
        sNotificationListenerInstance = this;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sIsCreated = true;
        mNotificationBadgingObserver = new SettingsObserver.Secure(getContentResolver()) {
            @Override
            public void onSettingChanged(boolean isNotificationBadgingEnabled) {
                if (!isNotificationBadgingEnabled) {
                    requestUnbind();
                }
            }
        };
        mNotificationBadgingObserver.register(NOTIFICATION_BADGING);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        sIsCreated = false;
        mNotificationBadgingObserver.unregister();
    }

    public static @Nullable NotificationListener getInstanceIfConnected() {
        return sIsConnected ? sNotificationListenerInstance : null;
    }

    public static void setNotificationsChangedListener(NotificationsChangedListener listener) {
        sNotificationsChangedListener = listener;

        NotificationListener notificationListener = getInstanceIfConnected();
        if (notificationListener != null) {
            notificationListener.onNotificationFullRefresh();
        } else if (!sIsCreated && sNotificationsChangedListener != null) {
            // User turned off badging globally, so we unbound this service;
            // tell the listener that there are no notifications to remove dots.
            sNotificationsChangedListener.onNotificationFullRefresh(
                    Collections.<StatusBarNotification>emptyList());
        }
    }

    public static void removeNotificationsChangedListener() {
        sNotificationsChangedListener = null;
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        sIsConnected = true;
        refreshIslandExtras();
        onNotificationFullRefresh();
    }

    private void onNotificationFullRefresh() {
        mWorkerHandler.obtainMessage(MSG_NOTIFICATION_FULL_REFRESH).sendToTarget();
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        sIsConnected = false;
    }

    @Override
    public void onNotificationPosted(final StatusBarNotification sbn) {
        super.onNotificationPosted(sbn);
        if (sbn != null && !sbn.isOngoing()) {
            try {
                Notification n = sbn.getNotification();
                if (n != null && n.extras != null
                        && (n.flags & Notification.FLAG_GROUP_SUMMARY) == 0) {
                    CharSequence titleCs = n.extras.getCharSequence(Notification.EXTRA_TITLE);
                    CharSequence textCs = n.extras.getCharSequence(Notification.EXTRA_TEXT);
                    String title = titleCs != null ? titleCs.toString().trim() : "";
                    String text = textCs != null ? textCs.toString().trim() : "";
                    String key = sbn.getKey();
                    boolean isDuplicate = TextUtils.equals(key, sLatestTickerKey)
                            && TextUtils.equals(title, sLatestTickerTitle)
                            && TextUtils.equals(text, sLatestTickerText);
                    if (!isDuplicate && (!TextUtils.isEmpty(title) || !TextUtils.isEmpty(text))) {
                        sLatestTickerKey = key;
                        sLatestTickerTitle = title;
                        sLatestTickerText = text;
                        sLatestTickerPkg = sbn.getPackageName();
                        sLatestTickerIntent = n.contentIntent;
                        sLatestTickerSeq++;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        refreshIslandExtras();
        mWorkerHandler.obtainMessage(MSG_NOTIFICATION_POSTED, new NotificationPostedMsg(sbn))
                .sendToTarget();
    }

    /**
     * An object containing data to send to MSG_NOTIFICATION_POSTED targets.
     */
    private class NotificationPostedMsg {
        final PackageUserKey packageUserKey;
        final NotificationKeyData notificationKey;
        final boolean shouldBeFilteredOut;

        NotificationPostedMsg(StatusBarNotification sbn) {
            packageUserKey = PackageUserKey.fromNotification(sbn);
            notificationKey = NotificationKeyData.fromNotification(sbn);
            shouldBeFilteredOut = shouldBeFilteredOut(sbn);
        }
    }

    @Override
    public void onNotificationRemoved(final StatusBarNotification sbn) {
        super.onNotificationRemoved(sbn);
        if (sbn != null && TextUtils.equals(sbn.getKey(), sLatestTickerKey)) {
            clearLatestTicker();
        }
        refreshIslandExtras();
        Pair<PackageUserKey, NotificationKeyData> packageUserKeyAndNotificationKey
                = new Pair<>(PackageUserKey.fromNotification(sbn),
                        NotificationKeyData.fromNotification(sbn));
        mWorkerHandler.obtainMessage(MSG_NOTIFICATION_REMOVED, packageUserKeyAndNotificationKey)
                .sendToTarget();
    }

    /** This makes a potentially expensive binder call and should be run on a background thread. */
    public List<StatusBarNotification> getNotificationsForKeys(List<NotificationKeyData> keys) {
        StatusBarNotification[] notifications = NotificationListener.this
                .getActiveNotifications(NotificationKeyData.extractKeysOnly(keys)
                        .toArray(new String[keys.size()]));
        return notifications == null
                ? Collections.<StatusBarNotification>emptyList() : Arrays.asList(notifications);
    }

    /**
     * Filter out notifications that don't have an intent
     * or are headers for grouped notifications.
     *
     * @see #shouldBeFilteredOut(StatusBarNotification)
     */
    private List<StatusBarNotification> filterNotifications(
            StatusBarNotification[] notifications) {
        if (notifications == null) return null;
        Set<Integer> removedNotifications = new ArraySet<>();
        for (int i = 0; i < notifications.length; i++) {
            if (shouldBeFilteredOut(notifications[i])) {
                removedNotifications.add(i);
            }
        }
        List<StatusBarNotification> filteredNotifications = new ArrayList<>(
                notifications.length - removedNotifications.size());
        for (int i = 0; i < notifications.length; i++) {
            if (!removedNotifications.contains(i)) {
                filteredNotifications.add(notifications[i]);
            }
        }
        return filteredNotifications;
    }

    private boolean shouldBeFilteredOut(StatusBarNotification sbn) {
        getCurrentRanking().getRanking(sbn.getKey(), mTempRanking);
        if (!mTempRanking.canShowBadge()) {
            return true;
        }
        Notification notification = sbn.getNotification();
        if (mTempRanking.getChannel().getId().equals(NotificationChannel.DEFAULT_CHANNEL_ID)) {
            // Special filtering for the default, legacy "Miscellaneous" channel.
            if ((notification.flags & Notification.FLAG_ONGOING_EVENT) != 0) {
                return true;
            }
        }
        boolean isGroupHeader = (notification.flags & Notification.FLAG_GROUP_SUMMARY) != 0;
        CharSequence title = notification.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = notification.extras.getCharSequence(Notification.EXTRA_TEXT);
        boolean missingTitleAndText = TextUtils.isEmpty(title) && TextUtils.isEmpty(text);
        return (isGroupHeader || missingTitleAndText);
    }

    public interface NotificationsChangedListener {
        void onNotificationPosted(PackageUserKey postedPackageUserKey,
                NotificationKeyData notificationKey, boolean shouldBeFilteredOut);
        void onNotificationRemoved(PackageUserKey removedPackageUserKey,
                NotificationKeyData notificationKey);
        void onNotificationFullRefresh(List<StatusBarNotification> activeNotifications);
    }
}
