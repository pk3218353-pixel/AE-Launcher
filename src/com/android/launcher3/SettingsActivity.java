/*
 * Copyright (C) 2015 The Android Open Source Project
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

package com.android.launcher3;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DialogFragment;
import android.app.FragmentManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceFragment;
import android.provider.Settings;

import com.android.launcher3.graphics.IconShapeOverride;
import com.android.launcher3.notification.NotificationListener;
import com.android.launcher3.util.SettingsObserver;
import com.android.launcher3.views.ButtonPreference;

/**
 * Settings activity for Launcher. Currently implements the following setting: Allow rotation
 */
public class SettingsActivity extends Activity {

    private static final String ICON_BADGING_PREFERENCE_KEY = "pref_icon_badging";
    /** Hidden field Settings.Secure.NOTIFICATION_BADGING */
    public static final String NOTIFICATION_BADGING = "notification_badging";
    /** Hidden field Settings.Secure.ENABLED_NOTIFICATION_LISTENERS */
    private static final String NOTIFICATION_ENABLED_LISTENERS = "enabled_notification_listeners";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getActionBar() != null) {
            getActionBar().setDisplayHomeAsUpEnabled(true);
        }

        if (savedInstanceState == null) {
            // Display the fragment as the main content.
            getFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new LauncherSettingsFragment())
                    .commit();
        }
    }

    @Override
    public boolean onNavigateUp() {
        finish();
        return true;
    }

    /**
     * This fragment shows the launcher preferences.
     */
    public static class LauncherSettingsFragment extends PreferenceFragment {

        private SystemDisplayRotationLockObserver mRotationLockObserver;
        private IconBadgingObserver mIconBadgingObserver;

        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            getPreferenceManager().setSharedPreferencesName(LauncherFiles.SHARED_PREFERENCES_KEY);
            addPreferencesFromResource(R.xml.launcher_preferences);

            ContentResolver resolver = getActivity().getContentResolver();

            // Setup allow rotation preference
            Preference rotationPref = findPreference(Utilities.ALLOW_ROTATION_PREFERENCE_KEY);
            if (getResources().getBoolean(R.bool.allow_rotation)) {
                // Launcher supports rotation by default. No need to show this setting.
                getPreferenceScreen().removePreference(rotationPref);
            } else {
                mRotationLockObserver = new SystemDisplayRotationLockObserver(rotationPref, resolver);

                // Register a content observer to listen for system setting changes while
                // this UI is active.
                mRotationLockObserver.register(Settings.System.ACCELEROMETER_ROTATION);

                // Initialize the UI once
                rotationPref.setDefaultValue(Utilities.getAllowRotationDefaultValue(getActivity()));
            }

            ButtonPreference iconBadgingPref =
                    (ButtonPreference) findPreference(ICON_BADGING_PREFERENCE_KEY);
            if (!Utilities.ATLEAST_OREO) {
                getPreferenceScreen().removePreference(
                        findPreference(SessionCommitReceiver.ADD_ICON_PREFERENCE_KEY));
                getPreferenceScreen().removePreference(iconBadgingPref);
            } else if (!getResources().getBoolean(R.bool.notification_badging_enabled)) {
                getPreferenceScreen().removePreference(iconBadgingPref);
            } else {
                // Listen to system notification badge settings while this UI is active.
                mIconBadgingObserver = new IconBadgingObserver(
                        iconBadgingPref, resolver, getFragmentManager());
                mIconBadgingObserver.register(NOTIFICATION_BADGING, NOTIFICATION_ENABLED_LISTENERS);
            }

            bindAePreferences();
        }

        private boolean mNeedsRestart = false;
        private static final int REQUEST_BACKUP_CREATE = 2001;
        private static final int REQUEST_BACKUP_OPEN = 2002;
        private static final int REQUEST_PERM_WEATHER = 2003;
        private static final int REQUEST_PERM_CALENDAR = 2004;
        private static final int REQUEST_PERM_CONTACTS = 2005;

        private void bindAePreferences() {
            Preference.OnPreferenceChangeListener restartListener =
                    new Preference.OnPreferenceChangeListener() {
                        @Override
                        public boolean onPreferenceChange(Preference preference, Object newValue) {
                            mNeedsRestart = true;
                            return true;
                        }
                    };
            String[] restartKeys = {
                    com.aelauncher.app.AeSettings.KEY_THEME_MODE,
                    com.aelauncher.app.AeSettings.KEY_GLASS_ICONS,
                    com.aelauncher.app.AeSettings.KEY_GLASS_STYLE,
                    com.aelauncher.app.AeSettings.KEY_DESKTOP_COLUMNS,
                    com.aelauncher.app.AeSettings.KEY_DESKTOP_ROWS,
                    com.aelauncher.app.AeSettings.KEY_DRAWER_COLUMNS,
                    com.aelauncher.app.AeSettings.KEY_DRAWER_ROWS,
                    com.aelauncher.app.AeSettings.KEY_HOTSEAT_ICONS,
                    com.aelauncher.app.AeSettings.KEY_DRAWER_SECTION_HEADERS,
                    com.aelauncher.app.AeSettings.KEY_MONOCHROME_ICONS,
                    com.aelauncher.app.AeSettings.KEY_BADGE_COUNT
            };
            for (String key : restartKeys) {
                Preference p = findPreference(key);
                if (p != null) {
                    p.setOnPreferenceChangeListener(restartListener);
                }
            }

            Preference calibrate = findPreference(com.aelauncher.app.AeSettings.KEY_ISLAND_CUSTOMIZE);
            if (calibrate != null) {
                calibrate.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                    @Override
                    public boolean onPreferenceClick(Preference preference) {
                        if (mNeedsRestart) {
                            mNeedsRestart = false;
                            restartLauncher(true);
                            return true;
                        }
                        Intent intent = new Intent(getActivity(), Launcher.class);
                        intent.putExtra(com.aelauncher.app.AeSettings.EXTRA_OPEN_ISLAND_CALIBRATOR, true);
                        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        startActivity(intent);
                        getActivity().finish();
                        return true;
                    }
                });
            }

            Preference glanceContext = findPreference(com.aelauncher.app.AeSettings.KEY_GLANCE_CONTEXT);
            if (glanceContext != null) {
                glanceContext.setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
                    @Override
                    public boolean onPreferenceChange(Preference preference, Object newValue) {
                        if (getActivity() != null) {
                            getActivity().getWindow().getDecorView().post(() ->
                                    com.aelauncher.app.AeGlanceWidgetProvider.refreshAll(getActivity()));
                        }
                        return true;
                    }
                });
            }

            bindOptionalPermissionSwitch(
                    com.aelauncher.app.AeSettings.KEY_GLANCE_WEATHER,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION,
                    REQUEST_PERM_WEATHER, true);
            bindOptionalPermissionSwitch(
                    com.aelauncher.app.AeSettings.KEY_GLANCE_CALENDAR,
                    android.Manifest.permission.READ_CALENDAR,
                    REQUEST_PERM_CALENDAR, true);
            bindOptionalPermissionSwitch(
                    com.aelauncher.app.AeSettings.KEY_DRAWER_CONTACTS,
                    android.Manifest.permission.READ_CONTACTS,
                    REQUEST_PERM_CONTACTS, false);

            Preference hiddenApps = findPreference(com.aelauncher.app.AeSettings.KEY_MANAGE_HIDDEN);
            if (hiddenApps != null) {
                hiddenApps.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                    @Override
                    public boolean onPreferenceClick(Preference preference) {
                        startActivity(new Intent(getActivity(), com.aelauncher.app.AeHiddenAppsActivity.class));
                        return true;
                    }
                });
            }

            Preference doubleTapSleep = findPreference(com.aelauncher.app.AeSettings.KEY_DOUBLE_TAP_SLEEP);
            if (doubleTapSleep != null) {
                doubleTapSleep.setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
                    @Override
                    public boolean onPreferenceChange(Preference preference, Object newValue) {
                        if (Boolean.TRUE.equals(newValue)
                                && !com.aelauncher.app.AeSleepService.isRunning()) {
                            android.widget.Toast.makeText(getActivity(),
                                    R.string.ae_double_tap_sleep_enable_prompt,
                                    android.widget.Toast.LENGTH_LONG).show();
                            try {
                                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                            } catch (Exception ignored) {
                            }
                        }
                        return true;
                    }
                });
            }

            Preference backupPref = findPreference(com.aelauncher.app.AeSettings.KEY_BACKUP_LAYOUT);
            if (backupPref != null) {
                backupPref.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                    @Override
                    public boolean onPreferenceClick(Preference preference) {
                        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("application/json");
                        intent.putExtra(Intent.EXTRA_TITLE, "ae-launcher-backup.json");
                        try {
                            startActivityForResult(intent, REQUEST_BACKUP_CREATE);
                        } catch (Exception e) {
                            android.widget.Toast.makeText(getActivity(),
                                    "Could not open file picker", android.widget.Toast.LENGTH_SHORT).show();
                        }
                        return true;
                    }
                });
            }

            Preference restorePref = findPreference(com.aelauncher.app.AeSettings.KEY_RESTORE_LAYOUT);
            if (restorePref != null) {
                restorePref.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                    @Override
                    public boolean onPreferenceClick(Preference preference) {
                        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("*/*");
                        try {
                            startActivityForResult(intent, REQUEST_BACKUP_OPEN);
                        } catch (Exception e) {
                            android.widget.Toast.makeText(getActivity(),
                                    "Could not open file picker", android.widget.Toast.LENGTH_SHORT).show();
                        }
                        return true;
                    }
                });
            }
        }

        @Override
        public void onActivityResult(int requestCode, int resultCode, Intent data) {
            super.onActivityResult(requestCode, resultCode, data);
            if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null
                    || getActivity() == null) {
                return;
            }
            final android.net.Uri uri = data.getData();
            final Context appCtx = getActivity().getApplicationContext();
            if (requestCode == REQUEST_BACKUP_CREATE) {
                Utilities.THREAD_POOL_EXECUTOR.execute(new Runnable() {
                    @Override
                    public void run() {
                        String msg;
                        try {
                            msg = com.aelauncher.app.AeBackupHelper.exportToUri(appCtx, uri);
                        } catch (Exception e) {
                            msg = "Backup failed: " + e.getMessage();
                        }
                        final String finalMsg = msg;
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    android.widget.Toast.makeText(appCtx, finalMsg,
                                            android.widget.Toast.LENGTH_LONG).show();
                                }
                            });
                        }
                    }
                });
            } else if (requestCode == REQUEST_BACKUP_OPEN) {
                Utilities.THREAD_POOL_EXECUTOR.execute(new Runnable() {
                    @Override
                    public void run() {
                        String msg;
                        boolean ok = false;
                        try {
                            msg = com.aelauncher.app.AeBackupHelper.importFromUri(appCtx, uri);
                            ok = true;
                        } catch (Exception e) {
                            msg = "Restore failed: " + e.getMessage();
                        }
                        final String finalMsg = msg;
                        final boolean restart = ok;
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    android.widget.Toast.makeText(appCtx, finalMsg,
                                            android.widget.Toast.LENGTH_LONG).show();
                                    if (restart && getActivity() != null) {
                                        mNeedsRestart = true;
                                        getActivity().finish();
                                    }
                                }
                            });
                        }
                    }
                });
            }
        }

        private void bindOptionalPermissionSwitch(final String key, final String permission,
                final int requestCode, final boolean refreshGlance) {
            Preference pref = findPreference(key);
            if (pref == null) {
                return;
            }
            pref.setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
                @Override
                public boolean onPreferenceChange(Preference preference, Object newValue) {
                    if (Boolean.TRUE.equals(newValue) && getActivity() != null
                            && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M
                            && getActivity().checkSelfPermission(permission)
                                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{permission}, requestCode);
                    }
                    if (refreshGlance && getActivity() != null) {
                        getActivity().getWindow().getDecorView().post(() ->
                                com.aelauncher.app.AeGlanceWidgetProvider.refreshAll(getActivity()));
                    }
                    return true;
                }
            });
        }

        @Override
        public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults);
            if (getActivity() == null || grantResults == null || grantResults.length == 0) {
                return;
            }
            boolean granted = grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
            if (requestCode == REQUEST_PERM_WEATHER || requestCode == REQUEST_PERM_CALENDAR) {
                if (granted) {
                    com.aelauncher.app.AeGlanceWidgetProvider.refreshAll(getActivity());
                } else {
                    String key = requestCode == REQUEST_PERM_WEATHER
                            ? com.aelauncher.app.AeSettings.KEY_GLANCE_WEATHER
                            : com.aelauncher.app.AeSettings.KEY_GLANCE_CALENDAR;
                    Preference p = findPreference(key);
                    if (p instanceof android.preference.SwitchPreference) {
                        ((android.preference.SwitchPreference) p).setChecked(false);
                    }
                }
            } else if (requestCode == REQUEST_PERM_CONTACTS && !granted) {
                Preference p = findPreference(com.aelauncher.app.AeSettings.KEY_DRAWER_CONTACTS);
                if (p instanceof android.preference.SwitchPreference) {
                    ((android.preference.SwitchPreference) p).setChecked(false);
                }
            }
        }

        private void restartLauncher(boolean openCalibrator) {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.setPackage(getActivity().getPackageName());
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            if (openCalibrator) {
                home.putExtra(com.aelauncher.app.AeSettings.EXTRA_OPEN_ISLAND_CALIBRATOR, true);
            }
            startActivity(home);
            android.os.Process.killProcess(android.os.Process.myPid());
        }

        @Override
        public void onPause() {
            super.onPause();
            if (mNeedsRestart && getActivity() != null
                    && getActivity().isFinishing()
                    && !getActivity().isChangingConfigurations()) {
                mNeedsRestart = false;
                restartLauncher(false);
            }
        }

        @Override
        public void onDestroy() {
            if (mRotationLockObserver != null) {
                mRotationLockObserver.unregister();
                mRotationLockObserver = null;
            }
            if (mIconBadgingObserver != null) {
                mIconBadgingObserver.unregister();
                mIconBadgingObserver = null;
            }
            super.onDestroy();
        }
    }

    /**
     * Content observer which listens for system auto-rotate setting changes, and enables/disables
     * the launcher rotation setting accordingly.
     */
    private static class SystemDisplayRotationLockObserver extends SettingsObserver.System {

        private final Preference mRotationPref;

        public SystemDisplayRotationLockObserver(
                Preference rotationPref, ContentResolver resolver) {
            super(resolver);
            mRotationPref = rotationPref;
        }

        @Override
        public void onSettingChanged(boolean enabled) {
            mRotationPref.setEnabled(enabled);
            mRotationPref.setSummary(enabled
                    ? R.string.allow_rotation_desc : R.string.allow_rotation_blocked_desc);
        }
    }

    /**
     * Content observer which listens for system badging setting changes,
     * and updates the launcher badging setting subtext accordingly.
     */
    private static class IconBadgingObserver extends SettingsObserver.Secure
            implements Preference.OnPreferenceClickListener {

        private final ButtonPreference mBadgingPref;
        private final ContentResolver mResolver;
        private final FragmentManager mFragmentManager;

        public IconBadgingObserver(ButtonPreference badgingPref, ContentResolver resolver,
                FragmentManager fragmentManager) {
            super(resolver);
            mBadgingPref = badgingPref;
            mResolver = resolver;
            mFragmentManager = fragmentManager;
        }

        @Override
        public void onSettingChanged(boolean enabled) {
            int summary = enabled ? R.string.icon_badging_desc_on : R.string.icon_badging_desc_off;

            boolean serviceEnabled = true;
            if (enabled) {
                // Check if the listener is enabled or not.
                String enabledListeners =
                        Settings.Secure.getString(mResolver, NOTIFICATION_ENABLED_LISTENERS);
                ComponentName myListener =
                        new ComponentName(mBadgingPref.getContext(), NotificationListener.class);
                serviceEnabled = enabledListeners != null &&
                        (enabledListeners.contains(myListener.flattenToString()) ||
                                enabledListeners.contains(myListener.flattenToShortString()));
                if (!serviceEnabled) {
                    summary = R.string.title_missing_notification_access;
                }
            }
            mBadgingPref.setWidgetFrameVisible(!serviceEnabled);
            mBadgingPref.setOnPreferenceClickListener(serviceEnabled ? null : this);
            mBadgingPref.setSummary(summary);

        }

        @Override
        public boolean onPreferenceClick(Preference preference) {
            new NotificationAccessConfirmation().show(mFragmentManager, "notification_access");
            return true;
        }
    }

    public static class NotificationAccessConfirmation
            extends DialogFragment implements DialogInterface.OnClickListener {

        @Override
        public Dialog onCreateDialog(Bundle savedInstanceState) {
            final Context context = getActivity();
            String msg = context.getString(R.string.msg_missing_notification_access,
                    context.getString(R.string.derived_app_name));
            return new AlertDialog.Builder(context)
                    .setTitle(R.string.title_missing_notification_access)
                    .setMessage(msg)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.title_change_settings, this)
                    .create();
        }

        @Override
        public void onClick(DialogInterface dialogInterface, int i) {
            ComponentName cn = new ComponentName(getActivity(), NotificationListener.class);
            Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(":settings:fragment_args_key", cn.flattenToString());
            getActivity().startActivity(intent);
        }
    }
}
