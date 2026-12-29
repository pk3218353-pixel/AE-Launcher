package com.aelauncher.app;

import android.content.ComponentName;
import android.content.Context;

import com.android.launcher3.AppFilter;

/**
 * Hides user-selected apps from the AE Launcher app drawer.
 */
public class AeAppFilter extends AppFilter {

    private final Context mContext;

    public AeAppFilter(Context context) {
        mContext = context.getApplicationContext();
    }

    @Override
    public boolean shouldShowApp(ComponentName app) {
        return app == null || !AeSettings.isAppHidden(mContext, app);
    }
}
