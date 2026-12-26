package ru.menshovanton.gachapoint.ui.fragment.statistics;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.db.entities.SubscriptionEntity;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.ui.animation.CarouselAnimator;
import ru.menshovanton.gachapoint.ui.animation.NumberCountAnimator;
import ru.menshovanton.gachapoint.ui.common.AvatarImageLoader;
import ru.menshovanton.gachapoint.ui.common.UiMessageHelper;
import ru.menshovanton.gachapoint.ui.fragment.statistics.adapter.RecentFiveStarAdapter;
import ru.menshovanton.gachapoint.ui.fragment.statistics.adapter.SubscriptionHistoryAdapter;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.BannerFilter;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.CharacterRecords;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.EconomyStatisticsData;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.FiveStarDropItem;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.LuckAssessment;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.PityBucket;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.PullsStatisticsData;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.StatisticsScreenState;
import ru.menshovanton.gachapoint.ui.fragment.statistics.share.ShareCardConfig;
import ru.menshovanton.gachapoint.ui.fragment.statistics.share.StatisticsShareSheetDialog;
import ru.menshovanton.gachapoint.ui.fragment.statistics.views.BannerStackedBarView;
import ru.menshovanton.gachapoint.ui.fragment.statistics.views.LuckMeterView;
import ru.menshovanton.gachapoint.ui.fragment.statistics.views.MonthlyPullsChartView;
import ru.menshovanton.gachapoint.ui.fragment.statistics.views.PityHistogramView;
import ru.menshovanton.gachapoint.ui.fragment.statistics.views.SavingsSourceBarView;
import ru.menshovanton.gachapoint.ui.main.GamesConfigBottomSheetDialog;
import ru.menshovanton.gachapoint.ui.main.MainActivityView;
import ru.menshovanton.gachapoint.ui.main.PillsAdapter;

public class StatisticsView extends Fragment {

    private static final int RECENT_PREVIEW_LIMIT = 5;
    private static final int HISTORY_PREVIEW_LIMIT = 2;

    private StatisticsViewModel viewModel;
    private NestedScrollView svStatistics;
    private RecyclerView rvGameTypes;
    private PillsAdapter pillsAdapter;
    private ImageButton btnShare;

    private LinearLayout llStatisticsLoading;
    private FrameLayout flContentHost;
    private android.view.ViewStub stubStatisticsEmpty;
    private LinearLayout llStatisticsEmpty;
    private TextView tvEmptyStatsTitle;
    private TextView tvEmptyStatsDesc;
    private MaterialButton btnEmptyStatsGoJournal;
    private LinearLayout llStatisticsMain;

    private MaterialButtonToggleGroup toggleStatSections;
    private LinearLayout llTabPulls;
    private android.view.ViewStub stubTabEconomy;
    private LinearLayout llTabEconomy;

    private HorizontalScrollView hsvBannerFilters;
    private ChipGroup cgBannerFilters;
    private android.view.ViewStub stubPullsEmpty;
    private LinearLayout llPullsEmpty;
    private MaterialButton btnPullsEmptyGoJournal;
    private LinearLayout llPullsContent;

    private TextView tvTotalPullsCount;
    private ImageView ivHeroCurrencyIcon;
    private TextView tvTotalCurrencySpent;
    private TextView tvAvgPityLabel;
    private TextView tvAvgPityValue;
    private TextView tvPityRangeValue;
    private TextView tvWinrateLabel;
    private TextView tvWinratePercent;
    private TextView tvWinrateCounts;
    private TextView tvHeroExtraLabel;
    private TextView tvHeroExtraValue;
    private TextView tvHeroExtraSub;
    private TextView tvPillFiveStar;
    private TextView tvPillFourStar;

    private MaterialCardView mcvLuckAssessment;
    private MaterialCardView cardLuckTierBadge;
    private TextView tvLuckTierBadge;
    private TextView tvLuckNotEnough;
    private LinearLayout llLuckPity;
    private TextView tvLuckPityDesc;
    private LuckMeterView luckMeterPity;
    private LinearLayout llLuckWinrate;
    private TextView tvLuckWinrateDesc;
    private LuckMeterView luckMeterWinrate;

    private MaterialCardView mcvPityHistogram;
    private TextView tvHistogramTitle;
    private TextView tvSoftPityHint;
    private PityHistogramView pityHistogramView;

    private LinearLayout llRecordsSection;
    private LinearLayout rowRecords1;
    private LinearLayout rowRecords2;
    private MaterialCardView mcvRecordLuckiest;
    private ImageView ivRecLuckiest;
    private TextView tvRecLuckiestLetter;
    private TextView tvRecLuckiestName;
    private TextView tvRecLuckiestBadge;
    private MaterialCardView mcvRecordUnluckiest;
    private ImageView ivRecUnluckiest;
    private TextView tvRecUnluckiestLetter;
    private TextView tvRecUnluckiestName;
    private TextView tvRecUnluckiestBadge;
    private MaterialCardView mcvRecordFreq5;
    private ImageView ivRecFreq5;
    private TextView tvRecFreq5Letter;
    private TextView tvRecFreq5Title;
    private TextView tvRecFreq5Name;
    private TextView tvRecFreq5Badge;
    private TextView tvRecFreq5BadgeEnd;
    private MaterialCardView mcvRecordFreq4;
    private ImageView ivRecFreq4;
    private TextView tvRecFreq4Letter;
    private TextView tvRecFreq4Title;
    private TextView tvRecFreq4Name;
    private TextView tvRecFreq4Badge;
    private TextView tvRecFreq4BadgeEnd;
    private MaterialCardView mcvBestStreak;
    private TextView tvBestStreakText;

    private MaterialCardView mcvRecentDrops;
    private TextView tvRecentDropsTitle;
    private RecyclerView rvRecentDrops;
    private MaterialButton btnRecentToggle;
    private RecentFiveStarAdapter recentAdapter;
    private boolean isRecentExpanded = false;
    private List<FiveStarDropItem> fullRecentList = new ArrayList<>();

    private MaterialCardView mcvMonthlyChart;
    private TextView tvMonthlyLegendLabel;
    private MonthlyPullsChartView monthlyPullsChart;

    private MaterialCardView mcvBannerDistribution;
    private BannerStackedBarView bannerStackedBar;

    private ImageView ivEconomyCurrencyIcon;
    private TextView tvTotalTrackedWealth;
    private TextView tvWealthSpentSplit;
    private TextView tvWealthSavedSplit;
    private GameType lastRenderedGame = null;
    private int transitionToken = 0;
    private int tabTransitionToken = 0;

    private TextView tvSavingsProgressSummary;
    private SavingsSourceBarView savingsSourceBar;
    private TextView tvSourceManualVal;
    private TextView tvSourceSubsVal;
    private TextView tvSourceDailiesVal;

    private TextView tvSubsPurchasedCount;
    private TextView tvSubsDaysSub;
    private TextView tvSubsAttendanceRate;
    private TextView tvHistoryEmpty;
    private RecyclerView rvSubsHistory;
    private MaterialButton btnHistoryToggle;
    private SubscriptionHistoryAdapter historyAdapter;
    private boolean isHistoryExpanded = false;
    private List<SubscriptionEntity> fullHistoryList = new ArrayList<>();
    private EconomyStatisticsData pendingEconomyData;
    private boolean pendingEconomyAnimate = false;

    private Bitmap pendingSaveBitmap;
    private GameType pendingSaveGameType;

    private final ActivityResultLauncher<String> requestStoragePermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    if (viewModel != null && getContext() != null && pendingSaveBitmap != null) {
                        viewModel.saveBitmapToGallery(requireContext(), pendingSaveBitmap, pendingSaveGameType);
                    }
                    pendingSaveBitmap = null;
                    pendingSaveGameType = null;
                } else {
                    pendingSaveBitmap = null;
                    pendingSaveGameType = null;
                    UiMessageHelper.showWithAction(
                            this,
                            R.string.stat_share_permission_denied,
                            R.string.nav_settings,
                            v -> openAppSettings()
                    );
                }
            });

    public StatisticsView() {}

    public static StatisticsView newInstance() {
        return new StatisticsView();
    }

    private void checkAndSaveBitmapToGallery(Bitmap bitmap, GameType gameType) {
        if (bitmap == null) return;
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                pendingSaveBitmap = bitmap;
                pendingSaveGameType = gameType;
                requestStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
                return;
            }
        }
        if (viewModel != null) {
            viewModel.saveBitmapToGallery(requireContext(), bitmap, gameType);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_statistics, container, false);
        bindViews(view);
        setupListeners();
        setupLists();
        setupPills(view);
        return view;
    }

    private void bindViews(View view) {
        svStatistics = view.findViewById(R.id.sv_statistics);
        ImageButton btnBack = view.findViewById(R.id.btn_back);
        btnShare = view.findViewById(R.id.btn_share);

        llStatisticsLoading = view.findViewById(R.id.ll_statistics_loading);
        flContentHost = view.findViewById(R.id.fl_statistics_content_host);
        stubStatisticsEmpty = view.findViewById(R.id.stub_statistics_empty);
        llStatisticsMain = view.findViewById(R.id.ll_statistics_main);

        toggleStatSections = view.findViewById(R.id.toggle_stat_sections);
        llTabPulls = view.findViewById(R.id.ll_tab_pulls);
        stubTabEconomy = view.findViewById(R.id.stub_tab_economy);

        hsvBannerFilters = view.findViewById(R.id.hsv_banner_filters);
        cgBannerFilters = view.findViewById(R.id.cg_banner_filters);
        stubPullsEmpty = view.findViewById(R.id.stub_pulls_empty);
        llPullsContent = view.findViewById(R.id.ll_pulls_content);

        tvTotalPullsCount = view.findViewById(R.id.tv_total_pulls_count);
        ivHeroCurrencyIcon = view.findViewById(R.id.iv_hero_currency_icon);
        tvTotalCurrencySpent = view.findViewById(R.id.tv_total_currency_spent);
        tvAvgPityLabel = view.findViewById(R.id.tv_avg_pity_label);
        tvAvgPityValue = view.findViewById(R.id.tv_avg_pity_value);
        tvPityRangeValue = view.findViewById(R.id.tv_pity_range_value);
        tvWinrateLabel = view.findViewById(R.id.tv_winrate_label);
        tvWinratePercent = view.findViewById(R.id.tv_winrate_percent);
        tvWinrateCounts = view.findViewById(R.id.tv_winrate_counts);
        tvHeroExtraLabel = view.findViewById(R.id.tv_hero_extra_label);
        tvHeroExtraValue = view.findViewById(R.id.tv_hero_extra_value);
        tvHeroExtraSub = view.findViewById(R.id.tv_hero_extra_sub);
        tvPillFiveStar = view.findViewById(R.id.tv_pill_five_star);
        tvPillFourStar = view.findViewById(R.id.tv_pill_four_star);

        mcvLuckAssessment = view.findViewById(R.id.mcv_luck_assessment);
        cardLuckTierBadge = view.findViewById(R.id.card_luck_tier_badge);
        tvLuckTierBadge = view.findViewById(R.id.tv_luck_tier_badge);
        tvLuckNotEnough = view.findViewById(R.id.tv_luck_not_enough);
        llLuckPity = view.findViewById(R.id.ll_luck_pity);
        tvLuckPityDesc = view.findViewById(R.id.tv_luck_pity_desc);
        luckMeterPity = view.findViewById(R.id.luck_meter_pity);
        llLuckWinrate = view.findViewById(R.id.ll_luck_winrate);
        tvLuckWinrateDesc = view.findViewById(R.id.tv_luck_winrate_desc);
        luckMeterWinrate = view.findViewById(R.id.luck_meter_winrate);

        mcvPityHistogram = view.findViewById(R.id.mcv_pity_histogram);
        tvHistogramTitle = view.findViewById(R.id.tv_histogram_title);
        tvSoftPityHint = view.findViewById(R.id.tv_soft_pity_hint);
        pityHistogramView = view.findViewById(R.id.pity_histogram_view);

        llRecordsSection = view.findViewById(R.id.ll_records_section);
        rowRecords1 = view.findViewById(R.id.row_records_1);
        rowRecords2 = view.findViewById(R.id.row_records_2);
        mcvRecordLuckiest = view.findViewById(R.id.mcv_record_luckiest);
        ivRecLuckiest = view.findViewById(R.id.iv_rec_luckiest);
        tvRecLuckiestLetter = view.findViewById(R.id.tv_rec_luckiest_letter);
        tvRecLuckiestName = view.findViewById(R.id.tv_rec_luckiest_name);
        tvRecLuckiestBadge = view.findViewById(R.id.tv_rec_luckiest_badge);
        mcvRecordUnluckiest = view.findViewById(R.id.mcv_record_unluckiest);
        ivRecUnluckiest = view.findViewById(R.id.iv_rec_unluckiest);
        tvRecUnluckiestLetter = view.findViewById(R.id.tv_rec_unluckiest_letter);
        tvRecUnluckiestName = view.findViewById(R.id.tv_rec_unluckiest_name);
        tvRecUnluckiestBadge = view.findViewById(R.id.tv_rec_unluckiest_badge);
        mcvRecordFreq5 = view.findViewById(R.id.mcv_record_freq_5);
        ivRecFreq5 = view.findViewById(R.id.iv_rec_freq5);
        tvRecFreq5Letter = view.findViewById(R.id.tv_rec_freq5_letter);
        tvRecFreq5Title = view.findViewById(R.id.tv_rec_freq5_title);
        tvRecFreq5Name = view.findViewById(R.id.tv_rec_freq5_name);
        tvRecFreq5Badge = view.findViewById(R.id.tv_rec_freq5_badge);
        tvRecFreq5BadgeEnd = view.findViewById(R.id.tv_rec_freq5_badge_end);
        mcvRecordFreq4 = view.findViewById(R.id.mcv_record_freq_4);
        ivRecFreq4 = view.findViewById(R.id.iv_rec_freq4);
        tvRecFreq4Letter = view.findViewById(R.id.tv_rec_freq4_letter);
        tvRecFreq4Title = view.findViewById(R.id.tv_rec_freq4_title);
        tvRecFreq4Name = view.findViewById(R.id.tv_rec_freq4_name);
        tvRecFreq4Badge = view.findViewById(R.id.tv_rec_freq4_badge);
        tvRecFreq4BadgeEnd = view.findViewById(R.id.tv_rec_freq4_badge_end);
        mcvBestStreak = view.findViewById(R.id.mcv_best_streak);
        tvBestStreakText = view.findViewById(R.id.tv_best_streak_text);

        mcvRecentDrops = view.findViewById(R.id.mcv_recent_drops);
        tvRecentDropsTitle = view.findViewById(R.id.tv_recent_drops_title);
        rvRecentDrops = view.findViewById(R.id.rv_recent_drops);
        btnRecentToggle = view.findViewById(R.id.btn_recent_toggle);

        mcvMonthlyChart = view.findViewById(R.id.mcv_monthly_chart);
        tvMonthlyLegendLabel = view.findViewById(R.id.tv_monthly_legend_label);
        monthlyPullsChart = view.findViewById(R.id.monthly_pulls_chart);

        mcvBannerDistribution = view.findViewById(R.id.mcv_banner_distribution);
        bannerStackedBar = view.findViewById(R.id.banner_stacked_bar);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> NavHostFragment.findNavController(this).navigateUp());
        }
    }

    private void navigateToJournalTab() {
        BottomNavigationView bnv = requireActivity().findViewById(R.id.bnv_main);
        if (bnv != null) {
            bnv.setSelectedItemId(R.id.nav_journal);
        }
    }

    private void ensureStatisticsEmptyInflated() {
        if (llStatisticsEmpty != null || stubStatisticsEmpty == null || stubStatisticsEmpty.getParent() == null) {
            return;
        }
        View inflated = stubStatisticsEmpty.inflate();
        llStatisticsEmpty = (LinearLayout) inflated;
        tvEmptyStatsTitle = inflated.findViewById(R.id.tv_empty_stats_title);
        tvEmptyStatsDesc = inflated.findViewById(R.id.tv_empty_stats_desc);
        btnEmptyStatsGoJournal = inflated.findViewById(R.id.btn_empty_stats_go_journal);
        if (btnEmptyStatsGoJournal != null) {
            btnEmptyStatsGoJournal.setOnClickListener(v -> navigateToJournalTab());
        }
    }

    private void ensurePullsEmptyInflated() {
        if (llPullsEmpty != null || stubPullsEmpty == null || stubPullsEmpty.getParent() == null) {
            return;
        }
        View inflated = stubPullsEmpty.inflate();
        llPullsEmpty = (LinearLayout) inflated;
        btnPullsEmptyGoJournal = inflated.findViewById(R.id.btn_pulls_empty_go_journal);
        if (btnPullsEmptyGoJournal != null) {
            btnPullsEmptyGoJournal.setOnClickListener(v -> navigateToJournalTab());
        }
    }

    private void ensureEconomyTabInflated() {
        if (llTabEconomy != null || stubTabEconomy == null || stubTabEconomy.getParent() == null) {
            return;
        }
        View inflated = stubTabEconomy.inflate();
        llTabEconomy = (LinearLayout) inflated;
        ivEconomyCurrencyIcon = inflated.findViewById(R.id.iv_economy_currency_icon);
        tvTotalTrackedWealth = inflated.findViewById(R.id.tv_total_tracked_wealth);
        tvWealthSpentSplit = inflated.findViewById(R.id.tv_wealth_spent_split);
        tvWealthSavedSplit = inflated.findViewById(R.id.tv_wealth_saved_split);

        tvSavingsProgressSummary = inflated.findViewById(R.id.tv_savings_progress_summary);
        savingsSourceBar = inflated.findViewById(R.id.savings_source_bar);
        tvSourceManualVal = inflated.findViewById(R.id.tv_source_manual_val);
        tvSourceSubsVal = inflated.findViewById(R.id.tv_source_subs_val);
        tvSourceDailiesVal = inflated.findViewById(R.id.tv_source_dailies_val);

        tvSubsPurchasedCount = inflated.findViewById(R.id.tv_subs_purchased_count);
        tvSubsDaysSub = inflated.findViewById(R.id.tv_subs_days_sub);
        tvSubsAttendanceRate = inflated.findViewById(R.id.tv_subs_attendance_rate);
        tvHistoryEmpty = inflated.findViewById(R.id.tv_history_empty);
        rvSubsHistory = inflated.findViewById(R.id.rv_subs_history);
        btnHistoryToggle = inflated.findViewById(R.id.btn_history_toggle);

        if (rvSubsHistory != null) {
            if (historyAdapter == null) {
                historyAdapter = new SubscriptionHistoryAdapter();
            }
            rvSubsHistory.setLayoutManager(new LinearLayoutManager(requireContext()) {
                @Override
                public boolean canScrollVertically() {
                    return false;
                }
            });
            rvSubsHistory.setAdapter(historyAdapter);
        }
        if (btnHistoryToggle != null) {
            btnHistoryToggle.setOnClickListener(v -> {
                isHistoryExpanded = !isHistoryExpanded;
                updateHistoryListDisplay();
            });
        }
        if (pendingEconomyData != null) {
            bindEconomyStatistics(pendingEconomyData, pendingEconomyAnimate);
        }
    }

    private void setupListeners() {

        if (btnShare != null) {
            btnShare.setOnClickListener(v -> {
                if (viewModel == null) return;
                StatisticsScreenState state = viewModel.getScreenStateLiveData().getValue();
                if (state == null || state.getUiState() != StatisticsScreenState.UiState.CONTENT) return;

                ShareCardConfig.ShareCardMode initialMode = (toggleStatSections != null && toggleStatSections.getCheckedButtonId() == R.id.btn_tab_economy)
                        ? ShareCardConfig.ShareCardMode.ECONOMY
                        : ShareCardConfig.ShareCardMode.PULLS;

                StatisticsShareSheetDialog sheet = StatisticsShareSheetDialog.newInstance();
                sheet.setInitialData(
                        state.getGameType(),
                        initialMode,
                        state.getSelectedBannerFilter(),
                        state.getPullsData(),
                        state.getEconomyData(),
                        new StatisticsShareSheetDialog.ShareActionListener() {
                            @Override
                            public void onRequestPullsData(BannerFilter filter, StatisticsShareSheetDialog.PullsDataCallback callback) {
                                if (viewModel != null) {
                                    viewModel.calculatePullsForShare(filter, callback);
                                }
                            }

                            @Override
                            public void onShareBitmap(Bitmap bitmap, GameType gameType) {
                                if (viewModel != null && getContext() != null) {
                                    viewModel.shareBitmap(requireContext(), bitmap, gameType);
                                }
                            }

                            @Override
                            public void onSaveBitmap(Bitmap bitmap, GameType gameType) {
                                checkAndSaveBitmapToGallery(bitmap, gameType);
                            }
                        }
                );
                sheet.show(getChildFragmentManager(), "StatisticsShareSheetDialog");
            });
        }

        if (toggleStatSections != null) {
            toggleStatSections.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
                if (!isChecked) return;
                if (checkedId == R.id.btn_tab_economy) {
                    ensureEconomyTabInflated();
                }
                View outgoing = (checkedId == R.id.btn_tab_pulls) ? llTabEconomy : llTabPulls;
                View incoming = (checkedId == R.id.btn_tab_pulls) ? llTabPulls : llTabEconomy;
                if (outgoing == null || incoming == null || incoming.getVisibility() == View.VISIBLE) {
                    return;
                }
                int token = ++tabTransitionToken;
                outgoing.animate().cancel();
                incoming.animate().cancel();
                outgoing.animate()
                        .alpha(0f)
                        .setDuration(100L)
                        .setInterpolator(new AccelerateInterpolator())
                        .withEndAction(() -> {
                            if (token != tabTransitionToken || !isAdded()) return;
                            outgoing.setVisibility(View.GONE);
                            outgoing.setAlpha(1f);
                            incoming.setAlpha(0f);
                            incoming.setVisibility(View.VISIBLE);
                            if (incoming == llTabEconomy && rvSubsHistory != null) {
                                rvSubsHistory.post(() -> {
                                    if (rvSubsHistory != null) rvSubsHistory.requestLayout();
                                });
                            }
                            incoming.animate()
                                    .alpha(1f)
                                    .setDuration(200L)
                                    .setInterpolator(new DecelerateInterpolator())
                                    .start();
                        })
                        .start();
            });
        }

        if (btnRecentToggle != null) {
            btnRecentToggle.setOnClickListener(v -> {
                isRecentExpanded = !isRecentExpanded;
                updateRecentDropsDisplay();
            });
        }
    }

    private void setupLists() {
        recentAdapter = new RecentFiveStarAdapter();
        rvRecentDrops.setLayoutManager(new LinearLayoutManager(requireContext()) {
            @Override
            public boolean canScrollVertically() {
                return false;
            }
        });
        rvRecentDrops.setAdapter(recentAdapter);
    }

    private void setupPills(View view) {
        rvGameTypes = view.findViewById(R.id.rv_game_types);
        rvGameTypes.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));

        MainActivityView mainActivityView = (getActivity() instanceof MainActivityView) ? (MainActivityView) getActivity() : null;
        List<GameType> enabledGames = mainActivityView != null ? mainActivityView.getEnabledGames() : Collections.singletonList(GameType.GENSHIN);
        GameType currentType = mainActivityView != null ? mainActivityView.getSubType() : null;
        if (currentType == null || !enabledGames.contains(currentType)) {
            currentType = !enabledGames.isEmpty() ? enabledGames.get(0) : GameType.GENSHIN;
            if (mainActivityView != null) {
                mainActivityView.setSubType(currentType);
            }
        }

        pillsAdapter = new PillsAdapter(
                enabledGames,
                currentType,
                (selectedGame, position) -> {
                    if (viewModel != null && selectedGame != viewModel.getCurrentGameType()) {
                        isHistoryExpanded = false;
                        isRecentExpanded = false;
                        if (mainActivityView != null) mainActivityView.setSubType(selectedGame);
                        viewModel.setGameType(selectedGame);
                        CarouselAnimator.alignPositionToStart(rvGameTypes, position, true);
                    }
                },
                () -> GamesConfigBottomSheetDialog.show(requireContext(), () -> {
                    if (mainActivityView != null) mainActivityView.refreshGamesConfig();
                })
        );

        CarouselAnimator.setupItemAnimator(rvGameTypes);
        if (rvGameTypes.getItemAnimator() instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) rvGameTypes.getItemAnimator()).setSupportsChangeAnimations(false);
        }
        rvGameTypes.setAdapter(pillsAdapter);
        updatePillsVisibility();
    }

    private void updatePillsVisibility() {
        if (rvGameTypes == null) return;
        MainActivityView mainActivityView = (getActivity() instanceof MainActivityView) ? (MainActivityView) getActivity() : null;
        if (mainActivityView == null) return;
        List<GameType> enabled = mainActivityView.getEnabledGames();
        ViewGroup root = (getView() instanceof ViewGroup) ? (ViewGroup) getView() : null;
        boolean isMultiGame = enabled.size() > 1;

        CarouselAnimator.setCarouselVisibility(rvGameTypes, root, isMultiGame);

        if (!isMultiGame) {
            GameType monoGame = !enabled.isEmpty() ? enabled.get(0) : GameType.GENSHIN;
            if (mainActivityView.getSubType() != monoGame) {
                mainActivityView.setSubType(monoGame);
            }
            if (viewModel != null && viewModel.getCurrentGameType() != monoGame) {
                isHistoryExpanded = false;
                isRecentExpanded = false;
                viewModel.setGameType(monoGame);
            }
        }
        if (pillsAdapter != null) {
            pillsAdapter.updateData(enabled, mainActivityView.getSubType());
            if (isMultiGame) {
                CarouselAnimator.alignSelectedGame(rvGameTypes, pillsAdapter, mainActivityView.getSubType(), false);
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updatePillsVisibility();
        long currentRevision = ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(requireContext()).getStatisticsRevision();
        if (viewModel != null && lastLoadedRevision != -1L && currentRevision != lastLoadedRevision) {
            lastLoadedRevision = currentRevision;
            viewModel.loadStatistics(viewModel.getCurrentGameType());
        }
    }

    private long lastLoadedRevision = -1L;

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(StatisticsViewModel.class);

        MainActivityView mainActivityView = (getActivity() instanceof MainActivityView) ? (MainActivityView) getActivity() : null;
        List<GameType> enabledGames = mainActivityView != null ? mainActivityView.getEnabledGames() : Collections.singletonList(GameType.GENSHIN);
        GameType initialGame = mainActivityView != null ? mainActivityView.getSubType() : null;
        if (initialGame == null || !enabledGames.contains(initialGame)) {
            initialGame = !enabledGames.isEmpty() ? enabledGames.get(0) : GameType.GENSHIN;
            if (mainActivityView != null) {
                mainActivityView.setSubType(initialGame);
            }
        }

        boolean isInitialLoad = (lastLoadedRevision == -1L);
        viewModel.initAndLoad(initialGame);
        if (isInitialLoad) {
            lastLoadedRevision = ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(requireContext()).getStatisticsRevision();
        }
        observeViewModel();
    }

    private void observeViewModel() {
        MainActivityView mainActivityView = (getActivity() instanceof MainActivityView) ? (MainActivityView) getActivity() : null;
        if (mainActivityView != null) {
            mainActivityView.getMainActivityViewModel().getEnabledGamesLiveData().observe(getViewLifecycleOwner(), games ->
                    updatePillsVisibility());
            mainActivityView.getMainActivityViewModel().getSubTypeLiveData().observe(getViewLifecycleOwner(), game -> {
                if (pillsAdapter != null) {
                    pillsAdapter.setSelectedGame(game);
                    CarouselAnimator.alignSelectedGame(rvGameTypes, pillsAdapter, game, rvGameTypes != null && rvGameTypes.isLaidOut());
                }
                if (viewModel != null && game != null && viewModel.getCurrentGameType() != game) {
                    isHistoryExpanded = false;
                    isRecentExpanded = false;
                    viewModel.setGameType(game);
                }
            });
        }

        viewModel.getScreenStateLiveData().observe(getViewLifecycleOwner(), this::onScreenStateChanged);

        ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(requireContext())
                .getStatisticsRevisionLiveData()
                .observe(getViewLifecycleOwner(), rev -> {
                    if (rev != null && rev != lastLoadedRevision) {
                        lastLoadedRevision = rev;
                        if (viewModel != null) {
                            viewModel.loadStatistics(viewModel.getCurrentGameType());
                        }
                    }
                });

        viewModel.getShareIntentEvent().observe(getViewLifecycleOwner(), shareIntent -> {
            if (shareIntent != null) {
                startActivity(shareIntent);
            }
        });

        viewModel.getSaveToGallerySuccessEvent().observe(getViewLifecycleOwner(), unused ->
                UiMessageHelper.show(this, R.string.stat_report_saved_success));

        viewModel.getErrorEvent().observe(getViewLifecycleOwner(), error -> {
            if (error != null) {
                UiMessageHelper.show(this, error);
            }
        });
    }

    private void onScreenStateChanged(StatisticsScreenState state) {
        if (state == null || viewModel == null) return;
        if (state.getGameType() != viewModel.getCurrentGameType()) return;

        if (state.getUiState() == StatisticsScreenState.UiState.LOADING) {
            if (lastRenderedGame == null && flContentHost.getVisibility() != View.VISIBLE) {
                llStatisticsLoading.setVisibility(View.VISIBLE);
                btnShare.setVisibility(View.GONE);
            }
            return;
        }

        boolean isNewGameRender = (lastRenderedGame == null || state.getGameType() != lastRenderedGame);
        bindScreenState(state, !isNewGameRender);
        lastRenderedGame = state.getGameType();
        llStatisticsLoading.setVisibility(View.GONE);

        if (flContentHost.getVisibility() != View.VISIBLE) {
            flContentHost.animate().cancel();
            flContentHost.setAlpha(0f);
            flContentHost.setVisibility(View.VISIBLE);
            flContentHost.animate()
                    .alpha(1f)
                    .setDuration(220L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void bindScreenState(StatisticsScreenState state, boolean animateNumbers) {
        if (state.getUiState() == StatisticsScreenState.UiState.EMPTY) {
            ensureStatisticsEmptyInflated();
            if (llStatisticsEmpty != null) llStatisticsEmpty.setVisibility(View.VISIBLE);
            llStatisticsMain.setVisibility(View.GONE);
            btnShare.setVisibility(View.GONE);
            GameType gt = state.getGameType();
            if (tvEmptyStatsTitle != null) tvEmptyStatsTitle.setText(gt.getEmptyStatsTitleResId());
            if (tvEmptyStatsDesc != null) tvEmptyStatsDesc.setText(gt.getEmptyStatsDescResId());
            return;
        }

        if (llStatisticsEmpty != null) llStatisticsEmpty.setVisibility(View.GONE);
        llStatisticsMain.setVisibility(View.VISIBLE);

        PullsStatisticsData pulls = state.getPullsData();
        btnShare.setVisibility(View.VISIBLE);

        if (pulls != null) {
            bindPullsStatistics(pulls, animateNumbers);
        }
        pendingEconomyData = state.getEconomyData();
        pendingEconomyAnimate = animateNumbers;
        if (llTabEconomy != null && pendingEconomyData != null) {
            bindEconomyStatistics(pendingEconomyData, animateNumbers);
        }
    }

    private void bindPullsStatistics(PullsStatisticsData data, boolean animateNumbers) {
        if (data == null) return;
        GameType gameType = data.getGameType();
        String legendaryRank = RareType.LEGENDARY.getDisplayRank(gameType, requireContext());
        String epicRank = RareType.EPIC.getDisplayRank(gameType, requireContext());

        renderBannerFilters(data.getAvailableFilters(), data.getBannerFilter(), gameType);

        if (data.getTotalPulls() <= 0) {
            ensurePullsEmptyInflated();
            if (llPullsEmpty != null) llPullsEmpty.setVisibility(View.VISIBLE);
            llPullsContent.setVisibility(View.GONE);
            return;
        }
        if (llPullsEmpty != null) llPullsEmpty.setVisibility(View.GONE);
        llPullsContent.setVisibility(View.VISIBLE);

        if (animateNumbers) {
            NumberCountAnimator.animate(tvTotalPullsCount, data.getTotalPulls(),
                    val -> String.format(Locale.getDefault(), "%,d", val).replace(',', ' '));
        } else {
            NumberCountAnimator.setImmediate(tvTotalPullsCount, data.getTotalPulls(),
                    val -> String.format(Locale.getDefault(), "%,d", val).replace(',', ' '));
        }
        ivHeroCurrencyIcon.setImageResource(gameType.getCurrencyIconResId());
        if (animateNumbers) {
            NumberCountAnimator.animate(tvTotalCurrencySpent, (int) Math.min(Integer.MAX_VALUE, data.getCurrencySpent()),
                    val -> String.format(Locale.getDefault(), "%,d", val).replace(',', ' '));
        } else {
            NumberCountAnimator.setImmediate(tvTotalCurrencySpent, (int) Math.min(Integer.MAX_VALUE, data.getCurrencySpent()),
                    val -> String.format(Locale.getDefault(), "%,d", val).replace(',', ' '));
        }

        tvAvgPityLabel.setText(getString(R.string.stat_avg_pity_rank_label, legendaryRank));
        if (data.getFiveStarCount() > 0) {
            if (animateNumbers) {
                NumberCountAnimator.animate(tvAvgPityValue, Math.round(data.getAvgFiveStarPity() * 10f),
                        val -> String.format(Locale.getDefault(), "%.1f", val / 10f));
            } else {
                NumberCountAnimator.setImmediate(tvAvgPityValue, Math.round(data.getAvgFiveStarPity() * 10f),
                        val -> String.format(Locale.getDefault(), "%.1f", val / 10f));
            }
            tvAvgPityValue.setTextColor(ContextCompat.getColor(requireContext(), R.color.text));
            tvPityRangeValue.setText(getString(R.string.stat_pity_min_max, data.getMinPity(), data.getMaxPity()));
        } else {
            tvAvgPityValue.setText("—");
            tvAvgPityValue.setTextColor(ContextCompat.getColor(requireContext(), R.color.text));
            tvPityRangeValue.setText("—");
        }

        BannerInfo selectedBannerInfo = data.getBannerFilter().isAll()
                ? null
                : gameType.getBannerInfo(data.getBannerFilter().getDbKey());
        boolean bannerSupports5050 = data.getBannerFilter().isAll()
                ? gameType.hasAnyFiftyFifty()
                : (selectedBannerInfo != null && selectedBannerInfo.hasFiftyFifty());

        if (bannerSupports5050) {
            tvWinrateLabel.setText(R.string.stat_winrate_5050_label);
            if (data.hasFiftyFiftyData()) {
                if (animateNumbers) {
                    NumberCountAnimator.animate(tvWinratePercent, Math.round(data.getWinRate5050() * 10f),
                            val -> String.format(Locale.getDefault(), "%.1f%%", val / 10f));
                } else {
                    NumberCountAnimator.setImmediate(tvWinratePercent, Math.round(data.getWinRate5050() * 10f),
                            val -> String.format(Locale.getDefault(), "%.1f%%", val / 10f));
                }
                tvWinratePercent.setTextColor(ContextCompat.getColor(requireContext(), R.color.text));
                String wlText = String.format(Locale.getDefault(), "%dW / %dL", data.getWin5050(), data.getLoss5050());
                int streak = data.getRecords().getCurrentStreak5050();
                if (Math.abs(streak) >= 2) {
                    String streakCode = streak > 0 ? streak + "W" : Math.abs(streak) + "L";
                    tvWinrateCounts.setText(getString(R.string.stat_winrate_counts_streak, wlText, streakCode));
                } else {
                    tvWinrateCounts.setText(wlText);
                }
            } else {
                tvWinratePercent.setText("—");
                tvWinratePercent.setTextColor(ContextCompat.getColor(requireContext(), R.color.text));
                tvWinrateCounts.setText("—");
            }
            tvHeroExtraLabel.setText(getString(R.string.stat_total_rank_label, legendaryRank));
            tvHeroExtraValue.setText(String.valueOf(data.getFiveStarCount()));
            if (data.getFiveStarCount() > 0) {
                float freq5 = (float) data.getTotalPulls() / data.getFiveStarCount();
                tvHeroExtraSub.setText(String.format(Locale.getDefault(), getString(R.string.stat_rank_freq_fmt), freq5));
            } else {
                tvHeroExtraSub.setText("—");
            }
        } else {
            tvWinrateLabel.setText(getString(R.string.stat_total_rank_label, legendaryRank));
            tvWinratePercent.setText(String.valueOf(data.getFiveStarCount()));
            tvWinratePercent.setTextColor(ContextCompat.getColor(requireContext(), R.color.text));
            if (data.getFiveStarCount() > 0) {
                float freq5 = (float) data.getTotalPulls() / data.getFiveStarCount();
                tvWinrateCounts.setText(String.format(Locale.getDefault(), getString(R.string.stat_rank_freq_fmt), freq5));
            } else {
                tvWinrateCounts.setText("—");
            }
            tvHeroExtraLabel.setText(getString(R.string.stat_total_rank_label, epicRank));
            tvHeroExtraValue.setText(String.valueOf(data.getFourStarCount()));
            if (data.getFourStarCount() > 0) {
                float freq4 = (float) data.getTotalPulls() / data.getFourStarCount();
                tvHeroExtraSub.setText(String.format(Locale.getDefault(), getString(R.string.stat_rank_freq_fmt), freq4));
            } else {
                tvHeroExtraSub.setText("—");
            }
        }

        String fiveLine = String.format(Locale.getDefault(), "%s · %.1f%%", legendaryRank, data.getFiveStarPercent());
        SpannableString fiveSpan = new SpannableString(fiveLine);
        fiveSpan.setSpan(new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.rare_legendary)), 0, legendaryRank.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tvPillFiveStar.setText(fiveSpan);

        String fourLine = String.format(Locale.getDefault(), "%s · %d (%.1f%%)", epicRank, data.getFourStarCount(), data.getFourStarPercent());
        SpannableString fourSpan = new SpannableString(fourLine);
        fourSpan.setSpan(new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.rare_epic)), 0, epicRank.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tvPillFourStar.setText(fourSpan);

        bindLuckAssessment(data.getLuck(), data.getFiveStarCount(), legendaryRank);
        bindHistogram(data, legendaryRank);
        bindRecords(data, legendaryRank, epicRank);
        bindRecentDrops(data, legendaryRank);
        bindMonthlyChart(data, legendaryRank);
        bindBannerDistribution(data);
    }

    private void renderBannerFilters(List<BannerFilter> filters, BannerFilter selected, GameType gameType) {
        if (filters == null || filters.size() < 2) {
            hsvBannerFilters.setVisibility(View.GONE);
            return;
        }
        hsvBannerFilters.setVisibility(View.VISIBLE);
        cgBannerFilters.setOnCheckedStateChangeListener(null);
        cgBannerFilters.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (BannerFilter filter : filters) {
            Chip chip = (Chip) inflater.inflate(R.layout.item_stat_banner_chip, cgBannerFilters, false);
            chip.setId(View.generateViewId());

            if (filter.isAll()) {
                chip.setText(R.string.stat_filter_all);
            } else {
                chip.setText(gameType.getBannerLabel(requireContext(), filter.getDbKey()));
            }
            chip.setTag(filter);
            chip.setChecked(filter.equals(selected));
            cgBannerFilters.addView(chip);
        }

        cgBannerFilters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            View checkedView = group.findViewById(checkedIds.get(0));
            if (checkedView != null && checkedView.getTag() instanceof BannerFilter) {
                isRecentExpanded = false;
                viewModel.setBannerFilter((BannerFilter) checkedView.getTag());
            }
        });
    }

    private void bindLuckAssessment(LuckAssessment luck, int fiveStarCount, String legendaryRank) {
        boolean hasNoLuckData = luck == null || (luck.getPityLuckPercentile() == null && luck.getWinRateLuckPercentile() == null);
        if (fiveStarCount <= 0 && hasNoLuckData) {
            mcvLuckAssessment.setVisibility(View.GONE);
            return;
        }
        mcvLuckAssessment.setVisibility(View.VISIBLE);
        if (hasNoLuckData) {
            cardLuckTierBadge.setVisibility(View.GONE);
            tvLuckNotEnough.setVisibility(View.VISIBLE);
            tvLuckNotEnough.setText(getString(R.string.stat_luck_not_enough_data, legendaryRank));
            llLuckPity.setVisibility(View.GONE);
            llLuckWinrate.setVisibility(View.GONE);
            return;
        }

        cardLuckTierBadge.setVisibility(View.VISIBLE);
        tvLuckNotEnough.setVisibility(View.GONE);
        applyLuckTierBadge(luck.getOverallLuckTier());

        if (luck.getPityLuckPercentile() != null) {
            llLuckPity.setVisibility(View.VISIBLE);
            tvLuckPityDesc.setText(String.format(Locale.getDefault(), getString(R.string.stat_luck_luckier_than), luck.getPityLuckPercentile()));
            luckMeterPity.setPercentile(luck.getPityLuckPercentile(), true);
        } else {
            llLuckPity.setVisibility(View.GONE);
        }

        if (luck.getWinRateLuckPercentile() != null) {
            llLuckWinrate.setVisibility(View.VISIBLE);
            tvLuckWinrateDesc.setText(String.format(Locale.getDefault(), getString(R.string.stat_luck_luckier_than), luck.getWinRateLuckPercentile()));
            luckMeterWinrate.setPercentile(luck.getWinRateLuckPercentile(), true);
        } else {
            llLuckWinrate.setVisibility(View.GONE);
        }
    }

    private void applyLuckTierBadge(LuckAssessment.LuckTier tier) {
        int textRes;
        int textColor;
        int bgColor;
        switch (tier) {
            case GODLIKE:
                textRes = R.string.stat_luck_tier_godlike;
                textColor = ContextCompat.getColor(requireContext(), R.color.checked);
                bgColor = ContextCompat.getColor(requireContext(), R.color.badge_green_bg);
                break;
            case LUCKY:
                textRes = R.string.stat_luck_tier_lucky;
                textColor = ContextCompat.getColor(requireContext(), R.color.checked);
                bgColor = ContextCompat.getColor(requireContext(), R.color.badge_green_bg);
                break;
            case UNLUCKY:
                textRes = R.string.stat_luck_tier_unlucky;
                textColor = ContextCompat.getColor(requireContext(), R.color.rare_legendary);
                bgColor = ContextCompat.getColor(requireContext(), R.color.badge_gold_bg);
                break;
            case CURSED:
                textRes = R.string.stat_luck_tier_cursed;
                textColor = ContextCompat.getColor(requireContext(), R.color.missed);
                bgColor = ContextCompat.getColor(requireContext(), R.color.badge_red_bg);
                break;
            case AVERAGE:
            default:
                textRes = R.string.stat_luck_tier_average;
                textColor = ContextCompat.getColor(requireContext(), R.color.check);
                bgColor = ContextCompat.getColor(requireContext(), R.color.badge_blue_bg);
                break;
        }
        tvLuckTierBadge.setText(textRes);
        tvLuckTierBadge.setTextColor(textColor);
        cardLuckTierBadge.setCardBackgroundColor(bgColor);
    }

    private int resolveLuckTierColor(LuckAssessment.LuckTier tier) {
        if (tier == null) return ContextCompat.getColor(requireContext(), R.color.rare_legendary);
        switch (tier) {
            case GODLIKE:
            case LUCKY:
                return ContextCompat.getColor(requireContext(), R.color.checked);
            case CURSED:
                return ContextCompat.getColor(requireContext(), R.color.missed);
            default:
                return ContextCompat.getColor(requireContext(), R.color.rare_legendary);
        }
    }

    private void bindHistogram(PullsStatisticsData data, String legendaryRank) {
        if (data.getFiveStarCount() <= 0 || data.getPityBuckets().isEmpty()) {
            mcvPityHistogram.setVisibility(View.GONE);
            return;
        }
        mcvPityHistogram.setVisibility(View.VISIBLE);
        tvHistogramTitle.setText(getString(R.string.stat_pity_distribution_title, legendaryRank));

        if (!data.getBannerFilter().isAll()) {
            BannerInfo info = data.getGameType().getBannerInfo(data.getBannerFilter().getDbKey());
            if (info != null) {
                tvSoftPityHint.setVisibility(View.VISIBLE);
                tvSoftPityHint.setText(getString(R.string.stat_soft_pity_hint, info.getSoftPityStart5Star()));
            } else {
                tvSoftPityHint.setVisibility(View.GONE);
            }
        } else {
            tvSoftPityHint.setVisibility(View.GONE);
        }

        List<PityBucket> buckets = data.getPityBuckets();
        pityHistogramView.setBuckets(buckets, true);
    }

    private void bindRecords(PullsStatisticsData data, String legendaryRank, String epicRank) {
        CharacterRecords records = data.getRecords();
        if (records == null || (data.getFiveStarCount() <= 0 && data.getFourStarCount() <= 0)) {
            llRecordsSection.setVisibility(View.GONE);
            return;
        }
        llRecordsSection.setVisibility(View.VISIBLE);

        int gapPx = Math.round(5f * getResources().getDisplayMetrics().density);

        FiveStarDropItem luckiest = records.getLuckiestFiveStar();
        FiveStarDropItem unluckiest = records.getUnluckiestFiveStar();
        boolean hasDistinctUnluckiest = data.getFiveStarCount() >= 2 && unluckiest != null;

        if (luckiest != null) {
            mcvRecordLuckiest.setVisibility(View.VISIBLE);
            String name = resolveDropDisplayName(luckiest.getName(), luckiest.getCatalogItem());
            tvRecLuckiestName.setText(name);
            tvRecLuckiestBadge.setText(getResources().getQuantityString(R.plurals.stat_pulls_plural, luckiest.getPity(), luckiest.getPity()));
            ViewGroup.MarginLayoutParams lpLuck = (ViewGroup.MarginLayoutParams) mcvRecordLuckiest.getLayoutParams();
            lpLuck.setMarginEnd(hasDistinctUnluckiest ? gapPx : 0);
            mcvRecordLuckiest.setLayoutParams(lpLuck);
            AvatarImageLoader.loadAvatar(requireContext(), luckiest.getCatalogItem() != null ? luckiest.getCatalogItem().getIconUrl() : null, name, ivRecLuckiest, tvRecLuckiestLetter);
        } else {
            mcvRecordLuckiest.setVisibility(View.GONE);
        }

        if (hasDistinctUnluckiest) {
            mcvRecordUnluckiest.setVisibility(View.VISIBLE);
            String name = resolveDropDisplayName(unluckiest.getName(), unluckiest.getCatalogItem());
            tvRecUnluckiestName.setText(name);
            tvRecUnluckiestBadge.setText(getResources().getQuantityString(R.plurals.stat_pulls_plural, unluckiest.getPity(), unluckiest.getPity()));
            AvatarImageLoader.loadAvatar(requireContext(), unluckiest.getCatalogItem() != null ? unluckiest.getCatalogItem().getIconUrl() : null, name, ivRecUnluckiest, tvRecUnluckiestLetter);
        } else {
            mcvRecordUnluckiest.setVisibility(View.GONE);
        }

        boolean row1Visible = luckiest != null || hasDistinctUnluckiest;
        rowRecords1.setVisibility(row1Visible ? View.VISIBLE : View.GONE);

        CharacterRecords.FrequentItem freq5 = records.getMostFrequentFiveStar();
        CharacterRecords.FrequentItem freq4 = records.getMostFrequentFourStar();
        boolean singleFreq = (freq5 != null) ^ (freq4 != null);

        if (freq5 != null) {
            mcvRecordFreq5.setVisibility(View.VISIBLE);
            String name = resolveDropDisplayName(freq5.getName(), freq5.getCatalogItem());
            tvRecFreq5Title.setText(getString(R.string.stat_record_most_freq_5, legendaryRank));
            tvRecFreq5Name.setText(name);
            String badgeText = getString(R.string.stat_record_count_badge, freq5.getCount());
            tvRecFreq5Badge.setText(badgeText);
            tvRecFreq5BadgeEnd.setText(badgeText);
            tvRecFreq5Badge.setVisibility(singleFreq ? View.GONE : View.VISIBLE);
            tvRecFreq5BadgeEnd.setVisibility(singleFreq ? View.VISIBLE : View.GONE);
            ViewGroup.MarginLayoutParams lp5 = (ViewGroup.MarginLayoutParams) mcvRecordFreq5.getLayoutParams();
            lp5.setMarginEnd(singleFreq ? 0 : gapPx);
            mcvRecordFreq5.setLayoutParams(lp5);
            AvatarImageLoader.loadAvatar(requireContext(), freq5.getCatalogItem() != null ? freq5.getCatalogItem().getIconUrl() : null, name, ivRecFreq5, tvRecFreq5Letter);
        } else {
            mcvRecordFreq5.setVisibility(View.GONE);
        }

        if (freq4 != null) {
            mcvRecordFreq4.setVisibility(View.VISIBLE);
            String name = resolveDropDisplayName(freq4.getName(), freq4.getCatalogItem());
            tvRecFreq4Title.setText(getString(R.string.stat_record_most_freq_4, epicRank));
            tvRecFreq4Name.setText(name);
            String badgeText = getString(R.string.stat_record_count_badge, freq4.getCount());
            tvRecFreq4Badge.setText(badgeText);
            tvRecFreq4BadgeEnd.setText(badgeText);
            tvRecFreq4Badge.setVisibility(singleFreq ? View.GONE : View.VISIBLE);
            tvRecFreq4BadgeEnd.setVisibility(singleFreq ? View.VISIBLE : View.GONE);
            ViewGroup.MarginLayoutParams lp4 = (ViewGroup.MarginLayoutParams) mcvRecordFreq4.getLayoutParams();
            lp4.setMarginStart(singleFreq ? 0 : gapPx);
            mcvRecordFreq4.setLayoutParams(lp4);
            AvatarImageLoader.loadAvatar(requireContext(), freq4.getCatalogItem() != null ? freq4.getCatalogItem().getIconUrl() : null, name, ivRecFreq4, tvRecFreq4Letter);
        } else {
            mcvRecordFreq4.setVisibility(View.GONE);
        }

        boolean row2Visible = freq5 != null || freq4 != null;
        rowRecords2.setVisibility(row2Visible ? View.VISIBLE : View.GONE);

        int bestStreak = records.getBestWinStreak5050();
        if (bestStreak >= 2) {
            mcvBestStreak.setVisibility(View.VISIBLE);
            tvBestStreakText.setText(getResources().getQuantityString(R.plurals.stat_streak_wins_plural, bestStreak, bestStreak));
        } else {
            mcvBestStreak.setVisibility(View.GONE);
        }
    }

    private String resolveDropDisplayName(String fallbackName, CatalogItem item) {
        if (item != null && !item.getName(requireContext()).isEmpty()) {
            return item.getName(requireContext());
        }
        return fallbackName != null ? fallbackName : "";
    }

    private void bindRecentDrops(PullsStatisticsData data, String legendaryRank) {
        fullRecentList = data.getRecentFiveStars();
        if (fullRecentList.isEmpty()) {
            mcvRecentDrops.setVisibility(View.GONE);
            return;
        }
        mcvRecentDrops.setVisibility(View.VISIBLE);
        tvRecentDropsTitle.setText(getString(R.string.stat_recent_drops_title, legendaryRank));
        updateRecentDropsDisplay();
    }

    private void updateRecentDropsDisplay() {
        StatisticsScreenState state = viewModel != null ? viewModel.getScreenStateLiveData().getValue() : null;
        PullsStatisticsData data = state != null ? state.getPullsData() : null;
        GameType gameType = data != null ? data.getGameType() : GameType.GENSHIN;
        boolean showBanner = data == null || data.getBannerFilter().isAll();

        if (fullRecentList.size() <= RECENT_PREVIEW_LIMIT) {
            btnRecentToggle.setVisibility(View.GONE);
            recentAdapter.setData(fullRecentList, gameType, showBanner);
        } else {
            btnRecentToggle.setVisibility(View.VISIBLE);
            if (isRecentExpanded) {
                btnRecentToggle.setText(R.string.stat_recent_collapse);
                recentAdapter.setData(fullRecentList, gameType, showBanner);
            } else {
                btnRecentToggle.setText(getString(R.string.stat_recent_show_all, fullRecentList.size()));
                recentAdapter.setData(fullRecentList.subList(0, RECENT_PREVIEW_LIMIT), gameType, showBanner);
            }
        }
    }

    private void bindMonthlyChart(PullsStatisticsData data, String legendaryRank) {
        if (data.getMonthlyStats().size() < 2) {
            mcvMonthlyChart.setVisibility(View.GONE);
            return;
        }
        mcvMonthlyChart.setVisibility(View.VISIBLE);
        tvMonthlyLegendLabel.setText(getString(R.string.stat_monthly_legend_dot, legendaryRank));
        monthlyPullsChart.setMonthlyStats(data.getMonthlyStats(), data.getGameType(), true);
    }

    private void bindBannerDistribution(PullsStatisticsData data) {
        Map<String, Integer> breakdown = data.getBannerBreakdown();
        if (!data.getBannerFilter().isAll() || breakdown.size() < 2) {
            mcvBannerDistribution.setVisibility(View.GONE);
            return;
        }
        mcvBannerDistribution.setVisibility(View.VISIBLE);

        List<BannerStackedBarView.Segment> segments = new ArrayList<>();
        int totalP = data.getTotalPulls();
        for (BannerInfo banner : data.getGameType().getBanners()) {
            Integer countObj = breakdown.get(banner.getDbKey());
            if (countObj != null && countObj > 0) {
                float pct = totalP > 0 ? (countObj * 100f / totalP) : 0f;
                segments.add(new BannerStackedBarView.Segment(getString(banner.getLabelResId()), countObj, pct));
            }
        }
        bannerStackedBar.setSegments(segments, totalP, true);
    }

    private void bindEconomyStatistics(EconomyStatisticsData data, boolean animateNumbers) {
        if (data == null) return;
        GameType gameType = data.getGameType();

        ivEconomyCurrencyIcon.setImageResource(gameType.getCurrencyIconResId());
        if (animateNumbers) {
            NumberCountAnimator.animate(tvTotalTrackedWealth, (int) Math.min(Integer.MAX_VALUE, data.getTotalTrackedCurrency()),
                    val -> String.format(Locale.getDefault(), "%,d", val).replace(',', ' '));
        } else {
            NumberCountAnimator.setImmediate(tvTotalTrackedWealth, (int) Math.min(Integer.MAX_VALUE, data.getTotalTrackedCurrency()),
                    val -> String.format(Locale.getDefault(), "%,d", val).replace(',', ' '));
        }

        long savedCurrency = (long) data.getTotalProgressPulls() * gameType.getPullCost();
        long spentCurrency = Math.max(0L, data.getTotalTrackedCurrency() - savedCurrency);
        String spentFormatted = String.format(Locale.getDefault(), "%,d", spentCurrency).replace(',', ' ');
        String savedFormatted = String.format(Locale.getDefault(), "%,d", savedCurrency).replace(',', ' ');
        tvWealthSpentSplit.setText(getString(R.string.stat_wealth_spent_label, spentFormatted));
        tvWealthSavedSplit.setText(getString(R.string.stat_wealth_saved_label, savedFormatted));

        String savingsSummary = String.format(Locale.getDefault(), "%d / %d",
                data.getTotalProgressPulls(), data.getTargetPulls());
        tvSavingsProgressSummary.setText(savingsSummary);

        savingsSourceBar.setSourceData(data.getManualPulls(), data.getSubsPulls(), data.getDailiesPulls(), animateNumbers);

        if (animateNumbers) {
            NumberCountAnimator.animate(tvSourceManualVal, data.getManualPulls(),
                    val -> getResources().getQuantityString(R.plurals.stat_pulls_plural, val, val));
            NumberCountAnimator.animate(tvSourceSubsVal, data.getSubsPulls(),
                    val -> getResources().getQuantityString(R.plurals.stat_pulls_plural, val, val));
            NumberCountAnimator.animate(tvSourceDailiesVal, data.getDailiesPulls(),
                    val -> getResources().getQuantityString(R.plurals.stat_pulls_plural, val, val));
        } else {
            NumberCountAnimator.setImmediate(tvSourceManualVal, data.getManualPulls(),
                    val -> getResources().getQuantityString(R.plurals.stat_pulls_plural, val, val));
            NumberCountAnimator.setImmediate(tvSourceSubsVal, data.getSubsPulls(),
                    val -> getResources().getQuantityString(R.plurals.stat_pulls_plural, val, val));
            NumberCountAnimator.setImmediate(tvSourceDailiesVal, data.getDailiesPulls(),
                    val -> getResources().getQuantityString(R.plurals.stat_pulls_plural, val, val));
        }

        String subsStr = getResources().getQuantityString(R.plurals.stat_subs_plural, data.getTotalSubsPurchased(), data.getTotalSubsPurchased());
        String daysStr = getResources().getQuantityString(R.plurals.stat_days_plural, data.getTotalSubDays(), data.getTotalSubDays());
        tvSubsPurchasedCount.setText(subsStr);
        tvSubsDaysSub.setText(daysStr);

        if (animateNumbers) {
            NumberCountAnimator.animate(tvSubsAttendanceRate, Math.round(data.getSubAttendanceRate() * 10f),
                    val -> String.format(Locale.getDefault(), "%.1f%%", val / 10f));
        } else {
            NumberCountAnimator.setImmediate(tvSubsAttendanceRate, Math.round(data.getSubAttendanceRate() * 10f),
                    val -> String.format(Locale.getDefault(), "%.1f%%", val / 10f));
        }

        fullHistoryList = data.getSubscriptionHistory();
        updateHistoryListDisplay();
    }

    private void updateHistoryListDisplay() {
        if (fullHistoryList == null || fullHistoryList.isEmpty()) {
            tvHistoryEmpty.setVisibility(View.VISIBLE);
            rvSubsHistory.setVisibility(View.GONE);
            btnHistoryToggle.setVisibility(View.GONE);
            return;
        }

        tvHistoryEmpty.setVisibility(View.GONE);
        rvSubsHistory.setVisibility(View.VISIBLE);

        GameType curGame = (viewModel != null && viewModel.getCurrentGameType() != null)
                ? viewModel.getCurrentGameType()
                : GameType.GENSHIN;

        if (fullHistoryList.size() <= HISTORY_PREVIEW_LIMIT) {
            btnHistoryToggle.setVisibility(View.GONE);
            historyAdapter.setData(fullHistoryList, curGame);
        } else {
            btnHistoryToggle.setVisibility(View.VISIBLE);
            if (isHistoryExpanded) {
                btnHistoryToggle.setText(R.string.stat_subs_collapse);
                historyAdapter.setData(fullHistoryList, curGame);
            } else {
                btnHistoryToggle.setText(getString(R.string.stat_subs_show_all, fullHistoryList.size()));
                historyAdapter.setData(fullHistoryList.subList(0, HISTORY_PREVIEW_LIMIT), curGame);
            }
        }
        rvSubsHistory.requestLayout();
    }

    private void openAppSettings() {
        if (getContext() == null) return;
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.fromParts("package", requireContext().getPackageName(), null));
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        transitionToken++;
        tabTransitionToken++;
        lastRenderedGame = null;
        pendingSaveBitmap = null;
        pendingSaveGameType = null;
        if (flContentHost != null) {
            flContentHost.animate().cancel();
        }
        if (llTabPulls != null) {
            llTabPulls.animate().cancel();
        }
        if (llTabEconomy != null) {
            llTabEconomy.animate().cancel();
        }
        super.onDestroyView();
        svStatistics = null;
        if (rvGameTypes != null) {
            rvGameTypes.setAdapter(null);
            rvGameTypes = null;
        }
        pillsAdapter = null;
        btnShare = null;
        llStatisticsLoading = null;
        flContentHost = null;
        stubStatisticsEmpty = null;
        llStatisticsEmpty = null;
        tvEmptyStatsTitle = null;
        tvEmptyStatsDesc = null;
        btnEmptyStatsGoJournal = null;
        llStatisticsMain = null;
        toggleStatSections = null;
        llTabPulls = null;
        stubTabEconomy = null;
        llTabEconomy = null;
        hsvBannerFilters = null;
        cgBannerFilters = null;
        stubPullsEmpty = null;
        llPullsEmpty = null;
        btnPullsEmptyGoJournal = null;
        llPullsContent = null;
        pendingEconomyData = null;
        tvTotalPullsCount = null;
        ivHeroCurrencyIcon = null;
        tvTotalCurrencySpent = null;
        tvAvgPityLabel = null;
        tvAvgPityValue = null;
        tvPityRangeValue = null;
        tvWinrateLabel = null;
        tvWinratePercent = null;
        tvWinrateCounts = null;
        tvHeroExtraLabel = null;
        tvHeroExtraValue = null;
        tvHeroExtraSub = null;
        tvPillFiveStar = null;
        tvPillFourStar = null;
        mcvLuckAssessment = null;
        cardLuckTierBadge = null;
        tvLuckTierBadge = null;
        tvLuckNotEnough = null;
        llLuckPity = null;
        tvLuckPityDesc = null;
        luckMeterPity = null;
        llLuckWinrate = null;
        tvLuckWinrateDesc = null;
        luckMeterWinrate = null;
        mcvPityHistogram = null;
        tvHistogramTitle = null;
        tvSoftPityHint = null;
        pityHistogramView = null;
        llRecordsSection = null;
        rowRecords1 = null;
        rowRecords2 = null;
        mcvRecordLuckiest = null;
        ivRecLuckiest = null;
        tvRecLuckiestLetter = null;
        tvRecLuckiestName = null;
        tvRecLuckiestBadge = null;
        mcvRecordUnluckiest = null;
        ivRecUnluckiest = null;
        tvRecUnluckiestLetter = null;
        tvRecUnluckiestName = null;
        tvRecUnluckiestBadge = null;
        mcvRecordFreq5 = null;
        ivRecFreq5 = null;
        tvRecFreq5Letter = null;
        tvRecFreq5Title = null;
        tvRecFreq5Name = null;
        tvRecFreq5Badge = null;
        tvRecFreq5BadgeEnd = null;
        mcvRecordFreq4 = null;
        ivRecFreq4 = null;
        tvRecFreq4Letter = null;
        tvRecFreq4Title = null;
        tvRecFreq4Name = null;
        tvRecFreq4Badge = null;
        tvRecFreq4BadgeEnd = null;
        mcvBestStreak = null;
        tvBestStreakText = null;
        mcvRecentDrops = null;
        tvRecentDropsTitle = null;
        if (rvRecentDrops != null) {
            rvRecentDrops.setAdapter(null);
            rvRecentDrops = null;
        }
        recentAdapter = null;
        btnRecentToggle = null;
        mcvMonthlyChart = null;
        tvMonthlyLegendLabel = null;
        monthlyPullsChart = null;
        mcvBannerDistribution = null;
        bannerStackedBar = null;
        ivEconomyCurrencyIcon = null;
        tvTotalTrackedWealth = null;
        tvWealthSpentSplit = null;
        tvWealthSavedSplit = null;
        tvSavingsProgressSummary = null;
        savingsSourceBar = null;
        tvSourceManualVal = null;
        tvSourceSubsVal = null;
        tvSourceDailiesVal = null;
        tvSubsPurchasedCount = null;
        tvSubsDaysSub = null;
        tvSubsAttendanceRate = null;
        tvHistoryEmpty = null;
        if (rvSubsHistory != null) {
            rvSubsHistory.setAdapter(null);
            rvSubsHistory = null;
        }
        historyAdapter = null;
        btnHistoryToggle = null;
    }
}
