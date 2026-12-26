package ru.menshovanton.gachapoint.ui.fragment.journal;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import ru.menshovanton.gachapoint.ui.common.UiMessageHelper;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.ui.common.AvatarImageLoader;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import java.util.HashSet;
import java.util.Set;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.ListPopupWindow;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import androidx.transition.ChangeBounds;
import androidx.transition.Fade;
import androidx.transition.TransitionManager;
import androidx.transition.TransitionSet;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import android.widget.ImageView;
import android.widget.LinearLayout;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.ui.common.BottomSheetHelper;
import ru.menshovanton.gachapoint.ui.common.ConfirmBottomSheetDialog;
import ru.menshovanton.gachapoint.ui.common.DatePickerBottomSheetDialog;
import ru.menshovanton.gachapoint.ui.common.HapticHelper;
import ru.menshovanton.gachapoint.ui.common.NoFilterArrayAdapter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;
import ru.menshovanton.gachapoint.domain.models.Pull;
import ru.menshovanton.gachapoint.ui.animation.CarouselAnimator;
import ru.menshovanton.gachapoint.ui.animation.NumberCountAnimator;
import ru.menshovanton.gachapoint.ui.fragment.journal.adapter.BannerPickerAdapter;
import ru.menshovanton.gachapoint.ui.fragment.journal.adapter.PullsAdapter;
import ru.menshovanton.gachapoint.ui.fragment.journal.dialog.BatchAddPullsBottomSheet;
import ru.menshovanton.gachapoint.ui.fragment.journal.dialog.ImportHistoryBottomSheet;
import ru.menshovanton.gachapoint.ui.main.GamesConfigBottomSheetDialog;
import ru.menshovanton.gachapoint.ui.main.MainActivityView;
import ru.menshovanton.gachapoint.ui.main.PillsAdapter;

public class JournalView extends Fragment {

    private JournalViewModel viewModel;
    private MainActivityView mainActivityView;

    private AppBarLayout appbarLayout;
    private View llAppBarContent;
    private PillsAdapter pillsAdapter;
    private LinearLayoutManager gameTypesLayoutManager;
    private RecyclerView rvGameTypes;

    private FloatingActionButton btnAdd;
    private FloatingActionButton btnScrollTop;
    private RecyclerView.OnScrollListener scrollListener;
    private View llHeaderRow;
    private ImageButton btnJournalSearch;
    private View viewFilterDot;
    private View llBannerHeaderRow;
    private View llBannerSelector;
    private TextView tvBannerSelector;
    private ImageView ivBannerChevron;
    private ListPopupWindow bannerListPopup;
    private ImageButton btnJournalImportExport;
    private View llSelectionBar;
    private TextView tvSelectionCount;
    private ImageButton btnCancelSelection;
    private ImageButton btnSelectAll;
    private ImageButton btnDeleteSelected;
    private RecyclerView recyclerView;
    private View emptyView;
    private View emptyContentView;
    private View cardBannerDashboard;
    private View cardSearch;
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private ImageButton btnJournalFilter;
    private View llStickyPityBar;
    private TextView tvStickyBannerName;
    private TextView tvStickyPity5Star;
    private TextView tvStickyPity4Star;
    private View llEmptyActions;
    private TextWatcher searchTextWatcher;
    private TextView tvEmptyTitle;
    private TextView tvEmptyDesc;
    private MaterialButton btnEmptyAddPulls;
    private MaterialButton btnEmptyImport;
    private LinearProgressIndicator progressBar;

    private TextView tvPity5StarCounter;
    private TextView tvLabel5Star;
    private LinearProgressIndicator progressPity5Star;
    private MaterialCardView badgePityStatus;
    private TextView tvPityStatusBadge;
    private TextView tvPity4StarCounter;
    private TextView tvLabel4Star;
    private LinearProgressIndicator progressPity4Star;

    private static final long CROSSFADE_OUT_DURATION_MS = 120L;
    private static final long CROSSFADE_IN_DURATION_MS = 150L;

    private PullsAdapter pullsAdapter;
    private SlideInItemAnimator slideInItemAnimator;
    private final Runnable restoreItemAnimatorRunnable = () -> {
        if (isAdded() && recyclerView != null && slideInItemAnimator != null && recyclerView.getItemAnimator() == null) {
            recyclerView.setItemAnimator(slideInItemAnimator);
        }
    };
    private String lastLoadedBannerKey = null;
    private GameType lastLoadedGameType = null;
    private String lastAppliedSearchQuery = "";
    private boolean isFirstLaunch = true;
    private long lastLoadedRevision = -1L;
    private boolean isSearchExpanded = false;
    private boolean isCrossfadingOut = false;
    private int switchGeneration = 0;
    private int appBarVerticalOffset = 0;

    public JournalView() {}

    public static JournalView newInstance() {
        return new JournalView();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mainActivityView = (MainActivityView) getActivity();
        viewModel = new ViewModelProvider(this).get(JournalViewModel.class);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mainActivityView = (MainActivityView) getActivity();
        isFirstLaunch = true;
        View view = inflater.inflate(R.layout.fragment_journal, container, false);

        appbarLayout = view.findViewById(R.id.appbar_journal);
        llAppBarContent = view.findViewById(R.id.ll_journal_appbar_content);
        cardBannerDashboard = view.findViewById(R.id.card_banner_dashboard);
        llHeaderRow = view.findViewById(R.id.ll_journal_header_row);
        btnJournalSearch = view.findViewById(R.id.btn_journal_search);
        viewFilterDot = view.findViewById(R.id.view_filter_dot);
        cardSearch = view.findViewById(R.id.card_journal_search);
        etSearch = view.findViewById(R.id.et_journal_search);
        btnClearSearch = view.findViewById(R.id.btn_clear_journal_search);
        btnJournalFilter = view.findViewById(R.id.btn_journal_filter);
        llStickyPityBar = view.findViewById(R.id.ll_sticky_pity_bar);
        tvStickyBannerName = view.findViewById(R.id.tv_sticky_banner_name);
        tvStickyPity5Star = view.findViewById(R.id.tv_sticky_pity_5star);
        tvStickyPity4Star = view.findViewById(R.id.tv_sticky_pity_4star);
        llEmptyActions = view.findViewById(R.id.ll_empty_actions);
        rvGameTypes = view.findViewById(R.id.rv_game_types);
        btnAdd = view.findViewById(R.id.btn_add);
        btnScrollTop = view.findViewById(R.id.btn_scroll_top);
        llBannerHeaderRow = view.findViewById(R.id.ll_banner_header_row);
        llBannerSelector = view.findViewById(R.id.ll_banner_selector);
        tvBannerSelector = view.findViewById(R.id.tv_banner_selector);
        ivBannerChevron = view.findViewById(R.id.iv_banner_chevron);
        btnJournalImportExport = view.findViewById(R.id.btn_journal_import_export);
        llSelectionBar = view.findViewById(R.id.ll_selection_bar);
        tvSelectionCount = view.findViewById(R.id.tv_selection_count);
        btnCancelSelection = view.findViewById(R.id.btn_cancel_selection);
        btnSelectAll = view.findViewById(R.id.btn_select_all);
        btnDeleteSelected = view.findViewById(R.id.btn_delete_selected);
        recyclerView = view.findViewById(R.id.rv_pulls_list);
        emptyView = view.findViewById(R.id.ll_empty_state);
        emptyContentView = view.findViewById(R.id.ll_empty_content);
        tvEmptyTitle = view.findViewById(R.id.tv_empty_title);
        tvEmptyDesc = view.findViewById(R.id.tv_empty_desc);
        btnEmptyAddPulls = view.findViewById(R.id.btn_empty_add_pulls);
        btnEmptyImport = view.findViewById(R.id.btn_empty_import);
        progressBar = view.findViewById(R.id.progress_loading);

        tvPity5StarCounter = view.findViewById(R.id.tv_pity_5star_counter);
        tvLabel5Star = view.findViewById(R.id.tv_label_5star);
        progressPity5Star = view.findViewById(R.id.progress_pity_5star);
        badgePityStatus = view.findViewById(R.id.badge_pity_status);
        tvPityStatusBadge = view.findViewById(R.id.tv_pity_status_badge);
        tvPity4StarCounter = view.findViewById(R.id.tv_pity_4star_counter);
        tvLabel4Star = view.findViewById(R.id.tv_label_4star);
        progressPity4Star = view.findViewById(R.id.progress_pity_4star);

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        recyclerView.setVisibility(View.VISIBLE);
        recyclerView.setAlpha(1f);
        recyclerView.setTranslationY(0f);
        emptyView.setVisibility(View.GONE);
        emptyView.setAlpha(0f);

        setupGameTypeSelector();
        setupRecyclerView();
        setupBannerSelector();
        setupSelectionBar();
        setupSearch();
        setupFilters();
        setupConfirmResultListeners();
        observeViewModel();

        btnAdd.setOnClickListener(v -> openBatchAddPullsSheet());
        btnScrollTop.setOnClickListener(v -> scrollToTop());

        if (cardBannerDashboard != null) {
            cardBannerDashboard.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                NavHostFragment.findNavController(this).navigate(R.id.action_journal_to_banners);
            });
        }

        if (btnEmptyAddPulls != null) {
            btnEmptyAddPulls.setOnClickListener(v -> openBatchAddPullsSheet());
        }
        if (btnEmptyImport != null) {
            btnEmptyImport.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                openImportExportSheet();
            });
        }

        if (btnJournalImportExport != null) {
            btnJournalImportExport.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                openImportExportSheet();
            });
        }

        if (llStickyPityBar != null) {
            llStickyPityBar.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                scrollToTop();
            });
        }

        if (appbarLayout != null) {
            appBarVerticalOffset = 0;
            appbarLayout.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                updateEmptyStateBottomOffset();
                updateStickyPityBarVisibility();
            });
            appbarLayout.addOnOffsetChangedListener((appBar, verticalOffset) -> {
                appBarVerticalOffset = verticalOffset;
                updateEmptyStateBottomOffset();
                updateStickyPityBarVisibility();
            });
        }
    }

    private void updateEmptyStateBottomOffset() {
        if (emptyView == null || appbarLayout == null) return;
        int bottomOffset = Math.max(0, appbarLayout.getTotalScrollRange() + appBarVerticalOffset);
        if (emptyView.getPaddingBottom() != bottomOffset) {
            emptyView.setPadding(0, 0, 0, bottomOffset);
        }
    }

    private void updateStickyPityBarVisibility() {
        if (llStickyPityBar == null || appbarLayout == null) return;
        int totalRange = appbarLayout.getTotalScrollRange();
        boolean listVisible = recyclerView != null && recyclerView.getVisibility() == View.VISIBLE;
        if (totalRange <= 0 || !listVisible) {
            llStickyPityBar.setAlpha(0f);
            llStickyPityBar.setClickable(false);
            llStickyPityBar.setFocusable(false);
            if (llStickyPityBar.getVisibility() != View.GONE) {
                llStickyPityBar.setVisibility(View.GONE);
            }
            return;
        }

        float progress = Math.min(1f, Math.max(0f, Math.abs(appBarVerticalOffset) / (float) totalRange));
        float barAlpha = Math.max(0f, Math.min(1f, (progress - 0.72f) / 0.28f));

        if (barAlpha > 0.01f) {
            if (llStickyPityBar.getVisibility() != View.VISIBLE) {
                llStickyPityBar.setVisibility(View.VISIBLE);
            }
            llStickyPityBar.setAlpha(barAlpha);
            boolean interactive = barAlpha > 0.5f;
            llStickyPityBar.setClickable(interactive);
            llStickyPityBar.setFocusable(interactive);
        } else {
            llStickyPityBar.setAlpha(0f);
            llStickyPityBar.setClickable(false);
            llStickyPityBar.setFocusable(false);
            if (llStickyPityBar.getVisibility() != View.GONE) {
                llStickyPityBar.setVisibility(View.GONE);
            }
        }
    }

    private void setupGameTypeSelector() {
        gameTypesLayoutManager = new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false);
        rvGameTypes.setLayoutManager(gameTypesLayoutManager);

        List<GameType> enabledGames = mainActivityView != null ? mainActivityView.getEnabledGames() : Collections.singletonList(GameType.GENSHIN);

        GameType currentType = mainActivityView != null ? mainActivityView.getSubType() : null;
        if (currentType == null || !enabledGames.contains(currentType)) {
            currentType = !enabledGames.isEmpty() ? enabledGames.get(0) : GameType.GENSHIN;
            if (mainActivityView != null) {
                mainActivityView.setSubType(currentType);
            }
        }

        boolean isInitialLoad = (lastLoadedRevision == -1L);
        boolean willSwitchGame = viewModel.getCurrentGameType() != currentType;
        viewModel.setGameType(currentType);
        if (isInitialLoad || willSwitchGame) {
            lastLoadedRevision = ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(requireContext()).getJournalRevision();
        }

        pillsAdapter = new PillsAdapter(
                enabledGames,
                currentType,
                (selectedGame, position) -> {
                    if (mainActivityView != null) {
                        mainActivityView.setSubType(selectedGame);
                    }
                    if (appbarLayout != null) {
                        appbarLayout.setExpanded(true, true);
                    }
                    if (btnScrollTop != null && btnScrollTop.getVisibility() == View.VISIBLE) {
                        btnScrollTop.hide();
                    }
                    if (etSearch != null) {
                        etSearch.setText("");
                    }
                    closeSearchBar(false);
                    viewModel.setGameType(selectedGame);
                    updateBannerSelector(selectedGame);
                    CarouselAnimator.alignPositionToStart(rvGameTypes, position, true);
                },
                () -> GamesConfigBottomSheetDialog.show(requireContext(), () -> {
                    if (mainActivityView != null) mainActivityView.refreshGamesConfig();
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

        GameType selectedGame = mainActivityView.getSubType();
        if (selectedGame == null || !enabled.contains(selectedGame)) {
            selectedGame = !enabled.isEmpty() ? enabled.get(0) : GameType.GENSHIN;
            mainActivityView.setSubType(selectedGame);
        }
        if (viewModel != null && viewModel.getCurrentGameType() != selectedGame) {
            viewModel.setGameType(selectedGame);
            updateBannerSelector(selectedGame);
        }
        if (pillsAdapter != null) {
            pillsAdapter.updateData(enabled, selectedGame);
            if (isMultiGame) {
                CarouselAnimator.alignSelectedGame(rvGameTypes, pillsAdapter, selectedGame, false);
            }
        }
    }

    private void setupConfirmResultListeners() {
        getParentFragmentManager().setFragmentResultListener(
                "journal_confirm_batch_delete",
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    if (!result.getBoolean(ConfirmBottomSheetDialog.RESULT_KEY_CONFIRMED, false)) return;
                    ArrayList<Integer> ids = result.getIntegerArrayList("ids");
                    if (ids != null && !ids.isEmpty()) {
                        pullsAdapter.clearSelection();
                        viewModel.deleteWishesBatch(ids);
                    }
                }
        );

        getParentFragmentManager().setFragmentResultListener(
                "journal_confirm_delete_pull",
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    if (!result.getBoolean(ConfirmBottomSheetDialog.RESULT_KEY_CONFIRMED, false)) return;
                    int pullId = result.getInt("pull_id", -1);
                    if (pullId != -1) {
                        if (activePullSheet != null && activePullSheet.isShowing()) {
                            activePullSheet.dismiss();
                        }
                        viewModel.deleteWish(pullId);
                    }
                }
        );
    }

    private void setupSelectionBar() {
        btnCancelSelection.setOnClickListener(v -> pullsAdapter.clearSelection());

        btnSelectAll.setOnClickListener(v -> pullsAdapter.selectAll());

        btnDeleteSelected.setOnClickListener(v -> {
            Set<Integer> selectedIds = pullsAdapter.getSelectedPullIds();
            if (selectedIds.isEmpty()) return;

            Bundle payload = new Bundle();
            payload.putIntegerArrayList("ids", new ArrayList<>(selectedIds));
            ConfirmBottomSheetDialog.newInstance(
                            "journal_confirm_batch_delete",
                            getString(R.string.delete_batch_confirm_title),
                            getString(R.string.delete_batch_confirm_message, selectedIds.size()),
                            getString(R.string.delete),
                            getString(R.string.cancel),
                            true,
                            payload)
                    .show(getParentFragmentManager(), "confirm_batch_delete");
        });
    }

    private ImportHistoryBottomSheet activeImportSheet;
    private BatchAddPullsBottomSheet activeBatchAddSheet;
    private BottomSheetDialog activePullSheet;

    private void openBatchAddPullsSheet() {
        if (!isAdded()) return;
        if (activeBatchAddSheet != null) {
            activeBatchAddSheet.dismiss();
        }
        activeBatchAddSheet = BatchAddPullsBottomSheet.show(requireContext(), getParentFragmentManager(), viewModel, 1);
    }
    private FrameLayout activePullSheetContainer;
    private Pull activeDetailsPull;
    private TextView activeDetailsPityView;

    private final androidx.activity.result.ActivityResultLauncher<String[]> openUigfFileLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(), uri -> {
                if (activeImportSheet != null && uri != null) {
                    activeImportSheet.onImportFileSelected(uri);
                }
            });

    private final androidx.activity.result.ActivityResultLauncher<String> createUigfFileLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (activeImportSheet != null && uri != null) {
                    activeImportSheet.onExportFileSelected(uri);
                }
            });

    private void openImportExportSheet() {
        if (getContext() == null) return;
        activeImportSheet = ImportHistoryBottomSheet.show(
                requireContext(),
                getViewLifecycleOwner(),
                viewModel,
                new ImportHistoryBottomSheet.FilePickerHost() {
                    @Override
                    public void launchOpenJsonDocument() {
                        openUigfFileLauncher.launch(new String[]{"application/json", "*/*"});
                    }

                    @Override
                    public void launchCreateJsonDocument(@NonNull String suggestedFileName) {
                        createUigfFileLauncher.launch(suggestedFileName);
                    }

                    @Override
                    public void onShowMessage(@NonNull String message) {
                        ru.menshovanton.gachapoint.ui.common.UiMessageHelper.show(JournalView.this, message);
                    }
                },
                () -> activeImportSheet = null
        );
    }

    private void updateSelectionUi(int selectedCount) {
        if (selectedCount > 0) {
            if (llSelectionBar.getVisibility() != View.VISIBLE) {
                llBannerHeaderRow.animate().cancel();
                llSelectionBar.animate().cancel();
                llBannerHeaderRow.animate().alpha(0f).setDuration(150).withEndAction(() -> {
                    if (!isAdded() || llBannerHeaderRow == null || llSelectionBar == null) return;
                    llBannerHeaderRow.setVisibility(View.GONE);
                    llSelectionBar.setAlpha(0f);
                    llSelectionBar.setVisibility(View.VISIBLE);
                    llSelectionBar.animate().alpha(1f).setDuration(150).start();
                }).start();
                btnAdd.hide();
            }
            tvSelectionCount.setText(getString(R.string.selected_count, selectedCount));
        } else {
            if (llSelectionBar.getVisibility() == View.VISIBLE) {
                llBannerHeaderRow.animate().cancel();
                llSelectionBar.animate().cancel();
                llSelectionBar.animate().alpha(0f).setDuration(150).withEndAction(() -> {
                    if (!isAdded() || llSelectionBar == null || llBannerHeaderRow == null) return;
                    llSelectionBar.setVisibility(View.GONE);
                    llBannerHeaderRow.setAlpha(0f);
                    llBannerHeaderRow.setVisibility(View.VISIBLE);
                    llBannerHeaderRow.animate().alpha(1f).setDuration(150).start();
                }).start();
                btnAdd.show();
            } else {
                llBannerHeaderRow.setVisibility(View.VISIBLE);
                llBannerHeaderRow.setAlpha(1f);
                llSelectionBar.setVisibility(View.GONE);
                btnAdd.show();
            }
        }
        updateAppBarScrollBehavior();
    }

    private boolean isHeaderLocked() {
        boolean searchHasText = etSearch != null && etSearch.getText() != null && etSearch.getText().length() > 0;
        boolean searchFocused = etSearch != null && etSearch.hasFocus();
        boolean selectionActive = pullsAdapter != null && pullsAdapter.isSelectionMode();
        return isSearchExpanded || searchHasText || searchFocused || selectionActive;
    }

    private void updateAppBarScrollBehavior() {
        if (llAppBarContent == null || !(llAppBarContent.getLayoutParams() instanceof AppBarLayout.LayoutParams)) {
            return;
        }
        boolean locked = isHeaderLocked();
        AppBarLayout.LayoutParams lp = (AppBarLayout.LayoutParams) llAppBarContent.getLayoutParams();
        int targetFlags = locked
                ? 0
                : (AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL
                | AppBarLayout.LayoutParams.SCROLL_FLAG_ENTER_ALWAYS
                | AppBarLayout.LayoutParams.SCROLL_FLAG_SNAP);
        if (lp.getScrollFlags() != targetFlags) {
            lp.setScrollFlags(targetFlags);
            llAppBarContent.setLayoutParams(lp);
        }
        if (locked && appbarLayout != null) {
            appbarLayout.setExpanded(true, true);
        }
    }

    private void setupSearch() {
        if (btnJournalSearch != null) {
            btnJournalSearch.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                openSearchBar();
            });
        }

        if (etSearch == null) return;
        searchTextWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int count, int after) {
                if (pullsAdapter != null && pullsAdapter.isSelectionMode()) {
                    pullsAdapter.clearSelection();
                }
                if (viewModel != null) {
                    viewModel.setSearchQuery(s != null ? s.toString() : "");
                }
                updateAppBarScrollBehavior();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        };
        etSearch.addTextChangedListener(searchTextWatcher);
        etSearch.setOnFocusChangeListener((v, hasFocus) -> updateAppBarScrollBehavior());

        if (btnClearSearch != null) {
            btnClearSearch.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                if (etSearch.getText() != null && etSearch.getText().length() > 0) {
                    etSearch.setText("");
                } else {
                    closeSearchBar(true);
                }
            });
        }
    }

    private void openSearchBar() {
        if (cardSearch == null || llHeaderRow == null || isSearchExpanded) return;
        isSearchExpanded = true;
        updateAppBarScrollBehavior();
        llHeaderRow.animate().cancel();
        cardSearch.animate().cancel();
        llHeaderRow.animate().alpha(0f).setDuration(140).withEndAction(() -> {
            if (!isAdded() || llHeaderRow == null || cardSearch == null) return;
            llHeaderRow.setVisibility(View.GONE);
            cardSearch.setAlpha(0f);
            cardSearch.setVisibility(View.VISIBLE);
            cardSearch.animate().alpha(1f).setDuration(160).withEndAction(() -> {
                if (isAdded() && etSearch != null) {
                    etSearch.requestFocus();
                    Context ctx = getContext();
                    if (ctx != null) {
                        InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) {
                            imm.showSoftInput(etSearch, 0);
                        }
                    }
                }
            }).start();
        }).start();
    }

    private void closeSearchBar(boolean animate) {
        if (cardSearch == null || llHeaderRow == null || !isSearchExpanded) return;
        isSearchExpanded = false;
        updateAppBarScrollBehavior();
        if (etSearch != null) {
            etSearch.clearFocus();
            Context ctx = getContext();
            if (ctx != null) {
                InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
                }
            }
        }
        llHeaderRow.animate().cancel();
        cardSearch.animate().cancel();
        if (!animate) {
            cardSearch.setVisibility(View.GONE);
            cardSearch.setAlpha(1f);
            llHeaderRow.setVisibility(View.VISIBLE);
            llHeaderRow.setAlpha(1f);
            return;
        }
        cardSearch.animate().alpha(0f).setDuration(140).withEndAction(() -> {
            if (!isAdded() || cardSearch == null || llHeaderRow == null) return;
            cardSearch.setVisibility(View.GONE);
            llHeaderRow.setAlpha(0f);
            llHeaderRow.setVisibility(View.VISIBLE);
            llHeaderRow.animate().alpha(1f).setDuration(160).start();
        }).start();
    }

    private void setupFilters() {
        if (btnJournalFilter != null) {
            btnJournalFilter.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                showFilterBottomSheet();
            });
        }
        updateFilterButtonTint();
    }

    private void updateFilterButtonTint() {
        if (btnJournalFilter == null || viewModel == null || getContext() == null) return;
        boolean active = viewModel.isFilterActive();
        int tintColor = ContextCompat.getColor(requireContext(), active ? R.color.check : R.color.text_secondary);
        btnJournalFilter.setImageTintList(ColorStateList.valueOf(tintColor));
        if (viewFilterDot != null) {
            viewFilterDot.setVisibility(active ? View.VISIBLE : View.GONE);
        }
    }

    private void showFilterBottomSheet() {
        if (getContext() == null || viewModel == null) return;

        BottomSheetDialog dialog = new BottomSheetDialog(requireContext(), R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams") View sheetView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_journal_filter_sheet, null);
        dialog.setContentView(sheetView);

        View btnClose = sheetView.findViewById(R.id.btn_sheet_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        GameType gameType = viewModel.getCurrentGameType();
        BannerInfo bannerInfo = viewModel.getCurrentBannerInfo();
        boolean isBangbooBanner = bannerInfo != null && bannerInfo.getType() == BannerType.BANGBOO;
        boolean isWeaponBanner = bannerInfo != null && bannerInfo.getType() == BannerType.WEAPON;

        Chip chip5Star = sheetView.findViewById(R.id.chip_sheet_5star);
        Chip chip4Star = sheetView.findViewById(R.id.chip_sheet_4star);
        Chip chip3Star = sheetView.findViewById(R.id.chip_sheet_3star);
        Chip chipCharacters = sheetView.findViewById(R.id.chip_sheet_characters);
        Chip chipWeapons = sheetView.findViewById(R.id.chip_sheet_weapons);
        Chip chipBangboo = sheetView.findViewById(R.id.chip_sheet_bangboo);
        Chip chipWin5050 = sheetView.findViewById(R.id.chip_sheet_win_5050);
        Chip chipLoss5050 = sheetView.findViewById(R.id.chip_sheet_loss_5050);
        Chip chipGuaranteed = sheetView.findViewById(R.id.chip_sheet_guaranteed);

        TextView tvSectionPity = sheetView.findViewById(R.id.tv_sheet_section_pity);
        ChipGroup cgPity = sheetView.findViewById(R.id.cg_sheet_pity);

        MaterialButton btnReset = sheetView.findViewById(R.id.btn_reset_filters);
        MaterialButton btnApply = sheetView.findViewById(R.id.btn_apply_filters);

        if (chip5Star != null) {
            chip5Star.setText(RareType.LEGENDARY.getDisplayRank(gameType, requireContext()));
        }
        if (chip4Star != null) {
            chip4Star.setText(RareType.EPIC.getDisplayRank(gameType, requireContext()));
        }
        if (chip3Star != null) {
            if (isBangbooBanner) {
                chip3Star.setVisibility(View.GONE);
            } else {
                chip3Star.setVisibility(View.VISIBLE);
                chip3Star.setText(RareType.COMMON.getDisplayRank(gameType, requireContext()));
            }
        }

        if (isBangbooBanner) {
            if (chipCharacters != null) chipCharacters.setVisibility(View.GONE);
            if (chipWeapons != null) chipWeapons.setVisibility(View.GONE);
            if (chipBangboo != null) {
                chipBangboo.setVisibility(View.VISIBLE);
                chipBangboo.setText(gameType == GameType.HI3 ? R.string.journal_filter_astralops : R.string.journal_filter_bangboo);
            }
        } else {
            if (chipBangboo != null) chipBangboo.setVisibility(View.GONE);
            if (chipCharacters != null) {
                chipCharacters.setVisibility(View.VISIBLE);
                chipCharacters.setText(gameType == GameType.ZZZ ? R.string.journal_filter_agents : R.string.journal_filter_characters);
            }
            if (chipWeapons != null) {
                chipWeapons.setVisibility(View.VISIBLE);
                if (gameType == GameType.HSR) {
                    chipWeapons.setText(R.string.journal_filter_light_cones);
                } else if (gameType == GameType.ZZZ) {
                    chipWeapons.setText(R.string.journal_filter_w_engines);
                } else {
                    chipWeapons.setText(R.string.journal_filter_weapons);
                }
            }
        }

        boolean hasFiftyFifty = bannerInfo != null && bannerInfo.hasFiftyFifty();
        if (tvSectionPity != null) {
            tvSectionPity.setVisibility(hasFiftyFifty ? View.VISIBLE : View.GONE);
        }
        if (cgPity != null) {
            cgPity.setVisibility(hasFiftyFifty ? View.VISIBLE : View.GONE);
        }
        if (hasFiftyFifty) {
            if (isWeaponBanner) {
                if (chipWin5050 != null) chipWin5050.setText(R.string.journal_filter_win_7525);
                if (chipLoss5050 != null) chipLoss5050.setText(R.string.journal_filter_loss_7525);
            } else {
                if (chipWin5050 != null) chipWin5050.setText(R.string.journal_filter_win_5050);
                if (chipLoss5050 != null) chipLoss5050.setText(R.string.journal_filter_loss_5050);
            }
        }

        Set<RareType> curRarities = viewModel.getSelectedRarities();
        if (chip5Star != null) chip5Star.setChecked(curRarities.contains(RareType.LEGENDARY));
        if (chip4Star != null) chip4Star.setChecked(curRarities.contains(RareType.EPIC));
        if (chip3Star != null && !isBangbooBanner) chip3Star.setChecked(curRarities.contains(RareType.COMMON));

        Set<String> curTypes = viewModel.getSelectedDropTypes();
        if (chipCharacters != null) chipCharacters.setChecked(curTypes.contains("CHARACTER"));
        if (chipWeapons != null) chipWeapons.setChecked(curTypes.contains("WEAPON"));
        if (chipBangboo != null) chipBangboo.setChecked(curTypes.contains("BANGBOO"));

        Set<PityStatus> curPity = viewModel.getSelectedPityStatuses();
        if (chipWin5050 != null) chipWin5050.setChecked(curPity.contains(PityStatus.WIN_50_50));
        if (chipLoss5050 != null) chipLoss5050.setChecked(curPity.contains(PityStatus.LOSS_50_50));
        if (chipGuaranteed != null) chipGuaranteed.setChecked(curPity.contains(PityStatus.GUARANTEED));

        if (btnReset != null) {
            btnReset.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                viewModel.resetFilters();
                updateFilterButtonTint();
                dialog.dismiss();
            });
        }

        if (btnApply != null) {
            btnApply.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);

                Set<RareType> newRarities = new HashSet<>();
                if (chip5Star != null && chip5Star.isChecked()) newRarities.add(RareType.LEGENDARY);
                if (chip4Star != null && chip4Star.isChecked()) newRarities.add(RareType.EPIC);
                if (chip3Star != null && !isBangbooBanner && chip3Star.isChecked()) newRarities.add(RareType.COMMON);

                Set<String> newTypes = new HashSet<>();
                if (isBangbooBanner) {
                    if (chipBangboo != null && chipBangboo.isChecked()) newTypes.add("BANGBOO");
                } else {
                    if (chipCharacters != null && chipCharacters.isChecked()) newTypes.add("CHARACTER");
                    if (chipWeapons != null && chipWeapons.isChecked()) newTypes.add("WEAPON");
                }

                Set<PityStatus> newPity = new HashSet<>();
                if (hasFiftyFifty) {
                    if (chipWin5050 != null && chipWin5050.isChecked()) newPity.add(PityStatus.WIN_50_50);
                    if (chipLoss5050 != null && chipLoss5050.isChecked()) newPity.add(PityStatus.LOSS_50_50);
                    if (chipGuaranteed != null && chipGuaranteed.isChecked()) newPity.add(PityStatus.GUARANTEED);
                }

                viewModel.setFilterCriteria(newRarities, newTypes, newPity);
                updateFilterButtonTint();
                dialog.dismiss();
            });
        }

        dialog.show();
    }

    private void setupRecyclerView() {
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        slideInItemAnimator = new SlideInItemAnimator();
        recyclerView.setItemAnimator(slideInItemAnimator);

        pullsAdapter = new PullsAdapter(requireContext());
        pullsAdapter.setMetadataProvider(new PullsAdapter.PullMetadataProvider() {
            @Override
            public String getPatchForDate(@NonNull GameType gameType, @NonNull String dateIso) {
                return viewModel != null ? viewModel.getPatchForDate(gameType, dateIso) : null;
            }

            @Override
            public String getItemIconUrl(@NonNull GameType gameType, @NonNull String itemName) {
                return viewModel != null ? viewModel.getItemIconUrl(gameType, itemName) : null;
            }
        });
        pullsAdapter.setOnItemClickListener(this::showPullDetailsDialog);
        pullsAdapter.setOnItemLongClickListener(pull -> {
            triggerHapticFeedback();
            pullsAdapter.startSelection(pull);
        });
        pullsAdapter.setOnSelectionChangedListener(this::updateSelectionUi);
        recyclerView.setAdapter(pullsAdapter);

        ItemTouchHelper itemTouchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean isLongPressDragEnabled() {
                return false;
            }

            @Override
            public boolean isItemViewSwipeEnabled() {
                return false;
            }

            @Override
            public int getMovementFlags(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                if (vh.getItemViewType() == PullsAdapter.VIEW_TYPE_HEADER) {
                    return 0;
                }
                if (pullsAdapter.isSelectionMode() && (viewModel == null || (viewModel.getSearchQuery().isEmpty() && !viewModel.isFilterActive()))) {
                    return makeMovementFlags(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0);
                }
                return 0;
            }

            @Override
            public boolean onMove(@NonNull RecyclerView rv,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                if (viewModel != null && (!viewModel.getSearchQuery().isEmpty() || viewModel.isFilterActive())) {
                    return false;
                }
                int from = viewHolder.getBindingAdapterPosition();
                int to = target.getBindingAdapterPosition();
                if (from != RecyclerView.NO_POSITION && to != RecyclerView.NO_POSITION) {
                    pullsAdapter.onItemMove(from, to);
                    return true;
                }
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
            }

            @Override
            public void onSelectedChanged(RecyclerView.ViewHolder viewHolder, int actionState) {
                super.onSelectedChanged(viewHolder, actionState);
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
                    recyclerView.setNestedScrollingEnabled(false);
                    triggerHapticFeedback();
                    if (viewHolder != null) {
                        viewHolder.itemView.setAlpha(0.85f);
                        viewHolder.itemView.setScaleX(1.02f);
                        viewHolder.itemView.setScaleY(1.02f);
                    }
                } else if (actionState == ItemTouchHelper.ACTION_STATE_IDLE) {
                    recyclerView.setNestedScrollingEnabled(true);
                }
            }

            @Override
            public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder viewHolder) {
                super.clearView(rv, viewHolder);
                viewHolder.itemView.setAlpha(1.0f);
                viewHolder.itemView.setScaleX(1.0f);
                viewHolder.itemView.setScaleY(1.0f);
                recyclerView.setNestedScrollingEnabled(true);
                viewModel.onPullsReordered(pullsAdapter.getCurrentPullsList());
            }
        });
        itemTouchHelper.attachToRecyclerView(recyclerView);
        pullsAdapter.setOnStartDragListener(vh -> {
            if (viewModel == null || viewModel.getSearchQuery().isEmpty()) {
                itemTouchHelper.startDrag(vh);
            }
        });

        scrollListener = new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                super.onScrolled(rv, dx, dy);
                LinearLayoutManager lm = (LinearLayoutManager) rv.getLayoutManager();
                boolean isSelection = pullsAdapter != null && pullsAdapter.isSelectionMode();
                if (!isSelection && btnAdd != null) {
                    if (dy > 8) {
                        if (btnAdd.isShown()) {
                            btnAdd.hide();
                        }
                    } else if (dy < -8 || !rv.canScrollVertically(-1)) {
                        if (!btnAdd.isShown()) {
                            btnAdd.show();
                        }
                    }
                }
                if (lm != null && btnScrollTop != null) {
                    int firstVisible = lm.findFirstVisibleItemPosition();
                    if (firstVisible >= 8 && dy < -8) {
                        if (!btnScrollTop.isShown()) {
                            btnScrollTop.show();
                        }
                    } else if (firstVisible < 8 || dy > 8) {
                        if (btnScrollTop.isShown()) {
                            btnScrollTop.hide();
                        }
                    }
                }
            }
        };
        recyclerView.addOnScrollListener(scrollListener);
    }

    public void scrollToTop() {
        if (recyclerView != null) {
            LinearLayoutManager lm = (LinearLayoutManager) recyclerView.getLayoutManager();
            if (lm != null) {
                int firstVisible = lm.findFirstVisibleItemPosition();
                if (firstVisible > 25) {
                    recyclerView.scrollToPosition(15);
                }
                recyclerView.smoothScrollToPosition(0);
            }
        }
        if (appbarLayout != null) {
            appbarLayout.setExpanded(true, true);
        }
        if (btnScrollTop != null && btnScrollTop.getVisibility() == View.VISIBLE) {
            btnScrollTop.hide();
        }
    }

    private void triggerHapticFeedback() {
        if (getView() != null) {
            getView().performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        GameType prevGame = viewModel != null ? viewModel.getCurrentGameType() : null;
        updatePillsVisibility();
        if (mainActivityView != null) {
            mainActivityView.setOnBottomNavReselectedListener(itemId -> {
                if (itemId == R.id.nav_journal) {
                    scrollToTop();
                }
            });
            if (mainActivityView.getSubType() != null) {
                List<GameType> enabled = mainActivityView.getEnabledGames();
                GameType current = mainActivityView.getSubType();
                if (!enabled.contains(current)) {
                    current = !enabled.isEmpty() ? enabled.get(0) : GameType.GENSHIN;
                    mainActivityView.setSubType(current);
                }
                if (viewModel != null && viewModel.getCurrentGameType() != current) {
                    viewModel.setGameType(current);
                    updateBannerSelector(current);
                }
            }
        }
        long currentRevision = ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(requireContext()).getJournalRevision();
        boolean switchedGame = viewModel != null && prevGame != viewModel.getCurrentGameType();
        if (switchedGame) {
            lastLoadedRevision = currentRevision;
        } else if (!isFirstLaunch && viewModel != null && currentRevision != lastLoadedRevision) {
            viewModel.refreshData(false);
            lastLoadedRevision = currentRevision;
        }
        isFirstLaunch = false;
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mainActivityView != null) {
            mainActivityView.setOnBottomNavReselectedListener(null);
        }
    }

    @Override
    public void onDestroyView() {
        if (recyclerView != null) {
            recyclerView.animate().cancel();
            if (scrollListener != null) {
                recyclerView.removeOnScrollListener(scrollListener);
                scrollListener = null;
            }
            recyclerView.setAdapter(null);
            recyclerView = null;
        }
        if (emptyView != null) {
            emptyView.animate().cancel();
        }
        if (emptyContentView != null) {
            emptyContentView.animate().cancel();
        }
        if (progressBar != null) {
            progressBar.animate().cancel();
        }
        if (llBannerHeaderRow != null) {
            llBannerHeaderRow.animate().cancel();
        }
        if (llSelectionBar != null) {
            llSelectionBar.animate().cancel();
        }
        if (llHeaderRow != null) {
            llHeaderRow.animate().cancel();
        }
        if (cardSearch != null) {
            cardSearch.animate().cancel();
        }
        if (ivBannerChevron != null) {
            ivBannerChevron.animate().cancel();
        }
        if (rvGameTypes != null) {
            rvGameTypes.setAdapter(null);
            rvGameTypes = null;
        }
        mainActivityView = null;
        pillsAdapter = null;
        gameTypesLayoutManager = null;
        appbarLayout = null;
        llAppBarContent = null;
        cardBannerDashboard = null;
        llHeaderRow = null;
        btnJournalSearch = null;
        viewFilterDot = null;
        llStickyPityBar = null;
        tvStickyBannerName = null;
        tvStickyPity5Star = null;
        tvStickyPity4Star = null;
        btnAdd = null;
        btnScrollTop = null;
        llBannerHeaderRow = null;
        if (bannerListPopup != null && bannerListPopup.isShowing()) {
            bannerListPopup.dismiss();
        }
        bannerListPopup = null;
        llBannerSelector = null;
        tvBannerSelector = null;
        ivBannerChevron = null;
        btnJournalImportExport = null;
        llSelectionBar = null;
        tvSelectionCount = null;
        btnCancelSelection = null;
        btnSelectAll = null;
        btnDeleteSelected = null;
        emptyView = null;
        emptyContentView = null;
        tvEmptyTitle = null;
        tvEmptyDesc = null;
        btnEmptyAddPulls = null;
        btnEmptyImport = null;
        llEmptyActions = null;
        if (etSearch != null) {
            if (searchTextWatcher != null) {
                etSearch.removeTextChangedListener(searchTextWatcher);
                searchTextWatcher = null;
            }
            etSearch.setOnFocusChangeListener(null);
        }
        etSearch = null;
        btnClearSearch = null;
        btnJournalFilter = null;
        cardSearch = null;
        progressBar = null;
        tvPity5StarCounter = null;
        tvLabel5Star = null;
        progressPity5Star = null;
        badgePityStatus = null;
        tvPityStatusBadge = null;
        tvPity4StarCounter = null;
        tvLabel4Star = null;
        progressPity4Star = null;
        if (activeImportSheet != null) {
            activeImportSheet.dismiss();
            activeImportSheet = null;
        }
        if (activeBatchAddSheet != null) {
            activeBatchAddSheet.dismiss();
            activeBatchAddSheet = null;
        }
        if (activePullSheet != null) {
            activePullSheet.dismiss();
            activePullSheet = null;
        }
        activePullSheetContainer = null;
        activeDetailsPull = null;
        activeDetailsPityView = null;
        if (recyclerView != null) {
            recyclerView.removeCallbacks(restoreItemAnimatorRunnable);
        }
        pullsAdapter = null;
        slideInItemAnimator = null;
        lastLoadedBannerKey = null;
        lastLoadedGameType = null;
        lastAppliedSearchQuery = "";
        isSearchExpanded = false;
        updateAppBarScrollBehavior();
        isCrossfadingOut = false;
        switchGeneration = 0;
        super.onDestroyView();
    }

    private void setupBannerSelector() {
        updateBannerSelector(viewModel.getCurrentGameType());

        if (llBannerSelector != null) {
            llBannerSelector.setOnClickListener(v -> {
                if (!isAdded()) return;
                HapticHelper.performClickHaptic(requireContext(), v);
                if (bannerListPopup != null && bannerListPopup.isShowing()) {
                    bannerListPopup.dismiss();
                    return;
                }
                List<BannerInfo> banners = viewModel.getVisibleBannersForCurrentGame();
                if (banners.isEmpty()) return;

                List<String> labels = new ArrayList<>(banners.size());
                String currentKey = viewModel.getCurrentBannerType();
                String currentLabel = null;
                for (BannerInfo banner : banners) {
                    String label = getString(banner.getLabelResId());
                    labels.add(label);
                    if (banner.getDbKey().equals(currentKey)) {
                        currentLabel = label;
                    }
                }

                bannerListPopup = new ListPopupWindow(requireContext());
                bannerListPopup.setAnchorView(llBannerSelector);
                bannerListPopup.setModal(true);
                bannerListPopup.setVerticalOffset(Math.round(4f * getResources().getDisplayMetrics().density));
                bannerListPopup.setBackgroundDrawable(ContextCompat.getDrawable(requireContext(), R.drawable.bg_dropdown_popup));

                NoFilterArrayAdapter<String> adapter = new NoFilterArrayAdapter<>(requireContext(), R.layout.item_dropdown_option, labels);
                if (currentLabel != null) {
                    adapter.setSelectedItem(currentLabel);
                }
                bannerListPopup.setAdapter(adapter);

                int minWidth = Math.round(200f * getResources().getDisplayMetrics().density);
                bannerListPopup.setWidth(Math.max(llBannerSelector.getWidth(), minWidth));

                bannerListPopup.setOnDismissListener(() -> {
                    if (ivBannerChevron != null) {
                        ivBannerChevron.animate().rotation(0f).setDuration(200L).start();
                    }
                });

                bannerListPopup.setOnItemClickListener((parent, itemView, position, id) -> {
                    if (position >= 0 && position < banners.size()) {
                        BannerInfo selected = banners.get(position);
                        String selectedLabel = labels.get(position);
                        if (tvBannerSelector != null) {
                            tvBannerSelector.setText(selectedLabel);
                        }
                        if (appbarLayout != null) {
                            appbarLayout.setExpanded(true, true);
                        }
                        if (btnScrollTop != null && btnScrollTop.getVisibility() == View.VISIBLE) {
                            btnScrollTop.hide();
                        }
                        if (etSearch != null) {
                            etSearch.setText("");
                        }
                        closeSearchBar(false);
                        viewModel.setBannerType(selected.getDbKey());
                        updateFilterButtonTint();
                    }
                    if (bannerListPopup != null) {
                        bannerListPopup.dismiss();
                    }
                });

                if (ivBannerChevron != null) {
                    ivBannerChevron.animate().rotation(180f).setDuration(200L).start();
                }
                bannerListPopup.show();
            });
        }
    }

    private void updateBannerSelector(GameType gameType) {
        if (gameType == null) return;
        String currentKey = viewModel.getCurrentBannerType();
        String currentLabel = gameType.getBannerLabel(requireContext(), currentKey);
        if (tvBannerSelector != null) {
            tvBannerSelector.setText(currentLabel);
        }
        updateEmptyState(gameType);
        updateFilterButtonTint();
    }

    private void updateEmptyState(GameType gameType) {
        if (gameType == null) return;
        if (tvEmptyTitle != null) {
            tvEmptyTitle.setText(gameType.getEmptyJournalTitleResId());
        }
        if (tvEmptyDesc != null) {
            tvEmptyDesc.setText(gameType.getEmptyJournalDescResId());
        }
    }

    @SuppressLint("SetTextI18n")
    private void updatePityTexts(@NonNull JournalViewModel.JournalUiState state, boolean animateNumbers) {
        if (getContext() == null) return;
        GameType gameType = state.gameType;
        BannerInfo bannerInfo = gameType.getBannerInfo(state.bannerType);
        String rank5 = RareType.LEGENDARY.getDisplayRank(gameType, requireContext());
        String rank4 = RareType.EPIC.getDisplayRank(gameType, requireContext());
        if (tvLabel5Star != null) {
            tvLabel5Star.setText(rank5);
        }
        if (tvLabel4Star != null) {
            tvLabel4Star.setText(rank4);
        }

        Preferences preferences = new Preferences(requireContext());
        int max5 = preferences.resolveDisplayMaxPity5Star(bannerInfo);
        int max4 = bannerInfo != null ? bannerInfo.getMaxPity4Star() : 10;

        int val5 = state.pity5Star;
        if (animateNumbers) {
            NumberCountAnimator.animateFraction(tvPity5StarCounter, val5, max5);
        } else {
            NumberCountAnimator.setImmediateFraction(tvPity5StarCounter, val5, max5);
        }
        if (tvPity5StarCounter != null) {
            int counterColorRes = val5 > max5 ? R.color.rare_legendary : R.color.text;
            tvPity5StarCounter.setTextColor(ContextCompat.getColor(requireContext(), counterColorRes));
        }
        if (progressPity5Star != null) {
            if (animateNumbers) {
                NumberCountAnimator.animateProgress(progressPity5Star, Math.min(val5, max5), max5);
            } else {
                NumberCountAnimator.setProgressImmediate(progressPity5Star, Math.min(val5, max5), max5);
            }
        }

        int val4 = state.pity4Star;
        if (animateNumbers) {
            NumberCountAnimator.animateFraction(tvPity4StarCounter, val4, max4);
        } else {
            NumberCountAnimator.setImmediateFraction(tvPity4StarCounter, val4, max4);
        }
        if (progressPity4Star != null) {
            if (animateNumbers) {
                NumberCountAnimator.animateProgress(progressPity4Star, Math.min(val4, max4), max4);
            } else {
                NumberCountAnimator.setProgressImmediate(progressPity4Star, Math.min(val4, max4), max4);
            }
        }

        if (tvStickyBannerName != null) {
            tvStickyBannerName.setText(getShortBannerLabel(gameType, state.bannerType));
        }
        if (tvStickyPity5Star != null) {
            tvStickyPity5Star.setText(getString(R.string.sticky_pity_counter_format, rank5, val5, max5));
        }
        if (tvStickyPity4Star != null) {
            tvStickyPity4Star.setText(getString(R.string.sticky_pity_counter_format, rank4, val4, max4));
        }

        boolean has5050 = bannerInfo != null && bannerInfo.hasFiftyFifty();
        if (has5050) {
            badgePityStatus.setVisibility(View.VISIBLE);
            if (state.isGuaranteed) {
                tvPityStatusBadge.setText(R.string.pity_status_guaranteed_short);
                badgePityStatus.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.badge_green_bg));
                tvPityStatusBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.checked));
            } else {
                tvPityStatusBadge.setText(R.string.pity_status_fifty_fifty_short);
                badgePityStatus.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.badge_gold_bg));
                tvPityStatusBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.rare_legendary));
            }
        } else {
            badgePityStatus.setVisibility(View.GONE);
        }
    }

    private String getShortBannerLabel(GameType gameType, String bannerKey) {
        String label = gameType.getBannerLabel(requireContext(), bannerKey);
        String trimmed = label.trim();
        if (trimmed.endsWith(" баннер")) {
            return trimmed.substring(0, trimmed.length() - " баннер".length()).trim();
        }
        if (trimmed.toLowerCase(Locale.ROOT).endsWith(" banner")) {
            return trimmed.substring(0, trimmed.length() - " banner".length()).trim();
        }
        return trimmed;
    }

    private void observeViewModel() {
        if (mainActivityView != null) {
            mainActivityView.getMainActivityViewModel().getEnabledGamesLiveData().observe(getViewLifecycleOwner(), games ->
                    updatePillsVisibility());
            mainActivityView.getMainActivityViewModel().getSubTypeLiveData().observe(getViewLifecycleOwner(), game -> {
                if (game == null) return;
                if (pillsAdapter != null) {
                    pillsAdapter.setSelectedGame(game);
                    CarouselAnimator.alignSelectedGame(rvGameTypes, pillsAdapter, game, rvGameTypes != null && rvGameTypes.isLaidOut());
                }
                if (viewModel != null && viewModel.getCurrentGameType() != game) {
                    viewModel.setGameType(game);
                    updateBannerSelector(game);
                }
            });
        }

        ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(requireContext())
                .getJournalRevisionLiveData()
                .observe(getViewLifecycleOwner(), rev -> {
                    if (rev != null && rev != lastLoadedRevision) {
                        lastLoadedRevision = rev;
                        if (viewModel != null) {
                            viewModel.refreshData(false);
                        }
                    }
                });

        viewModel.getIsLoadingLiveData().observe(getViewLifecycleOwner(), isLoading -> {
            if (Boolean.TRUE.equals(isLoading)) {
                progressBar.animate().cancel();
                progressBar.setAlpha(0f);
                progressBar.setVisibility(View.VISIBLE);
                progressBar.animate().alpha(1f).setDuration(120).start();
            } else {
                progressBar.animate().cancel();
                progressBar.animate().alpha(0f).setDuration(120).withEndAction(() -> {
                    if (isAdded() && progressBar != null) {
                        progressBar.setVisibility(View.GONE);
                    }
                }).start();
            }
        });

        viewModel.getUiStateLiveData().observe(getViewLifecycleOwner(), state -> {
            if (state == null) return;
            if (state.gameType != viewModel.getCurrentGameType()
                    || !Objects.equals(state.bannerType, viewModel.getCurrentBannerType())) {
                return;
            }

            if (state.isLoading) {
                if (lastLoadedGameType == null) {
                    emptyView.animate().cancel();
                    emptyView.setAlpha(0f);
                    emptyView.setVisibility(View.GONE);
                } else {
                    startCrossfadeOutIfNeeded();
                }
                updateStickyPityBarVisibility();
                return;
            }

            boolean isFirstReveal = (lastLoadedGameType == null);
            boolean bannerChanged = !Objects.equals(lastLoadedBannerKey, state.bannerType);
            boolean gameChanged = (lastLoadedGameType != null && lastLoadedGameType != state.gameType);
            boolean isContextSwitch = !isFirstReveal && (bannerChanged || gameChanged);

            if (isContextSwitch) {
                if (slideInItemAnimator != null) {
                    slideInItemAnimator.setInitialRevealEnabled(false);
                }
                if (isCrossfadingOut) {
                    return;
                }
                boolean hasVisibleList = recyclerView.getVisibility() == View.VISIBLE && recyclerView.getAlpha() > 0.01f;
                boolean hasVisibleEmpty = emptyView.getVisibility() == View.VISIBLE && emptyView.getAlpha() > 0.01f;
                if (hasVisibleList || hasVisibleEmpty) {
                    startCrossfadeOutIfNeeded();
                    return;
                }
                applyUiState(state, true);
                return;
            }

            if (isCrossfadingOut) {
                switchGeneration++;
                isCrossfadingOut = false;
                recyclerView.animate().cancel();
                emptyView.animate().cancel();
            }
            applyUiState(state, false);
        });

        viewModel.getCurrentBannerTypeLiveData().observe(getViewLifecycleOwner(), bannerKey -> {
            String label = viewModel.getCurrentGameType().getBannerLabel(requireContext(), bannerKey);
            if (tvBannerSelector != null) {
                tvBannerSelector.setText(label);
            }
        });

        viewModel.getHasSpecialBannerPullsLiveData().observe(getViewLifecycleOwner(), hasSpecial ->
                updateBannerSelector(viewModel.getCurrentGameType())
        );

        viewModel.getOpenDialogEvent().observe(getViewLifecycleOwner(), unused -> openBatchAddPullsSheet());
    }

    private void startCrossfadeOutIfNeeded() {
        if (isCrossfadingOut) {
            return;
        }
        boolean listVisible = recyclerView.getVisibility() == View.VISIBLE && recyclerView.getAlpha() > 0.01f;
        boolean emptyVisible = emptyView.getVisibility() == View.VISIBLE && emptyView.getAlpha() > 0.01f;
        if (!listVisible && !emptyVisible) {
            return;
        }
        isCrossfadingOut = true;
        final int gen = switchGeneration;
        if (listVisible) {
            recyclerView.animate().cancel();
            recyclerView.animate()
                    .alpha(0f)
                    .setDuration(CROSSFADE_OUT_DURATION_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> onCrossfadeOutComplete(gen))
                    .start();
        } else {
            emptyView.animate().cancel();
            emptyView.animate()
                    .alpha(0f)
                    .setDuration(CROSSFADE_OUT_DURATION_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> onCrossfadeOutComplete(gen))
                    .start();
        }
    }

    private void onCrossfadeOutComplete(int gen) {
        if (!isAdded() || recyclerView == null || emptyView == null || viewModel == null || gen != switchGeneration) {
            return;
        }
        isCrossfadingOut = false;
        JournalViewModel.JournalUiState latest = viewModel.getUiStateLiveData().getValue();
        if (latest == null
                || latest.isLoading
                || latest.gameType != viewModel.getCurrentGameType()
                || !Objects.equals(latest.bannerType, viewModel.getCurrentBannerType())) {
            return;
        }
        applyUiState(latest, true);
    }

    private void applyUiState(@NonNull JournalViewModel.JournalUiState state, boolean fromCrossfade) {
        boolean isEmpty = state.wishes.isEmpty();
        if (activePullSheet != null && activePullSheet.isShowing()
                && activeDetailsPull != null && activeDetailsPityView != null) {
            for (Pull p : state.wishes) {
                if (p.getId() == activeDetailsPull.getId()) {
                    activeDetailsPull = p;
                    RareType rt = RareType.from(p.getDropRare(), state.gameType);
                    int pityVal = (rt == RareType.EPIC) ? p.getPity4StarNumber() : p.getPityNumber();
                    activeDetailsPityView.setText(String.format(getString(R.string.pity_pull_at), pityVal));
                    break;
                }
            }
        }
        boolean hasAnyWishes = state.hasAnyWishes;
        boolean isFilteredEmpty = isEmpty && hasAnyWishes;

        if (btnJournalSearch != null) {
            btnJournalSearch.setVisibility(hasAnyWishes ? View.VISIBLE : View.GONE);
        }
        if (!hasAnyWishes && isSearchExpanded && (etSearch == null || etSearch.getText().length() == 0)) {
            closeSearchBar(false);
        }

        String currentBannerKey = state.bannerType;
        GameType currentGameType = state.gameType;
        String currentSearchQuery = viewModel != null ? viewModel.getSearchQuery() : "";
        boolean searchChanged = !Objects.equals(lastAppliedSearchQuery, currentSearchQuery);
        boolean wasRecyclerHidden = recyclerView.getVisibility() != View.VISIBLE;
        boolean disableItemAnimations = searchChanged || fromCrossfade || (wasRecyclerHidden && !isEmpty);
        boolean isFirstReveal = (lastLoadedGameType == null);
        boolean bannerChanged = !Objects.equals(lastLoadedBannerKey, currentBannerKey);
        boolean gameChanged = (lastLoadedGameType != null && lastLoadedGameType != currentGameType);
        int previousSize = pullsAdapter.getPullsCount();

        recyclerView.removeCallbacks(restoreItemAnimatorRunnable);
        if (disableItemAnimations) {
            RecyclerView.ItemAnimator currentAnimator = recyclerView.getItemAnimator();
            if (currentAnimator != null) {
                currentAnimator.endAnimations();
            }
            resetRecyclerChildrenTransforms();
            recyclerView.setItemAnimator(null);
        } else if (slideInItemAnimator != null) {
            if (recyclerView.getItemAnimator() == null) {
                recyclerView.setItemAnimator(slideInItemAnimator);
            }
            slideInItemAnimator.setInitialRevealEnabled(isFirstReveal && !isEmpty);
            slideInItemAnimator.setSuppressAddAnimations(false);
        }

        pullsAdapter.setCurrentGameType(currentGameType);

        List<Pull> newList = new ArrayList<>(state.wishes);
        pullsAdapter.submitList(newList, () -> {
            if (!isAdded() || recyclerView == null || emptyView == null || viewModel == null) {
                return;
            }
            JournalViewModel.JournalUiState latest = viewModel.getUiStateLiveData().getValue();
            if (latest == null
                    || latest.isLoading
                    || latest.gameType != currentGameType
                    || !Objects.equals(latest.bannerType, currentBannerKey)) {
                return;
            }

            if (slideInItemAnimator != null) {
                slideInItemAnimator.setSuppressAddAnimations(false);
            }

            lastLoadedBannerKey = currentBannerKey;
            lastLoadedGameType = currentGameType;
            lastAppliedSearchQuery = currentSearchQuery;
            progressBar.setVisibility(View.GONE);

            if (tvBannerSelector != null) {
                tvBannerSelector.setText(currentGameType.getBannerLabel(requireContext(), currentBannerKey));
            }
            if ((gameChanged || bannerChanged) && bannerListPopup != null && bannerListPopup.isShowing()) {
                bannerListPopup.dismiss();
            }

            boolean animatePity = !isFirstReveal && !bannerChanged && !gameChanged;
            updatePityTexts(state, animatePity);

            if (isEmpty) {
                RecyclerView.ItemAnimator activeAnimator = recyclerView.getItemAnimator();
                if (activeAnimator != null) {
                    activeAnimator.endAnimations();
                }
                if (isFilteredEmpty) {
                    tvEmptyTitle.setText(R.string.search_no_results_title);
                    tvEmptyDesc.setText(R.string.search_no_results_desc);
                    if (llEmptyActions != null) {
                        llEmptyActions.setVisibility(View.GONE);
                    }
                } else {
                    updateEmptyState(currentGameType);
                    if (llEmptyActions != null) {
                        llEmptyActions.setVisibility(View.VISIBLE);
                    }
                }
                recyclerView.animate().cancel();
                recyclerView.setAlpha(0f);
                recyclerView.setTranslationY(0f);
                recyclerView.setVisibility(View.GONE);
                if (emptyView.getVisibility() != View.VISIBLE || emptyView.getAlpha() < 0.99f) {
                    showEmptyStateAnimated();
                }
                if (appbarLayout != null) {
                    appbarLayout.setExpanded(true, true);
                    updateEmptyStateBottomOffset();
                }
                if (btnScrollTop != null && btnScrollTop.getVisibility() == View.VISIBLE) {
                    btnScrollTop.hide();
                }
            } else {
                emptyView.animate().cancel();
                emptyView.setAlpha(0f);
                emptyView.setVisibility(View.GONE);

                if (newList.size() > previousSize || bannerChanged || gameChanged) {
                    LinearLayoutManager lm = (LinearLayoutManager) recyclerView.getLayoutManager();
                    if (lm != null) {
                        lm.scrollToPositionWithOffset(0, 0);
                    }
                }

                recyclerView.setTranslationY(0f);
                if (fromCrossfade || (!isFirstReveal && (recyclerView.getVisibility() != View.VISIBLE || recyclerView.getAlpha() < 0.99f))) {
                    recyclerView.animate().cancel();
                    recyclerView.setAlpha(0f);
                    recyclerView.setVisibility(View.VISIBLE);
                    recyclerView.animate()
                            .alpha(1f)
                            .setDuration(CROSSFADE_IN_DURATION_MS)
                            .setInterpolator(new DecelerateInterpolator())
                            .setListener(null)
                            .start();
                } else if (isFirstReveal) {
                    recyclerView.animate().cancel();
                    recyclerView.setAlpha(1f);
                    recyclerView.setVisibility(View.VISIBLE);
                }
            }

            if (appbarLayout != null && appbarLayout.getLayoutParams() instanceof CoordinatorLayout.LayoutParams) {
                CoordinatorLayout.LayoutParams lp = (CoordinatorLayout.LayoutParams) appbarLayout.getLayoutParams();
                AppBarLayout.Behavior behavior = (AppBarLayout.Behavior) lp.getBehavior();
                if (behavior == null) {
                    behavior = new AppBarLayout.Behavior();
                    lp.setBehavior(behavior);
                }
                behavior.setDragCallback(new AppBarLayout.Behavior.DragCallback() {
                    @Override
                    public boolean canDrag(@NonNull AppBarLayout appBarLayout) {
                        return !isEmpty && !isHeaderLocked();
                    }
                });
            }

            updateStickyPityBarVisibility();
            if (disableItemAnimations && slideInItemAnimator != null) {
                recyclerView.post(restoreItemAnimatorRunnable);
            }
        });
    }

    private void resetRecyclerChildrenTransforms() {
        if (recyclerView == null) return;
        for (int i = 0; i < recyclerView.getChildCount(); i++) {
            View child = recyclerView.getChildAt(i);
            if (child != null) {
                child.animate().cancel();
                child.setAlpha(1f);
                child.setTranslationX(0f);
                child.setTranslationY(0f);
                child.setScaleX(1f);
                child.setScaleY(1f);
            }
        }
    }

    private void showEmptyStateAnimated() {
        emptyView.animate().cancel();
        emptyView.setAlpha(0f);
        emptyView.setVisibility(View.VISIBLE);

        if (emptyContentView != null) {
            emptyContentView.animate().cancel();
            emptyContentView.setScaleX(0.92f);
            emptyContentView.setScaleY(0.92f);
            emptyContentView.setAlpha(0f);
            emptyContentView.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(240)
                    .setInterpolator(new DecelerateInterpolator())
                    .setListener(null);
        }

        emptyView.animate()
                .alpha(1f)
                .setDuration(240)
                .setInterpolator(new DecelerateInterpolator())
                .setListener(null);
    }

    private boolean ensurePullSheet(@NonNull Context context) {
        if (activePullSheet != null && activePullSheet.isShowing() && activePullSheetContainer != null) {
            return true;
        }
        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        FrameLayout container = new FrameLayout(context);
        container.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        dialog.setContentView(container);
        BottomSheetHelper.applyImeInsets(dialog, container);

        dialog.setOnShowListener(d -> {
            BottomSheetDialog bsd = (BottomSheetDialog) d;
            FrameLayout bottomSheet = bsd.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                int maxHeight = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.8f);
                behavior.setMaxHeight(maxHeight);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });

        dialog.setOnDismissListener(d -> {
            if (activePullSheet == dialog) {
                activePullSheet = null;
                activePullSheetContainer = null;
                activeDetailsPull = null;
                activeDetailsPityView = null;
            }
        });
        activePullSheet = dialog;
        activePullSheetContainer = container;
        return false;
    }

    private void setPullSheetContent(@NonNull View nextView, boolean animateTransition) {
        if (activePullSheet == null || activePullSheetContainer == null) return;
        if (animateTransition) {
            FrameLayout bottomSheet = activePullSheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            ViewGroup target = bottomSheet != null ? bottomSheet : activePullSheetContainer;
            TransitionSet transition = new TransitionSet()
                    .addTransition(new ChangeBounds())
                    .addTransition(new Fade(Fade.IN | Fade.OUT))
                    .setDuration(240)
                    .setInterpolator(new AccelerateDecelerateInterpolator());
            TransitionManager.beginDelayedTransition(target, transition);
        }
        activePullSheetContainer.removeAllViews();
        activePullSheetContainer.addView(nextView);
        if (!activePullSheet.isShowing()) {
            activePullSheet.show();
        }
    }

    private void showPullDetailsDialog(@NonNull Pull pull) {
        showPullDetailsContent(pull, false);
    }

    @SuppressLint("SetTextI18n")
    private void showPullDetailsContent(@NonNull Pull pull, boolean animateTransition) {
        if (!isAdded()) return;
        Context context = requireContext();
        boolean isTransition = ensurePullSheet(context) || animateTransition;
        BottomSheetDialog dialog = activePullSheet;
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_pull_details, activePullSheetContainer, false);

        GameType currentGameType = viewModel.getCurrentGameType();

        MaterialCardView cardAvatar = view.findViewById(R.id.card_details_avatar);
        ImageView ivAvatar = view.findViewById(R.id.iv_details_avatar);
        TextView tvLetter = view.findViewById(R.id.tv_details_avatar_letter);
        TextView tvName = view.findViewById(R.id.tv_details_item_name);
        MaterialCardView cardRarity = view.findViewById(R.id.card_details_rarity_badge);
        TextView tvRarity = view.findViewById(R.id.tv_details_rarity);
        TextView tvPity = view.findViewById(R.id.tv_details_pity);
        MaterialCardView cardOutcome = view.findViewById(R.id.card_details_outcome);
        TextView tvOutcome = view.findViewById(R.id.tv_details_outcome);
        TextView tvBanner = view.findViewById(R.id.tv_details_banner_title);
        TextView tvDate = view.findViewById(R.id.tv_details_date);

        MaterialButton btnEdit = view.findViewById(R.id.btn_details_edit);
        MaterialButton btnDuplicate = view.findViewById(R.id.btn_details_duplicate);
        MaterialButton btnDelete = view.findViewById(R.id.btn_details_delete);
        ImageButton btnClose = view.findViewById(R.id.btn_details_close);

        activeDetailsPull = pull;
        activeDetailsPityView = tvPity;

        String name = pull.getDropType() != null ? pull.getDropType().trim() : "";
        tvName.setText(name);

        RareType rareType = RareType.from(pull.getDropRare(), currentGameType);
        if (rareType == RareType.LEGENDARY) {
            tvRarity.setText(RareType.LEGENDARY.getDisplayRank(currentGameType, context));
            tvRarity.setTextColor(ContextCompat.getColor(context, R.color.rare_legendary));
            cardRarity.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_gold_bg));
            cardAvatar.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_gold_bg));
            cardAvatar.setStrokeColor(ContextCompat.getColor(context, R.color.rare_legendary));
            tvLetter.setTextColor(ContextCompat.getColor(context, R.color.rare_legendary));
            tvPity.setText(String.format(getString(R.string.pity_pull_at), pull.getPityNumber()));
        } else if (rareType == RareType.EPIC) {
            tvRarity.setText(RareType.EPIC.getDisplayRank(currentGameType, context));
            tvRarity.setTextColor(ContextCompat.getColor(context, R.color.rare_epic));
            cardRarity.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_purple_bg));
            cardAvatar.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_purple_bg));
            cardAvatar.setStrokeColor(ContextCompat.getColor(context, R.color.rare_epic));
            tvLetter.setTextColor(ContextCompat.getColor(context, R.color.rare_epic));
            tvPity.setText(String.format(getString(R.string.pity_pull_at), pull.getPity4StarNumber()));
        } else {
            tvRarity.setText(RareType.COMMON.getDisplayRank(currentGameType, context));
            tvRarity.setTextColor(ContextCompat.getColor(context, R.color.check));
            cardRarity.setCardBackgroundColor(ContextCompat.getColor(context, R.color.pull_pity_badge_bg));
            cardAvatar.setCardBackgroundColor(ContextCompat.getColor(context, R.color.pull_pity_badge_bg));
            cardAvatar.setStrokeColor(ContextCompat.getColor(context, R.color.pull_row_stroke));
            tvLetter.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            tvPity.setText(String.format(getString(R.string.pity_pull_at), pull.getPityNumber()));
        }

        CatalogItem catalogItem = CatalogRepository.getInstance(context).findItemByName(currentGameType, name);
        String iconUrl = (catalogItem != null && catalogItem.getIconUrl() != null) ? catalogItem.getIconUrl().trim() : null;
        boolean showAvatar = (rareType == RareType.LEGENDARY || rareType == RareType.EPIC)
                && iconUrl != null && !iconUrl.isEmpty();
        if (showAvatar) {
            cardAvatar.setVisibility(View.VISIBLE);
            String letter = !name.isEmpty() ? String.valueOf(name.charAt(0)).toUpperCase(java.util.Locale.ROOT) : "•";
            tvLetter.setText(letter);
            AvatarImageLoader.loadAvatar(context, iconUrl, name, ivAvatar, tvLetter);
        } else {
            cardAvatar.setVisibility(View.GONE);
            if (tvName.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) tvName.getLayoutParams();
                lp.topMargin = 0;
                tvName.setLayoutParams(lp);
            }
        }

        BannerInfo bannerInfo = currentGameType.getBannerInfo(pull.getBannerType());
        boolean bannerHas5050 = bannerInfo != null && bannerInfo.hasFiftyFifty();
        PityStatus pityStatus = pull.getPityStatus();
        if (rareType == RareType.LEGENDARY && bannerHas5050) {
            if (pityStatus == null || pityStatus == PityStatus.NONE) {
                CatalogRepository catalogRepo = CatalogRepository.getInstance(context);
                boolean isStd = catalogRepo.isStandardFiveStar(currentGameType, name);
                pityStatus = isStd ? PityStatus.LOSS_50_50 : PityStatus.WIN_50_50;
            }
            cardOutcome.setVisibility(View.VISIBLE);
            tvOutcome.setText(pityStatus.getLabelResId());
            if (pityStatus == PityStatus.WIN_50_50) {
                cardOutcome.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_green_bg));
                cardOutcome.setStrokeColor(ContextCompat.getColor(context, R.color.checked));
                tvOutcome.setTextColor(ContextCompat.getColor(context, R.color.checked));
            } else if (pityStatus == PityStatus.LOSS_50_50) {
                cardOutcome.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_red_bg));
                cardOutcome.setStrokeColor(ContextCompat.getColor(context, R.color.missed));
                tvOutcome.setTextColor(ContextCompat.getColor(context, R.color.missed));
            } else {
                cardOutcome.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_blue_bg));
                cardOutcome.setStrokeColor(ContextCompat.getColor(context, R.color.check));
                tvOutcome.setTextColor(ContextCompat.getColor(context, R.color.check));
            }
        } else {
            cardOutcome.setVisibility(View.GONE);
        }

        DateTimeFormatter displayFormatter = DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.getDefault());
        DateTimeFormatter dbFormatter = DateTimeFormatter.ISO_LOCAL_DATE;
        if (pull.getDateTime() != null) {
            try {
                LocalDate date = LocalDate.parse(pull.getDateTime(), dbFormatter);
                tvDate.setText(date.format(displayFormatter));
            } catch (Exception e) {
                tvDate.setText(pull.getDateTime());
            }
        } else {
            tvDate.setText("");
        }

        String bannerLabel = currentGameType.getBannerLabel(context, pull.getBannerType());
        String patch = BannerScheduleRepository.getInstance(context).getPatchForDate(currentGameType, pull.getDateTime());
        if (patch != null && !patch.isEmpty()) {
            tvBanner.setText(bannerLabel + " • " + patch);
        } else {
            tvBanner.setText(bannerLabel);
        }

        btnEdit.setOnClickListener(v -> showEditPullContent(pull));

        btnDuplicate.setOnClickListener(v -> {
            viewModel.duplicatePull(pull);
            dialog.dismiss();
            UiMessageHelper.show(this, R.string.journal_duplicate_success);
            HapticHelper.performClickHaptic(context, btnDuplicate);
        });

        btnDelete.setOnClickListener(v -> {
            Bundle payload = new Bundle();
            payload.putInt("pull_id", pull.getId());
            ConfirmBottomSheetDialog.newInstance(
                            "journal_confirm_delete_pull",
                            getString(R.string.warning),
                            getString(R.string.delete_confirm_message),
                            getString(R.string.delete),
                            getString(R.string.cancel),
                            true,
                            payload)
                    .show(getParentFragmentManager(), "confirm_delete_pull");
        });

        btnClose.setOnClickListener(v -> dialog.dismiss());
        setPullSheetContent(view, isTransition);
    }

    private void showEditPullContent(@NonNull Pull pull) {
        if (!isAdded()) return;
        Context context = requireContext();
        ensurePullSheet(context);
        BottomSheetDialog dialog = activePullSheet;
        activeDetailsPityView = null;

        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_edit_pull_record, activePullSheetContainer, false);

        ImageButton btnBack = dialogView.findViewById(R.id.btn_edit_back);
        View cardSelectedDrop = dialogView.findViewById(R.id.card_selected_drop);
        ImageView ivDropAvatar = dialogView.findViewById(R.id.iv_selected_drop_avatar);
        TextView tvDropLetter = dialogView.findViewById(R.id.tv_selected_drop_letter);
        TextView tvDropName = dialogView.findViewById(R.id.tv_selected_drop_name);
        TextView tvDropRarity = dialogView.findViewById(R.id.tv_selected_drop_rarity);

        View llEditRaritySection = dialogView.findViewById(R.id.ll_edit_rarity_section);
        MaterialCardView cardRarityCommon = dialogView.findViewById(R.id.card_edit_rarity_common);
        TextView tvRarityCommon = dialogView.findViewById(R.id.tv_edit_rarity_common);
        MaterialCardView cardRarityEpic = dialogView.findViewById(R.id.card_edit_rarity_epic);
        TextView tvRarityEpic = dialogView.findViewById(R.id.tv_edit_rarity_epic);
        MaterialCardView cardRarityLegendary = dialogView.findViewById(R.id.card_edit_rarity_legendary);
        TextView tvRarityLegendary = dialogView.findViewById(R.id.tv_edit_rarity_legendary);

        View llPityStatusSection = dialogView.findViewById(R.id.ll_pity_status_section);
        MaterialCardView cardPityWin = dialogView.findViewById(R.id.card_pity_win);
        TextView tvPityWin = dialogView.findViewById(R.id.tv_pity_win);
        MaterialCardView cardPityLoss = dialogView.findViewById(R.id.card_pity_loss);
        TextView tvPityLoss = dialogView.findViewById(R.id.tv_pity_loss);
        MaterialCardView cardPityGuaranteed = dialogView.findViewById(R.id.card_pity_guaranteed);
        TextView tvPityGuaranteed = dialogView.findViewById(R.id.tv_pity_guaranteed);

        EditText editDate = dialogView.findViewById(R.id.tiet_edit_date);
        MaterialButton btnCopyPrevDate = dialogView.findViewById(R.id.btn_copy_prev_date);
        MaterialButton btnPickBannerDate = dialogView.findViewById(R.id.btn_pick_banner_date);
        MaterialButton btnSave = dialogView.findViewById(R.id.btn_save_pull);
        MaterialButton btnDelete = dialogView.findViewById(R.id.btn_dialog_delete);

        GameType currentGameType = viewModel.getCurrentGameType();
        CatalogRepository catalogRepo = CatalogRepository.getInstance(context);

        DateTimeFormatter displayFormatter = DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.getDefault());
        DateTimeFormatter dbFormatter = DateTimeFormatter.ISO_LOCAL_DATE;

        final LocalDate[] selectedDate = new LocalDate[1];
        try {
            selectedDate[0] = LocalDate.parse(pull.getDateTime(), dbFormatter);
        } catch (Exception e) {
            selectedDate[0] = LocalDate.now();
        }

        final BannerScheduleItem[] selectedBannerSchedule = new BannerScheduleItem[1];
        String currentBannerType = pull.getBannerType() != null ? pull.getBannerType() : viewModel.getCurrentBannerType();
        BannerInfo bannerInfo = currentGameType.getBannerInfo(currentBannerType);
        BannerType resolvedBannerType = bannerInfo != null ? bannerInfo.getType() : BannerType.EVENT;

        if (tvRarityCommon != null) {
            tvRarityCommon.setText(RareType.COMMON.getDisplayRank(currentGameType, context));
        }
        if (tvRarityEpic != null) {
            tvRarityEpic.setText(RareType.EPIC.getDisplayRank(currentGameType, context));
        }
        if (tvRarityLegendary != null) {
            tvRarityLegendary.setText(RareType.LEGENDARY.getDisplayRank(currentGameType, context));
        }
        if (cardRarityCommon != null) {
            cardRarityCommon.setVisibility(resolvedBannerType == BannerType.BANGBOO ? View.GONE : View.VISIBLE);
        }

        boolean bannerHas5050 = bannerInfo != null && bannerInfo.hasFiftyFifty();
        boolean isStandardBanner = resolvedBannerType == BannerType.STANDARD || resolvedBannerType == BannerType.BEGINNER;

        final String[] selectedDropName = {pull.getDropType() != null ? pull.getDropType().trim() : ""};
        final RareType[] selectedRareType = {RareType.from(pull.getDropRare(), currentGameType)};

        CatalogItem initialCatalogItem = catalogRepo.findItemByName(currentGameType, selectedDropName[0]);
        final String[] selectedIconUrl = {initialCatalogItem != null ? initialCatalogItem.getIconUrl() : null};
        final boolean[] isCustomDrop = {initialCatalogItem == null};

        PityStatus initStatus = pull.getPityStatus();
        if (initStatus == null || initStatus == PityStatus.NONE) {
            boolean isStd = catalogRepo.isStandardFiveStar(currentGameType, selectedDropName[0]);
            initStatus = isStd ? PityStatus.LOSS_50_50 : PityStatus.WIN_50_50;
        }
        final PityStatus[] selectedPityStatus = {initStatus};


        Runnable syncRarityToggle = () -> {
            if (llEditRaritySection != null) {
                llEditRaritySection.setVisibility(isCustomDrop[0] ? View.VISIBLE : View.GONE);
            }
            if (!isCustomDrop[0]) return;
            applySegmentStyle(cardRarityCommon, tvRarityCommon, selectedRareType[0] == RareType.COMMON,
                    R.color.badge_blue_bg, R.color.check, context);
            applySegmentStyle(cardRarityEpic, tvRarityEpic, selectedRareType[0] == RareType.EPIC,
                    R.color.badge_purple_bg, R.color.rare_epic, context);
            applySegmentStyle(cardRarityLegendary, tvRarityLegendary, selectedRareType[0] == RareType.LEGENDARY,
                    R.color.badge_gold_bg, R.color.rare_legendary, context);
        };

        Runnable syncOutcomeToggle = () -> {
            if (!bannerHas5050 || selectedRareType[0] != RareType.LEGENDARY) {
                if (llPityStatusSection != null) llPityStatusSection.setVisibility(View.GONE);
                return;
            }
            if (llPityStatusSection != null) llPityStatusSection.setVisibility(View.VISIBLE);
            applySegmentStyle(cardPityWin, tvPityWin, selectedPityStatus[0] == PityStatus.WIN_50_50,
                    R.color.badge_green_bg, R.color.checked, context);
            applySegmentStyle(cardPityLoss, tvPityLoss, selectedPityStatus[0] == PityStatus.LOSS_50_50,
                    R.color.badge_red_bg, R.color.missed, context);
            applySegmentStyle(cardPityGuaranteed, tvPityGuaranteed, selectedPityStatus[0] == PityStatus.GUARANTEED,
                    R.color.badge_blue_bg, R.color.check, context);
        };

        Runnable bindSelectedDropCard = () -> {
            String displayName = selectedDropName[0].isEmpty()
                    ? getString(R.string.default_pull_content)
                    : selectedDropName[0];
            if (tvDropName != null) tvDropName.setText(displayName);
            if (tvDropRarity != null) {
                tvDropRarity.setText(selectedRareType[0].getDisplayRank(currentGameType, context));
                int colorRes = selectedRareType[0] == RareType.LEGENDARY
                        ? R.color.rare_legendary
                        : (selectedRareType[0] == RareType.EPIC ? R.color.rare_epic : R.color.check);
                tvDropRarity.setTextColor(ContextCompat.getColor(context, colorRes));
            }
            if (ivDropAvatar != null && tvDropLetter != null) {
                String letter = !displayName.isEmpty()
                        ? String.valueOf(displayName.charAt(0)).toUpperCase(Locale.ROOT)
                        : "•";
                tvDropLetter.setText(letter);
                if (selectedIconUrl[0] != null && !selectedIconUrl[0].trim().isEmpty()) {
                    AvatarImageLoader.loadAvatar(context, selectedIconUrl[0], displayName, ivDropAvatar, tvDropLetter);
                } else {
                    ivDropAvatar.setVisibility(View.GONE);
                    tvDropLetter.setVisibility(View.VISIBLE);
                }
            }
            syncRarityToggle.run();
            syncOutcomeToggle.run();
        };

        java.util.function.Consumer<RareType> onRaritySelected = newRarity -> {
            if (selectedRareType[0] == newRarity) return;
            beginPullSheetTransition();
            selectedRareType[0] = newRarity;
            if (newRarity == RareType.LEGENDARY && bannerHas5050
                    && (selectedPityStatus[0] == null || selectedPityStatus[0] == PityStatus.NONE)) {
                Boolean isGuaranteed = viewModel.getIsGuaranteedLiveData().getValue();
                selectedPityStatus[0] = Boolean.TRUE.equals(isGuaranteed)
                        ? PityStatus.GUARANTEED
                        : PityStatus.WIN_50_50;
            }
            bindSelectedDropCard.run();
        };

        if (cardRarityCommon != null) {
            cardRarityCommon.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                onRaritySelected.accept(RareType.COMMON);
            });
        }
        if (cardRarityEpic != null) {
            cardRarityEpic.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                onRaritySelected.accept(RareType.EPIC);
            });
        }
        if (cardRarityLegendary != null) {
            cardRarityLegendary.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                onRaritySelected.accept(RareType.LEGENDARY);
            });
        }

        if (cardPityWin != null) {
            cardPityWin.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                selectedPityStatus[0] = PityStatus.WIN_50_50;
                syncOutcomeToggle.run();
            });
        }
        if (cardPityLoss != null) {
            cardPityLoss.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                selectedPityStatus[0] = PityStatus.LOSS_50_50;
                syncOutcomeToggle.run();
            });
        }
        if (cardPityGuaranteed != null) {
            cardPityGuaranteed.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                selectedPityStatus[0] = PityStatus.GUARANTEED;
                syncOutcomeToggle.run();
            });
        }

        bindSelectedDropCard.run();
        if (editDate != null) {
            editDate.setText(selectedDate[0].format(displayFormatter));
            editDate.setOnClickListener(v -> DatePickerBottomSheetDialog.show(
                    context,
                    selectedDate[0],
                    true,
                    date -> {
                        selectedDate[0] = date;
                        editDate.setText(selectedDate[0].format(displayFormatter));
                    }
            ));
        }

        if (btnCopyPrevDate != null) {
            boolean hasLatestPull = viewModel.getLatestPullDate() != null;
            btnCopyPrevDate.setEnabled(hasLatestPull);
            btnCopyPrevDate.setAlpha(hasLatestPull ? 1f : 0.45f);
            btnCopyPrevDate.setOnClickListener(v -> {
                LocalDate prevDate = viewModel.getLatestPullDate();
                if (prevDate != null) {
                    selectedDate[0] = prevDate;
                    if (editDate != null) editDate.setText(selectedDate[0].format(displayFormatter));
                    HapticHelper.performClickHaptic(context, btnCopyPrevDate);
                }
            });
        }

        if (btnPickBannerDate != null) {
            BannerScheduleRepository bannerRepo = BannerScheduleRepository.getInstance(context);
            boolean hasBanners = !bannerRepo.getBanners(currentGameType, resolvedBannerType).isEmpty()
                    || !bannerRepo.getBanners(currentGameType).isEmpty();
            btnPickBannerDate.setEnabled(hasBanners);
            btnPickBannerDate.setAlpha(hasBanners ? 1f : 0.45f);
            btnPickBannerDate.setOnClickListener(v ->
                    showBannerDatePickerContent(
                            currentGameType,
                            resolvedBannerType,
                            chosen -> {
                                selectedBannerSchedule[0] = chosen;
                                try {
                                    LocalDate start = LocalDate.parse(chosen.getStartDate(), dbFormatter);
                                    LocalDate end = LocalDate.parse(chosen.getEndDate(), dbFormatter);
                                    LocalDate now = LocalDate.now();
                                    if (!now.isBefore(start) && !now.isAfter(end)) {
                                        selectedDate[0] = now;
                                    } else {
                                        selectedDate[0] = start;
                                    }
                                } catch (Exception e) {
                                    selectedDate[0] = LocalDate.now();
                                }
                                if (editDate != null) editDate.setText(selectedDate[0].format(displayFormatter));
                                setPullSheetContent(dialogView, true);
                            },
                            () -> setPullSheetContent(dialogView, true)
                    ));
        }

        if (cardSelectedDrop != null) {
            cardSelectedDrop.setOnClickListener(v ->
                    showEditDropPickerContent(
                            currentGameType,
                            resolvedBannerType,
                            isStandardBanner,
                            selectedDate[0],
                            selectedBannerSchedule[0],
                            selectedRareType[0],
                            (name, rareType, iconUrl, isStandardFive, isCustom) -> {
                                selectedDropName[0] = name;
                                selectedRareType[0] = rareType;
                                selectedIconUrl[0] = iconUrl;
                                isCustomDrop[0] = isCustom;
                                if (rareType == RareType.LEGENDARY && bannerHas5050) {
                                    if (isStandardFive) {
                                        selectedPityStatus[0] = PityStatus.LOSS_50_50;
                                    } else if (selectedPityStatus[0] == PityStatus.LOSS_50_50) {
                                        Boolean isGuaranteed = viewModel.getIsGuaranteedLiveData().getValue();
                                        selectedPityStatus[0] = Boolean.TRUE.equals(isGuaranteed) ? PityStatus.GUARANTEED : PityStatus.WIN_50_50;
                                    }
                                }
                                bindSelectedDropCard.run();
                                setPullSheetContent(dialogView, true);
                            },
                            () -> setPullSheetContent(dialogView, true)
                    ));
        }

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> showPullDetailsContent(pull, true));
        }

        if (btnDelete != null) {
            btnDelete.setOnClickListener(v -> {
                Bundle payload = new Bundle();
                payload.putInt("pull_id", pull.getId());
                ConfirmBottomSheetDialog.newInstance(
                                "journal_confirm_delete_pull",
                                getString(R.string.warning),
                                getString(R.string.delete_confirm_message),
                                getString(R.string.delete),
                                getString(R.string.cancel),
                                true,
                                payload)
                        .show(getParentFragmentManager(), "confirm_delete_wish");
            });
        }

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                String dropType = selectedDropName[0].trim();
                String dropRare = selectedRareType[0].getDisplayRank(currentGameType, context);
                PityStatus finalStatus = (selectedRareType[0] == RareType.LEGENDARY && bannerHas5050)
                        ? selectedPityStatus[0]
                        : PityStatus.NONE;
                String finalDropType = dropType.isEmpty() ? getString(R.string.default_pull_content) : dropType;

                Pull previewPull = new Pull(
                        pull.getId(),
                        dropRare,
                        finalDropType,
                        selectedDate[0].toString(),
                        pull.getBannerType(),
                        selectedRareType[0] == RareType.LEGENDARY,
                        finalStatus,
                        pull.getOrderIndex(),
                        pull.getRecordId(),
                        pull.getUid(),
                        pull.getItemId()
                );
                previewPull.setPityNumber(pull.getPityNumber());
                previewPull.setPity4StarNumber(pull.getPity4StarNumber());

                viewModel.saveWishFromUi(
                        pull,
                        selectedDate[0],
                        finalDropType,
                        dropRare,
                        finalStatus
                );
                showPullDetailsContent(previewPull, true);
            });
        }

        setPullSheetContent(dialogView, true);
    }

    private interface OnEditDropPickedListener {
        void onPicked(@NonNull String name, @NonNull RareType rareType, @Nullable String iconUrl, boolean isStandardFive, boolean isCustom);
    }

    private void showEditDropPickerContent(@NonNull GameType gameType,
                                           @NonNull BannerType resolvedBannerType,
                                           boolean isStandardBanner,
                                           @NonNull LocalDate selectedDate,
                                           @Nullable BannerScheduleItem selectedBannerSchedule,
                                           @NonNull RareType currentRareType,
                                           @NonNull OnEditDropPickedListener listener,
                                           @NonNull Runnable onBack) {
        if (!isAdded()) return;
        Context context = requireContext();
        View pickerView = LayoutInflater.from(context).inflate(R.layout.dialog_edit_drop_picker, activePullSheetContainer, false);

        ImageButton btnBack = pickerView.findViewById(R.id.btn_edit_picker_back);
        EditText etSearch = pickerView.findViewById(R.id.et_edit_picker_search);
        ImageButton btnClearSearch = pickerView.findViewById(R.id.btn_edit_picker_search_clear);
        RecyclerView rvDrops = pickerView.findViewById(R.id.rv_edit_picker_drops);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> onBack.run());
        }

        CatalogRepository catalogRepo = CatalogRepository.getInstance(context);
        List<CatalogItem> catalogItems = catalogRepo.getItemsForGame(gameType);

        BannerScheduleItem activeBanner = null;
        if (!isStandardBanner && resolvedBannerType != BannerType.BANGBOO && resolvedBannerType != BannerType.SPECIAL) {
            DateTimeFormatter dbFormatter = DateTimeFormatter.ISO_LOCAL_DATE;
            if (selectedBannerSchedule != null) {
                try {
                    LocalDate start = LocalDate.parse(selectedBannerSchedule.getStartDate(), dbFormatter);
                    LocalDate end = LocalDate.parse(selectedBannerSchedule.getEndDate(), dbFormatter);
                    if (!selectedDate.isBefore(start) && !selectedDate.isAfter(end)) {
                        activeBanner = selectedBannerSchedule;
                    }
                } catch (Exception ignored) {}
            }
            if (activeBanner == null) {
                BannerScheduleRepository bannerRepo = BannerScheduleRepository.getInstance(context);
                activeBanner = bannerRepo.getBannerForDate(gameType, resolvedBannerType, selectedDate);
                if (activeBanner == null) {
                    activeBanner = bannerRepo.getCurrentBanner(gameType, resolvedBannerType);
                }
            }
        }

        boolean isWeaponBanner = resolvedBannerType == BannerType.WEAPON;
        boolean isCharacterBanner = resolvedBannerType == BannerType.EVENT;

        List<String> featuredFives = activeBanner != null
                ? activeBanner.getFeaturedFiveStars(context)
                : Collections.emptyList();
        List<String> featuredFours = activeBanner != null
                ? activeBanner.getFeaturedFourStars(context)
                : Collections.emptyList();

        List<EditPickerEntry> allEntries = new ArrayList<>();
        Set<String> addedNames = new HashSet<>();

        for (String featName : featuredFives) {
            CatalogItem featItem = catalogRepo.findItemByName(gameType, featName);
            if (featItem != null && featItem.isFiveStar() && addedNames.add(featItem.getName())) {
                allEntries.add(new EditPickerEntry(featItem, true, RareType.LEGENDARY));
            }
        }

        for (String fourName : featuredFours) {
            CatalogItem fourItem = catalogRepo.findItemByName(gameType, fourName);
            if (fourItem != null && fourItem.isFourStar() && addedNames.add(fourItem.getName())) {
                allEntries.add(new EditPickerEntry(fourItem, true, RareType.EPIC));
            }
        }

        List<CatalogItem> stdFiveChars = new ArrayList<>();
        List<CatalogItem> stdFiveOthers = new ArrayList<>();
        for (CatalogItem item : catalogItems) {
            if (item.isFiveStar() && item.isStandard()) {
                if (isCharacterBanner && !"CHARACTER".equalsIgnoreCase(item.getType())) continue;
                if (isWeaponBanner && !"WEAPON".equalsIgnoreCase(item.getType())) continue;
                if (addedNames.add(item.getName())) {
                    if ("CHARACTER".equalsIgnoreCase(item.getType())) {
                        stdFiveChars.add(item);
                    } else {
                        stdFiveOthers.add(item);
                    }
                }
            }
        }
        if (isWeaponBanner) {
            for (CatalogItem item : stdFiveOthers) allEntries.add(new EditPickerEntry(item, false, RareType.LEGENDARY));
            for (CatalogItem item : stdFiveChars) allEntries.add(new EditPickerEntry(item, false, RareType.LEGENDARY));
        } else {
            for (CatalogItem item : stdFiveChars) allEntries.add(new EditPickerEntry(item, false, RareType.LEGENDARY));
            for (CatalogItem item : stdFiveOthers) allEntries.add(new EditPickerEntry(item, false, RareType.LEGENDARY));
        }

        if (isStandardBanner || featuredFours.isEmpty()) {
            List<CatalogItem> stdFourChars = new ArrayList<>();
            List<CatalogItem> stdFourOthers = new ArrayList<>();
            for (CatalogItem item : catalogItems) {
                if (item.isFourStar() && item.isStandard() && addedNames.add(item.getName())) {
                    if ("CHARACTER".equalsIgnoreCase(item.getType())) {
                        stdFourChars.add(item);
                    } else {
                        stdFourOthers.add(item);
                    }
                }
            }
            if (isWeaponBanner) {
                for (CatalogItem item : stdFourOthers) allEntries.add(new EditPickerEntry(item, false, RareType.EPIC));
                for (CatalogItem item : stdFourChars) allEntries.add(new EditPickerEntry(item, false, RareType.EPIC));
            } else {
                for (CatalogItem item : stdFourChars) allEntries.add(new EditPickerEntry(item, false, RareType.EPIC));
                for (CatalogItem item : stdFourOthers) allEntries.add(new EditPickerEntry(item, false, RareType.EPIC));
            }
        }

        rvDrops.setLayoutManager(new LinearLayoutManager(context));
        EditPickerDropAdapter adapter = new EditPickerDropAdapter(context, gameType, new EditPickerDropAdapter.OnDropClickListener() {
            @Override
            public void onItemClick(@NonNull EditPickerEntry entry) {
                CatalogItem item = entry.item;
                listener.onPicked(item.getName(context), entry.rareType, item.getIconUrl(), item.isFiveStar() && item.isStandard(), false);
            }

            @Override
            public void onCustomClick(@NonNull String customName) {
                String trimmed = customName.trim();
                CatalogItem matched = catalogRepo.findItemByName(gameType, trimmed);
                if (matched != null) {
                    RareType rt = matched.isFiveStar() ? RareType.LEGENDARY : (matched.isFourStar() ? RareType.EPIC : RareType.COMMON);
                    listener.onPicked(matched.getName(context), rt, matched.getIconUrl(), matched.isFiveStar() && matched.isStandard(), false);
                } else {
                    listener.onPicked(trimmed, currentRareType, null, false, true);
                }
            }
        });
        rvDrops.setAdapter(adapter);

        Runnable applyFilter = () -> {
            String query = etSearch != null && etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
            String queryLower = query.toLowerCase(Locale.ROOT);
            List<EditPickerEntry> filtered = new ArrayList<>();
            boolean hasExact = false;
            for (EditPickerEntry entry : allEntries) {
                CatalogItem item = entry.item;
                boolean matches = queryLower.isEmpty()
                        || item.getName(context).toLowerCase(Locale.ROOT).contains(queryLower)
                        || item.getNameRu().toLowerCase(Locale.ROOT).contains(queryLower)
                        || item.getNameEn().toLowerCase(Locale.ROOT).contains(queryLower);
                if (!matches) {
                    for (String alias : item.getAliases()) {
                        if (alias.toLowerCase(Locale.ROOT).contains(queryLower)) {
                            matches = true;
                            break;
                        }
                    }
                }
                if (matches) {
                    filtered.add(entry);
                }
                if (!query.isEmpty() && (item.getName(context).equalsIgnoreCase(query) || item.getName().equalsIgnoreCase(query))) {
                    hasExact = true;
                }
            }
            String customAction = (!query.isEmpty() && !hasExact) ? query : null;
            adapter.submitList(filtered, customAction);
            rvDrops.scrollToPosition(0);
        };

        if (etSearch != null) {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    if (btnClearSearch != null) {
                        btnClearSearch.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
                    }
                    applyFilter.run();
                }
            });
        }
        if (btnClearSearch != null) {
            btnClearSearch.setOnClickListener(v -> {
                if (etSearch != null) etSearch.setText("");
            });
        }

        applyFilter.run();
        setPullSheetContent(pickerView, true);
    }

    private void showBannerDatePickerContent(@NonNull GameType gameType,
                                             @NonNull BannerType bannerType,
                                             @NonNull java.util.function.Consumer<BannerScheduleItem> onPicked,
                                             @NonNull Runnable onBack) {
        if (!isAdded()) return;
        Context ctx = requireContext();
        BannerScheduleRepository bannerRepo = BannerScheduleRepository.getInstance(ctx);
        List<BannerScheduleItem> banners = bannerRepo.getBanners(gameType, bannerType);
        if (banners.isEmpty()) {
            banners = bannerRepo.getBanners(gameType);
        }
        if (banners.isEmpty()) {
            return;
        }

        float density = ctx.getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, Math.round(8f * density), 0, Math.round(16f * density));

        View handle = new View(ctx);
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(
                ctx.getResources().getDimensionPixelSize(R.dimen.sheet_drag_handle_width),
                ctx.getResources().getDimensionPixelSize(R.dimen.sheet_drag_handle_height));
        handleLp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        handleLp.bottomMargin = Math.round(12f * density);
        handle.setBackgroundResource(R.drawable.sheet_drag_handle);
        root.addView(handle, handleLp);

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        header.setPadding(Math.round(16f * density), 0, Math.round(20f * density), Math.round(8f * density));

        ImageButton btnBack = new ImageButton(ctx);
        android.util.TypedValue outValue = new android.util.TypedValue();
        ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true);
        btnBack.setBackgroundResource(outValue.resourceId);
        btnBack.setContentDescription(getString(R.string.a11y_btn_back));
        int backPad = Math.round(9f * density);
        btnBack.setPadding(backPad, backPad, backPad, backPad);
        btnBack.setScaleType(ImageView.ScaleType.FIT_CENTER);
        btnBack.setImageResource(R.drawable.icon_left_arrow);
        btnBack.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.text)));
        btnBack.setOnClickListener(v -> onBack.run());
        int backSize = Math.round(40f * density);
        header.addView(btnBack, new LinearLayout.LayoutParams(backSize, backSize));

        TextView title = new TextView(ctx);
        title.setText(R.string.journal_banners_dialog_title);
        title.setTextColor(ContextCompat.getColor(ctx, R.color.text));
        title.setTextSize(18f);
        title.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(ctx, R.font.genshin_font), android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.setMarginStart(Math.round(4f * density));
        header.addView(title, titleLp);

        root.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        RecyclerView rvBanners = new RecyclerView(ctx);
        rvBanners.setLayoutManager(new LinearLayoutManager(ctx));
        rvBanners.setClipToPadding(false);
        rvBanners.setPadding(0, Math.round(4f * density), 0, Math.round(8f * density));
        root.addView(rvBanners, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        BannerPickerAdapter adapter = new BannerPickerAdapter(gameType, onPicked::accept);
        adapter.setItems(banners);
        rvBanners.setAdapter(adapter);

        setPullSheetContent(root, true);
    }

    private static class EditPickerEntry {
        final CatalogItem item;
        final boolean isFeatured;
        final RareType rareType;

        EditPickerEntry(@NonNull CatalogItem item, boolean isFeatured, @NonNull RareType rareType) {
            this.item = item;
            this.isFeatured = isFeatured;
            this.rareType = rareType;
        }
    }

    private static class EditPickerDropAdapter extends RecyclerView.Adapter<EditPickerDropAdapter.ViewHolder> {

        interface OnDropClickListener {
            void onItemClick(@NonNull EditPickerEntry entry);
            void onCustomClick(@NonNull String customName);
        }

        private final Context context;
        private final GameType gameType;
        private final OnDropClickListener listener;
        private final List<EditPickerEntry> entries = new ArrayList<>();
        @Nullable private String customActionName;

        EditPickerDropAdapter(@NonNull Context context, @NonNull GameType gameType, @NonNull OnDropClickListener listener) {
            this.context = context;
            this.gameType = gameType;
            this.listener = listener;
        }

        @SuppressLint("NotifyDataSetChanged")
        void submitList(@NonNull List<EditPickerEntry> newEntries, @Nullable String customActionName) {
            this.entries.clear();
            this.entries.addAll(newEntries);
            this.customActionName = customActionName;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_batch_picker_drop, parent, false);
            return new ViewHolder(v);
        }

        @SuppressLint("SetTextI18n")
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            boolean hasCustom = customActionName != null;
            if (hasCustom && position == 0) {
                String query = customActionName;
                holder.ivAvatar.setVisibility(View.GONE);
                holder.tvLetter.setVisibility(View.GONE);
                holder.ivCustomIcon.setVisibility(View.VISIBLE);
                holder.tvName.setText(context.getString(R.string.batch_picker_select_custom_format, query));
                holder.tvName.setTextColor(ContextCompat.getColor(context, R.color.check));
                holder.cardEventBadge.setVisibility(View.GONE);
                holder.row.setOnClickListener(v -> {
                    HapticHelper.performClickHaptic(context, holder.row);
                    listener.onCustomClick(query);
                });
            } else {
                int entryIndex = hasCustom ? position - 1 : position;
                EditPickerEntry entry = entries.get(entryIndex);
                CatalogItem item = entry.item;
                String itemName = item.getName(context);

                holder.ivCustomIcon.setVisibility(View.GONE);
                holder.tvName.setText(itemName);
                holder.tvName.setTextColor(ContextCompat.getColor(context, R.color.text));
                AvatarImageLoader.loadAvatar(context, item.getIconUrl(), itemName, holder.ivAvatar, holder.tvLetter);

                String rankLabel = entry.rareType.getDisplayRank(gameType, context);
                holder.cardEventBadge.setVisibility(View.VISIBLE);
                if (entry.rareType == RareType.LEGENDARY) {
                    holder.cardEventBadge.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_gold_bg));
                    holder.tvEventBadge.setTextColor(ContextCompat.getColor(context, R.color.rare_legendary));
                } else {
                    holder.cardEventBadge.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_purple_bg));
                    holder.tvEventBadge.setTextColor(ContextCompat.getColor(context, R.color.rare_epic));
                }
                if (entry.isFeatured) {
                    holder.tvEventBadge.setText(rankLabel + " • " + context.getString(R.string.batch_picker_event_badge));
                } else {
                    holder.tvEventBadge.setText(rankLabel);
                }

                holder.row.setOnClickListener(v -> {
                    HapticHelper.performClickHaptic(context, holder.row);
                    listener.onItemClick(entry);
                });
            }

            holder.divider.setVisibility(position < getItemCount() - 1 ? View.VISIBLE : View.GONE);
        }

        @Override
        public int getItemCount() {
            return entries.size() + (customActionName != null ? 1 : 0);
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final View row;
            final TextView tvName;
            final TextView tvLetter;
            final ImageView ivAvatar;
            final ImageView ivCustomIcon;
            final MaterialCardView cardEventBadge;
            final TextView tvEventBadge;
            final View divider;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                row = itemView.findViewById(R.id.ll_picker_drop_row);
                tvName = itemView.findViewById(R.id.tv_picker_drop_name);
                tvLetter = itemView.findViewById(R.id.tv_picker_drop_letter);
                ivAvatar = itemView.findViewById(R.id.iv_picker_drop_avatar);
                ivCustomIcon = itemView.findViewById(R.id.iv_picker_drop_custom_icon);
                cardEventBadge = itemView.findViewById(R.id.card_picker_drop_event_badge);
                tvEventBadge = itemView.findViewById(R.id.tv_picker_drop_event_badge);
                divider = itemView.findViewById(R.id.v_picker_drop_divider);
            }
        }
    }

    private void beginPullSheetTransition() {
        if (activePullSheet == null || activePullSheetContainer == null) return;
        FrameLayout bottomSheet = activePullSheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        ViewGroup target = bottomSheet != null ? bottomSheet : activePullSheetContainer;
        TransitionSet transition = new TransitionSet()
                .addTransition(new ChangeBounds())
                .addTransition(new Fade(Fade.IN | Fade.OUT))
                .setDuration(220)
                .setInterpolator(new AccelerateDecelerateInterpolator());
        TransitionManager.beginDelayedTransition(target, transition);
    }

    private void applySegmentStyle(@Nullable MaterialCardView card,
                                   @Nullable TextView label,
                                   boolean isSelected,
                                   int activeBgColorRes,
                                   int activeTextColorRes,
                                   @NonNull Context ctx) {
        if (card == null || label == null) return;
        if (isSelected) {
            card.setCardBackgroundColor(ContextCompat.getColor(ctx, activeBgColorRes));
            label.setTextColor(ContextCompat.getColor(ctx, activeTextColorRes));
        } else {
            card.setCardBackgroundColor(Color.TRANSPARENT);
            label.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
        }
    }

    private void applyOutcomeButtonStyle(MaterialButton button, boolean isChecked, int activeColor, Context ctx) {
        if (button == null) return;
        if (isChecked) {
            button.setBackgroundTintList(ColorStateList.valueOf(activeColor));
            button.setStrokeColor(ColorStateList.valueOf(activeColor));
            button.setTextColor(Color.WHITE);
        } else {
            button.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.pull_row_bg)));
            button.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.pull_row_stroke)));
            button.setTextColor(ContextCompat.getColor(ctx, R.color.text));
        }
    }

}
