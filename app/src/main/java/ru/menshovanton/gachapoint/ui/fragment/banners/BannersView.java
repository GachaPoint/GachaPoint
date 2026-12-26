package ru.menshovanton.gachapoint.ui.fragment.banners;

import android.annotation.SuppressLint;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.List;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.domain.models.CharacterRerunInfo;
import ru.menshovanton.gachapoint.ui.animation.CarouselAnimator;
import ru.menshovanton.gachapoint.ui.common.HapticHelper;
import ru.menshovanton.gachapoint.ui.main.PillsAdapter;

public class BannersView extends Fragment {

    private BannersViewModel viewModel;
    private BannersScheduleAdapter scheduleAdapter;
    private CharacterRerunAdapter rerunAdapter;

    private RecyclerView rvGameTypes;
    private MaterialButtonToggleGroup toggleBannerMode;
    private RecyclerView rvContent;
    private androidx.swiperefreshlayout.widget.SwipeRefreshLayout srlBanners;
    private View cardOfflineNotice;
    private PillsAdapter pillsAdapter;

    private View cardSearch;
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private ImageButton btnBannersFilter;
    private View emptySearchState;
    private AppBarLayout appbarLayout;
    private int appBarVerticalOffset = 0;
    private TextView tvEmptyTitle;
    private TextView tvEmptyDesc;
    private MaterialButton btnEmptyReset;
    private TextWatcher searchTextWatcher;

    private List<GameType> getEnabledGames() {
        if (getActivity() instanceof ru.menshovanton.gachapoint.ui.main.MainActivityView) {
            return ((ru.menshovanton.gachapoint.ui.main.MainActivityView) getActivity()).getEnabledGames();
        }
        return viewModel != null ? viewModel.getEnabledGames() : java.util.Collections.emptyList();
    }

    public BannersView() {}

    public static BannersView newInstance() {
        return new BannersView();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_banners, container, false);

        rvGameTypes = root.findViewById(R.id.rv_game_types);
        toggleBannerMode = root.findViewById(R.id.toggle_banner_mode);
        rvContent = root.findViewById(R.id.rv_banners_content);
        srlBanners = root.findViewById(R.id.srl_banners);
        cardOfflineNotice = root.findViewById(R.id.card_offline_notice);

        cardSearch = root.findViewById(R.id.card_banners_search);
        etSearch = root.findViewById(R.id.et_banners_search);
        btnClearSearch = root.findViewById(R.id.btn_clear_banners_search);
        btnBannersFilter = root.findViewById(R.id.btn_banners_filter);
        emptySearchState = root.findViewById(R.id.ll_empty_search);
        appbarLayout = root.findViewById(R.id.appbar_banners);
        if (appbarLayout != null && emptySearchState != null) {
            appBarVerticalOffset = 0;
            appbarLayout.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                    updateEmptyStateBottomOffset());
            appbarLayout.addOnOffsetChangedListener((appBar, verticalOffset) -> {
                appBarVerticalOffset = verticalOffset;
                updateEmptyStateBottomOffset();
            });
        }
        tvEmptyTitle = root.findViewById(R.id.tv_empty_search_title);
        tvEmptyDesc = root.findViewById(R.id.tv_empty_search_desc);
        btnEmptyReset = root.findViewById(R.id.btn_empty_banners_reset);

        if (btnEmptyReset != null) {
            btnEmptyReset.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                if (etSearch != null && etSearch.getText() != null && etSearch.getText().length() > 0) {
                    etSearch.setText("");
                }
                if (viewModel != null) {
                    viewModel.resetCurrentFilters();
                    updateFilterButtonTint();
                }
            });
        }

        ImageButton btnBack = root.findViewById(R.id.btn_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                NavHostFragment.findNavController(this).popBackStack();
            });
        }

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(BannersViewModel.class);

        List<GameType> enabledGames = getEnabledGames();
        Bundle args = getArguments();
        GameType targetGame = null;
        if (args != null && args.containsKey("game_type")) {
            int gCode = args.getInt("game_type", -1);
            if (gCode >= 0) {
                targetGame = GameType.fromCode(gCode);
            }
        }
        if (targetGame == null || !enabledGames.contains(targetGame)) {
            if (getActivity() instanceof ru.menshovanton.gachapoint.ui.main.MainActivityView) {
                GameType subType = ((ru.menshovanton.gachapoint.ui.main.MainActivityView) getActivity()).getSubType();
                if (subType != null && enabledGames.contains(subType)) {
                    targetGame = subType;
                }
            }
        }
        if (targetGame == null || !enabledGames.contains(targetGame)) {
            targetGame = !enabledGames.isEmpty() ? enabledGames.get(0) : GameType.GENSHIN;
        }
        viewModel.selectGameType(targetGame);

        setupGamePills();

        scheduleAdapter = new BannersScheduleAdapter();
        scheduleAdapter.setIconResolver(viewModel::getItemIconUrl);
        rerunAdapter = new CharacterRerunAdapter();
        rerunAdapter.setIconResolver(viewModel::getItemIconUrl);
        rvContent.setAdapter(scheduleAdapter);

        setupModeToggle();
        setupSearch();
        setupFilters();

        viewModel.refreshNetworkStatus();

        if (srlBanners != null) {
            srlBanners.setColorSchemeResources(R.color.check);
            srlBanners.setProgressBackgroundColorSchemeResource(R.color.card_bg);
            srlBanners.setOnChildScrollUpCallback((parent, child) ->
                    appBarVerticalOffset < 0 || (rvContent != null && rvContent.canScrollVertically(-1)));
            srlBanners.setOnRefreshListener(() -> viewModel.loadData(true));
        }

        observeViewModel();

        GameType current = viewModel.getSelectedGameType().getValue();
        if (current == null || !enabledGames.contains(current)) current = targetGame;
        viewModel.markBannersAsViewed(current);
    }

    private void setupSearch() {
        if (etSearch == null) return;
        searchTextWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int count, int after) {
                if (btnClearSearch != null) {
                    btnClearSearch.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
                }
                if (viewModel != null) {
                    viewModel.setSearchQuery(s != null ? s.toString() : "");
                }
                updateSearchPinning();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        };
        etSearch.addTextChangedListener(searchTextWatcher);
        etSearch.setOnFocusChangeListener((v, hasFocus) -> updateSearchPinning());

        if (btnClearSearch != null) {
            btnClearSearch.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                etSearch.setText("");
            });
        }
    }

    private void updateSearchPinning() {
        if (cardSearch == null || !(cardSearch.getLayoutParams() instanceof AppBarLayout.LayoutParams)) {
            return;
        }
        boolean searchActive = etSearch != null
                && (etSearch.hasFocus() || (etSearch.getText() != null && etSearch.getText().length() > 0));
        AppBarLayout.LayoutParams lp = (AppBarLayout.LayoutParams) cardSearch.getLayoutParams();
        int targetFlags = searchActive
                ? 0
                : (AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL
                | AppBarLayout.LayoutParams.SCROLL_FLAG_ENTER_ALWAYS
                | AppBarLayout.LayoutParams.SCROLL_FLAG_SNAP);
        if (lp.getScrollFlags() != targetFlags) {
            lp.setScrollFlags(targetFlags);
            cardSearch.setLayoutParams(lp);
        }
        if (searchActive && appbarLayout != null) {
            appbarLayout.setExpanded(true, true);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.refreshNetworkStatus();
        }
        updatePillsVisibility();
    }

    private void updateEmptyStateBottomOffset() {
        if (emptySearchState == null || appbarLayout == null) return;
        int bottomOffset = Math.max(0, appbarLayout.getTotalScrollRange() + appBarVerticalOffset);
        if (emptySearchState.getPaddingBottom() != bottomOffset) {
            emptySearchState.setPadding(0, 0, 0, bottomOffset);
        }
    }

    private void updateEmptyState() {
        if (emptySearchState == null || rvContent == null) return;
        boolean isLoading = viewModel != null && Boolean.TRUE.equals(viewModel.getIsLoading().getValue());
        if (isLoading) {
            emptySearchState.setVisibility(View.GONE);
            rvContent.setVisibility(View.VISIBLE);
            return;
        }
        boolean hasQuery = viewModel != null && !viewModel.getSearchQuery().isEmpty();
        boolean isFilterActive = false;
        boolean isEmpty = false;
        if (viewModel != null) {
            BannersViewModel.DisplayMode mode = viewModel.getDisplayMode().getValue();
            isFilterActive = viewModel.isFilterActive();
            if (mode == BannersViewModel.DisplayMode.RERUNS) {
                List<CharacterRerunInfo> list = viewModel.getRerunList().getValue();
                isEmpty = list == null || list.isEmpty();
            } else {
                List<BannerScheduleItem> list = viewModel.getBannersList().getValue();
                isEmpty = list == null || list.isEmpty();
            }
        }
        if (isEmpty) {
            if (tvEmptyTitle != null) {
                tvEmptyTitle.setText(hasQuery ? R.string.search_no_results_title : R.string.banners_empty_title);
            }
            if (tvEmptyDesc != null) {
                tvEmptyDesc.setText(hasQuery ? R.string.search_no_results_desc : R.string.banners_empty_desc);
            }
            if (btnEmptyReset != null) {
                btnEmptyReset.setVisibility((hasQuery || isFilterActive) ? View.VISIBLE : View.GONE);
            }
            emptySearchState.setVisibility(View.VISIBLE);
            rvContent.setVisibility(View.GONE);
        } else {
            emptySearchState.setVisibility(View.GONE);
            rvContent.setVisibility(View.VISIBLE);
        }
    }

    private void updateMainBadge() {
        if (getActivity() instanceof ru.menshovanton.gachapoint.ui.main.MainActivityView) {
            ((ru.menshovanton.gachapoint.ui.main.MainActivityView) getActivity()).updatePromocodesBadge();
        }
    }

    private void updatePillsBadges() {
        if (viewModel != null) {
            viewModel.refreshBadgeGames();
        }
    }

    private void updatePillsVisibility() {
        if (rvGameTypes == null) return;
        List<GameType> enabled = getEnabledGames();
        ViewGroup root = (getView() instanceof ViewGroup) ? (ViewGroup) getView() : null;
        boolean isMultiGame = enabled.size() > 1;
        CarouselAnimator.setCarouselVisibility(rvGameTypes, root, isMultiGame);
        if (isMultiGame && pillsAdapter != null && viewModel != null) {
            CarouselAnimator.alignSelectedGame(rvGameTypes, pillsAdapter, viewModel.getSelectedGameType().getValue(), false);
        }
    }

    private void setupGamePills() {
        List<GameType> enabledGames = getEnabledGames();
        GameType current = viewModel.getSelectedGameType().getValue();
        if (current == null || !enabledGames.contains(current)) {
            current = !enabledGames.isEmpty() ? enabledGames.get(0) : GameType.GENSHIN;
            viewModel.selectGameType(current);
        }

        ru.menshovanton.gachapoint.ui.main.MainActivityView mainActivity =
                getActivity() instanceof ru.menshovanton.gachapoint.ui.main.MainActivityView
                        ? (ru.menshovanton.gachapoint.ui.main.MainActivityView) getActivity()
                        : null;

        pillsAdapter = new PillsAdapter(
                enabledGames,
                current,
                (gameType, position) -> {
                    HapticHelper.performClickHaptic(requireContext(), null);
                    CarouselAnimator.alignPositionToStart(rvGameTypes, position, true);
                    viewModel.selectGameType(gameType);
                    viewModel.markBannersAsViewed(gameType);
                },
                () -> ru.menshovanton.gachapoint.ui.main.GamesConfigBottomSheetDialog.show(requireContext(), () -> {
                    if (mainActivity != null) mainActivity.refreshGamesConfig();
                })
        );
        CarouselAnimator.setupItemAnimator(rvGameTypes);
        rvGameTypes.setAdapter(pillsAdapter);
        updatePillsBadges();
        updatePillsVisibility();
    }

    private void setupModeToggle() {
        toggleBannerMode.check(R.id.btn_tab_schedule);
        toggleBannerMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                HapticHelper.performClickHaptic(requireContext(), null);
                if (checkedId == R.id.btn_tab_schedule) {
                    viewModel.setDisplayMode(BannersViewModel.DisplayMode.SCHEDULE);
                    scheduleAdapter.submitList(viewModel.getBannersList().getValue());
                    rvContent.setAdapter(scheduleAdapter);
                } else if (checkedId == R.id.btn_tab_reruns) {
                    viewModel.setDisplayMode(BannersViewModel.DisplayMode.RERUNS);
                    rerunAdapter.submitList(viewModel.getRerunList().getValue());
                    rvContent.setAdapter(rerunAdapter);
                }
                updateFilterButtonTint();
                updateEmptyState();
            }
        });
    }

    private void setupFilters() {
        if (btnBannersFilter != null) {
            btnBannersFilter.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                showFilterBottomSheet();
            });
        }
        updateFilterButtonTint();
    }

    private void updateFilterButtonTint() {
        if (btnBannersFilter == null || viewModel == null || getContext() == null) return;
        boolean active = viewModel.isFilterActive();
        int tintColor = ContextCompat.getColor(requireContext(), active ? R.color.check : R.color.text_secondary);
        btnBannersFilter.setImageTintList(ColorStateList.valueOf(tintColor));
    }

    private void showFilterBottomSheet() {
        if (getContext() == null || viewModel == null) return;

        BottomSheetDialog dialog = new BottomSheetDialog(requireContext(), R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams") View sheetView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_banners_filter_sheet, null);
        dialog.setContentView(sheetView);

        View btnClose = sheetView.findViewById(R.id.btn_sheet_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        boolean isRerunsMode = viewModel.getDisplayMode().getValue() == BannersViewModel.DisplayMode.RERUNS;
        GameType gameType = viewModel.getSelectedGameType().getValue();

        TextView tvSectionCategory = sheetView.findViewById(R.id.tv_sheet_section_category);
        ChipGroup cgCategory = sheetView.findViewById(R.id.cg_sheet_banner_category);
        Chip chipCharacters = sheetView.findViewById(R.id.chip_sheet_characters);
        Chip chipWeapons = sheetView.findViewById(R.id.chip_sheet_weapons);

        ChipGroup cgScheduleStatus = sheetView.findViewById(R.id.cg_sheet_schedule_status);
        Chip chipScheduleAll = sheetView.findViewById(R.id.chip_sheet_schedule_all);
        Chip chipScheduleCurrent = sheetView.findViewById(R.id.chip_sheet_schedule_current);
        Chip chipScheduleFuture = sheetView.findViewById(R.id.chip_sheet_schedule_future);
        Chip chipSchedulePast = sheetView.findViewById(R.id.chip_sheet_schedule_past);

        ChipGroup cgRerunStatus = sheetView.findViewById(R.id.cg_sheet_rerun_status);
        Chip chipRerunAll = sheetView.findViewById(R.id.chip_sheet_rerun_all);
        Chip chipRerunActive = sheetView.findViewById(R.id.chip_sheet_rerun_active);
        Chip chipRerunOverdue = sheetView.findViewById(R.id.chip_sheet_rerun_overdue);
        Chip chipRerunNever = sheetView.findViewById(R.id.chip_sheet_rerun_never);

        MaterialButton btnReset = sheetView.findViewById(R.id.btn_reset_filters);
        MaterialButton btnApply = sheetView.findViewById(R.id.btn_apply_filters);

        if (isRerunsMode) {
            if (tvSectionCategory != null) tvSectionCategory.setVisibility(View.GONE);
            if (cgCategory != null) cgCategory.setVisibility(View.GONE);
            if (cgScheduleStatus != null) cgScheduleStatus.setVisibility(View.GONE);
            if (cgRerunStatus != null) cgRerunStatus.setVisibility(View.VISIBLE);

            BannersViewModel.RerunFilter rerunFilter = viewModel.getRerunFilter();
            if (rerunFilter == BannersViewModel.RerunFilter.ACTIVE && chipRerunActive != null) {
                chipRerunActive.setChecked(true);
            } else if (rerunFilter == BannersViewModel.RerunFilter.OVERDUE && chipRerunOverdue != null) {
                chipRerunOverdue.setChecked(true);
            } else if (rerunFilter == BannersViewModel.RerunFilter.NEVER && chipRerunNever != null) {
                chipRerunNever.setChecked(true);
            } else if (chipRerunAll != null) {
                chipRerunAll.setChecked(true);
            }
        } else {
            if (tvSectionCategory != null) tvSectionCategory.setVisibility(View.VISIBLE);
            if (cgCategory != null) cgCategory.setVisibility(View.VISIBLE);
            if (cgScheduleStatus != null) cgScheduleStatus.setVisibility(View.VISIBLE);
            if (cgRerunStatus != null) cgRerunStatus.setVisibility(View.GONE);

            if (chipCharacters != null) {
                chipCharacters.setText(gameType == GameType.ZZZ ? R.string.journal_filter_agents : R.string.journal_filter_characters);
            }
            if (chipWeapons != null) {
                if (gameType == GameType.HSR) {
                    chipWeapons.setText(R.string.journal_filter_light_cones);
                } else if (gameType == GameType.ZZZ) {
                    chipWeapons.setText(R.string.journal_filter_w_engines);
                } else {
                    chipWeapons.setText(R.string.journal_filter_weapons);
                }
            }

            if (viewModel.getScheduleCategory() == BannersViewModel.ScheduleCategory.WEAPONS) {
                if (chipWeapons != null) chipWeapons.setChecked(true);
            } else if (chipCharacters != null) {
                chipCharacters.setChecked(true);
            }

            BannersViewModel.ScheduleFilter scheduleFilter = viewModel.getScheduleFilter();
            if (scheduleFilter == BannersViewModel.ScheduleFilter.CURRENT && chipScheduleCurrent != null) {
                chipScheduleCurrent.setChecked(true);
            } else if (scheduleFilter == BannersViewModel.ScheduleFilter.FUTURE && chipScheduleFuture != null) {
                chipScheduleFuture.setChecked(true);
            } else if (scheduleFilter == BannersViewModel.ScheduleFilter.PAST && chipSchedulePast != null) {
                chipSchedulePast.setChecked(true);
            } else if (chipScheduleAll != null) {
                chipScheduleAll.setChecked(true);
            }
        }

        if (btnReset != null) {
            btnReset.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                if (isRerunsMode) {
                    if (chipRerunAll != null) chipRerunAll.setChecked(true);
                } else {
                    if (chipCharacters != null) chipCharacters.setChecked(true);
                    if (chipScheduleAll != null) chipScheduleAll.setChecked(true);
                }
            });
        }

        if (btnApply != null) {
            btnApply.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                if (isRerunsMode) {
                    BannersViewModel.RerunFilter selectedRerun = getSelectedRerun(cgRerunStatus);
                    viewModel.setRerunFilter(selectedRerun);
                } else {
                    BannersViewModel.ScheduleCategory selectedCategory = BannersViewModel.ScheduleCategory.CHARACTERS;
                    if (cgCategory != null && cgCategory.getCheckedChipId() == R.id.chip_sheet_weapons) {
                        selectedCategory = BannersViewModel.ScheduleCategory.WEAPONS;
                    }
                    BannersViewModel.ScheduleFilter selectedStatus = getSelectedStatus(cgScheduleStatus);
                    viewModel.setScheduleFilters(selectedCategory, selectedStatus);
                }
                updateFilterButtonTint();
                updateEmptyState();
                dialog.dismiss();
            });
        }

        dialog.show();
    }

    @NonNull
    private static BannersViewModel.ScheduleFilter getSelectedStatus(ChipGroup cgScheduleStatus) {
        BannersViewModel.ScheduleFilter selectedStatus = BannersViewModel.ScheduleFilter.ALL;
        if (cgScheduleStatus != null) {
            int checkedId = cgScheduleStatus.getCheckedChipId();
            if (checkedId == R.id.chip_sheet_schedule_current) {
                selectedStatus = BannersViewModel.ScheduleFilter.CURRENT;
            } else if (checkedId == R.id.chip_sheet_schedule_future) {
                selectedStatus = BannersViewModel.ScheduleFilter.FUTURE;
            } else if (checkedId == R.id.chip_sheet_schedule_past) {
                selectedStatus = BannersViewModel.ScheduleFilter.PAST;
            }
        }
        return selectedStatus;
    }

    @NonNull
    private static BannersViewModel.RerunFilter getSelectedRerun(ChipGroup cgRerunStatus) {
        BannersViewModel.RerunFilter selectedRerun = BannersViewModel.RerunFilter.ALL;
        if (cgRerunStatus != null) {
            int checkedId = cgRerunStatus.getCheckedChipId();
            if (checkedId == R.id.chip_sheet_rerun_active) {
                selectedRerun = BannersViewModel.RerunFilter.ACTIVE;
            } else if (checkedId == R.id.chip_sheet_rerun_overdue) {
                selectedRerun = BannersViewModel.RerunFilter.OVERDUE;
            } else if (checkedId == R.id.chip_sheet_rerun_never) {
                selectedRerun = BannersViewModel.RerunFilter.NEVER;
            }
        }
        return selectedRerun;
    }

    private void observeViewModel() {
        ru.menshovanton.gachapoint.ui.main.MainActivityView mainActivity =
                getActivity() instanceof ru.menshovanton.gachapoint.ui.main.MainActivityView
                        ? (ru.menshovanton.gachapoint.ui.main.MainActivityView) getActivity()
                        : null;
        if (mainActivity != null) {
            mainActivity.getMainActivityViewModel().getEnabledGamesLiveData().observe(getViewLifecycleOwner(), enabled -> {
                if (enabled == null || enabled.isEmpty()) return;
                GameType current = viewModel.getSelectedGameType().getValue();
                if (current == null || !enabled.contains(current)) {
                    current = enabled.get(0);
                    viewModel.selectGameType(current);
                }
                if (pillsAdapter != null) {
                    pillsAdapter.updateData(enabled, current);
                }
                updatePillsBadges();
                updatePillsVisibility();
            });
        }

        viewModel.getBannersList().observe(getViewLifecycleOwner(), banners -> {
            if (viewModel.getDisplayMode().getValue() == BannersViewModel.DisplayMode.SCHEDULE) {
                scheduleAdapter.submitList(banners);
                updateEmptyState();
            }
        });

        viewModel.getRerunList().observe(getViewLifecycleOwner(), reruns -> {
            rerunAdapter.submitList(reruns);
            updateEmptyState();
        });

        viewModel.getIsLoading().observe(getViewLifecycleOwner(), loading -> {
            if (srlBanners != null) {
                srlBanners.setRefreshing(Boolean.TRUE.equals(loading));
            }
            updateEmptyState();
        });

        viewModel.getIsOfflineNotice().observe(getViewLifecycleOwner(), offline -> {
            if (cardOfflineNotice != null) {
                cardOfflineNotice.setVisibility(Boolean.TRUE.equals(offline) ? View.VISIBLE : View.GONE);
            }
        });

        viewModel.getBadgeGames().observe(getViewLifecycleOwner(), badges -> {
            if (pillsAdapter != null) {
                pillsAdapter.setBadgeGames(badges);
            }
        });

        viewModel.getBadgeUpdatedEvent().observe(getViewLifecycleOwner(), v -> updateMainBadge());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (etSearch != null) {
            if (searchTextWatcher != null) {
                etSearch.removeTextChangedListener(searchTextWatcher);
                searchTextWatcher = null;
            }
            etSearch.setOnFocusChangeListener(null);
        }
        etSearch = null;
        btnClearSearch = null;
        btnBannersFilter = null;
        emptySearchState = null;
        appbarLayout = null;
        tvEmptyTitle = null;
        tvEmptyDesc = null;
        btnEmptyReset = null;
        cardSearch = null;
        if (srlBanners != null) {
            srlBanners.setOnChildScrollUpCallback(null);
            srlBanners.setOnRefreshListener(null);
            srlBanners = null;
        }
        cardOfflineNotice = null;
        if (rvContent != null) {
            rvContent.setAdapter(null);
            rvContent = null;
        }
        if (rvGameTypes != null) {
            rvGameTypes.setAdapter(null);
            rvGameTypes = null;
        }
        pillsAdapter = null;
        scheduleAdapter = null;
        rerunAdapter = null;
        toggleBannerMode = null;
    }
}
