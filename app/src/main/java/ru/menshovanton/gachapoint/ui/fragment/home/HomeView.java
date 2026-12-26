package ru.menshovanton.gachapoint.ui.fragment.home;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.text.NumberFormat;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.domain.models.Statistic;
import ru.menshovanton.gachapoint.ui.animation.CarouselAnimator;
import ru.menshovanton.gachapoint.ui.animation.NumberCountAnimator;
import ru.menshovanton.gachapoint.ui.common.AvatarImageLoader;
import ru.menshovanton.gachapoint.ui.common.HapticHelper;
import ru.menshovanton.gachapoint.ui.common.WhatsNewSheetDialog;
import ru.menshovanton.gachapoint.ui.fragment.home.model.HomeWidgetItem;
import ru.menshovanton.gachapoint.ui.fragment.journal.dialog.BatchAddPullsBottomSheet;
import ru.menshovanton.gachapoint.ui.fragment.journal.JournalViewModel;
import ru.menshovanton.gachapoint.ui.main.GamesConfigBottomSheetDialog;
import ru.menshovanton.gachapoint.ui.main.MainActivityView;
import ru.menshovanton.gachapoint.ui.main.PillsAdapter;

public class HomeView extends Fragment {

    private MainActivityView mainActivityView;
    private HomeViewModel viewModel;
    private JournalViewModel journalViewModel;
    private boolean hasPendingBatchAdd = false;
    private boolean isStatisticsWidgetEnabled = false;
    private boolean isFirstLaunch = true;
    private GameType lastRenderedSavingsGame = null;

    private MaterialCardView cardAppVersion;
    private TextView tvAppVersion;
    private MaterialCardView mcvCustomizeWidgets;
    private RecyclerView rvGameTypes;
    private PillsAdapter pillsAdapter;
    private LinearLayoutManager layoutManager;

    private LinearLayout llWidgetsContainer;
    private MaterialCardView mcvQuickActions;
    private MaterialCardView mcvSavings;
    private MaterialCardView mcvStatistics;
    private MaterialCardView mcvPity;
    private MaterialCardView mcvMultiCheckin;
    private MaterialCardView mcvCurrentBanners;
    private MaterialCardView mcvPromoCodes;
    private MaterialCardView mcvDailyChecklist;
    private android.view.ViewStub stubMultiCheckin;
    private android.view.ViewStub stubCurrentBanners;
    private android.view.ViewStub stubPromoCodes;
    private android.view.ViewStub stubDailyChecklist;

    private MaterialCardView btnQuickDaily;
    private ImageView ivQuickDailyIcon;
    private TextView tvQuickDailyStatus;

    private MaterialCardView btnQuickSub;
    private ImageView ivQuickSubIcon;
    private TextView tvQuickSubTitle;
    private TextView tvQuickSubStatus;

    private TextView tvSavedCounter;
    private ImageView ivSavedPulls;
    private TextView tvSavedPercent;
    private LinearProgressIndicator pbSaveProgress;
    private ValueAnimator piggyProgressAnimator;
    private static final int PIGGY_PROGRESS_PRECISION = 1000;
    private TextView tvSavingsCurrency;
    private TextView tvSavingsForecast;

    private ImageView ivGem;
    private ImageView ivPull;
    private TextView tvReceivedGems, tvOmittedGems, tvUpcomingGems;
    private TextView tvReceivedPulls, tvOmittedPulls, tvUpcomingPulls;

    private TextView tvPityBannerName;
    private TextView tvPity5StarCounter;
    private TextView tvPityGuaranteeBadge;
    private LinearProgressIndicator pbPityProgress;
    private TextView tvPityUntil5Star;
    private ImageView btnPityQuickAdd;

    private TextView tvMultiCheckinFilter;
    private LinearLayout llMultiCheckinRows;
    private TextView tvMultiCheckinEmpty;

    private TextView tvBannersPhase;
    private LinearLayout llBannersContent;
    private LinearLayout llBannersAvatars;
    private TextView tvBannersNames;
    private TextView tvBannersTimer;
    private TextView tvBannersEmpty;

    private ImageView ivPromocodesGem;
    private TextView tvPromocodesSummary;

    private TextView tvChecklistCount;
    private LinearLayout llChecklistItems;
    private TextView tvChecklistEmpty;
    private LinearLayout llChecklistAddRow;
    private EditText etChecklistNew;
    private MaterialCardView btnChecklistAdd;

    public HomeView() {}

    public static HomeView newInstance() {
        return new HomeView();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mainActivityView = (MainActivityView) getActivity();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        mainActivityView = (MainActivityView) getActivity();
        initViews(view);
        initGameTypePills(view);

        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);
        journalViewModel = new ViewModelProvider(this).get(JournalViewModel.class);
        if (mainActivityView != null && mainActivityView.getSubType() != null) {
            viewModel.setGameType(mainActivityView.getSubType());
            journalViewModel.setGameType(mainActivityView.getSubType());
        } else {
            viewModel.loadData();
        }
        journalViewModel.setBannerType(BannerType.EVENT.getDbKey());

        observeViewModel();
        setupClickListeners();
        showWhatsNewIfNeeded(view);

        return view;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (piggyProgressAnimator != null) {
            piggyProgressAnimator.cancel();
            piggyProgressAnimator = null;
        }
        mainActivityView = null;
        cardAppVersion = null;
        tvAppVersion = null;
        mcvCustomizeWidgets = null;
        rvGameTypes = null;
        pillsAdapter = null;
        layoutManager = null;
        llWidgetsContainer = null;
        mcvQuickActions = null;
        mcvSavings = null;
        mcvStatistics = null;
        mcvPity = null;
        mcvMultiCheckin = null;
        mcvCurrentBanners = null;
        mcvPromoCodes = null;
        mcvDailyChecklist = null;
        stubMultiCheckin = null;
        stubCurrentBanners = null;
        stubPromoCodes = null;
        stubDailyChecklist = null;
        btnQuickDaily = null;
        ivQuickDailyIcon = null;
        tvQuickDailyStatus = null;
        btnQuickSub = null;
        ivQuickSubIcon = null;
        tvQuickSubTitle = null;
        tvQuickSubStatus = null;
        tvSavedCounter = null;
        ivSavedPulls = null;
        tvSavedPercent = null;
        pbSaveProgress = null;
        tvSavingsCurrency = null;
        tvSavingsForecast = null;
        ivGem = null;
        ivPull = null;
        tvReceivedGems = null;
        tvOmittedGems = null;
        tvUpcomingGems = null;
        tvReceivedPulls = null;
        tvOmittedPulls = null;
        tvUpcomingPulls = null;
        tvPityBannerName = null;
        tvPity5StarCounter = null;
        tvPityGuaranteeBadge = null;
        pbPityProgress = null;
        tvPityUntil5Star = null;
        btnPityQuickAdd = null;
        tvMultiCheckinFilter = null;
        llMultiCheckinRows = null;
        tvMultiCheckinEmpty = null;
        tvBannersPhase = null;
        llBannersContent = null;
        llBannersAvatars = null;
        tvBannersNames = null;
        tvBannersTimer = null;
        tvBannersEmpty = null;
        ivPromocodesGem = null;
        tvPromocodesSummary = null;
        tvChecklistCount = null;
        llChecklistItems = null;
        tvChecklistEmpty = null;
        llChecklistAddRow = null;
        etChecklistNew = null;
        btnChecklistAdd = null;
        lastRenderedSavingsGame = null;
    }

    private void initViews(View view) {
        cardAppVersion = view.findViewById(R.id.card_app_version);
        tvAppVersion = view.findViewById(R.id.tv_app_version);
        if (tvAppVersion != null) {
            tvAppVersion.setText(WhatsNewSheetDialog.getCurrentVersionLabel(view.getContext()));
        }
        mcvCustomizeWidgets = view.findViewById(R.id.mcv_customize_widgets);
        llWidgetsContainer = view.findViewById(R.id.ll_widgets_container);

        mcvQuickActions = view.findViewById(R.id.mcv_widget_quick_actions);
        mcvSavings = view.findViewById(R.id.mcv_widget_savings);
        mcvStatistics = view.findViewById(R.id.mcv_widget_statistics);
        mcvPity = view.findViewById(R.id.mcv_widget_pity);
        stubMultiCheckin = view.findViewById(R.id.stub_widget_multi_checkin);
        stubCurrentBanners = view.findViewById(R.id.stub_widget_current_banners);
        stubPromoCodes = view.findViewById(R.id.stub_widget_promo_codes);
        stubDailyChecklist = view.findViewById(R.id.stub_widget_daily_checklist);

        btnQuickDaily = view.findViewById(R.id.btn_quick_daily);
        ivQuickDailyIcon = view.findViewById(R.id.iv_quick_daily_icon);
        tvQuickDailyStatus = view.findViewById(R.id.tv_quick_daily_status);

        btnQuickSub = view.findViewById(R.id.btn_quick_sub);
        ivQuickSubIcon = view.findViewById(R.id.iv_quick_sub_icon);
        tvQuickSubTitle = view.findViewById(R.id.tv_quick_sub_title);
        tvQuickSubStatus = view.findViewById(R.id.tv_quick_sub_status);

        tvSavedCounter = view.findViewById(R.id.tv_saved_counter);
        ivSavedPulls = view.findViewById(R.id.iv_saved_pulls);
        tvSavedPercent = view.findViewById(R.id.tv_saved_percent);
        pbSaveProgress = view.findViewById(R.id.pb_save_progress);
        tvSavingsCurrency = view.findViewById(R.id.tv_savings_currency);
        tvSavingsForecast = view.findViewById(R.id.tv_savings_forecast);

        ivGem = view.findViewById(R.id.iv_gem);
        ivPull = view.findViewById(R.id.iv_pull);
        tvReceivedGems = view.findViewById(R.id.tv_received_gems);
        tvOmittedGems = view.findViewById(R.id.tv_omitted_gems);
        tvUpcomingGems = view.findViewById(R.id.tv_upcoming_gems);
        tvReceivedPulls = view.findViewById(R.id.tv_received_pulls);
        tvOmittedPulls = view.findViewById(R.id.tv_omitted_pulls);
        tvUpcomingPulls = view.findViewById(R.id.tv_upcoming_pulls);

        tvPityBannerName = view.findViewById(R.id.tv_pity_banner_name);
        tvPity5StarCounter = view.findViewById(R.id.tv_pity_5star_counter);
        tvPityGuaranteeBadge = view.findViewById(R.id.tv_pity_guarantee_badge);
        pbPityProgress = view.findViewById(R.id.pb_pity_progress);
        tvPityUntil5Star = view.findViewById(R.id.tv_pity_until_5star);
        btnPityQuickAdd = view.findViewById(R.id.btn_pity_quick_add);
    }

    private void ensureWidgetInflated(HomeWidgetItem.Type type) {
        switch (type) {
            case MULTI_CHECKIN:
                ensureMultiCheckinInflated();
                break;
            case CURRENT_BANNERS:
                ensureCurrentBannersInflated();
                break;
            case PROMO_CODES:
                ensurePromoCodesInflated();
                break;
            case DAILY_CHECKLIST:
                ensureDailyChecklistInflated();
                break;
            default:
                break;
        }
    }

    private void ensureMultiCheckinInflated() {
        if (mcvMultiCheckin != null || stubMultiCheckin == null || stubMultiCheckin.getParent() == null) {
            return;
        }
        View inflated = stubMultiCheckin.inflate();
        mcvMultiCheckin = (MaterialCardView) inflated;
        tvMultiCheckinFilter = inflated.findViewById(R.id.tv_multi_checkin_filter);
        llMultiCheckinRows = inflated.findViewById(R.id.ll_multi_checkin_rows);
        tvMultiCheckinEmpty = inflated.findViewById(R.id.tv_multi_checkin_empty);
        if (tvMultiCheckinFilter != null) {
            tvMultiCheckinFilter.setOnClickListener(v -> {
                triggerVibration();
                viewModel.toggleMultiCheckinFilter();
            });
        }
        renderMultiCheckin();
    }

    private void ensureCurrentBannersInflated() {
        if (mcvCurrentBanners != null || stubCurrentBanners == null || stubCurrentBanners.getParent() == null) {
            return;
        }
        View inflated = stubCurrentBanners.inflate();
        mcvCurrentBanners = (MaterialCardView) inflated;
        tvBannersPhase = inflated.findViewById(R.id.tv_banners_phase);
        llBannersContent = inflated.findViewById(R.id.ll_banners_content);
        llBannersAvatars = inflated.findViewById(R.id.ll_banners_avatars);
        tvBannersNames = inflated.findViewById(R.id.tv_banners_names);
        tvBannersTimer = inflated.findViewById(R.id.tv_banners_timer);
        tvBannersEmpty = inflated.findViewById(R.id.tv_banners_empty);
        mcvCurrentBanners.setOnClickListener(v -> {
            triggerVibration();
            navigateToBanners();
        });
        if (viewModel != null) {
            renderCurrentBanner(viewModel.getCurrentBannerLiveData().getValue());
        }
    }

    private void ensurePromoCodesInflated() {
        if (mcvPromoCodes != null || stubPromoCodes == null || stubPromoCodes.getParent() == null) {
            return;
        }
        View inflated = stubPromoCodes.inflate();
        mcvPromoCodes = (MaterialCardView) inflated;
        ivPromocodesGem = inflated.findViewById(R.id.iv_promocodes_gem);
        tvPromocodesSummary = inflated.findViewById(R.id.tv_promocodes_summary);
        mcvPromoCodes.setOnClickListener(v -> {
            triggerVibration();
            navigateToPromocodes();
        });
        if (viewModel != null) {
            renderPromoSummary(viewModel.getPromoSummaryLiveData().getValue());
        }
    }

    private void ensureDailyChecklistInflated() {
        if (mcvDailyChecklist != null || stubDailyChecklist == null || stubDailyChecklist.getParent() == null) {
            return;
        }
        View inflated = stubDailyChecklist.inflate();
        mcvDailyChecklist = (MaterialCardView) inflated;
        tvChecklistCount = inflated.findViewById(R.id.tv_checklist_count);
        llChecklistItems = inflated.findViewById(R.id.ll_checklist_items);
        tvChecklistEmpty = inflated.findViewById(R.id.tv_checklist_empty);
        llChecklistAddRow = inflated.findViewById(R.id.ll_checklist_add_row);
        etChecklistNew = inflated.findViewById(R.id.et_checklist_new);
        btnChecklistAdd = inflated.findViewById(R.id.btn_checklist_add);
        if (btnChecklistAdd != null) {
            btnChecklistAdd.setOnClickListener(v -> submitChecklistInput());
        }
        if (etChecklistNew != null) {
            etChecklistNew.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    submitChecklistInput();
                    return true;
                }
                return false;
            });
        }
        if (viewModel != null) {
            renderDailyChecklist(viewModel.getDailyChecklistLiveData().getValue());
        }
    }

    private void setupClickListeners() {
        if (mcvCustomizeWidgets != null) {
            mcvCustomizeWidgets.setOnClickListener(v -> {
                triggerVibration();
                showWidgetsBottomSheet();
            });
        }

        if (btnQuickDaily != null) {
            btnQuickDaily.setOnClickListener(v -> {
                triggerVibration();
                viewModel.markDailyToday(isDone -> {});
            });
        }

        if (btnQuickSub != null) {
            btnQuickSub.setOnClickListener(v -> {
                triggerVibration();
                Integer remaining = viewModel.getSubDaysRemainingTodayLiveData().getValue();
                if (remaining == null || remaining <= 0) {
                    navigateToTracker();
                } else {
                    viewModel.markSubToday(isClaimed -> {});
                }
            });
        }

        if (mcvSavings != null) {
            mcvSavings.setOnClickListener(v -> {
                triggerVibration();
                navigateToPiggyBank();
            });
        }

        if (mcvStatistics != null) {
            mcvStatistics.setOnClickListener(v -> {
                triggerVibration();
                navigateToTracker();
            });
        }

        if (mcvPity != null) {
            mcvPity.setOnClickListener(v -> {
                triggerVibration();
                navigateToJournal();
            });
        }

        if (btnPityQuickAdd != null) {
            btnPityQuickAdd.setOnClickListener(v -> {
                triggerVibration();
                if (getContext() == null || journalViewModel == null) return;
                GameType current = getCurrent();
                journalViewModel.setGameType(current);
                journalViewModel.setBannerType(BannerType.EVENT.getDbKey());
                hasPendingBatchAdd = true;
                BatchAddPullsBottomSheet.show(requireContext(), getParentFragmentManager(), journalViewModel, 1);
            });
        }

        if (cardAppVersion != null) {
            cardAppVersion.setOnClickListener(v -> {
                triggerVibration();
                WhatsNewSheetDialog.show(requireContext());
            });
        }
    }

    @NonNull
    private GameType getCurrent() {
        GameType current = viewModel.getGameTypeLiveData().getValue();
        if (current == null && mainActivityView != null) {
            List<GameType> enabled = mainActivityView.getEnabledGames();
            GameType subType = mainActivityView.getSubType();
            current = (subType != null && enabled.contains(subType))
                    ? subType
                    : (!enabled.isEmpty() ? enabled.get(0) : GameType.GENSHIN);
        }
        if (current == null) current = GameType.GENSHIN;
        return current;
    }

    private void submitChecklistInput() {
        if (etChecklistNew == null || viewModel == null) return;
        String text = etChecklistNew.getText() != null ? etChecklistNew.getText().toString().trim() : "";
        if (!text.isEmpty()) {
            triggerVibration();
            viewModel.addChecklistItem(text);
            etChecklistNew.setText("");
        }
    }

    private void showWhatsNewIfNeeded(@NonNull View view) {
        Context context = getContext();
        if (context == null) return;
        Preferences preferences = new Preferences(context);
        if (!preferences.isOnboardingCompleted()) return;
        long currentVersionCode = WhatsNewSheetDialog.getCurrentVersionCode(context);
        if (currentVersionCode > 0 && preferences.getLastSeenVersionCode() < currentVersionCode) {
            preferences.setLastSeenVersionCode(currentVersionCode);
            view.post(() -> {
                if (isAdded() && getContext() != null) {
                    WhatsNewSheetDialog.show(requireContext());
                }
            });
        }
    }

    private Bundle createGameArgs() {
        Bundle args = new Bundle();
        GameType current = viewModel != null ? viewModel.getGameTypeLiveData().getValue() : null;
        if (current == null && mainActivityView != null) {
            current = mainActivityView.getSubType();
        }
        if (current != null) {
            args.putInt("game_type", current.getCode());
        }
        return args;
    }

    private void navigateToPiggyBank() {
        try {
            NavHostFragment.findNavController(this).navigate(R.id.action_home_to_piggy_bank, createGameArgs());
        } catch (Exception ignored) {
        }
    }

    private void navigateToBanners() {
        try {
            NavHostFragment.findNavController(this).navigate(R.id.action_home_to_banners, createGameArgs());
        } catch (Exception ignored) {
        }
    }

    private void navigateToPromocodes() {
        try {
            NavHostFragment.findNavController(this).navigate(R.id.action_home_to_promocodes, createGameArgs());
        } catch (Exception ignored) {
        }
    }

    private void navigateToTracker() {
        if (getActivity() != null) {
            BottomNavigationView bnv = getActivity().findViewById(R.id.bnv_main);
            if (bnv != null) {
                bnv.setSelectedItemId(R.id.nav_tracker);
            }
        }
    }

    private void navigateToJournal() {
        if (getActivity() != null) {
            BottomNavigationView bnv = getActivity().findViewById(R.id.bnv_main);
            if (bnv != null) {
                bnv.setSelectedItemId(R.id.nav_journal);
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updatePillsVisibility();
        if (mainActivityView != null && mainActivityView.getSubType() != null) {
            GameType current = mainActivityView.getSubType();
            if (viewModel != null && viewModel.getGameTypeLiveData().getValue() != current) {
                viewModel.setGameType(current);
            } else if (!isFirstLaunch && viewModel != null) {
                viewModel.loadData();
            }
        } else if (!isFirstLaunch && viewModel != null) {
            viewModel.loadData();
        }
        isFirstLaunch = false;
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded() && viewModel != null) {
            updatePillsVisibility();
            GameType current = mainActivityView != null ? mainActivityView.getSubType() : null;
            if (current != null && viewModel.getGameTypeLiveData().getValue() != current) {
                viewModel.setGameType(current);
            } else {
                viewModel.loadData();
            }
        }
    }

    private void initGameTypePills(View view) {
        rvGameTypes = view.findViewById(R.id.rv_game_types);

        layoutManager = new LinearLayoutManager(getActivity(), LinearLayoutManager.HORIZONTAL, false);
        rvGameTypes.setLayoutManager(layoutManager);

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
                (selected, position) -> {
                    if (mainActivityView != null) mainActivityView.setSubType(selected);
                    viewModel.setGameType(selected);
                    CarouselAnimator.alignPositionToStart(rvGameTypes, position, true);
                },
                () -> GamesConfigBottomSheetDialog.show(requireContext(), () -> {
                    if (mainActivityView != null) mainActivityView.refreshGamesConfig();
                    if (viewModel != null) viewModel.loadData();
                })
        );

        CarouselAnimator.setupItemAnimator(rvGameTypes);
        rvGameTypes.setAdapter(pillsAdapter);
        updatePillsVisibility();
    }

    private void updatePillsVisibility() {
        if (rvGameTypes == null || mainActivityView == null) return;
        List<GameType> enabled = mainActivityView.getEnabledGames();
        ViewGroup root = (getView() instanceof ViewGroup) ? (ViewGroup) getView() : null;
        boolean isMultiGame = enabled.size() > 1;

        CarouselAnimator.setCarouselVisibility(rvGameTypes, root, isMultiGame);

        if (!isMultiGame) {
            GameType monoGame = !enabled.isEmpty() ? enabled.get(0) : GameType.GENSHIN;
            if (mainActivityView.getSubType() != monoGame) {
                mainActivityView.setSubType(monoGame);
            }
            if (viewModel != null && viewModel.getGameTypeLiveData().getValue() != monoGame) {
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

    private void observeViewModel() {
        if (mainActivityView != null) {
            mainActivityView.getMainActivityViewModel().getEnabledGamesLiveData().observe(getViewLifecycleOwner(), games ->
                    updatePillsVisibility());
            mainActivityView.getMainActivityViewModel().getSubTypeLiveData().observe(getViewLifecycleOwner(), game -> {
                if (pillsAdapter != null) {
                    pillsAdapter.setSelectedGame(game);
                    CarouselAnimator.alignSelectedGame(rvGameTypes, pillsAdapter, game, rvGameTypes != null && rvGameTypes.isLaidOut());
                }
                if (viewModel != null && viewModel.getGameTypeLiveData().getValue() != game) {
                    viewModel.setGameType(game);
                }
            });
        }

        viewModel.getGameTypeLiveData().observe(getViewLifecycleOwner(), this::updateGameTheme);

        viewModel.getSavingsStateLiveData().observe(getViewLifecycleOwner(), this::updatePiggyProgress);
        viewModel.getPityStateLiveData().observe(getViewLifecycleOwner(), this::updatePityUi);

        viewModel.getStatisticLiveData().observe(getViewLifecycleOwner(), this::updateStatisticsUi);
        viewModel.getSubDaysRemainingTodayLiveData().observe(getViewLifecycleOwner(), this::updateSubRemainingUi);

        viewModel.getIsDailyDoneTodayLiveData().observe(getViewLifecycleOwner(), this::updateDailyStatusUi);
        viewModel.getIsSubClaimedTodayLiveData().observe(getViewLifecycleOwner(), isClaimed -> updateSubClaimStatusUi());

        viewModel.getWidgetsConfigLiveData().observe(getViewLifecycleOwner(), this::applyWidgetsConfig);
        viewModel.getMultiCheckinLiveData().observe(getViewLifecycleOwner(), list -> renderMultiCheckin());
        viewModel.getMultiCheckinHideInactiveLiveData().observe(getViewLifecycleOwner(), hide -> renderMultiCheckin());
        viewModel.getCurrentBannerLiveData().observe(getViewLifecycleOwner(), this::renderCurrentBanner);
        viewModel.getPromoSummaryLiveData().observe(getViewLifecycleOwner(), this::renderPromoSummary);
        viewModel.getDailyChecklistLiveData().observe(getViewLifecycleOwner(), this::renderDailyChecklist);

        if (journalViewModel != null) {
            journalViewModel.getWishesLiveData().observe(getViewLifecycleOwner(), wishes -> {
                if (hasPendingBatchAdd) {
                    hasPendingBatchAdd = false;
                    viewModel.loadData();
                }
            });
        }
    }

    private void applyWidgetsConfig(List<HomeWidgetItem> config) {
        if (config == null || llWidgetsContainer == null) return;

        for (HomeWidgetItem item : config) {
            if (item.isVisible) {
                ensureWidgetInflated(item.type);
            }
        }

        Map<HomeWidgetItem.Type, View> widgetMap = new EnumMap<>(HomeWidgetItem.Type.class);
        widgetMap.put(HomeWidgetItem.Type.QUICK_ACTIONS, mcvQuickActions);
        widgetMap.put(HomeWidgetItem.Type.SAVINGS, mcvSavings);
        widgetMap.put(HomeWidgetItem.Type.STATISTICS, mcvStatistics);
        widgetMap.put(HomeWidgetItem.Type.PITY, mcvPity);
        widgetMap.put(HomeWidgetItem.Type.MULTI_CHECKIN, mcvMultiCheckin);
        widgetMap.put(HomeWidgetItem.Type.CURRENT_BANNERS, mcvCurrentBanners);
        widgetMap.put(HomeWidgetItem.Type.PROMO_CODES, mcvPromoCodes);
        widgetMap.put(HomeWidgetItem.Type.DAILY_CHECKLIST, mcvDailyChecklist);

        boolean needsRebuild = false;
        int visibleCount = 0;
        for (HomeWidgetItem item : config) {
            if (item.isVisible) visibleCount++;
        }
        int currentVisibleChildren = 0;
        for (int i = 0; i < llWidgetsContainer.getChildCount(); i++) {
            if (!(llWidgetsContainer.getChildAt(i) instanceof android.view.ViewStub)) {
                currentVisibleChildren++;
            }
        }
        if (currentVisibleChildren != visibleCount) {
            needsRebuild = true;
        } else {
            int index = 0;
            for (HomeWidgetItem item : config) {
                if (item.isVisible) {
                    View child = llWidgetsContainer.getChildAt(index);
                    while (child instanceof android.view.ViewStub && index < llWidgetsContainer.getChildCount() - 1) {
                        index++;
                        child = llWidgetsContainer.getChildAt(index);
                    }
                    View expectedView = widgetMap.get(item.type);
                    if (child != expectedView) {
                        needsRebuild = true;
                        break;
                    }
                    index++;
                }
            }
        }

        if (!needsRebuild) {
            return;
        }

        llWidgetsContainer.removeAllViews();

        isStatisticsWidgetEnabled = false;
        for (HomeWidgetItem item : config) {
            if (item.type == HomeWidgetItem.Type.STATISTICS) {
                isStatisticsWidgetEnabled = item.isVisible;
            }
            View widgetView = widgetMap.get(item.type);
            if (widgetView != null) {
                if (item.isVisible) {
                    if (item.type == HomeWidgetItem.Type.STATISTICS) {
                        updateStatisticsVisibility();
                    } else {
                        widgetView.setVisibility(View.VISIBLE);
                    }
                    llWidgetsContainer.addView(widgetView);
                } else {
                    widgetView.setVisibility(View.GONE);
                }
            }
        }

        if (mcvMultiCheckin == null && stubMultiCheckin != null) llWidgetsContainer.addView(stubMultiCheckin);
        if (mcvCurrentBanners == null && stubCurrentBanners != null) llWidgetsContainer.addView(stubCurrentBanners);
        if (mcvPromoCodes == null && stubPromoCodes != null) llWidgetsContainer.addView(stubPromoCodes);
        if (mcvDailyChecklist == null && stubDailyChecklist != null) llWidgetsContainer.addView(stubDailyChecklist);
    }

    private void updateStatisticsVisibility() {
        if (mcvStatistics == null || viewModel == null) return;
        Integer remaining = viewModel.getSubDaysRemainingTodayLiveData().getValue();
        boolean hasActiveSub = remaining != null && remaining > 0;
        mcvStatistics.setVisibility(isStatisticsWidgetEnabled && hasActiveSub ? View.VISIBLE : View.GONE);
    }

    private void showWidgetsBottomSheet() {
        if (getContext() == null) return;
        HomeWidgetsSheetDialog.show(requireContext(), () -> viewModel.loadWidgetsConfig());
    }

    private void updateDailyStatusUi(Boolean isDone) {
        if (getContext() == null || tvQuickDailyStatus == null || ivQuickDailyIcon == null) return;

        int checkedColor = ContextCompat.getColor(requireContext(), R.color.checked);
        int checkColor = ContextCompat.getColor(requireContext(), R.color.check);

        if (isDone != null && isDone) {
            tvQuickDailyStatus.setText(R.string.home_action_daily_done);
            tvQuickDailyStatus.setTextColor(checkedColor);
            ivQuickDailyIcon.setImageResource(R.drawable.icon_check);
            ivQuickDailyIcon.setImageTintList(ColorStateList.valueOf(checkedColor));
        } else {
            tvQuickDailyStatus.setText(R.string.home_action_daily_todo);
            tvQuickDailyStatus.setTextColor(checkColor);
            ivQuickDailyIcon.setImageResource(R.drawable.icon_daily_task);
            ivQuickDailyIcon.setImageTintList(ColorStateList.valueOf(checkColor));
        }
    }

    private void updateSubClaimStatusUi() {
        if (getContext() == null || tvQuickSubStatus == null || ivQuickSubIcon == null) return;

        Integer remaining = viewModel.getSubDaysRemainingTodayLiveData().getValue();
        Boolean isClaimed = viewModel.getIsSubClaimedTodayLiveData().getValue();

        int checkedColor = ContextCompat.getColor(requireContext(), R.color.checked);
        int checkColor = ContextCompat.getColor(requireContext(), R.color.check);
        int secondaryColor = ContextCompat.getColor(requireContext(), R.color.text_secondary);

        if (tvQuickSubTitle != null) {
            tvQuickSubTitle.setText(R.string.home_action_sub);
        }

        if (remaining == null || remaining <= 0) {
            tvQuickSubStatus.setText(R.string.home_action_sub_none);
            tvQuickSubStatus.setTextColor(secondaryColor);
            ivQuickSubIcon.setImageResource(R.drawable.icon_subscription);
            ivQuickSubIcon.setImageTintList(ColorStateList.valueOf(secondaryColor));
        } else if (isClaimed != null && isClaimed) {
            tvQuickSubStatus.setText(getString(R.string.home_action_sub_claimed_days_format, remaining));
            tvQuickSubStatus.setTextColor(checkedColor);
            ivQuickSubIcon.setImageResource(R.drawable.icon_check);
            ivQuickSubIcon.setImageTintList(ColorStateList.valueOf(checkedColor));
        } else {
            tvQuickSubStatus.setText(getString(R.string.home_action_sub_claim_days_format, remaining));
            tvQuickSubStatus.setTextColor(checkColor);
            ivQuickSubIcon.setImageResource(R.drawable.icon_subscription);
            ivQuickSubIcon.setImageTintList(ColorStateList.valueOf(checkColor));
        }
    }

    private void updateSubRemainingUi(Integer remaining) {
        updateSubClaimStatusUi();
        updateStatisticsVisibility();
        HomeViewModel.HomeSavingsState savingsState = viewModel != null ? viewModel.getSavingsStateLiveData().getValue() : null;
        GameType currentGame = viewModel != null ? viewModel.getGameTypeLiveData().getValue() : null;
        if (savingsState != null && (currentGame == null || savingsState.gameType == currentGame)) {
            updateSavingsForecast(savingsState);
        } else if (tvSavingsForecast != null) {
            tvSavingsForecast.setVisibility(View.GONE);
        }
    }

    @SuppressLint("SetTextI18n")
    private void updatePiggyProgress(@Nullable HomeViewModel.HomeSavingsState state) {
        GameType currentGame = viewModel != null ? viewModel.getGameTypeLiveData().getValue() : null;
        if (state == null || (currentGame != null && state.gameType != currentGame)) return;

        boolean isGameSwitch = (lastRenderedSavingsGame != null && lastRenderedSavingsGame != state.gameType);
        lastRenderedSavingsGame = state.gameType;

        int curProgress = state.progress;
        int curTarget = state.target;

        if (pbSaveProgress != null && tvSavedCounter != null) {
            animatePiggySaveProgress(curProgress, curTarget);
            if (curTarget <= 0) {
                NumberCountAnimator.setImmediateFraction(tvSavedCounter, 0, 0);
            } else if (isGameSwitch) {
                NumberCountAnimator.setImmediateFraction(tvSavedCounter, curProgress, curTarget);
            } else {
                NumberCountAnimator.animateFraction(tvSavedCounter, curProgress, curTarget);
            }
        }

        if (tvSavedPercent != null) {
            if (curTarget <= 0) {
                NumberCountAnimator.setImmediatePercent(tvSavedPercent, 0);
            } else {
                int percent = (int) Math.min(100, Math.round((curProgress * 100.0) / curTarget));
                if (isGameSwitch) {
                    NumberCountAnimator.setImmediatePercent(tvSavedPercent, percent);
                } else {
                    NumberCountAnimator.animatePercent(tvSavedPercent, percent);
                }
            }
        }

        if (tvSavingsCurrency != null) {
            int pullCost = state.gameType.getPullCost();
            int effectiveGems = state.totalGems > 0 ? state.totalGems : (curProgress * pullCost);
            NumberCountAnimator.Formatter currencyFormatter = progressVal -> {
                String formatted = NumberFormat.getIntegerInstance().format(progressVal);
                return getString(R.string.savings_currency_approx_format, formatted, getString(R.string.home_savings_in_currency));
            };
            if (isGameSwitch) {
                NumberCountAnimator.setImmediate(tvSavingsCurrency, effectiveGems, currencyFormatter);
            } else {
                NumberCountAnimator.animate(tvSavingsCurrency, effectiveGems, currencyFormatter);
            }
        }
        updateSavingsForecast(state);
    }

    private void animatePiggySaveProgress(int curProgress, int curTarget) {
        if (pbSaveProgress == null) return;
        if (piggyProgressAnimator != null) {
            piggyProgressAnimator.cancel();
            piggyProgressAnimator = null;
        }

        int currentMax = pbSaveProgress.getMax();
        int startProgress;
        if (currentMax != PIGGY_PROGRESS_PRECISION) {
            startProgress = currentMax > 0
                    ? Math.round(((float) pbSaveProgress.getProgress() / currentMax) * PIGGY_PROGRESS_PRECISION)
                    : 0;
            pbSaveProgress.setProgressCompat(0, false);
            pbSaveProgress.setMax(PIGGY_PROGRESS_PRECISION);
            pbSaveProgress.setProgressCompat(startProgress, false);
        } else {
            startProgress = pbSaveProgress.getProgress();
        }

        int targetScaled = curTarget > 0
                ? Math.round(Math.max(0f, Math.min(1f, (float) curProgress / curTarget)) * PIGGY_PROGRESS_PRECISION)
                : 0;

        if (!pbSaveProgress.isAttachedToWindow() || startProgress == targetScaled) {
            pbSaveProgress.setProgressCompat(targetScaled, false);
            return;
        }

        ValueAnimator animator = ValueAnimator.ofInt(startProgress, targetScaled);
        animator.setDuration(220L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(anim -> {
            if (pbSaveProgress != null) {
                pbSaveProgress.setProgressCompat((int) anim.getAnimatedValue(), false);
            }
        });
        piggyProgressAnimator = animator;
        animator.start();
    }

    private void updateSavingsForecast(@Nullable HomeViewModel.HomeSavingsState state) {
        if (tvSavingsForecast == null || getContext() == null) return;
        if (state == null || state.target <= 0 || state.progress >= state.target) {
            tvSavingsForecast.setVisibility(View.GONE);
            return;
        }
        GameType currentGame = viewModel != null ? viewModel.getGameTypeLiveData().getValue() : null;
        if (currentGame == null) currentGame = GameType.GENSHIN;
        int pullCost = currentGame.getPullCost();
        int effectiveGems = state.totalGems > 0 ? state.totalGems : (state.progress * pullCost);
        int remainingGems = Math.max(0, state.target * pullCost - effectiveGems);

        Integer subDays = viewModel != null ? viewModel.getSubDaysRemainingTodayLiveData().getValue() : null;
        boolean hasActiveSub = subDays != null && subDays > 0;
        int dailyIncome = currentGame.getDailyReward() + (hasActiveSub ? currentGame.getCurrencyPerDay() : 0);

        if (dailyIncome <= 0 || remainingGems == 0) {
            tvSavingsForecast.setVisibility(View.GONE);
            return;
        }
        int days = (int) Math.ceil((double) remainingGems / dailyIncome);
        tvSavingsForecast.setText(getString(R.string.home_savings_forecast_days, days));
        tvSavingsForecast.setVisibility(View.VISIBLE);
    }

    private void updateStatisticsUi(Statistic statistic) {
        if (statistic == null) return;

        NumberCountAnimator.animate(tvReceivedGems, statistic.claimGems);
        NumberCountAnimator.animate(tvOmittedGems, statistic.missedGems);
        NumberCountAnimator.animate(tvReceivedPulls, statistic.claimWishes);
        NumberCountAnimator.animate(tvOmittedPulls, statistic.missedWishes);

        NumberCountAnimator.animate(tvUpcomingGems, Math.max(0, statistic.laterGems));
        NumberCountAnimator.animate(tvUpcomingPulls, Math.max(0, statistic.laterWishes));
    }

    @SuppressLint("SetTextI18n")
    private void updatePityUi(@Nullable HomeViewModel.HomePityState state) {
        if (getContext() == null || tvPity5StarCounter == null || pbPityProgress == null || state == null) return;

        int p = state.pity5Star;
        int m = state.maxPity > 0 ? state.maxPity : 90;
        boolean isGuar = state.isGuaranteed;

        if (tvPity5StarCounter.isAttachedToWindow()) {
            NumberCountAnimator.animateFraction(tvPity5StarCounter, p, m);
        } else {
            NumberCountAnimator.setImmediateFraction(tvPity5StarCounter, p, m);
        }
        if (pbPityProgress != null) {
            NumberCountAnimator.animateProgress(pbPityProgress, p, m);
        }

        int until = Math.max(0, m - p);
        if (tvPityUntil5Star != null) {
            NumberCountAnimator.Formatter untilFormatter = p == 0
                    ? val -> getString(R.string.home_pity_until_5star, val) + getString(R.string.home_pity_record_hint)
                    : val -> getString(R.string.home_pity_until_5star, val);
            if (tvPityUntil5Star.isAttachedToWindow()) {
                NumberCountAnimator.animate(tvPityUntil5Star, until, untilFormatter);
            } else {
                NumberCountAnimator.setImmediate(tvPityUntil5Star, until, untilFormatter);
            }
        }

        if (tvPityGuaranteeBadge != null) {
            if (isGuar) {
                int goldBg = ContextCompat.getColor(requireContext(), R.color.badge_gold_bg);
                int goldText = ContextCompat.getColor(requireContext(), R.color.rare_legendary);
                tvPityGuaranteeBadge.setText(R.string.home_pity_guaranteed_badge);
                tvPityGuaranteeBadge.setTextColor(goldText);
                tvPityGuaranteeBadge.setBackgroundTintList(ColorStateList.valueOf(goldBg));
            } else {
                int blueBg = ContextCompat.getColor(requireContext(), R.color.badge_blue_bg);
                int blueText = ContextCompat.getColor(requireContext(), R.color.check);
                tvPityGuaranteeBadge.setText(R.string.home_pity_fifty_fifty_badge);
                tvPityGuaranteeBadge.setTextColor(blueText);
                tvPityGuaranteeBadge.setBackgroundTintList(ColorStateList.valueOf(blueBg));
            }
        }
    }

    private void updateGameTheme(GameType gameType) {
        if (gameType == null) return;

        if (ivGem != null) ivGem.setImageResource(gameType.getCurrencyIconResId());
        if (ivPull != null) ivPull.setImageResource(gameType.getPullIconResId());
        if (ivSavedPulls != null) ivSavedPulls.setImageResource(gameType.getPullIconResId());
        if (ivPromocodesGem != null) ivPromocodesGem.setImageResource(gameType.getCurrencyIconResId());

        if (tvPityBannerName != null && getContext() != null) {
            BannerInfo banner = gameType.getBannerInfo(BannerType.EVENT.getDbKey());
            int labelRes = (banner != null) ? banner.getLabelResId() : R.string.home_pity_event;
            tvPityBannerName.setText(labelRes);
        }
    }

    private void triggerVibration() {
        Context context = getContext();
        if (context == null) return;
        HapticHelper.vibrate(context, 50);
    }

    private void renderMultiCheckin() {
        Context context = getContext();
        if (context == null || llMultiCheckinRows == null || tvMultiCheckinEmpty == null || viewModel == null) return;

        boolean hideInactive = Boolean.TRUE.equals(viewModel.getMultiCheckinHideInactiveLiveData().getValue());
        if (tvMultiCheckinFilter != null) {
            tvMultiCheckinFilter.setText(hideInactive
                    ? R.string.home_multi_checkin_hide_inactive
                    : R.string.home_multi_checkin_show_all);
        }

        List<HomeViewModel.MultiCheckinGameState> states = viewModel.getMultiCheckinLiveData().getValue();
        llMultiCheckinRows.removeAllViews();
        if (states == null || states.isEmpty()) {
            tvMultiCheckinEmpty.setVisibility(View.VISIBLE);
            return;
        }

        float density = context.getResources().getDisplayMetrics().density;
        int checkedColor = ContextCompat.getColor(context, R.color.checked);
        int checkColor = ContextCompat.getColor(context, R.color.check);
        int textColor = ContextCompat.getColor(context, R.color.text);
        int secondaryColor = ContextCompat.getColor(context, R.color.text_secondary);
        int cardBgLight = ContextCompat.getColor(context, R.color.card_background_light);
        int greenBg = ContextCompat.getColor(context, R.color.badge_green_bg);
        int blueBg = ContextCompat.getColor(context, R.color.badge_blue_bg);

        int shown = 0;
        for (HomeViewModel.MultiCheckinGameState st : states) {
            boolean hasSub = st.subDaysRemaining > 0;
            if (hideInactive && !hasSub) {
                continue;
            }
            shown++;

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.topMargin = (int) (6 * density);
            row.setLayoutParams(rowLp);

            ImageView ivGame = new ImageView(context);
            int iconSize = (int) (20 * density);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
            iconLp.setMarginEnd((int) (8 * density));
            ivGame.setLayoutParams(iconLp);
            ivGame.setImageResource(st.gameType.getCurrencyIconResId());
            row.addView(ivGame);

            TextView tvGame = new TextView(context);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            nameLp.setMarginEnd((int) (6 * density));
            tvGame.setLayoutParams(nameLp);
            tvGame.setText(st.gameType.getNameResId());
            tvGame.setTextColor(textColor);
            tvGame.setTextSize(13f);
            tvGame.setMaxLines(1);
            tvGame.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(tvGame);

            TextView btnDaily = createCheckinPill(
                    context,
                    getString(R.string.home_multi_checkin_daily_short),
                    st.isDailyDone ? checkedColor : checkColor,
                    st.isDailyDone ? greenBg : cardBgLight,
                    density
            );
            btnDaily.setOnClickListener(v -> {
                triggerVibration();
                viewModel.toggleMultiCheckinDaily(st.gameType, st.isDailyDone);
            });
            row.addView(btnDaily);

            if (hasSub) {
                TextView btnSub = createCheckinPill(
                        context,
                        context.getResources().getQuantityString(R.plurals.home_sub_days_plural, st.subDaysRemaining, st.subDaysRemaining),
                        st.isSubClaimed ? checkedColor : checkColor,
                        st.isSubClaimed ? greenBg : blueBg,
                        density
                );
                LinearLayout.LayoutParams subLp = (LinearLayout.LayoutParams) btnSub.getLayoutParams();
                subLp.setMarginStart((int) (6 * density));
                btnSub.setLayoutParams(subLp);
                btnSub.setOnClickListener(v -> {
                    triggerVibration();
                    viewModel.toggleMultiCheckinSub(st.gameType, st.isSubClaimed, st.subDaysRemaining);
                });
                row.addView(btnSub);
            } else {
                TextView tvNoSub = createCheckinPill(
                        context,
                        getString(R.string.home_action_sub_none),
                        secondaryColor,
                        cardBgLight,
                        density
                );
                LinearLayout.LayoutParams subLp = (LinearLayout.LayoutParams) tvNoSub.getLayoutParams();
                subLp.setMarginStart((int) (6 * density));
                tvNoSub.setLayoutParams(subLp);
                row.addView(tvNoSub);
            }

            llMultiCheckinRows.addView(row);
        }

        tvMultiCheckinEmpty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    private TextView createCheckinPill(Context context, String label, int textColor, int bgColor, float density) {
        TextView tv = new TextView(context);
        tv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tv.setBackgroundResource(R.drawable.pill_background);
        tv.setBackgroundTintList(ColorStateList.valueOf(bgColor));
        tv.setText(label);
        tv.setTextColor(textColor);
        tv.setTextSize(11f);
        tv.setPadding((int) (10 * density), (int) (5 * density), (int) (10 * density), (int) (5 * density));
        try {
            tv.setTypeface(ResourcesCompat.getFont(context, R.font.genshin_font), android.graphics.Typeface.BOLD);
        } catch (Exception ignored) {}
        return tv;
    }

    private void renderCurrentBanner(@Nullable HomeViewModel.CurrentBannerState state) {
        Context context = getContext();
        if (context == null || llBannersContent == null || tvBannersEmpty == null || tvBannersPhase == null) return;

        if (state == null || state.banner == null) {
            llBannersContent.setVisibility(View.GONE);
            tvBannersPhase.setVisibility(View.GONE);
            tvBannersEmpty.setVisibility(View.VISIBLE);
            return;
        }

        BannerScheduleItem banner = state.banner;
        llBannersContent.setVisibility(View.VISIBLE);
        tvBannersEmpty.setVisibility(View.GONE);

        String cleanVersion = banner.getVersion().replaceAll("^[vV]+", "");
        tvBannersPhase.setText(getString(R.string.home_banners_phase_format, cleanVersion, banner.getPhase()));
        tvBannersPhase.setVisibility(View.VISIBLE);

        List<String> fiveStars = banner.getFeaturedFiveStars(context);
        if (tvBannersNames != null) {
            tvBannersNames.setText(fiveStars.isEmpty() ? "—" : TextUtils.join(", ", fiveStars));
        }
        if (tvBannersTimer != null) {
            tvBannersTimer.setText(getString(R.string.home_banners_time_left, state.daysLeft, state.hoursLeft));
        }

        if (llBannersAvatars != null) {
            llBannersAvatars.removeAllViews();
            if (fiveStars.isEmpty()) {
                llBannersAvatars.setVisibility(View.GONE);
            } else {
                llBannersAvatars.setVisibility(View.VISIBLE);
                GameType gameType = viewModel != null && viewModel.getGameTypeLiveData().getValue() != null
                        ? viewModel.getGameTypeLiveData().getValue()
                        : GameType.GENSHIN;
                CatalogRepository catalogRepo = CatalogRepository.getInstance(context);
                float density = context.getResources().getDisplayMetrics().density;
                int size = (int) (32 * density);
                int margin = (int) (4 * density);
                int strokeColor = ContextCompat.getColor(context, R.color.rare_legendary);
                int bgColor = ContextCompat.getColor(context, R.color.badge_gold_bg);

                int limit = Math.min(3, fiveStars.size());
                for (int i = 0; i < limit; i++) {
                    String name = fiveStars.get(i);
                    CatalogItem item = catalogRepo.findItemByName(gameType, name);

                    MaterialCardView card = new MaterialCardView(context);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
                    lp.setMarginEnd(margin);
                    card.setLayoutParams(lp);
                    card.setRadius(size / 2f);
                    card.setCardElevation(0);
                    card.setStrokeWidth((int) (1.5f * density));
                    card.setStrokeColor(ColorStateList.valueOf(strokeColor));
                    card.setCardBackgroundColor(ColorStateList.valueOf(bgColor));

                    FrameLayout fl = new FrameLayout(context);
                    fl.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

                    TextView tv = new TextView(context);
                    tv.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    tv.setGravity(Gravity.CENTER);
                    tv.setTextColor(strokeColor);
                    tv.setTextSize(12f);

                    ImageView iv = new ImageView(context);
                    iv.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);

                    fl.addView(tv);
                    fl.addView(iv);
                    card.addView(fl);

                    AvatarImageLoader.loadAvatar(context, item != null ? item.getIconUrl() : null, name, iv, tv);
                    llBannersAvatars.addView(card);
                }
            }
        }
    }

    private void renderPromoSummary(@Nullable HomeViewModel.PromoSummaryState state) {
        Context context = getContext();
        if (context == null || tvPromocodesSummary == null || ivPromocodesGem == null) return;
        if (state == null || state.activeCount <= 0) {
            tvPromocodesSummary.setText(R.string.home_promocodes_empty);
            ivPromocodesGem.setVisibility(View.GONE);
            return;
        }
        String countText = context.getResources().getQuantityString(
                R.plurals.home_promocodes_active_count, state.activeCount, state.activeCount);
        if (state.totalGems > 0) {
            ivPromocodesGem.setVisibility(View.VISIBLE);
            GameType gameType = viewModel != null && viewModel.getGameTypeLiveData().getValue() != null
                    ? viewModel.getGameTypeLiveData().getValue()
                    : GameType.GENSHIN;
            String formattedGems = NumberFormat.getIntegerInstance().format(state.totalGems);
            String currencyName = getString(gameType.getCurrencyNameResId()).toLowerCase(java.util.Locale.getDefault());
            int pullCost = gameType.getPullCost();
            int pulls = pullCost > 0 ? state.totalGems / pullCost : 0;
            if (pulls >= 1) {
                String pullsText = context.getResources().getQuantityString(
                        R.plurals.home_pulls_plural, pulls, pulls);
                tvPromocodesSummary.setText(getString(
                        R.string.home_promocodes_count_currency_pulls, countText, formattedGems, currencyName, pullsText));
            } else {
                tvPromocodesSummary.setText(getString(
                        R.string.home_promocodes_count_currency, countText, formattedGems, currencyName));
            }
        } else {
            ivPromocodesGem.setVisibility(View.GONE);
            tvPromocodesSummary.setText(countText);
        }
    }

    private void renderDailyChecklist(@Nullable List<HomeViewModel.DailyChecklistItem> items) {
        Context context = getContext();
        if (context == null || llChecklistItems == null || tvChecklistEmpty == null || tvChecklistCount == null) return;

        int count = items != null ? items.size() : 0;
        int doneCount = 0;
        if (items != null) {
            for (HomeViewModel.DailyChecklistItem item : items) {
                if (item.checked) doneCount++;
            }
        }
        tvChecklistCount.setText(getString(R.string.home_checklist_limit_format, doneCount, count));
        if (llChecklistAddRow != null) {
            llChecklistAddRow.setVisibility(count >= HomeViewModel.MAX_CHECKLIST_ITEMS ? View.GONE : View.VISIBLE);
        }

        llChecklistItems.removeAllViews();
        if (items == null || items.isEmpty()) {
            tvChecklistEmpty.setVisibility(View.VISIBLE);
            return;
        }
        tvChecklistEmpty.setVisibility(View.GONE);

        float density = context.getResources().getDisplayMetrics().density;
        int checkColor = ContextCompat.getColor(context, R.color.check);
        int textColor = ContextCompat.getColor(context, R.color.text);
        int secondaryColor = ContextCompat.getColor(context, R.color.text_secondary);

        for (HomeViewModel.DailyChecklistItem item : items) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.topMargin = (int) (4 * density);
            row.setLayoutParams(rowLp);
            row.setPadding(0, (int) (4 * density), 0, (int) (4 * density));
            row.setOnClickListener(v -> {
                triggerVibration();
                viewModel.toggleChecklistItem(item.id);
            });

            com.google.android.material.checkbox.MaterialCheckBox checkBox =
                    new com.google.android.material.checkbox.MaterialCheckBox(context);
            LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                    (int) (24 * density), (int) (24 * density));
            cbLp.setMarginEnd((int) (10 * density));
            checkBox.setLayoutParams(cbLp);
            checkBox.setMinWidth(0);
            checkBox.setMinHeight(0);
            checkBox.setClickable(false);
            checkBox.setFocusable(false);
            checkBox.setChecked(item.checked);
            checkBox.setButtonTintList(ColorStateList.valueOf(item.checked ? checkColor : secondaryColor));
            row.addView(checkBox);

            TextView tvTitle = new TextView(context);
            tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvTitle.setText(item.title);
            tvTitle.setTextSize(13f);
            tvTitle.setTextColor(item.checked ? secondaryColor : textColor);
            if (item.checked) {
                tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            row.addView(tvTitle);

            TextView btnRemove = new TextView(context);
            btnRemove.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            btnRemove.setText("×");
            btnRemove.setTextColor(secondaryColor);
            btnRemove.setTextSize(18f);
            btnRemove.setPadding((int) (10 * density), 0, (int) (4 * density), 0);
            btnRemove.setOnClickListener(v -> {
                triggerVibration();
                viewModel.removeChecklistItem(item.id);
            });
            row.addView(btnRemove);

            llChecklistItems.addView(row);
        }
    }
}