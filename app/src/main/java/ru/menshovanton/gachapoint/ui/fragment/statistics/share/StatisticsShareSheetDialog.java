package ru.menshovanton.gachapoint.ui.fragment.statistics.share;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.transition.ChangeBounds;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.ListPopupWindow;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.List;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.ui.common.NoFilterArrayAdapter;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.BannerFilter;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.EconomyStatisticsData;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.PullsStatisticsData;

public class StatisticsShareSheetDialog extends BottomSheetDialogFragment {

    public interface PullsDataCallback {
        void onDataReady(PullsStatisticsData data);
    }

    public interface ShareActionListener {
        void onRequestPullsData(BannerFilter filter, PullsDataCallback callback);
        void onShareBitmap(Bitmap bitmap, GameType gameType);
        void onSaveBitmap(Bitmap bitmap, GameType gameType);
    }

    private ShareActionListener listener;
    private GameType gameType = GameType.GENSHIN;
    private ShareCardConfig.ShareCardMode currentMode = ShareCardConfig.ShareCardMode.PULLS;
    private BannerFilter currentBannerFilter = BannerFilter.all();
    private boolean showCurrency = true;
    private PullsStatisticsData currentPullsData;
    private EconomyStatisticsData economyData;

    private ViewGroup rootContainer;
    private FrameLayout flPreviewContainer;
    private ImageView ivPreviewA;
    private ImageView ivPreviewB;
    private ProgressBar pbPreview;
    private MaterialButtonToggleGroup toggleMode;
    private MaterialButton btnModePulls;
    private MaterialButton btnModeEconomy;
    private MaterialCardView mcvPullsOptions;
    private View rowBanner;
    private TextView tvBannerValue;
    private ImageView ivBannerChevron;
    private View divOptions;
    private View rowCurrency;
    private MaterialSwitch cbCurrency;
    private MaterialButton btnSave;
    private MaterialButton btnSend;

    private ListPopupWindow bannerListPopup;
    private Bitmap currentBitmap;
    private boolean showingA = true;
    private boolean hasDisplayedFirstPreview = false;
    private int renderGeneration = 0;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable resetSaveButtonRunnable = this::resetSaveButtonState;

    public static StatisticsShareSheetDialog newInstance() {
        return new StatisticsShareSheetDialog();
    }

    public void setInitialData(
            GameType gameType,
            ShareCardConfig.ShareCardMode initialMode,
            BannerFilter initialFilter,
            PullsStatisticsData pullsData,
            EconomyStatisticsData economyData,
            ShareActionListener listener
    ) {
        this.gameType = gameType != null ? gameType : GameType.GENSHIN;
        this.currentPullsData = pullsData;
        this.economyData = economyData;
        this.currentBannerFilter = initialFilter != null ? initialFilter : BannerFilter.all();
        boolean hasPulls = pullsData != null && pullsData.getTotalPulls() > 0;
        this.currentMode = hasPulls
                ? (initialMode != null ? initialMode : ShareCardConfig.ShareCardMode.PULLS)
                : ShareCardConfig.ShareCardMode.ECONOMY;
        this.listener = listener;
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() instanceof BottomSheetDialog) {
            BottomSheetDialog dialog = (BottomSheetDialog) getDialog();
            View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(sheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.dialog_share_sheet, container, false);

        rootContainer = view.findViewById(R.id.ll_share_sheet_root);
        ImageButton btnClose = view.findViewById(R.id.btn_share_close);
        flPreviewContainer = view.findViewById(R.id.fl_preview_container);
        ivPreviewA = view.findViewById(R.id.iv_preview_a);
        ivPreviewB = view.findViewById(R.id.iv_preview_b);
        pbPreview = view.findViewById(R.id.pb_share_preview);
        toggleMode = view.findViewById(R.id.toggle_share_mode);
        btnModePulls = view.findViewById(R.id.btn_share_mode_pulls);
        btnModeEconomy = view.findViewById(R.id.btn_share_mode_economy);
        mcvPullsOptions = view.findViewById(R.id.mcv_share_pulls_options);
        rowBanner = view.findViewById(R.id.row_share_banner);
        tvBannerValue = view.findViewById(R.id.tv_share_banner_value);
        ivBannerChevron = view.findViewById(R.id.iv_share_banner_chevron);
        divOptions = view.findViewById(R.id.div_share_options);
        rowCurrency = view.findViewById(R.id.row_share_currency);
        cbCurrency = view.findViewById(R.id.cb_share_currency);
        btnSave = view.findViewById(R.id.btn_share_save);
        btnSend = view.findViewById(R.id.btn_share_send);

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dismiss());
        }

        boolean hasPulls = currentPullsData != null && currentPullsData.getTotalPulls() > 0;
        btnModePulls.setEnabled(hasPulls);
        btnModeEconomy.setEnabled(economyData != null);

        toggleMode.check(currentMode == ShareCardConfig.ShareCardMode.ECONOMY ? R.id.btn_share_mode_economy : R.id.btn_share_mode_pulls);
        setupBannerSelector();
        updateModeOptionsVisibility(false);

        toggleMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            currentMode = (checkedId == R.id.btn_share_mode_economy)
                    ? ShareCardConfig.ShareCardMode.ECONOMY
                    : ShareCardConfig.ShareCardMode.PULLS;
            updateModeOptionsVisibility(true);
            triggerRender();
        });

        cbCurrency.setChecked(showCurrency);
        if (rowCurrency != null) {
            rowCurrency.setOnClickListener(v -> {
                showCurrency = !showCurrency;
                cbCurrency.setChecked(showCurrency);
                triggerRender();
            });
        }

        btnSave.setOnClickListener(v -> {
            if (currentBitmap != null && listener != null) {
                listener.onSaveBitmap(currentBitmap, gameType);
                showSaveFeedback();
            }
        });

        btnSend.setOnClickListener(v -> {
            if (currentBitmap != null && listener != null) {
                listener.onShareBitmap(currentBitmap, gameType);
                dismiss();
            }
        });

        triggerRender();
        return view;
    }

    private void setupBannerSelector() {
        List<BannerFilter> filters = currentPullsData != null ? currentPullsData.getAvailableFilters() : null;
        boolean showBannerRow = filters != null && filters.size() > 1;
        rowBanner.setVisibility(showBannerRow ? View.VISIBLE : View.GONE);
        divOptions.setVisibility(showBannerRow ? View.VISIBLE : View.GONE);
        if (!showBannerRow) return;

        updateBannerLabel();

        bannerListPopup = new ListPopupWindow(requireContext());
        bannerListPopup.setAnchorView(rowBanner);
        bannerListPopup.setModal(true);
        bannerListPopup.setVerticalOffset(Math.round(4f * getResources().getDisplayMetrics().density));
        bannerListPopup.setBackgroundDrawable(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dropdown_popup));

        List<String> labels = new ArrayList<>(filters.size());
        for (BannerFilter f : filters) {
            labels.add(getFilterLabel(f));
        }

        NoFilterArrayAdapter<String> adapter = new NoFilterArrayAdapter<>(requireContext(), R.layout.item_dropdown_option, labels);
        adapter.setSelectedItem(getFilterLabel(currentBannerFilter));
        bannerListPopup.setAdapter(adapter);

        bannerListPopup.setOnDismissListener(() -> {
            if (ivBannerChevron != null) {
                ivBannerChevron.animate().rotation(0f).setDuration(200L).start();
            }
        });

        rowBanner.setOnClickListener(v -> {
            if (bannerListPopup == null) return;
            int marginPx = Math.round(12f * getResources().getDisplayMetrics().density);
            int cardWidth = mcvPullsOptions != null && mcvPullsOptions.getWidth() > marginPx
                    ? mcvPullsOptions.getWidth() - marginPx
                    : Math.round(240f * getResources().getDisplayMetrics().density);
            bannerListPopup.setWidth(cardWidth);
            if (ivBannerChevron != null) {
                ivBannerChevron.animate().rotation(180f).setDuration(200L).start();
            }
            bannerListPopup.show();
        });

        bannerListPopup.setOnItemClickListener((parent, itemView, position, id) -> {
            if (position >= 0 && position < filters.size()) {
                BannerFilter nextFilter = filters.get(position);
                if (!nextFilter.equals(currentBannerFilter)) {
                    currentBannerFilter = nextFilter;
                    updateBannerLabel();
                    adapter.setSelectedItem(getFilterLabel(nextFilter));
                    if (listener != null) {
                        setRenderingState(true);
                        int token = ++renderGeneration;
                        listener.onRequestPullsData(nextFilter, data -> {
                            if (token != renderGeneration || !isAdded()) return;
                            currentPullsData = data;
                            renderBitmapForToken(token);
                        });
                    }
                }
            }
            bannerListPopup.dismiss();
        });
    }

    private String getFilterLabel(BannerFilter filter) {
        if (filter == null || filter.isAll()) {
            return getString(R.string.stat_share_all_banners);
        }
        return gameType.getBannerLabel(requireContext(), filter.getDbKey());
    }

    private void updateBannerLabel() {
        if (tvBannerValue == null) return;
        tvBannerValue.setText(getFilterLabel(currentBannerFilter));
    }

    private void showSaveFeedback() {
        if (btnSave == null || getContext() == null) return;
        mainHandler.removeCallbacks(resetSaveButtonRunnable);
        btnSave.animate().cancel();
        btnSave.setScaleX(0.96f);
        btnSave.setScaleY(0.96f);
        btnSave.setText(R.string.stat_share_btn_saved);
        btnSave.setIconResource(R.drawable.icon_check);
        int checkedColor = ContextCompat.getColor(requireContext(), R.color.checked);
        btnSave.setTextColor(checkedColor);
        btnSave.setIconTint(ColorStateList.valueOf(checkedColor));
        btnSave.setStrokeColor(ColorStateList.valueOf(checkedColor));
        btnSave.animate().scaleX(1f).scaleY(1f).setDuration(160L).start();
        mainHandler.postDelayed(resetSaveButtonRunnable, 1500L);
    }

    private void resetSaveButtonState() {
        if (!isAdded() || btnSave == null || getContext() == null) return;
        btnSave.setText(R.string.stat_share_btn_save);
        btnSave.setIconResource(R.drawable.icon_download);
        int secondaryColor = ContextCompat.getColor(requireContext(), R.color.text_secondary);
        int strokeColor = ContextCompat.getColor(requireContext(), R.color.card_stroke);
        btnSave.setTextColor(secondaryColor);
        btnSave.setIconTint(ColorStateList.valueOf(secondaryColor));
        btnSave.setStrokeColor(ColorStateList.valueOf(strokeColor));
    }

    private void updateModeOptionsVisibility(boolean animate) {
        if (mcvPullsOptions == null) return;
        if (animate) {
            View bottomSheet = getDialog() != null
                    ? getDialog().findViewById(com.google.android.material.R.id.design_bottom_sheet)
                    : null;
            ViewGroup transitionRoot = (bottomSheet != null && bottomSheet.getParent() instanceof ViewGroup)
                    ? (ViewGroup) bottomSheet.getParent()
                    : rootContainer;
            if (transitionRoot != null) {
                ChangeBounds changeBounds = new ChangeBounds();
                if (flPreviewContainer != null) {
                    changeBounds.excludeTarget(flPreviewContainer, true);
                    changeBounds.excludeChildren(flPreviewContainer, true);
                }
                TransitionSet transitionSet = new TransitionSet()
                        .setOrdering(TransitionSet.ORDERING_TOGETHER)
                        .addTransition(changeBounds)
                        .addTransition(new Fade())
                        .setDuration(240L)
                        .setInterpolator(new FastOutSlowInInterpolator());
                TransitionManager.beginDelayedTransition(transitionRoot, transitionSet);
            }
        }
        boolean isPulls = currentMode == ShareCardConfig.ShareCardMode.PULLS;
        mcvPullsOptions.setVisibility(isPulls ? View.VISIBLE : View.GONE);
    }

    private void triggerRender() {
        int token = ++renderGeneration;
        setRenderingState(true);
        renderBitmapForToken(token);
    }

    private void renderBitmapForToken(int token) {
        if (!isAdded() || getContext() == null) return;
        ShareCardConfig config = new ShareCardConfig(currentMode, currentBannerFilter, showCurrency);
        StatsReportGenerator.renderBitmapAsync(
                requireContext(),
                currentPullsData,
                economyData,
                config,
                new StatsReportGenerator.BitmapCallback() {
                    @Override
                    public void onSuccess(Bitmap bitmap) {
                        if (token != renderGeneration || !isAdded() || ivPreviewA == null || ivPreviewB == null) return;
                        currentBitmap = bitmap;
                        RoundedBitmapDrawable rounded = RoundedBitmapDrawableFactory.create(getResources(), bitmap);
                        rounded.setCornerRadius(bitmap.getWidth() * 0.032f);
                        rounded.setAntiAlias(true);

                        ivPreviewA.animate().cancel();
                        ivPreviewB.animate().cancel();

                        if (!hasDisplayedFirstPreview) {
                            hasDisplayedFirstPreview = true;
                            showingA = true;
                            ivPreviewB.setVisibility(View.INVISIBLE);
                            ivPreviewB.setImageDrawable(null);
                            ivPreviewA.setAlpha(0f);
                            ivPreviewA.setVisibility(View.VISIBLE);
                            ivPreviewA.setImageDrawable(rounded);
                            ivPreviewA.animate()
                                    .alpha(1f)
                                    .setDuration(180L)
                                    .setInterpolator(new DecelerateInterpolator())
                                    .start();
                        } else {
                            ImageView incoming = showingA ? ivPreviewB : ivPreviewA;
                            ImageView outgoing = showingA ? ivPreviewA : ivPreviewB;
                            incoming.setImageDrawable(null);
                            showingA = !showingA;

                            incoming.setAlpha(0f);
                            incoming.setVisibility(View.VISIBLE);
                            incoming.setImageDrawable(rounded);
                            incoming.bringToFront();

                            incoming.animate()
                                    .alpha(1f)
                                    .setDuration(180L)
                                    .setInterpolator(new DecelerateInterpolator())
                                    .start();

                            outgoing.animate()
                                    .alpha(0f)
                                    .setDuration(180L)
                                    .setInterpolator(new DecelerateInterpolator())
                                    .withEndAction(() -> {
                                        if (!isAdded()) return;
                                        outgoing.setVisibility(View.INVISIBLE);
                                        outgoing.setImageDrawable(null);
                                    })
                                    .start();
                        }
                        setRenderingState(false);
                    }

                    @Override
                    public void onError(Exception e) {
                        if (token != renderGeneration || !isAdded()) return;
                        setRenderingState(false);
                    }
                }
        );
    }

    private void setRenderingState(boolean rendering) {
        if (pbPreview != null) {
            pbPreview.setVisibility((rendering && !hasDisplayedFirstPreview) ? View.VISIBLE : View.GONE);
        }
        if (btnSave != null) {
            btnSave.setEnabled(!rendering && currentBitmap != null);
        }
        if (btnSend != null) {
            btnSend.setEnabled(!rendering && currentBitmap != null);
        }
    }

    @Override
    public void onDestroyView() {
        renderGeneration++;
        mainHandler.removeCallbacks(resetSaveButtonRunnable);
        if (bannerListPopup != null) {
            bannerListPopup.dismiss();
            bannerListPopup = null;
        }
        if (ivPreviewA != null) {
            ivPreviewA.animate().cancel();
            ivPreviewA.setImageDrawable(null);
            ivPreviewA = null;
        }
        if (ivPreviewB != null) {
            ivPreviewB.animate().cancel();
            ivPreviewB.setImageDrawable(null);
            ivPreviewB = null;
        }
        if (ivBannerChevron != null) {
            ivBannerChevron.animate().cancel();
            ivBannerChevron = null;
        }
        if (btnSave != null) {
            btnSave.animate().cancel();
        }
        currentBitmap = null;
        hasDisplayedFirstPreview = false;
        showingA = true;
        rootContainer = null;
        flPreviewContainer = null;
        pbPreview = null;
        toggleMode = null;
        btnModePulls = null;
        btnModeEconomy = null;
        mcvPullsOptions = null;
        rowBanner = null;
        tvBannerValue = null;
        divOptions = null;
        rowCurrency = null;
        cbCurrency = null;
        btnSave = null;
        btnSend = null;
        super.onDestroyView();
    }
}
