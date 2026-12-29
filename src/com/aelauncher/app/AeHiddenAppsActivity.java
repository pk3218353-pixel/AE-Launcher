package com.aelauncher.app;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import com.android.launcher3.LauncherAppState;
import com.android.launcher3.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Simple native activity for hiding or unhiding apps in the app drawer.
 */
public class AeHiddenAppsActivity extends Activity {

    private static final int REQUEST_CONFIRM_LOCK = 1001;
    private ListView mListView;
    private final List<Entry> mEntries = new ArrayList<>();
    private Set<String> mHidden;
    private boolean mChanged = false;

    private static final class Entry {
        final String label;
        final ComponentName component;
        final Drawable icon;

        Entry(String label, ComponentName component, Drawable icon) {
            this.label = label;
            this.component = component;
            this.icon = icon;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getActionBar() != null) {
            getActionBar().setDisplayHomeAsUpEnabled(true);
        }
        mListView = new ListView(this);
        setContentView(mListView);

        if (AeSettings.isLockHiddenAppsEnabled(this)) {
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null && km.isDeviceSecure()) {
                Intent confirm = km.createConfirmDeviceCredentialIntent(
                        getString(R.string.ae_hidden_apps_title), null);
                if (confirm != null) {
                    startActivityForResult(confirm, REQUEST_CONFIRM_LOCK);
                    return;
                }
            }
        }
        loadApps();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_CONFIRM_LOCK) {
            if (resultCode == RESULT_OK) {
                loadApps();
            } else {
                finish();
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private void loadApps() {
        mHidden = AeSettings.getHiddenApps(this);
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(main, 0);
        String selfPkg = getPackageName();
        mEntries.clear();
        for (ResolveInfo ri : resolved) {
            if (ri.activityInfo == null || selfPkg.equals(ri.activityInfo.packageName)) {
                continue;
            }
            ComponentName cn = new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name);
            String label = ri.loadLabel(pm).toString();
            mEntries.add(new Entry(label, cn, ri.loadIcon(pm)));
        }
        Collections.sort(mEntries, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        mListView.setAdapter(new HiddenAdapter());
    }

    @Override
    public boolean onNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mChanged) {
            mChanged = false;
            LauncherAppState.getInstance(this).getModel().forceReload();
        }
    }

    private final class HiddenAdapter extends BaseAdapter {

        @Override
        public int getCount() {
            return mEntries.size();
        }

        @Override
        public Entry getItem(int position) {
            return mEntries.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView;
            Holder holder;
            if (row == null) {
                android.widget.LinearLayout layout = new android.widget.LinearLayout(AeHiddenAppsActivity.this);
                layout.setOrientation(android.widget.LinearLayout.HORIZONTAL);
                layout.setGravity(android.view.Gravity.CENTER_VERTICAL);
                int pad = dp(16);
                layout.setPadding(pad, dp(10), pad, dp(10));

                ImageView icon = new ImageView(AeHiddenAppsActivity.this);
                int iconSize = dp(40);
                android.widget.LinearLayout.LayoutParams iconLp =
                        new android.widget.LinearLayout.LayoutParams(iconSize, iconSize);
                iconLp.setMarginEnd(dp(14));
                layout.addView(icon, iconLp);

                TextView label = new TextView(AeHiddenAppsActivity.this);
                label.setTextSize(15f);
                android.widget.LinearLayout.LayoutParams labelLp =
                        new android.widget.LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                layout.addView(label, labelLp);

                CheckBox check = new CheckBox(AeHiddenAppsActivity.this);
                check.setClickable(false);
                check.setFocusable(false);
                layout.addView(check);

                holder = new Holder(icon, label, check);
                layout.setTag(holder);
                row = layout;
            } else {
                holder = (Holder) row.getTag();
            }

            final Entry entry = getItem(position);
            holder.icon.setImageDrawable(entry.icon);
            holder.label.setText(entry.label);
            final String key = entry.component.flattenToString();
            holder.check.setChecked(mHidden.contains(key));

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    boolean nowHidden = !mHidden.contains(key);
                    if (nowHidden) {
                        mHidden.add(key);
                    } else {
                        mHidden.remove(key);
                    }
                    AeSettings.setAppHidden(AeHiddenAppsActivity.this, entry.component, nowHidden);
                    holder.check.setChecked(nowHidden);
                    mChanged = true;
                }
            });
            return row;
        }

        private int dp(int value) {
            return Math.round(value * getResources().getDisplayMetrics().density);
        }
    }

    private static final class Holder {
        final ImageView icon;
        final TextView label;
        final CheckBox check;

        Holder(ImageView icon, TextView label, CheckBox check) {
            this.icon = icon;
            this.label = label;
            this.check = check;
        }
    }
}
