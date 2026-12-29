package com.aelauncher.app;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.speech.RecognizerIntent;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.launcher3.R;

/**
 * Clean theme-aware bottom search bar pill docked below the home screen hotseat.
 */
public class AeBottomSearchBar extends LinearLayout {

    public AeBottomSearchBar(Context context) {
        this(context, null);
    }

    public AeBottomSearchBar(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AeBottomSearchBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setClickable(true);
        setFocusable(true);
        setContentDescription(context.getString(R.string.all_apps_search_bar_hint));
        initViews(context);
    }

    private void initViews(Context context) {
        float dp = getResources().getDisplayMetrics().density;
        int padH = Math.round(16 * dp);
        setPadding(padH, 0, Math.round(10 * dp), 0);

        boolean dark = AeSettings.isDarkMode(context);
        setBackgroundResource(dark ? R.drawable.ae_search_pill_dark : R.drawable.ae_search_pill_light);
        setElevation(2f * dp);
        int fgPrimary = dark ? 0xCCFFFFFF : 0xCC202124;
        int fgIcon = dark ? 0xFF4FC3F7 : 0xFF1A73E8;

        ImageView searchIcon = new ImageView(context);
        searchIcon.setImageResource(R.drawable.ic_ae_search);
        searchIcon.setColorFilter(fgIcon);
        LayoutParams iconLp = new LayoutParams(Math.round(22 * dp), Math.round(22 * dp));
        iconLp.setMarginEnd(Math.round(12 * dp));
        addView(searchIcon, iconLp);

        TextView label = new TextView(context);
        label.setText("Search");
        label.setTextSize(15f);
        label.setTextColor(fgPrimary);
        label.setSingleLine(true);
        LayoutParams labelLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        addView(label, labelLp);

        ImageView micIcon = new ImageView(context);
        micIcon.setImageResource(R.drawable.ic_ae_mic);
        micIcon.setColorFilter(dark ? 0xCCFFFFFF : 0xCC5F6368);
        int micSize = Math.round(36 * dp);
        int micPad = Math.round(7 * dp);
        micIcon.setPadding(micPad, micPad, micPad, micPad);
        micIcon.setClickable(true);
        micIcon.setFocusable(true);
        micIcon.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                openVoiceSearch(v.getContext());
            }
        });
        addView(micIcon, new LayoutParams(micSize, micSize));

        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                openSearch(v.getContext());
            }
        });
    }

    private static void openSearch(Context context) {
        try {
            Intent launch = context.getPackageManager()
                    .getLaunchIntentForPackage("com.google.android.googlequicksearchbox");
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(launch);
                return;
            }
        } catch (Exception ignored) {
        }
        try {
            Intent webSearch = new Intent(Intent.ACTION_WEB_SEARCH);
            webSearch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(webSearch);
        } catch (Exception e) {
            try {
                context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) {
            }
        }
    }

    private static void openVoiceSearch(Context context) {
        try {
            Intent voice = new Intent(RecognizerIntent.ACTION_WEB_SEARCH);
            voice.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(voice);
        } catch (Exception e) {
            try {
                Intent cmd = new Intent("android.intent.action.VOICE_COMMAND");
                cmd.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(cmd);
            } catch (Exception ignored) {
            }
        }
    }
}
