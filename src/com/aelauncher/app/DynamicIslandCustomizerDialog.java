package com.aelauncher.app;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherAppState;
import com.android.launcher3.LauncherModel;
import com.android.launcher3.R;

/**
 * Live bottom-sheet calibrator for Dynamic Island placement, sizing, and indicators.
 */
public final class DynamicIslandCustomizerDialog {

    public interface OnCustomizerListener {
        void onDimensionsChanged();
    }

    private DynamicIslandCustomizerDialog() {
    }

    public static Dialog show(final Context context, final OnCustomizerListener listener) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        final View view = LayoutInflater.from(context).inflate(R.layout.dialog_dynamic_island_customizer, null);
        builder.setView(view);

        final AlertDialog dialog = builder.create();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setGravity(Gravity.BOTTOM);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                WindowManager.LayoutParams lp = window.getAttributes();
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                window.setAttributes(lp);
            }
        }

        dialog.setOnShowListener(d -> {
            int maxH = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.75f);
            if (view.getHeight() > maxH) {
                ViewGroup.LayoutParams lp = view.getLayoutParams();
                if (lp != null) {
                    lp.height = maxH;
                    view.setLayoutParams(lp);
                }
            }
        });

        final TextView valOffsetY = view.findViewById(R.id.val_offset_y);
        final SeekBar seekOffsetY = view.findViewById(R.id.seek_offset_y);
        seekOffsetY.setMax(60);
        seekOffsetY.setProgress(Math.min(Math.max(AeSettings.getIslandMarginTop(context), 0), 60));
        valOffsetY.setText(seekOffsetY.getProgress() == 0 ? "0 dp (Top Edge)" : seekOffsetY.getProgress() + " dp");
        seekOffsetY.setOnSeekBarChangeListener(new SimpleSeek(progress -> {
            valOffsetY.setText(progress == 0 ? "0 dp (Top Edge)" : progress + " dp");
            AeSettings.setIslandMarginTop(context, progress);
            notifyListener(context, listener);
        }));

        final TextView valOffsetX = view.findViewById(R.id.val_offset_x);
        final SeekBar seekOffsetX = view.findViewById(R.id.seek_offset_x);
        seekOffsetX.setMax(240);
        seekOffsetX.setProgress(Math.min(Math.max(AeSettings.getIslandOffsetX(context) + 120, 0), 240));
        int initX = seekOffsetX.getProgress() - 120;
        valOffsetX.setText(initX == 0 ? "0 dp (Center)" : initX + " dp");
        seekOffsetX.setOnSeekBarChangeListener(new SimpleSeek(progress -> {
            int offset = progress - 120;
            valOffsetX.setText(offset == 0 ? "0 dp (Center)" : offset + " dp");
            AeSettings.setIslandOffsetX(context, offset);
            notifyListener(context, listener);
        }));

        final TextView valWidth = view.findViewById(R.id.val_width);
        final SeekBar seekWidth = view.findViewById(R.id.seek_width);
        seekWidth.setMax(180);
        seekWidth.setProgress(Math.max(0, Math.min(AeSettings.getIslandWidth(context) - 80, 180)));
        valWidth.setText((seekWidth.getProgress() + 80) + " dp");
        seekWidth.setOnSeekBarChangeListener(new SimpleSeek(progress -> {
            int widthDp = progress + 80;
            valWidth.setText(widthDp + " dp");
            AeSettings.setIslandWidth(context, widthDp);
            notifyListener(context, listener);
        }));

        final TextView valHeight = view.findViewById(R.id.val_height);
        final SeekBar seekHeight = view.findViewById(R.id.seek_height);
        seekHeight.setMax(26);
        seekHeight.setProgress(Math.max(0, Math.min(AeSettings.getIslandHeight(context) - 18, 26)));
        valHeight.setText((seekHeight.getProgress() + 18) + " dp");
        seekHeight.setOnSeekBarChangeListener(new SimpleSeek(progress -> {
            int heightDp = progress + 18;
            valHeight.setText(heightDp + " dp");
            AeSettings.setIslandHeight(context, heightDp);
            notifyListener(context, listener);
        }));

        CheckBox cbBattery = view.findViewById(R.id.cb_battery);
        cbBattery.setChecked(AeSettings.isIslandBatteryEnabled(context));
        cbBattery.setOnCheckedChangeListener((b, c) -> {
            AeSettings.setIslandBatteryEnabled(context, c);
            notifyListener(context, listener);
        });

        CheckBox cbMedia = view.findViewById(R.id.cb_media);
        cbMedia.setChecked(AeSettings.isIslandMediaEnabled(context));
        cbMedia.setOnCheckedChangeListener((b, c) -> {
            AeSettings.setIslandMediaEnabled(context, c);
            notifyListener(context, listener);
        });

        CheckBox cbClock = view.findViewById(R.id.cb_clock);
        cbClock.setChecked(AeSettings.isIslandClockEnabled(context));
        cbClock.setOnCheckedChangeListener((b, c) -> {
            AeSettings.setIslandClockEnabled(context, c);
            notifyListener(context, listener);
        });

        CheckBox cbDate = view.findViewById(R.id.cb_date);
        cbDate.setChecked(AeSettings.isIslandDateEnabled(context));
        cbDate.setOnCheckedChangeListener((b, c) -> {
            AeSettings.setIslandDateEnabled(context, c);
            notifyListener(context, listener);
        });

        CheckBox cbNotifs = view.findViewById(R.id.cb_notifications);
        cbNotifs.setChecked(AeSettings.isIslandNotificationsEnabled(context));
        cbNotifs.setOnCheckedChangeListener((b, c) -> {
            AeSettings.setIslandNotificationsEnabled(context, c);
            notifyListener(context, listener);
        });

        CheckBox cbHideStatus = view.findViewById(R.id.cb_hide_status_bar);
        cbHideStatus.setChecked(AeSettings.isIslandHideStatusBar(context));
        cbHideStatus.setOnCheckedChangeListener((b, c) -> {
            AeSettings.setIslandHideStatusBar(context, c);
            notifyListener(context, listener);
        });

        CheckBox cbAutoHide = view.findViewById(R.id.cb_auto_hide);
        cbAutoHide.setChecked(AeSettings.isIslandAutoHideEnabled(context));
        cbAutoHide.setOnCheckedChangeListener((b, c) -> {
            AeSettings.setIslandAutoHideEnabled(context, c);
            notifyListener(context, listener);
        });

        RadioGroup rgStyle = view.findViewById(R.id.rg_island_style);
        String currentStyle = AeSettings.getIslandStyle(context);
        if (AeSettings.ISLAND_STYLE_GLASS.equals(currentStyle)) {
            rgStyle.check(R.id.rb_style_glass);
        } else if (AeSettings.ISLAND_STYLE_ACCENT.equals(currentStyle)) {
            rgStyle.check(R.id.rb_style_accent);
        } else {
            rgStyle.check(R.id.rb_style_black);
        }
        rgStyle.setOnCheckedChangeListener((group, checkedId) -> {
            String next = AeSettings.ISLAND_STYLE_BLACK;
            if (checkedId == R.id.rb_style_glass) {
                next = AeSettings.ISLAND_STYLE_GLASS;
            } else if (checkedId == R.id.rb_style_accent) {
                next = AeSettings.ISLAND_STYLE_ACCENT;
            }
            AeSettings.setIslandStyle(context, next);
            notifyListener(context, listener);
        });

        Button btnReset = view.findViewById(R.id.btn_reset);
        btnReset.setOnClickListener(v -> {
            AeSettings.setIslandMarginTop(context, 4);
            AeSettings.setIslandOffsetX(context, 0);
            AeSettings.setIslandWidth(context, 125);
            AeSettings.setIslandHeight(context, 28);
            AeSettings.setIslandBatteryEnabled(context, true);
            AeSettings.setIslandMediaEnabled(context, true);
            AeSettings.setIslandClockEnabled(context, false);
            AeSettings.setIslandDateEnabled(context, false);
            AeSettings.setIslandNotificationsEnabled(context, true);
            AeSettings.setIslandHideStatusBar(context, true);
            AeSettings.setIslandAutoHideEnabled(context, false);
            AeSettings.setIslandStyle(context, AeSettings.ISLAND_STYLE_BLACK);

            seekOffsetY.setProgress(4);
            valOffsetY.setText("4 dp");
            seekOffsetX.setProgress(120);
            valOffsetX.setText("0 dp (Center)");
            seekWidth.setProgress(45);
            valWidth.setText("125 dp");
            seekHeight.setProgress(10);
            valHeight.setText("28 dp");
            cbBattery.setChecked(true);
            cbMedia.setChecked(true);
            cbClock.setChecked(false);
            cbDate.setChecked(false);
            cbNotifs.setChecked(true);
            cbHideStatus.setChecked(true);
            cbAutoHide.setChecked(false);
            rgStyle.check(R.id.rb_style_black);
            notifyListener(context, listener);
        });

        view.findViewById(R.id.btn_done).setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        return dialog;
    }

    private static void notifyListener(Context context, OnCustomizerListener listener) {
        if (listener != null) {
            listener.onDimensionsChanged();
        }
        try {
            LauncherModel.Callbacks callback = LauncherAppState.getInstance(context).getModel().getCallback();
            if (callback instanceof Launcher) {
                DynamicIslandView island = ((Launcher) callback).findViewById(R.id.dynamic_island);
                if (island != null) {
                    island.post(island::updateDimensionsFromSettings);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private interface IntConsumer {
        void accept(int value);
    }

    private static final class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        private final IntConsumer mConsumer;

        SimpleSeek(IntConsumer consumer) {
            mConsumer = consumer;
        }

        @Override
        public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            if (fromUser) {
                mConsumer.accept(progress);
            }
        }

        @Override
        public void onStartTrackingTouch(SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
        }
    }
}
