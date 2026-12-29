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
package com.android.launcher3.allapps.search;

import android.content.Context;
import android.graphics.Rect;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import android.text.Editable;
import android.text.Selection;
import android.text.SpannableStringBuilder;
import android.text.TextWatcher;
import android.text.method.TextKeyListener;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import com.aelauncher.app.AeSettings;
import com.android.launcher3.DeviceProfile;
import com.android.launcher3.ExtendedEditText;
import com.android.launcher3.Launcher;
import com.android.launcher3.R;
import com.android.launcher3.Utilities;
import com.android.launcher3.allapps.AllAppsGridAdapter;
import com.android.launcher3.allapps.AllAppsRecyclerView;
import com.android.launcher3.allapps.AlphabeticalAppsList;
import com.android.launcher3.allapps.SearchUiManager;
import com.android.launcher3.discovery.AppDiscoveryItem;
import com.android.launcher3.discovery.AppDiscoveryUpdateState;
import com.android.launcher3.util.ComponentKey;
import java.util.ArrayList;

/**
 * Layout to contain the All-apps search UI.
 */
public class AppsSearchContainerLayout extends FrameLayout
        implements SearchUiManager, AllAppsSearchBarController.Callbacks {

    private final Launcher mLauncher;
    private final int mMinHeight;
    private final int mSearchBoxHeight;
    private final AllAppsSearchBarController mSearchBarController;
    private final SpannableStringBuilder mSearchQueryBuilder;

    private ExtendedEditText mSearchInput;
    private View mSearchPill;
    private ImageView mSearchIcon;
    private ImageView mClearButton;
    private View mQuickPanel;
    private android.widget.TextView mMathResultView;
    private android.widget.LinearLayout mContactsRow;
    private String mCurrentQuery = "";
    private AlphabeticalAppsList mApps;
    private AllAppsRecyclerView mAppsRecyclerView;
    private AllAppsGridAdapter mAdapter;
    private View mDivider;
    private HeaderElevationController mElevationController;

    private SpringAnimation mSpring;

    public AppsSearchContainerLayout(Context context) {
        this(context, null);
    }

    public AppsSearchContainerLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AppsSearchContainerLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        mLauncher = Launcher.getLauncher(context);
        mMinHeight = getResources().getDimensionPixelSize(R.dimen.all_apps_search_bar_height);
        mSearchBoxHeight = getResources()
                .getDimensionPixelSize(R.dimen.all_apps_search_bar_field_height);
        mSearchBarController = new AllAppsSearchBarController();

        mSearchQueryBuilder = new SpannableStringBuilder();
        Selection.setSelection(mSearchQueryBuilder, 0);

        // Note: This spring does nothing.
        mSpring = new SpringAnimation(new FloatValueHolder()).setSpring(new SpringForce(0));
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mSearchInput = findViewById(R.id.search_box_input);
        mSearchPill = findViewById(R.id.search_pill);
        mSearchIcon = findViewById(R.id.search_icon);
        mClearButton = findViewById(R.id.search_clear_btn);
        mQuickPanel = findViewById(R.id.ae_quick_search_panel);
        mMathResultView = findViewById(R.id.ae_quick_math_result);
        mContactsRow = findViewById(R.id.ae_quick_contacts_row);
        mDivider = findViewById(R.id.search_divider);
        mElevationController = new HeaderElevationController(mDivider);

        View chipWeb = findViewById(R.id.ae_chip_web);
        if (chipWeb != null) {
            chipWeb.setOnClickListener(v ->
                    com.aelauncher.app.AeQuickSearchHelper.openWebSearch(getContext(), mCurrentQuery));
        }
        View chipPlay = findViewById(R.id.ae_chip_play);
        if (chipPlay != null) {
            chipPlay.setOnClickListener(v ->
                    com.aelauncher.app.AeQuickSearchHelper.openPlayStoreSearch(getContext(), mCurrentQuery));
        }
        View chipYt = findViewById(R.id.ae_chip_youtube);
        if (chipYt != null) {
            chipYt.setOnClickListener(v ->
                    com.aelauncher.app.AeQuickSearchHelper.openYouTubeSearch(getContext(), mCurrentQuery));
        }

        boolean dark = AeSettings.isDarkMode(getContext());
        if (mSearchPill != null) {
            mSearchPill.setBackgroundResource(
                    dark ? R.drawable.ae_search_pill_dark : R.drawable.ae_search_pill_light);
        }
        if (mSearchIcon != null) {
            mSearchIcon.setColorFilter(dark ? 0xFF4FC3F7 : 0xFF1A73E8);
        }
        if (mClearButton != null) {
            mClearButton.setColorFilter(dark ? 0xCCFFFFFF : 0xCC5F6368);
            mClearButton.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    mSearchInput.setText("");
                }
            });
        }
        mSearchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String q = s != null ? s.toString().trim() : "";
                mCurrentQuery = q;
                if (mClearButton != null) {
                    mClearButton.setVisibility(q.length() > 0 ? View.VISIBLE : View.GONE);
                }
                updateQuickSearchPanel(q);
            }
        });
    }

    private void updateQuickSearchPanel(String query) {
        if (mQuickPanel == null) {
            return;
        }
        if (query.isEmpty()) {
            mQuickPanel.setVisibility(View.GONE);
            if (mMathResultView != null) mMathResultView.setVisibility(View.GONE);
            if (mContactsRow != null) mContactsRow.removeAllViews();
            requestLayout();
            return;
        }
        mQuickPanel.setVisibility(View.VISIBLE);
        if (mMathResultView != null) {
            String math = com.aelauncher.app.AeQuickSearchHelper.evaluateMathOrUnit(query);
            if (math != null) {
                mMathResultView.setText(math);
                mMathResultView.setVisibility(View.VISIBLE);
            } else {
                mMathResultView.setVisibility(View.GONE);
            }
        }
        if (mContactsRow != null) {
            mContactsRow.removeAllViews();
            java.util.List<com.aelauncher.app.AeQuickSearchHelper.ContactResult> contacts =
                    com.aelauncher.app.AeQuickSearchHelper.queryContacts(getContext(), query, 3);
            float d = getResources().getDisplayMetrics().density;
            for (final com.aelauncher.app.AeQuickSearchHelper.ContactResult c : contacts) {
                android.widget.TextView chip = new android.widget.TextView(getContext());
                chip.setText("👤 " + c.name);
                chip.setTextSize(12.5f);
                chip.setSingleLine(true);
                chip.setBackgroundResource(R.drawable.bg_search_chip);
                chip.setTextColor(AeSettings.isDarkMode(getContext()) ? 0xFFFFFFFF : 0xFF202124);
                chip.setPadding(Math.round(12 * d), 0, Math.round(12 * d), 0);
                chip.setGravity(android.view.Gravity.CENTER_VERTICAL);
                android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, Math.round(34 * d));
                lp.setMarginEnd(Math.round(8 * d));
                chip.setOnClickListener(v ->
                        com.aelauncher.app.AeQuickSearchHelper.openContact(getContext(), c));
                mContactsRow.addView(chip, lp);
            }
        }
        requestLayout();
    }

    private int getEffectiveTopInset() {
        int insetTop = mLauncher.getDragLayer().getInsets().top;
        Context ctx = getContext();
        if (AeSettings.isIslandEnabled(ctx)) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int islandBottom = (int) Utilities.pxFromDp(
                    AeSettings.getIslandMarginTop(ctx) + AeSettings.getIslandHeight(ctx) + 10, dm);
            return Math.max(insetTop, islandBottom);
        }
        return insetTop;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (!mLauncher.getDeviceProfile().isVerticalBarLayout()) {
            int extra = 0;
            if (mQuickPanel != null && mQuickPanel.getVisibility() == View.VISIBLE) {
                float d = getResources().getDisplayMetrics().density;
                extra = Math.round(44 * d);
                if (mMathResultView != null && mMathResultView.getVisibility() == View.VISIBLE) {
                    extra += Math.round(42 * d);
                }
            }
            getLayoutParams().height = getEffectiveTopInset() + mMinHeight + extra;
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }


    @Override
    public void initialize(
            AlphabeticalAppsList appsList, AllAppsRecyclerView recyclerView) {
        mApps = appsList;
        mAppsRecyclerView = recyclerView;
        mAppsRecyclerView.addOnScrollListener(mElevationController);
        mAdapter = (AllAppsGridAdapter) mAppsRecyclerView.getAdapter();
        mSearchBarController.initialize(
                new DefaultAppSearchAlgorithm(appsList.getApps()), mSearchInput, mLauncher, this);
    }

    @Override
    public @NonNull SpringAnimation getSpringForFling() {
        return mSpring;
    }

    @Override
    public void refreshSearchResult() {
        mSearchBarController.refreshSearchResult();
    }

    @Override
    public void reset() {
        mElevationController.reset();
        mSearchBarController.reset();
    }

    @Override
    public void preDispatchKeyEvent(KeyEvent event) {
        // Determine if the key event was actual text, if so, focus the search bar and then dispatch
        // the key normally so that it can process this key event
        if (!mSearchBarController.isSearchFieldFocused() &&
                event.getAction() == KeyEvent.ACTION_DOWN) {
            final int unicodeChar = event.getUnicodeChar();
            final boolean isKeyNotWhitespace = unicodeChar > 0 &&
                    !Character.isWhitespace(unicodeChar) && !Character.isSpaceChar(unicodeChar);
            if (isKeyNotWhitespace) {
                boolean gotKey = TextKeyListener.getInstance().onKeyDown(this, mSearchQueryBuilder,
                        event.getKeyCode(), event);
                if (gotKey && mSearchQueryBuilder.length() > 0) {
                    mSearchBarController.focusSearchField();
                }
            }
        }
    }

    @Override
    public void onSearchResult(String query, ArrayList<ComponentKey> apps) {
        if (apps != null) {
            mAdapter.setLastSearchQuery(query);
            mApps.setOrderedFilter(apps);
            notifyResultChanged();
        }
    }

    @Override
    public void clearSearchResult() {
        if (mApps.setOrderedFilter(null)) {
            notifyResultChanged();
        }

        // Clear the search query
        mSearchQueryBuilder.clear();
        mSearchQueryBuilder.clearSpans();
        Selection.setSelection(mSearchQueryBuilder, 0);
    }

    @Override
    public void onAppDiscoverySearchUpdate(
            @Nullable AppDiscoveryItem app, @NonNull AppDiscoveryUpdateState state) {
        if (!mLauncher.isDestroyed()) {
            mApps.onAppDiscoverySearchUpdate(app, state);
            notifyResultChanged();
        }
    }

    private void notifyResultChanged() {
        mElevationController.reset();
        mAppsRecyclerView.onSearchResultsChanged();
    }

    @Override
    public void addOnScrollRangeChangeListener(final OnScrollRangeChangeListener listener) {
        mLauncher.getHotseat().addOnLayoutChangeListener(new OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                    int oldLeft, int oldTop, int oldRight, int oldBottom) {
                DeviceProfile dp = mLauncher.getDeviceProfile();
                if (!dp.isVerticalBarLayout()) {
                    Rect insets = mLauncher.getDragLayer().getInsets();
                    int hotseatBottom = bottom - dp.hotseatBarBottomPaddingPx - insets.bottom;
                    int searchTopMargin = getEffectiveTopInset() + (mMinHeight - mSearchBoxHeight)
                            + ((MarginLayoutParams) getLayoutParams()).bottomMargin;
                    listener.onScrollRangeChanged(hotseatBottom - searchTopMargin);
                } else {
                    listener.onScrollRangeChanged(bottom);
                }
            }
        });
    }
}
