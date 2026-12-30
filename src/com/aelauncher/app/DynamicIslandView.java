package com.aelauncher.app;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.StatusBarNotification;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.android.launcher3.Insettable;
import com.android.launcher3.notification.NotificationListener;

import java.lang.reflect.Method;
import java.util.Date;
import java.util.List;

/**
 * Interactive floating Dynamic Island pill with cached paints, shaders, and system state.
 */
public class DynamicIslandView extends View implements Insettable {

    public static final int STATE_COMPACT = 0;
    public static final int STATE_EXPANDED = 1;

    private int mCurrentState = STATE_COMPACT;
    private float mExpandProgress = 0f;
    private ValueAnimator mExpandAnimator;

    private final Paint mBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mSubTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mAccentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mWavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint mTrackPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mBoundsRect = new RectF();

    private LinearGradient mRimShader;
    private float mLastRimWidth = -1f;
    private float mLastRimHeight = -1f;
    private float mDensity = 1f;
    private float mScaledDensity = 1f;

    private AudioManager mAudioManager;
    private MediaSessionManager mMediaSessionManager;
    private NotificationManager mNotificationManager;
    private AlarmManager mAlarmManager;
    private BatteryManager mBatteryManager;
    private ComponentName mNotificationListenerComponent;

    private int mBatteryLevel = 100;
    private boolean mIsCharging = false;
    private int mRingerMode = AudioManager.RINGER_MODE_NORMAL;
    private boolean mDndActive = false;
    private boolean mBtAudioConnected = false;
    private int mActiveNotificationCount = 0;
    private boolean mNotifAccessGranted = false;
    private String mCachedTrackTitle = null;
    private String mActiveMediaPkg = null;
    private String mCachedEllipsizedTrack = null;
    private android.graphics.Bitmap mAlbumArtBitmap = null;
    private android.graphics.BitmapShader mAlbumArtShader = null;
    private long mMediaDurationMs = 0L;
    private long mMediaPositionMs = 0L;
    private final java.util.Map<String, android.graphics.drawable.Drawable> mPeekIconCache = new java.util.HashMap<>();
    private final RectF mRectPeek0 = new RectF();
    private final RectF mRectPeek1 = new RectF();
    private final Runnable mLiveTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (NotificationListener.sActiveCallPresent
                    || NotificationListener.sActiveTimerPresent
                    || (mIsPlayingMedia && mCurrentState == STATE_EXPANDED)) {
                invalidate();
                mAnimationHandler.postDelayed(this, 1000L);
            }
        }
    };
    private String mCachedAlarmLabel = null;
    private long mLastClockMinute = -1L;
    private long mLastDateDay = -1L;
    private String mCachedTimeStr = "";
    private String mCachedShortDateStr = "";
    private String mCachedMediumDateStr = "";

    private long mLastSeenTickerSeq = 0L;
    private boolean mTickerActive = false;
    private String mTickerKey = null;
    private String mTickerText = null;
    private final Runnable mDismissTickerRunnable = this::dismissTicker;

    private void dismissTicker() {
        mAnimationHandler.removeCallbacks(mDismissTickerRunnable);
        if (mTickerActive || mTickerText != null || mTickerKey != null) {
            mTickerActive = false;
            mTickerKey = null;
            mTickerText = null;
            requestLayout();
            invalidate();
        }
    }

    private boolean mIsPlayingMedia = false;
    private long mLastMediaActionTime = 0L;
    private final float[] mWaveHeights = new float[]{0.3f, 0.7f, 0.5f, 0.9f, 0.4f};
    private final Handler mAnimationHandler = new Handler(Looper.getMainLooper());
    private boolean mAnimationRunning = false;
    private float mAnimPhase = 0f;

    private boolean mShowBattery = true;
    private boolean mShowMedia = true;
    private boolean mShowClock = false;
    private boolean mShowDate = false;
    private boolean mShowNotifications = true;
    private boolean mHideStatusBar = true;
    private boolean mAnimateWave = true;
    private boolean mAutoHideIdle = false;
    private String mPillStyle = AeSettings.ISLAND_STYLE_BLACK;

    private int mCompactWidth;
    private int mCompactHeight;
    private int mExpandedWidth;
    private int mExpandedHeight;

    private final RectF mRectBatteryJump = new RectF();
    private final RectF mRectHeader = new RectF();
    private final RectF mRectTrackJump = new RectF();
    private final RectF mRectTune = new RectF();
    private final RectF mRectPrev = new RectF();
    private final RectF mRectPlayPause = new RectF();
    private final RectF mRectNext = new RectF();
    private final RectF mRectTorch = new RectF();
    private final RectF mRectRinger = new RectF();
    private final RectF mRectDnd = new RectF();
    private final RectF mRectLock = new RectF();
    private final RectF mRectSettings = new RectF();

    private boolean mTorchEnabled = false;
    private String mCameraId = null;

    private float mDownX;
    private float mDownY;
    private boolean mIsLongClickTriggered = false;
    private boolean mIsSwipeHandled = false;

    private final BroadcastReceiver mBatteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && scale > 0) {
                    mBatteryLevel = (int) ((level / (float) scale) * 100);
                }
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                mIsCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
                        || status == BatteryManager.BATTERY_STATUS_FULL;
                invalidate();
            }
        }
    };

    private final BroadcastReceiver mRingerReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (mAudioManager != null) {
                try {
                    mRingerMode = mAudioManager.getRingerMode();
                } catch (Throwable ignored) {
                }
            }
            invalidate();
        }
    };

    private final Runnable mNotificationCallback = () -> post(() -> {
        refreshDynamicState();
        invalidate();
    });

    private final Runnable mWaveAnimationRunnable = new Runnable() {
        @Override
        public void run() {
            if (!mAnimationRunning || !mAnimateWave) {
                return;
            }
            mIsPlayingMedia = mAudioManager != null && mAudioManager.isMusicActive();
            if (mIsPlayingMedia) {
                mAnimPhase += 0.25f;
                for (int i = 0; i < mWaveHeights.length; i++) {
                    float wave = (float) Math.abs(Math.sin(mAnimPhase + i * 0.9));
                    mWaveHeights[i] = 0.25f + 0.75f * wave;
                }
                invalidate();
                mAnimationHandler.postDelayed(this, 50);
            } else {
                mAnimationRunning = false;
                invalidate();
            }
        }
    };

    private final Runnable mLongClickRunnable = () -> {
        mIsLongClickTriggered = true;
        DynamicIslandCustomizerDialog.show(getContext(), DynamicIslandView.this::updateDimensionsFromSettings);
    };

    public DynamicIslandView(Context context) {
        this(context, null);
    }

    public DynamicIslandView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public DynamicIslandView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        mDensity = dm.density;
        mScaledDensity = dm.scaledDensity;
        Context ctx = getContext();
        if (ctx != null) {
            mAudioManager = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            mMediaSessionManager = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            mNotificationManager = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            mAlarmManager = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            mBatteryManager = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
            mNotificationListenerComponent = new ComponentName(ctx, NotificationListener.class);
        }

        mBgPaint.setStyle(Paint.Style.FILL);
        mBgPaint.setColor(0xFF000000);
        mBorderPaint.setStyle(Paint.Style.STROKE);
        mBorderPaint.setStrokeWidth(dp(1.2f));
        mBorderPaint.setColor(0x35FFFFFF);
        mTextPaint.setColor(0xFFFFFFFF);
        mTextPaint.setTextSize(sp(11.5f));
        mTextPaint.setFakeBoldText(true);
        mTextPaint.setTextAlign(Paint.Align.LEFT);
        mSubTextPaint.setColor(0xAAFFFFFF);
        mSubTextPaint.setTextSize(sp(10f));
        mAccentPaint.setColor(0xFF00E676);
        mAccentPaint.setStyle(Paint.Style.FILL);
        mWavePaint.setColor(0xFF00E5FF);
        mWavePaint.setStyle(Paint.Style.FILL);
        mWavePaint.setStrokeCap(Paint.Cap.ROUND);
        mShadowPaint.setColor(0x55000000);
        mShadowPaint.setStyle(Paint.Style.FILL);

        updateDimensionsFromSettings();
    }

    @Override
    public void setInsets(Rect insets) {
        // Keep island anchored directly around the cutout regardless of insets.
    }

    public boolean isExpanded() {
        return mCurrentState == STATE_EXPANDED;
    }

    public void updateDimensionsFromSettings() {
        Context context = getContext();
        if (context == null) {
            return;
        }
        boolean enabled = AeSettings.isIslandEnabled(context);
        setVisibility(enabled ? VISIBLE : GONE);
        if (!enabled) {
            mHideStatusBar = false;
            applyStatusBarPreference(context);
            return;
        }

        mShowBattery = AeSettings.isIslandBatteryEnabled(context);
        mShowMedia = AeSettings.isIslandMediaEnabled(context);
        mShowClock = AeSettings.isIslandClockEnabled(context);
        mShowDate = AeSettings.isIslandDateEnabled(context);
        mShowNotifications = AeSettings.isIslandNotificationsEnabled(context);
        mHideStatusBar = AeSettings.isIslandHideStatusBar(context);
        mAnimateWave = AeSettings.isIslandWaveEnabled(context);
        mAutoHideIdle = AeSettings.isIslandAutoHideEnabled(context);
        mPillStyle = AeSettings.getIslandStyle(context);
        if (mAutoHideIdle && getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE) {
            setVisibility(GONE);
            return;
        }
        applyStatusBarPreference(context);

        mCompactWidth = Math.round(dp(AeSettings.getIslandWidth(context)));
        mCompactHeight = Math.round(dp(AeSettings.getIslandHeight(context)));
        mExpandedWidth = Math.round(dp(340));
        mExpandedHeight = Math.round(dp(174));

        ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) lp;
            flp.topMargin = Math.round(dp(AeSettings.getIslandMarginTop(context)));
            int offsetXPx = Math.round(dp(AeSettings.getIslandOffsetX(context)));
            String position = AeSettings.getIslandPosition(context);
            if ("left".equals(position)) {
                flp.gravity = Gravity.TOP | Gravity.START;
                flp.leftMargin = Math.round(dp(16)) + offsetXPx;
                flp.rightMargin = 0;
            } else if ("right".equals(position)) {
                flp.gravity = Gravity.TOP | Gravity.END;
                flp.rightMargin = Math.round(dp(16)) - offsetXPx;
                flp.leftMargin = 0;
            } else {
                flp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                flp.leftMargin = offsetXPx;
                flp.rightMargin = 0;
            }
            setLayoutParams(flp);
        }

        if (mAnimateWave) {
            checkAndStartWaveAnimation();
        } else {
            stopWaveAnimation();
        }
        requestLayout();
        invalidate();
    }

    private void applyStatusBarPreference(Context context) {
        if (!(context instanceof Activity)) {
            return;
        }
        Window window = ((Activity) context).getWindow();
        if (window == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = window.getAttributes();
            if (lp.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                window.setAttributes(lp);
            }
        }
        View decor = window.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (mHideStatusBar) {
            flags |= View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
        } else {
            flags &= ~View.SYSTEM_UI_FLAG_FULLSCREEN;
        }
        decor.setSystemUiVisibility(flags);
    }

    private void refreshDynamicState() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        mNotifAccessGranted = isNotificationAccessGranted(ctx);
        mActiveNotificationCount = getActiveNotificationCount();
        String track = resolveActiveMediaTitle();
        if (!TextUtils.equals(track, mCachedTrackTitle)) {
            mCachedTrackTitle = track;
            mCachedEllipsizedTrack = null;
        }
        mAnimationHandler.removeCallbacks(mLiveTickRunnable);
        if (NotificationListener.sActiveCallPresent
                || NotificationListener.sActiveTimerPresent
                || (mIsPlayingMedia && mCurrentState == STATE_EXPANDED)) {
            mAnimationHandler.postDelayed(mLiveTickRunnable, 1000L);
        }
        if (mAudioManager != null) {
            try {
                mRingerMode = mAudioManager.getRingerMode();
                if (System.currentTimeMillis() - mLastMediaActionTime > 2000) {
                    mIsPlayingMedia = mAudioManager.isMusicActive();
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    boolean bt = false;
                    AudioDeviceInfo[] outputs = mAudioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
                    if (outputs != null) {
                        for (AudioDeviceInfo d : outputs) {
                            int t = d.getType();
                            if (t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                                    || t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                                    || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                                            && t == AudioDeviceInfo.TYPE_BLE_HEADSET)) {
                                bt = true;
                                break;
                            }
                        }
                    }
                    mBtAudioConnected = bt;
                }
            } catch (Throwable ignored) {
            }
        }
        if (mNotificationManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                int filter = mNotificationManager.getCurrentInterruptionFilter();
                mDndActive = filter != NotificationManager.INTERRUPTION_FILTER_ALL
                        && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN;
            } catch (Throwable ignored) {
            }
        }
        if (mAlarmManager != null) {
            try {
                AlarmManager.AlarmClockInfo alarm = mAlarmManager.getNextAlarmClock();
                if (alarm != null) {
                    String p = DateFormat.is24HourFormat(ctx) ? "EEE HH:mm" : "EEE h:mm a";
                    mCachedAlarmLabel = DateFormat.format(p, alarm.getTriggerTime()).toString();
                } else {
                    mCachedAlarmLabel = null;
                }
            } catch (Throwable ignored) {
                mCachedAlarmLabel = null;
            }
        }
        // Trigger brief notification ticker only for genuinely new, active notifications
        String latestKey = NotificationListener.sLatestTickerKey;
        long latestSeq = NotificationListener.sLatestTickerSeq;
        if (mTickerActive && (TextUtils.isEmpty(latestKey)
                || (mTickerKey != null && !TextUtils.equals(mTickerKey, latestKey)
                        && latestSeq <= mLastSeenTickerSeq))) {
            dismissTicker();
        }
        if (mShowNotifications && latestSeq > mLastSeenTickerSeq) {
            mLastSeenTickerSeq = latestSeq;
            if (!TextUtils.isEmpty(latestKey) && mCurrentState == STATE_COMPACT) {
                String t = NotificationListener.sLatestTickerTitle;
                String b = NotificationListener.sLatestTickerText;
                String combined = !TextUtils.isEmpty(t)
                        ? (!TextUtils.isEmpty(b) ? (t + ": " + b) : t)
                        : b;
                if (!TextUtils.isEmpty(combined)) {
                    mTickerKey = latestKey;
                    mTickerText = combined;
                    mTickerActive = true;
                    mAnimationHandler.removeCallbacks(mDismissTickerRunnable);
                    mAnimationHandler.postDelayed(mDismissTickerRunnable, 3500L);
                    requestLayout();
                }
            }
        }
    }

    private void ensureTimeAndDateCache() {
        long now = System.currentTimeMillis();
        long minute = now / 60000L;
        if (minute != mLastClockMinute) {
            mLastClockMinute = minute;
            Context ctx = getContext();
            if (ctx != null) {
                Date d = new Date(now);
                mCachedTimeStr = DateFormat.getTimeFormat(ctx).format(d);
                long day = now / 86400000L;
                if (day != mLastDateDay) {
                    mLastDateDay = day;
                    mCachedShortDateStr = DateFormat.format("MMM d", d).toString();
                    mCachedMediumDateStr = DateFormat.getMediumDateFormat(ctx).format(d);
                }
            }
        }
    }

    @Nullable
    private String resolveActiveMediaTitle() {
        try {
            if (mMediaSessionManager != null) {
                List<MediaController> controllers = mMediaSessionManager.getActiveSessions(mNotificationListenerComponent);
                if (controllers != null) {
                    for (MediaController controller : controllers) {
                        if (controller == null) {
                            continue;
                        }
                        MediaMetadata meta = controller.getMetadata();
                        if (meta != null) {
                            String title = meta.getString(MediaMetadata.METADATA_KEY_TITLE);
                            String artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST);
                            if (!TextUtils.isEmpty(title)) {
                                mActiveMediaPkg = controller.getPackageName();
                                mMediaDurationMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION);
                                PlaybackState ps = controller.getPlaybackState();
                                mMediaPositionMs = ps != null ? ps.getPosition() : 0L;
                                android.graphics.Bitmap art = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                                if (art == null) {
                                    art = meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
                                }
                                if (art != mAlbumArtBitmap) {
                                    mAlbumArtBitmap = art;
                                    mAlbumArtShader = null;
                                }
                                return TextUtils.isEmpty(artist) ? title : title + " • " + artist;
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        mActiveMediaPkg = null;
        mAlbumArtBitmap = null;
        mAlbumArtShader = null;
        mMediaDurationMs = 0L;
        mMediaPositionMs = 0L;
        return null;
    }

    private int getActiveNotificationCount() {
        try {
            NotificationListener listener = NotificationListener.getInstanceIfConnected();
            if (listener != null) {
                StatusBarNotification[] notifs = listener.getActiveNotifications();
                if (notifs != null) {
                    int count = 0;
                    for (StatusBarNotification sbn : notifs) {
                        if (sbn != null && !sbn.isOngoing()) {
                            count++;
                        }
                    }
                    return count;
                }
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private static boolean isNotificationAccessGranted(Context context) {
        String pkg = context.getPackageName();
        String flat = android.provider.Settings.Secure.getString(
                context.getContentResolver(), "enabled_notification_listeners");
        if (TextUtils.isEmpty(flat)) {
            return false;
        }
        for (String name : flat.split(":")) {
            ComponentName cn = ComponentName.unflattenFromString(name);
            if (cn != null && TextUtils.equals(pkg, cn.getPackageName())) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateDimensionsFromSettings();
        Context ctx = getContext();
        if (ctx != null) {
            ContextCompat.registerReceiver(ctx, mBatteryReceiver,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_EXPORTED);
            ContextCompat.registerReceiver(ctx, mRingerReceiver,
                    new IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION), ContextCompat.RECEIVER_EXPORTED);
        }
        // Avoid replaying stale pre-attach notifications when view re-attaches
        mLastSeenTickerSeq = NotificationListener.sLatestTickerSeq;
        refreshDynamicState();
        ensureTimeAndDateCache();
        NotificationListener.addNotificationUpdateCallback(mNotificationCallback);
        if (mAnimateWave) {
            checkAndStartWaveAnimation();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mExpandAnimator != null && mExpandAnimator.isRunning()) {
            mExpandAnimator.cancel();
        }
        removeCallbacks(mLongClickRunnable);
        mAnimationHandler.removeCallbacks(mDismissTickerRunnable);
        mAnimationHandler.removeCallbacks(mLiveTickRunnable);
        Context ctx = getContext();
        if (ctx != null) {
            try {
                ctx.unregisterReceiver(mBatteryReceiver);
            } catch (Exception ignored) {
            }
            try {
                ctx.unregisterReceiver(mRingerReceiver);
            } catch (Exception ignored) {
            }
        }
        NotificationListener.removeNotificationUpdateCallback(mNotificationCallback);
        stopWaveAnimation();
    }

    public void checkAndStartWaveAnimation() {
        if (mAudioManager != null && mAudioManager.isMusicActive()) {
            mIsPlayingMedia = true;
            if (!mAnimationRunning && mAnimateWave) {
                mAnimationRunning = true;
                mAnimationHandler.removeCallbacks(mWaveAnimationRunnable);
                mAnimationHandler.post(mWaveAnimationRunnable);
            }
        } else {
            mIsPlayingMedia = false;
            stopWaveAnimation();
            invalidate();
        }
    }

    private void stopWaveAnimation() {
        mAnimationRunning = false;
        mAnimationHandler.removeCallbacks(mWaveAnimationRunnable);
    }

    private boolean isIdleForAutoHide() {
        return mAutoHideIdle && !mIsCharging && !mIsPlayingMedia
                && !NotificationListener.sActiveCallPresent
                && !NotificationListener.sActiveTimerPresent
                && mActiveNotificationCount == 0 && !mTickerActive
                && !mBtAudioConnected && mCurrentState == STATE_COMPACT;
    }

    private String formatLiveElapsed(long baseMs, boolean countDown) {
        long diffMs = countDown ? (baseMs - System.currentTimeMillis()) : (System.currentTimeMillis() - baseMs);
        long sec = Math.max(0L, diffMs / 1000L);
        long h = sec / 3600L;
        long m = (sec % 3600L) / 60L;
        long s = sec % 60L;
        if (h > 0) {
            return String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s);
        }
        return String.format(java.util.Locale.US, "%02d:%02d", m, s);
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateDimensionsFromSettings();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int baseCompactW = mCompactWidth;
        int baseCompactH = mCompactHeight;
        if (mTickerActive && mCurrentState == STATE_COMPACT) {
            baseCompactW = Math.round(dp(312));
            baseCompactH = mCompactHeight + Math.round(dp(32));
        } else if (isIdleForAutoHide()) {
            baseCompactW = Math.round(dp(42));
        }
        List<NotificationListener.NotifPeek> peeks = NotificationListener.sRecentPeeks;
        int extraPeekH = (peeks != null && !peeks.isEmpty()) ? Math.round(dp(Math.min(2, peeks.size()) * 20 + 10)) : 0;
        int targetExpandedH = mExpandedHeight + extraPeekH;
        int w = (int) (baseCompactW + (mExpandedWidth - baseCompactW) * mExpandProgress);
        int h = (int) (baseCompactH + (targetExpandedH - baseCompactH) * mExpandProgress);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float width = getWidth();
        final float height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        final float compactRadius = (mTickerActive && mCurrentState == STATE_COMPACT)
                ? dp(22) : (mCompactHeight * 0.5f);
        final float radius = compactRadius + (dp(24) - compactRadius) * mExpandProgress;
        mBoundsRect.set(0, 0, width, height);

        boolean glassLight = AeSettings.ISLAND_STYLE_GLASS.equals(mPillStyle)
                && !AeSettings.isDarkMode(getContext());
        if (AeSettings.ISLAND_STYLE_GLASS.equals(mPillStyle)) {
            mBgPaint.setColor(glassLight ? 0xEBEEF2F6 : 0xCC1B1D22);
        } else {
            mBgPaint.setColor(0xFF000000);
        }

        canvas.drawRoundRect(0, dp(3), width, height + dp(3), radius, radius, mShadowPaint);
        canvas.drawRoundRect(mBoundsRect, radius, radius, mBgPaint);

        if (AeSettings.ISLAND_STYLE_ACCENT.equals(mPillStyle)) {
            int accentColor = mIsCharging ? 0xFF00E676
                    : (mBatteryLevel <= 20 ? 0xFFFF5252
                            : (mIsPlayingMedia ? 0xFF00E5FF : 0xFF4FC3F7));
            mBorderPaint.setShader(null);
            mBorderPaint.setStrokeWidth(dp(1.6f));
            mBorderPaint.setColor(accentColor);
        } else {
            mBorderPaint.setStrokeWidth(dp(1.2f));
            if (mRimShader == null || width != mLastRimWidth || height != mLastRimHeight) {
                mLastRimWidth = width;
                mLastRimHeight = height;
                mRimShader = new LinearGradient(0, 0, width, height,
                        glassLight
                                ? new int[]{0x44000000, 0x18000000, 0x28000000}
                                : new int[]{0x55FFFFFF, 0x15FFFFFF, 0x30FFFFFF},
                        null, Shader.TileMode.CLAMP);
            }
            mBorderPaint.setShader(mRimShader);
        }
        canvas.drawRoundRect(mBoundsRect, radius, radius, mBorderPaint);

        if (mExpandProgress < 0.5f) {
            drawCompactContent(canvas, width, height, glassLight);
        } else {
            drawExpandedContent(canvas, width, height, glassLight);
        }
    }

    private void drawCompactContent(Canvas canvas, float width, float height, boolean lightSurface) {
        if (isIdleForAutoHide()) {
            return;
        }
        final float centerY = height * 0.5f;
        final int fgPrimary = lightSurface ? 0xFF1F2329 : 0xFFFFFFFF;
        final int fgSecondary = lightSurface ? 0xCC1F2329 : 0xEEFFFFFF;

        // Priority 1: Live Call pill
        if (NotificationListener.sActiveCallPresent) {
            float pad = dp(11);
            mAccentPaint.setColor(0xFF00E676);
            canvas.drawCircle(pad + dp(3.5f), centerY, dp(3.5f), mAccentPaint);
            mTextPaint.setTextAlign(Paint.Align.LEFT);
            mTextPaint.setTextSize(sp(10.5f));
            mTextPaint.setFakeBoldText(true);
            mTextPaint.setColor(0xFF00E676);
            canvas.drawText("📞 Call", pad + dp(10), centerY + dp(3.8f), mTextPaint);
            mTextPaint.setTextAlign(Paint.Align.RIGHT);
            mTextPaint.setColor(fgPrimary);
            canvas.drawText(formatLiveElapsed(NotificationListener.sActiveCallBaseMs, false),
                    width - pad, centerY + dp(3.8f), mTextPaint);
            return;
        }

        // Priority 2: Live Timer / Stopwatch pill
        if (NotificationListener.sActiveTimerPresent) {
            float pad = dp(11);
            mAccentPaint.setColor(0xFFFFB300);
            canvas.drawCircle(pad + dp(3.5f), centerY, dp(3.5f), mAccentPaint);
            mTextPaint.setTextAlign(Paint.Align.LEFT);
            mTextPaint.setTextSize(sp(10.5f));
            mTextPaint.setFakeBoldText(true);
            mTextPaint.setColor(0xFFFFB300);
            canvas.drawText(NotificationListener.sActiveTimerCountDown ? "⏱ Timer" : "⏱ Watch",
                    pad + dp(10), centerY + dp(3.8f), mTextPaint);
            mTextPaint.setTextAlign(Paint.Align.RIGHT);
            mTextPaint.setColor(fgPrimary);
            canvas.drawText(formatLiveElapsed(
                    NotificationListener.sActiveTimerBaseMs,
                    NotificationListener.sActiveTimerCountDown),
                    width - pad, centerY + dp(3.8f), mTextPaint);
            return;
        }

        if (mTickerActive && !TextUtils.isEmpty(mTickerText)) {
            float pad = dp(12);
            // Row 1: left and right of the camera cutout (keep center completely clear)
            float row1CenterY = mCompactHeight * 0.5f;
            mAccentPaint.setColor(0xFFFFD54F);
            canvas.drawCircle(pad + dp(3.5f), row1CenterY, dp(3.5f), mAccentPaint);
            android.graphics.drawable.Drawable tickerIcon =
                    getCachedAppIcon(NotificationListener.sLatestTickerPkg);
            if (tickerIcon != null) {
                int iconSize = Math.round(dp(16));
                int ix = Math.round(pad + dp(11));
                int iy = Math.round(row1CenterY - iconSize * 0.5f);
                tickerIcon.setBounds(ix, iy, ix + iconSize, iy + iconSize);
                tickerIcon.draw(canvas);
            }
            mTextPaint.setTextAlign(Paint.Align.RIGHT);
            mTextPaint.setTextSize(sp(10f));
            mTextPaint.setFakeBoldText(true);
            mTextPaint.setColor(0xFFFFD54F);
            String badgeLabel = mActiveNotificationCount > 1
                    ? ("🔔 " + mActiveNotificationCount) : "New";
            canvas.drawText(badgeLabel, width - pad, row1CenterY + dp(3.5f), mTextPaint);

            // Row 2: full unobstructed notification content directly below the camera cutout
            float row2CenterY = mCompactHeight + dp(14);
            mTextPaint.setTextAlign(Paint.Align.LEFT);
            mTextPaint.setTextSize(sp(11.5f));
            mTextPaint.setFakeBoldText(true);
            mTextPaint.setColor(fgPrimary);
            mTrackPaint.set(mTextPaint);
            String clipped = TextUtils.ellipsize(mTickerText, mTrackPaint,
                    Math.max(10f, width - pad * 2), TextUtils.TruncateAt.END).toString();
            canvas.drawText(clipped, pad, row2CenterY + dp(4f), mTextPaint);
            return;
        }

        ensureTimeAndDateCache();

        float left = dp(10);
        mTextPaint.setTextAlign(Paint.Align.LEFT);
        if (mShowBattery) {
            mAccentPaint.setColor(mIsCharging ? 0xFF00E676 : (mBatteryLevel <= 20 ? 0xFFFF5252 : 0xFF29B6F6));
            canvas.drawCircle(left + dp(3.5f), centerY, dp(3.5f), mAccentPaint);
            mTextPaint.setTextSize(sp(10.5f));
            mTextPaint.setColor(mIsCharging ? (lightSurface ? 0xFF00873E : 0xFF00E676) : fgPrimary);
            canvas.drawText((mIsCharging ? "⚡" : "") + mBatteryLevel + "%",
                    left + dp(10), centerY + dp(3.8f), mTextPaint);
        } else if (mShowClock) {
            mTextPaint.setTextSize(sp(10.5f));
            mTextPaint.setColor(fgPrimary);
            canvas.drawText(mCachedTimeStr, left + dp(2), centerY + dp(3.8f), mTextPaint);
        } else if (mShowDate) {
            mTextPaint.setTextSize(sp(10f));
            mTextPaint.setColor(fgSecondary);
            canvas.drawText(mCachedShortDateStr, left + dp(2), centerY + dp(3.8f), mTextPaint);
        }

        float right = dp(10);
        if (mShowMedia && mIsPlayingMedia) {
            float barW = dp(2.5f);
            float spacing = dp(2f);
            float maxH = height * 0.55f;
            mWavePaint.setColor(mIsCharging ? 0xFF00E676 : 0xFF00E5FF);
            for (int i = 0; i < mWaveHeights.length; i++) {
                float barH = maxH * mWaveHeights[i];
                float x = width - right - ((mWaveHeights.length - 1 - i) * (barW + spacing));
                canvas.drawRoundRect(x, centerY - barH * 0.5f, x + barW, centerY + barH * 0.5f,
                        barW * 0.5f, barW * 0.5f, mWavePaint);
            }
        } else {
            mTextPaint.setTextAlign(Paint.Align.RIGHT);
            if (mBtAudioConnected) {
                mTextPaint.setTextSize(sp(10.5f));
                mTextPaint.setColor(0xFF4FC3F7);
                canvas.drawText("🎧", width - right, centerY + dp(3.8f), mTextPaint);
            } else if (mShowClock && mShowBattery) {
                mTextPaint.setTextSize(sp(10.5f));
                mTextPaint.setColor(fgSecondary);
                canvas.drawText(mCachedTimeStr, width - right, centerY + dp(3.8f), mTextPaint);
            } else if (mShowDate) {
                mTextPaint.setTextSize(sp(10f));
                mTextPaint.setColor(fgSecondary);
                canvas.drawText(mCachedShortDateStr, width - right, centerY + dp(3.8f), mTextPaint);
            } else if (mShowNotifications && mActiveNotificationCount > 0) {
                mTextPaint.setTextSize(sp(10f));
                mTextPaint.setColor(0xFFFFD54F);
                canvas.drawText("🔔 " + mActiveNotificationCount, width - right, centerY + dp(3.8f), mTextPaint);
            }
        }
    }

    private String getChargeEtaLabel() {
        if (!mIsCharging || mBatteryManager == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return null;
        }
        try {
            long ms = mBatteryManager.computeChargeTimeRemaining();
            if (ms > 60_000L && ms < 86_400_000L) {
                long mins = ms / 60_000L;
                return mins >= 60 ? ((mins / 60) + "h " + (mins % 60) + "m left") : (mins + "m left");
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private void drawExpandedContent(Canvas canvas, float width, float height, boolean lightSurface) {
        float padding = dp(14);
        final int fgPrimary = lightSurface ? 0xFF1F2329 : 0xFFFFFFFF;
        final int fgSub = lightSurface ? 0xCC1F2329 : 0xCCFFFFFF;
        final int tileBg = lightSurface ? 0x1A000000 : 0x22FFFFFF;
        ensureTimeAndDateCache();

        boolean hasMusic = mIsPlayingMedia || !TextUtils.isEmpty(mCachedTrackTitle);
        mTextPaint.setTextAlign(Paint.Align.LEFT);
        mTextPaint.setTextSize(sp(13f));
        mTextPaint.setColor(fgPrimary);
        mTextPaint.setFakeBoldText(true);
        String headerTitle = mIsCharging ? "⚡ Charging"
                : (hasMusic ? "🎵 Now Playing" : (mBtAudioConnected ? "🎧 Audio Connected" : "Dynamic Island"));
        canvas.drawText(headerTitle, padding, padding + dp(8), mTextPaint);

        mRectBatteryJump.set(padding, padding - dp(6), width - padding - dp(38), padding + dp(26));
        mSubTextPaint.setTextAlign(Paint.Align.LEFT);
        mSubTextPaint.setTextSize(sp(10.5f));
        mSubTextPaint.setColor(fgSub);
        String sub = "Battery " + mBatteryLevel + "%";
        String eta = getChargeEtaLabel();
        if (eta != null) {
            sub += " (" + eta + ")";
        }
        if (mCachedAlarmLabel != null) {
            sub += " • ⏰ " + mCachedAlarmLabel;
        } else if (mShowDate) {
            sub += " • " + mCachedMediumDateStr;
        }
        canvas.drawText(sub, padding, padding + dp(23), mSubTextPaint);

        mRectHeader.set(padding, padding + dp(27), width - padding - dp(36), padding + dp(42));
        String notifText = mNotifAccessGranted
                ? (mActiveNotificationCount > 0 ? "🔔 " + mActiveNotificationCount + " notifications" : "🔔 No notifications")
                : "🔔 Tap to grant notification access";
        mTextPaint.setColor(mNotifAccessGranted
                ? (mActiveNotificationCount > 0 ? (lightSurface ? 0xFFB26A00 : 0xFFFFD54F) : fgSub)
                : 0xFF2196F3);
        mTextPaint.setTextSize(sp(10f));
        mTextPaint.setFakeBoldText(false);
        canvas.drawText(notifText, padding, padding + dp(38), mTextPaint);

        float tuneSize = dp(26);
        mRectTune.set(width - padding - tuneSize, padding - dp(4), width - padding, padding - dp(4) + tuneSize);
        mAccentPaint.setColor(tileBg);
        canvas.drawRoundRect(mRectTune, tuneSize * 0.5f, tuneSize * 0.5f, mAccentPaint);
        mTextPaint.setTextSize(sp(13f));
        mTextPaint.setColor(fgPrimary);
        mTextPaint.setFakeBoldText(true);
        mTextPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("🎛", mRectTune.centerX(), mRectTune.centerY() + dp(4.5f), mTextPaint);

        float trackY = padding + dp(53);
        float nextY = padding + dp(62);

        // Quick notification peek (up to 2 recent snippets with app icon)
        mRectPeek0.setEmpty();
        mRectPeek1.setEmpty();
        List<NotificationListener.NotifPeek> peeks = NotificationListener.sRecentPeeks;
        float peekY = padding + dp(45);
        if (peeks != null && !peeks.isEmpty()) {
            int maxP = Math.min(2, peeks.size());
            for (int i = 0; i < maxP; i++) {
                NotificationListener.NotifPeek p = peeks.get(i);
                float rowTop = peekY + i * dp(20);
                RectF hitRect = i == 0 ? mRectPeek0 : mRectPeek1;
                hitRect.set(padding, rowTop, width - padding, rowTop + dp(18));
                android.graphics.drawable.Drawable appIcon = getCachedAppIcon(p.pkg);
                if (appIcon != null) {
                    int iconSize = Math.round(dp(14));
                    int left = Math.round(padding);
                    int top = Math.round(rowTop + dp(2));
                    appIcon.setBounds(left, top, left + iconSize, top + iconSize);
                    appIcon.draw(canvas);
                }
                String line = !TextUtils.isEmpty(p.title)
                        ? (!TextUtils.isEmpty(p.text) ? (p.title + ": " + p.text) : p.title)
                        : p.text;
                mTextPaint.setTextAlign(Paint.Align.LEFT);
                mTextPaint.setTextSize(sp(9.5f));
                mTextPaint.setFakeBoldText(false);
                mTextPaint.setColor(fgSub);
                mTrackPaint.set(mTextPaint);
                String clipped = TextUtils.ellipsize(line, mTrackPaint,
                        width - padding * 2 - dp(20), TextUtils.TruncateAt.END).toString();
                canvas.drawText(clipped, padding + dp(19), rowTop + dp(12.5f), mTextPaint);
            }
            trackY = peekY + maxP * dp(20) + dp(13);
            nextY = trackY + dp(14);
        }

        // Media row with optional album art thumbnail + thin progress bar
        float textLeft = padding;
        if (mAlbumArtBitmap != null && !mAlbumArtBitmap.isRecycled()) {
            float artSize = dp(24);
            RectF artRect = new RectF(padding, trackY - dp(15), padding + artSize, trackY - dp(15) + artSize);
            if (mAlbumArtShader == null) {
                android.graphics.Bitmap scaled = android.graphics.Bitmap.createScaledBitmap(
                        mAlbumArtBitmap, Math.max(1, Math.round(artSize)), Math.max(1, Math.round(artSize)), true);
                mAlbumArtShader = new android.graphics.BitmapShader(
                        scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            }
            mAccentPaint.setShader(mAlbumArtShader);
            canvas.save();
            canvas.translate(artRect.left, artRect.top);
            canvas.drawRoundRect(0, 0, artSize, artSize, dp(6), dp(6), mAccentPaint);
            canvas.restore();
            mAccentPaint.setShader(null);
            textLeft = artRect.right + dp(8);
        }

        mRectTrackJump.set(padding, trackY - dp(14), width - padding, trackY + dp(8));
        mTextPaint.setTextAlign(Paint.Align.LEFT);
        if (!TextUtils.isEmpty(mCachedTrackTitle)) {
            mTextPaint.setColor(lightSurface ? 0xFF0B57D0 : 0xFF00E5FF);
            mTextPaint.setTextSize(sp(11f));
            mTextPaint.setFakeBoldText(true);
            mTrackPaint.set(mTextPaint);
            String clippedTrack = TextUtils.ellipsize(
                    "🎵 " + mCachedTrackTitle, mTrackPaint,
                    Math.max(10f, width - textLeft - padding), TextUtils.TruncateAt.END).toString();
            canvas.drawText(clippedTrack, textLeft, trackY, mTextPaint);
            if (mMediaDurationMs > 0) {
                float frac = Math.min(1f, Math.max(0f, mMediaPositionMs / (float) mMediaDurationMs));
                float barTop = trackY + dp(5);
                float barRight = width - padding;
                mAccentPaint.setColor(tileBg);
                canvas.drawRoundRect(textLeft, barTop, barRight, barTop + dp(2.5f), dp(1.5f), dp(1.5f), mAccentPaint);
                mAccentPaint.setColor(lightSurface ? 0xFF0B57D0 : 0xFF00E5FF);
                canvas.drawRoundRect(textLeft, barTop,
                        textLeft + (barRight - textLeft) * frac, barTop + dp(2.5f), dp(1.5f), dp(1.5f), mAccentPaint);
            }
        } else {
            mTextPaint.setColor(mIsPlayingMedia ? (lightSurface ? 0xFF0B57D0 : 0xFF00E5FF) : fgSub);
            mTextPaint.setTextSize(sp(10.5f));
            canvas.drawText(mIsPlayingMedia ? "🎵 Audio playing" : "🎧 Media idle", textLeft, trackY, mTextPaint);
        }

        float mediaTop = nextY;
        float btnH = dp(32);
        mRectPrev.set(padding, mediaTop, padding + dp(38), mediaTop + btnH);
        drawPillButton(canvas, mRectPrev, "⏮", tileBg, fgPrimary, sp(14f));
        mRectPlayPause.set(mRectPrev.right + dp(8), mediaTop, mRectPrev.right + dp(52), mediaTop + btnH);
        drawPillButton(canvas, mRectPlayPause, mIsPlayingMedia ? "⏸" : "▶",
                mIsPlayingMedia ? 0xFF00E5FF : 0x4000E5FF, mIsPlayingMedia ? 0xFF000000 : fgPrimary, sp(15f));
        mRectNext.set(mRectPlayPause.right + dp(8), mediaTop, mRectPlayPause.right + dp(46), mediaTop + btnH);
        drawPillButton(canvas, mRectNext, "⏭", tileBg, fgPrimary, sp(14f));

        // 5 quick toggles: Flashlight, Ringer, DND, Lock Screen, Settings
        float qsTop = mediaTop + btnH + dp(8);
        float qsH = dp(32);
        float qsGap = dp(6);
        float tileW = (width - padding * 2 - qsGap * 4) / 5f;
        mRectTorch.set(padding, qsTop, padding + tileW, qsTop + qsH);
        drawPillButton(canvas, mRectTorch, "🔦", mTorchEnabled ? 0xFFFFA000 : tileBg,
                mTorchEnabled ? 0xFF000000 : fgPrimary, sp(14f));

        mRectRinger.set(mRectTorch.right + qsGap, qsTop, mRectTorch.right + qsGap + tileW, qsTop + qsH);
        String ringerIcon = mRingerMode == AudioManager.RINGER_MODE_VIBRATE ? "📳"
                : (mRingerMode == AudioManager.RINGER_MODE_SILENT ? "🔇" : "🔔");
        drawPillButton(canvas, mRectRinger, ringerIcon, tileBg, fgPrimary, sp(14f));

        mRectDnd.set(mRectRinger.right + qsGap, qsTop, mRectRinger.right + qsGap + tileW, qsTop + qsH);
        drawPillButton(canvas, mRectDnd, "🌙", mDndActive ? 0xFF7C4DFF : tileBg,
                mDndActive ? 0xFFFFFFFF : fgPrimary, sp(14f));

        mRectLock.set(mRectDnd.right + qsGap, qsTop, mRectDnd.right + qsGap + tileW, qsTop + qsH);
        drawPillButton(canvas, mRectLock, "🔒", tileBg, fgPrimary, sp(14f));

        mRectSettings.set(mRectLock.right + qsGap, qsTop, mRectLock.right + qsGap + tileW, qsTop + qsH);
        drawPillButton(canvas, mRectSettings, "⚙", tileBg, fgPrimary, sp(14f));
    }

    private void drawPillButton(Canvas canvas, RectF rect, String icon, int bgColor, int fgColor, float textSize) {
        mAccentPaint.setColor(bgColor);
        canvas.drawRoundRect(rect, dp(11), dp(11), mAccentPaint);
        mTextPaint.setTextSize(textSize);
        mTextPaint.setColor(fgColor);
        mTextPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(icon, rect.centerX(), rect.centerY() + dp(5f), mTextPaint);
    }

    private void sendMediaKey(int keyCode) {
        try {
            if (mMediaSessionManager != null) {
                List<MediaController> controllers = mMediaSessionManager.getActiveSessions(mNotificationListenerComponent);
                if (controllers != null && !controllers.isEmpty()) {
                    MediaController controller = controllers.get(0);
                    MediaController.TransportControls tc = controller.getTransportControls();
                    if (tc != null) {
                        if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                            PlaybackState state = controller.getPlaybackState();
                            if (state != null && state.getState() == PlaybackState.STATE_PLAYING) {
                                tc.pause();
                            } else {
                                tc.play();
                            }
                            return;
                        } else if (keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
                            tc.skipToPrevious();
                            return;
                        } else if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT) {
                            tc.skipToNext();
                            return;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (mAudioManager != null) {
            try {
                mAudioManager.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
                mAudioManager.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
            } catch (Throwable ignored) {
            }
        }
    }

    private void toggleTorch() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        mTorchEnabled = !mTorchEnabled;
        invalidate();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
                if (cm != null) {
                    if (mCameraId == null) {
                        for (String id : cm.getCameraIdList()) {
                            CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                            if (Boolean.TRUE.equals(cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                                mCameraId = id;
                                break;
                            }
                        }
                    }
                    if (mCameraId != null) {
                        cm.setTorchMode(mCameraId, mTorchEnabled);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void toggleDndMode() {
        Context ctx = getContext();
        if (ctx == null || mNotificationManager == null
                || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return;
        }
        try {
            if (!mNotificationManager.isNotificationPolicyAccessGranted()) {
                ctx.startActivity(new Intent(
                        android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                collapse();
                return;
            }
            int current = mNotificationManager.getCurrentInterruptionFilter();
            boolean enable = current == NotificationManager.INTERRUPTION_FILTER_ALL
                    || current == NotificationManager.INTERRUPTION_FILTER_UNKNOWN;
            mNotificationManager.setInterruptionFilter(enable
                    ? NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    : NotificationManager.INTERRUPTION_FILTER_ALL);
            mDndActive = enable;
        } catch (Throwable ignored) {
        }
        invalidate();
    }

    private void toggleRingerMode() {
        if (mAudioManager == null) {
            return;
        }
        try {
            int cur = mAudioManager.getRingerMode();
            int next = cur == AudioManager.RINGER_MODE_NORMAL
                    ? AudioManager.RINGER_MODE_VIBRATE
                    : (cur == AudioManager.RINGER_MODE_VIBRATE
                            ? AudioManager.RINGER_MODE_SILENT : AudioManager.RINGER_MODE_NORMAL);
            mAudioManager.setRingerMode(next);
            mRingerMode = mAudioManager.getRingerMode();
        } catch (Throwable ignored) {
        }
        invalidate();
    }

    private void openTickerTarget() {
        Context ctx = getContext();
        android.app.PendingIntent intent = NotificationListener.sLatestTickerIntent;
        String pkg = NotificationListener.sLatestTickerPkg;
        NotificationListener.clearLatestTicker();
        dismissTicker();
        if (ctx == null) {
            return;
        }
        try {
            if (intent != null) {
                intent.send();
                return;
            }
        } catch (Throwable ignored) {
        }
        try {
            if (!TextUtils.isEmpty(pkg)) {
                Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(launch);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void expandNotifications() {
        Context ctx = getContext();
        if (ctx == null) {
            return;
        }
        try {
            Object service = ctx.getSystemService("statusbar");
            if (service != null) {
                Method m = Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel");
                m.invoke(service);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = event.getX();
                mDownY = event.getY();
                mIsLongClickTriggered = false;
                mIsSwipeHandled = false;
                postDelayed(mLongClickRunnable, 450);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dy = event.getY() - mDownY;
                float dx = Math.abs(event.getX() - mDownX);
                if (!mIsSwipeHandled && mTickerActive && mCurrentState == STATE_COMPACT
                        && (dy < -dp(16) || dx > dp(24))) {
                    mIsSwipeHandled = true;
                    removeCallbacks(mLongClickRunnable);
                    NotificationListener.clearLatestTicker();
                    dismissTicker();
                    return true;
                }
                if (!mIsSwipeHandled && dy > dp(25) && dy > dx * 1.3f) {
                    mIsSwipeHandled = true;
                    removeCallbacks(mLongClickRunnable);
                    expandNotifications();
                    return true;
                }
                if (dx > dp(10) || Math.abs(dy) > dp(10)) {
                    removeCallbacks(mLongClickRunnable);
                }
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(mLongClickRunnable);
                if (!mIsLongClickTriggered && !mIsSwipeHandled) {
                    if (mCurrentState == STATE_COMPACT) {
                        if (NotificationListener.sActiveCallPresent
                                && NotificationListener.sActiveCallIntent != null) {
                            playSoundEffect(SoundEffectConstants.CLICK);
                            try {
                                NotificationListener.sActiveCallIntent.send();
                                return true;
                            } catch (Throwable ignored) {
                            }
                        }
                        if (NotificationListener.sActiveTimerPresent
                                && NotificationListener.sActiveTimerIntent != null) {
                            playSoundEffect(SoundEffectConstants.CLICK);
                            try {
                                NotificationListener.sActiveTimerIntent.send();
                                return true;
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                    if (mTickerActive && mCurrentState == STATE_COMPACT) {
                        playSoundEffect(SoundEffectConstants.CLICK);
                        openTickerTarget();
                        return true;
                    }
                    if (mCurrentState == STATE_EXPANDED && handleExpandedTap(event.getX(), event.getY())) {
                        return true;
                    }
                    if (mCurrentState == STATE_COMPACT) {
                        expand();
                    } else {
                        collapse();
                    }
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(mLongClickRunnable);
                return true;
        }
        return super.onTouchEvent(event);
    }

    private boolean handleExpandedTap(float x, float y) {
        Context ctx = getContext();
        if (ctx == null) {
            return false;
        }
        if (mRectPeek0.contains(x, y) || mRectPeek1.contains(x, y)) {
            int idx = mRectPeek0.contains(x, y) ? 0 : 1;
            List<NotificationListener.NotifPeek> peeks = NotificationListener.sRecentPeeks;
            if (peeks != null && idx < peeks.size()) {
                NotificationListener.NotifPeek p = peeks.get(idx);
                playSoundEffect(SoundEffectConstants.CLICK);
                try {
                    if (p.intent != null) {
                        p.intent.send();
                        collapse();
                        return true;
                    }
                    Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(p.pkg);
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(launch);
                        collapse();
                        return true;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        if (mRectBatteryJump.contains(x, y)) {
            playSoundEffect(SoundEffectConstants.CLICK);
            try {
                ctx.startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) {
                try {
                    ctx.startActivity(new Intent(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception ignored) {
                }
            }
            collapse();
            return true;
        }
        if (mRectTrackJump.contains(x, y) && !TextUtils.isEmpty(mActiveMediaPkg)) {
            playSoundEffect(SoundEffectConstants.CLICK);
            try {
                Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(mActiveMediaPkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(launch);
                    collapse();
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        if (mRectHeader.contains(x, y) && !mNotifAccessGranted) {
            playSoundEffect(SoundEffectConstants.CLICK);
            try {
                ctx.startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) {
            }
            return true;
        }
        if (mRectTune.contains(x, y)) {
            playSoundEffect(SoundEffectConstants.CLICK);
            DynamicIslandCustomizerDialog.show(ctx, this::updateDimensionsFromSettings);
            collapse();
            return true;
        }
        if (mRectPrev.contains(x, y) || mRectPlayPause.contains(x, y) || mRectNext.contains(x, y)) {
            playSoundEffect(SoundEffectConstants.CLICK);
            mLastMediaActionTime = System.currentTimeMillis();
            int key = mRectPrev.contains(x, y) ? KeyEvent.KEYCODE_MEDIA_PREVIOUS
                    : (mRectNext.contains(x, y) ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            sendMediaKey(key);
            postDelayed(() -> {
                refreshDynamicState();
                checkAndStartWaveAnimation();
                invalidate();
            }, 350);
            return true;
        }
        if (mRectTorch.contains(x, y)) {
            playSoundEffect(SoundEffectConstants.CLICK);
            toggleTorch();
            return true;
        }
        if (mRectRinger.contains(x, y)) {
            playSoundEffect(SoundEffectConstants.CLICK);
            toggleRingerMode();
            return true;
        }
        if (mRectDnd.contains(x, y)) {
            playSoundEffect(SoundEffectConstants.CLICK);
            toggleDndMode();
            return true;
        }
        if (mRectLock.contains(x, y)) {
            playSoundEffect(SoundEffectConstants.CLICK);
            collapse();
            AeSleepService.lockScreen(ctx);
            return true;
        }
        if (mRectSettings.contains(x, y)) {
            playSoundEffect(SoundEffectConstants.CLICK);
            try {
                ctx.startActivity(new Intent(Intent.ACTION_APPLICATION_PREFERENCES)
                        .setPackage(ctx.getPackageName())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) {
            }
            collapse();
            return true;
        }
        return false;
    }

    public void expand() {
        dismissTicker();
        refreshDynamicState();
        ensureTimeAndDateCache();
        animateTo(STATE_EXPANDED, 1f, 320, true);
    }

    public void collapse() {
        animateTo(STATE_COMPACT, 0f, 260, false);
    }

    private void animateTo(int state, float target, long duration, boolean overshoot) {
        if (mExpandAnimator != null && mExpandAnimator.isRunning()) {
            mExpandAnimator.cancel();
        }
        mCurrentState = state;
        mExpandAnimator = ValueAnimator.ofFloat(mExpandProgress, target);
        mExpandAnimator.setDuration(duration);
        mExpandAnimator.setInterpolator(overshoot ? new OvershootInterpolator(1.1f) : new DecelerateInterpolator());
        mExpandAnimator.addUpdateListener(anim -> {
            mExpandProgress = (float) anim.getAnimatedValue();
            requestLayout();
            invalidate();
        });
        mExpandAnimator.start();
    }

    private android.graphics.drawable.Drawable getCachedAppIcon(String pkg) {
        if (TextUtils.isEmpty(pkg) || getContext() == null) {
            return null;
        }
        if (mPeekIconCache.containsKey(pkg)) {
            return mPeekIconCache.get(pkg);
        }
        try {
            android.graphics.drawable.Drawable d = getContext().getPackageManager().getApplicationIcon(pkg);
            mPeekIconCache.put(pkg, d);
            return d;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private float dp(float value) {
        return value * mDensity;
    }

    private float sp(float value) {
        return value * mScaledDensity;
    }
}
