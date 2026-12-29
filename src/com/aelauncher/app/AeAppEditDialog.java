package com.aelauncher.app;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.android.launcher3.ItemInfo;
import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherAppState;
import com.android.launcher3.R;

/**
 * Per-app customization dialog: rename label, quick hide, and biometric/PIN lock.
 */
public final class AeAppEditDialog {

    private AeAppEditDialog() {
    }

    public static void show(final Launcher launcher, final ItemInfo itemInfo) {
        if (launcher == null || itemInfo == null) {
            return;
        }
        final ComponentName cn = itemInfo.getTargetComponent();
        if (cn == null) {
            Toast.makeText(launcher, "Cannot edit this item", Toast.LENGTH_SHORT).show();
            return;
        }
        final Context ctx = launcher;
        float d = ctx.getResources().getDisplayMetrics().density;
        int pad = Math.round(20 * d);

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, Math.round(12 * d), pad, Math.round(4 * d));

        final EditText labelInput = new EditText(ctx);
        labelInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        labelInput.setHint(ctx.getString(R.string.ae_edit_app_hint));
        String existingLabel = AeSettings.getCustomLabel(ctx, cn);
        if (existingLabel != null) {
            labelInput.setText(existingLabel);
            labelInput.setSelection(existingLabel.length());
        } else if (itemInfo.title != null) {
            labelInput.setHint(itemInfo.title + " (" + ctx.getString(R.string.ae_edit_app_hint) + ")");
        }
        container.addView(labelInput);

        final CheckBox cbHide = new CheckBox(ctx);
        cbHide.setText(R.string.ae_edit_app_hide);
        cbHide.setChecked(AeSettings.isAppHidden(ctx, cn));
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cbLp.topMargin = Math.round(12 * d);
        container.addView(cbHide, cbLp);

        final CheckBox cbLock = new CheckBox(ctx);
        cbLock.setText(R.string.ae_edit_app_lock);
        cbLock.setChecked(AeSettings.isAppLocked(ctx, cn));
        LinearLayout.LayoutParams cbLockLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cbLockLp.topMargin = Math.round(6 * d);
        container.addView(cbLock, cbLockLp);

        String title = itemInfo.title != null ? itemInfo.title.toString()
                : ctx.getString(R.string.ae_edit_app_title);

        new AlertDialog.Builder(ctx, AeSettings.isDarkMode(ctx)
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle(title)
                .setView(container)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    AeSettings.setCustomLabel(ctx, cn, labelInput.getText().toString());
                    AeSettings.setAppHidden(ctx, cn, cbHide.isChecked());
                    AeSettings.setAppLocked(ctx, cn, cbLock.isChecked());
                    LauncherAppState.getInstance(ctx).getModel().forceReload();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
