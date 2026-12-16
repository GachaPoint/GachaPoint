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
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import java.util.HashSet;
import java.util.Set;
import android.widget.Button;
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

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import android.widget.ImageView;
import android.widget.LinearLayout;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.ui.common.BottomSheetHelper;
import ru.menshovanton.gachapoint.ui.common.HapticHelper;
import ru.menshovanton.gachapoint.ui.common.NoFilterArrayAdapter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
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
import ru.menshovanton.gachapoint.ui.fragment.journal.adapter.CatalogAutoCompleteAdapter;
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
    private String lastLoadedBannerKey = null;
    private GameType lastLoadedGameType = null;
    private boolean isFirstLaunch = true;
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
        View view = inflater.inflate(R.layout.fragment_journal, container, false);

        appbarLayout = view.findViewById(R.id.appbar_journal);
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
        observeViewModel();

        btnAdd.setOnClickListener(v -> BatchAddPullsBottomSheet.show(requireContext(), getParentFragmentManager(), viewModel, 1));
        btnScrollTop.setOnClickListener(v -> scrollToTop());

        if (cardBannerDashboard != null) {
            cardBannerDashboard.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(requireContext(), v);
                NavHostFragment.findNavController(this).navigate(R.id.action_journal_to_banners);
            });
        }

        if (btnEmptyAddPulls != null) {
            btnEmptyAddPulls.setOnClickListener(v -> BatchAddPullsBottomSheet.show(requireContext(), getParentFragmentManager(), viewModel, 1));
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

        GameType currentType = (mainActivityView != null && mainActivityView.getSubType() != null)
                ? mainActivityView.getSubType()
                : GameType.GENSHIN;

        List<GameType> enabledGames = mainActivityView != null ? mainActivityView.getEnabledGames() : Collections.singletonList(GameType.GENSHIN);

        viewModel.setGameType(currentType);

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

        if (!isMultiGame) {
            GameType monoGame = !enabled.isEmpty() ? enabled.get(0) : GameType.GENSHIN;
            if (mainActivityView.getSubType() != monoGame) {
                mainActivityView.setSubType(monoGame);
            }
            if (viewModel != null && viewModel.getCurrentGameType() != monoGame) {
                viewModel.setGameType(monoGame);
                updateBannerSelector(monoGame);
            }
        }
        if (pillsAdapter != null) {
            pillsAdapter.updateData(enabled, mainActivityView.getSubType());
            if (isMultiGame) {
                CarouselAnimator.alignSelectedGame(rvGameTypes, pillsAdapter, mainActivityView.getSubType(), false);
            }
        }
    }

    private void setupSelectionBar() {
        btnCancelSelection.setOnClickListener(v -> pullsAdapter.clearSelection());

        btnSelectAll.setOnClickListener(v -> pullsAdapter.selectAll());

        btnDeleteSelected.setOnClickListener(v -> {
            Set<Integer> selectedIds = pullsAdapter.getSelectedPullIds();
            if (selectedIds.isEmpty()) return;

            Context contextThemeWrapper = new ContextThemeWrapper(requireContext(), R.style.Dialog_GachaPoint_AlertDialog);
            androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(contextThemeWrapper, R.style.Dialog_GachaPoint_AlertDialog)
                    .setTitle(R.string.delete_batch_confirm_title)
                    .setMessage(getString(R.string.delete_batch_confirm_message, selectedIds.size()))
                    .setPositiveButton(R.string.delete, (d, which) -> {
                        pullsAdapter.clearSelection();
                        viewModel.deleteWishesBatch(new ArrayList<>(selectedIds));
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .create();

            dialog.setOnShowListener(d -> {
                Button btnPositive = dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE);
                if (btnPositive != null) {
                    btnPositive.setTextColor(ContextCompat.getColor(requireContext(), R.color.missed));
                }
            });
            dialog.show();
        });
    }

    private ImportHistoryBottomSheet activeImportSheet;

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
            }

            @Override
            public void afterTextChanged(Editable s) {}
        };
        etSearch.addTextChangedListener(searchTextWatcher);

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
        llHeaderRow.animate().cancel();
        cardSearch.animate().cancel();
        llHeaderRow.animate().alpha(0f).setDuration(140).withEndAction(() -> {
            if (llHeaderRow == null || cardSearch == null) return;
            llHeaderRow.setVisibility(View.GONE);
            cardSearch.setAlpha(0f);
            cardSearch.setVisibility(View.VISIBLE);
            cardSearch.animate().alpha(1f).setDuration(160).withEndAction(() -> {
                if (etSearch != null) {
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
            if (cardSearch == null || llHeaderRow == null) return;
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
                if (lm != null && btnScrollTop != null) {
                    int firstVisible = lm.findFirstVisibleItemPosition();
                    if (firstVisible >= 8) {
                        if (btnScrollTop.getVisibility() != View.VISIBLE) {
                            btnScrollTop.show();
                        }
                    } else {
                        if (btnScrollTop.getVisibility() == View.VISIBLE) {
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
        updatePillsVisibility();
        if (mainActivityView != null) {
            mainActivityView.setOnBottomNavReselectedListener(itemId -> {
                if (itemId == R.id.nav_journal) {
                    scrollToTop();
                }
            });
            if (mainActivityView.getSubType() != null) {
                GameType current = mainActivityView.getSubType();
                if (viewModel != null && viewModel.getCurrentGameType() != current) {
                    viewModel.setGameType(current);
                    updateBannerSelector(current);
                }
            }
        }
        if (!isFirstLaunch && viewModel != null) {
            viewModel.refreshData(false);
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
        if (rvGameTypes != null) {
            rvGameTypes.setAdapter(null);
            rvGameTypes = null;
        }
        mainActivityView = null;
        pillsAdapter = null;
        gameTypesLayoutManager = null;
        appbarLayout = null;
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
        if (etSearch != null && searchTextWatcher != null) {
            etSearch.removeTextChangedListener(searchTextWatcher);
            searchTextWatcher = null;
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
        activeImportSheet = null;
        pullsAdapter = null;
        slideInItemAnimator = null;
        lastLoadedBannerKey = null;
        lastLoadedGameType = null;
        isSearchExpanded = false;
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

        viewModel.getIsLoadingLiveData().observe(getViewLifecycleOwner(), isLoading -> {
            if (Boolean.TRUE.equals(isLoading)) {
                progressBar.animate().cancel();
                progressBar.setAlpha(0f);
                progressBar.setVisibility(View.VISIBLE);
                progressBar.animate().alpha(1f).setDuration(120).start();
            } else {
                progressBar.animate().cancel();
                progressBar.animate().alpha(0f).setDuration(120).withEndAction(() -> progressBar.setVisibility(View.GONE)).start();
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

        viewModel.getOpenDialogEvent().observe(getViewLifecycleOwner(), unused ->
                BatchAddPullsBottomSheet.show(requireContext(), getParentFragmentManager(), viewModel, 1)
        );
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
        boolean isFirstReveal = (lastLoadedGameType == null);
        boolean bannerChanged = !Objects.equals(lastLoadedBannerKey, currentBannerKey);
        boolean gameChanged = (lastLoadedGameType != null && lastLoadedGameType != currentGameType);
        int previousSize = pullsAdapter.getPullsCount();

        if (slideInItemAnimator != null) {
            slideInItemAnimator.setInitialRevealEnabled(isFirstReveal && !isEmpty);
            slideInItemAnimator.setSuppressAddAnimations(fromCrossfade);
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
            progressBar.setVisibility(View.GONE);

            boolean animatePity = !isFirstReveal && !bannerChanged && !gameChanged;
            updatePityTexts(state, animatePity);

            if (isEmpty) {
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
                        return !isEmpty;
                    }
                });
            }

            updateStickyPityBarVisibility();
        });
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

    @SuppressLint("SetTextI18n")
    private void showPullDetailsDialog(@NonNull Pull pull) {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext(), R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams") View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_pull_details, null);
        dialog.setContentView(view);

        BottomSheetHelper.applyImeInsets(dialog, view);

        dialog.setOnShowListener(d -> {
            BottomSheetDialog bsd = (BottomSheetDialog) d;
            android.widget.FrameLayout bottomSheet = bsd.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior<android.widget.FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });

        GameType currentGameType = viewModel.getCurrentGameType();
        Context context = requireContext();

        MaterialCardView cardAvatar = view.findViewById(R.id.card_details_avatar);
        ImageView ivAvatar = view.findViewById(R.id.iv_details_avatar);
        TextView tvLetter = view.findViewById(R.id.tv_details_avatar_letter);
        TextView tvName = view.findViewById(R.id.tv_details_item_name);
        MaterialCardView cardRarity = view.findViewById(R.id.card_details_rarity_badge);
        TextView tvRarity = view.findViewById(R.id.tv_details_rarity);
        MaterialCardView cardPity = view.findViewById(R.id.card_details_pity_badge);
        TextView tvPity = view.findViewById(R.id.tv_details_pity);
        MaterialCardView cardOutcome = view.findViewById(R.id.card_details_outcome);
        TextView tvOutcome = view.findViewById(R.id.tv_details_outcome);
        TextView tvBanner = view.findViewById(R.id.tv_details_banner_title);
        TextView tvDate = view.findViewById(R.id.tv_details_date);

        MaterialButton btnEdit = view.findViewById(R.id.btn_details_edit);
        MaterialButton btnDuplicate = view.findViewById(R.id.btn_details_duplicate);
        ImageButton btnDelete = view.findViewById(R.id.btn_details_delete);
        ImageButton btnClose = view.findViewById(R.id.btn_details_close);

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

        btnEdit.setOnClickListener(v -> {
            dialog.dismiss();
            showWishDialog(pull);
        });

        btnDuplicate.setOnClickListener(v -> {
            viewModel.duplicatePull(pull);
            dialog.dismiss();
            UiMessageHelper.show(this, R.string.journal_duplicate_success);
            HapticHelper.performClickHaptic(context, btnDuplicate);
        });

        btnDelete.setOnClickListener(v -> {
            Context contextThemeWrapper = new ContextThemeWrapper(context, R.style.Dialog_GachaPoint_AlertDialog);
            androidx.appcompat.app.AlertDialog confirmDialog = new MaterialAlertDialogBuilder(contextThemeWrapper, R.style.Dialog_GachaPoint_AlertDialog)
                    .setTitle(R.string.warning)
                    .setMessage(R.string.delete_confirm_message)
                    .setPositiveButton(R.string.delete, (d, w) -> {
                        dialog.dismiss();
                        viewModel.deleteWish(pull.getId());
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .create();
            confirmDialog.setOnShowListener(cd -> {
                Button btnPositive = confirmDialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE);
                if (btnPositive != null) {
                    btnPositive.setTextColor(ContextCompat.getColor(context, R.color.missed));
                }
            });
            confirmDialog.show();
        });

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    @SuppressLint("SetTextI18n")
    private void showWishDialog(@Nullable Pull wishToEdit) {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext(), R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams") View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_edit_pull_record, null);
        dialog.setContentView(dialogView);

        BottomSheetHelper.applyImeInsets(dialog, dialogView);

        dialog.setOnShowListener(d -> {
            BottomSheetDialog bsd = (BottomSheetDialog) d;
            android.widget.FrameLayout bottomSheet = bsd.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior<android.widget.FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });

        TextView dialogTitle = dialogView.findViewById(R.id.tv_dialog_header);
        ImageButton btnDelete = dialogView.findViewById(R.id.btn_dialog_delete);
        ImageButton btnClose = dialogView.findViewById(R.id.btn_dialog_close);
        GameType currentGameType = viewModel.getCurrentGameType();
        MaterialButtonToggleGroup toggleRarity = dialogView.findViewById(R.id.toggle_rarity);
        MaterialButton btnRare5 = dialogView.findViewById(R.id.btn_rare_5);
        MaterialButton btnRare4 = dialogView.findViewById(R.id.btn_rare_4);
        MaterialButton btnRare3 = dialogView.findViewById(R.id.btn_rare_3);
        if (btnRare5 != null) btnRare5.setText(RareType.LEGENDARY.getDisplayRank(currentGameType, requireContext()));
        if (btnRare4 != null) btnRare4.setText(RareType.EPIC.getDisplayRank(currentGameType, requireContext()));
        if (btnRare3 != null) btnRare3.setText(RareType.COMMON.getDisplayRank(currentGameType, requireContext()));

        View llPityStatusSection = dialogView.findViewById(R.id.ll_pity_status_section);
        MaterialButtonToggleGroup togglePityStatus = dialogView.findViewById(R.id.toggle_pity_status);
        MaterialButton btnPityWin = dialogView.findViewById(R.id.btn_pity_win);
        MaterialButton btnPityLoss = dialogView.findViewById(R.id.btn_pity_loss);
        MaterialButton btnPityGuaranteed = dialogView.findViewById(R.id.btn_pity_guaranteed);

        View llCustomInputContainer = dialogView.findViewById(R.id.ll_custom_input_container);
        View llCatalogMatchInfo = dialogView.findViewById(R.id.ll_catalog_match_info);
        ImageView ivMatchAvatar = dialogView.findViewById(R.id.iv_match_avatar);
        TextView tvMatchLetter = dialogView.findViewById(R.id.tv_match_letter);
        TextView tvMatchInfo = dialogView.findViewById(R.id.tv_match_info);

        MaterialAutoCompleteTextView editDropType = dialogView.findViewById(R.id.tiet_drop_name_edit);
        if (editDropType != null) {
            int dropDownHeight = (int) (200 * getResources().getDisplayMetrics().density);
            editDropType.setDropDownHeight(dropDownHeight);
        }
        TextInputEditText editDate = dialogView.findViewById(R.id.tiet_edit_date);
        MaterialButton btnCopyPrevDate = dialogView.findViewById(R.id.btn_copy_prev_date);
        MaterialButton btnPickBannerDate = dialogView.findViewById(R.id.btn_pick_banner_date);
        MaterialButton btnSave = dialogView.findViewById(R.id.btn_save_pull);
        LinearLayout llDropChips = dialogView.findViewById(R.id.ll_drop_chips);
        View btnToggleCustomName = dialogView.findViewById(R.id.btn_toggle_custom_name);
        ImageView ivCustomNameChevron = dialogView.findViewById(R.id.iv_custom_name_chevron);

        DateTimeFormatter displayFormatter = DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.getDefault());
        DateTimeFormatter dbFormatter = DateTimeFormatter.ISO_LOCAL_DATE;

        final LocalDate[] selectedDate = new LocalDate[1];
        final BannerScheduleItem[] selectedBannerSchedule = new BannerScheduleItem[1];
        final boolean[] isSelectingFromChip = new boolean[]{false};
        boolean isEditMode = (wishToEdit != null);
        if (isEditMode) {
            try {
                selectedDate[0] = LocalDate.parse(wishToEdit.getDateTime(), dbFormatter);
            } catch (Exception e) {
                selectedDate[0] = LocalDate.now();
            }
        } else {
            selectedDate[0] = LocalDate.now();
        }
        final boolean[] suppressAutoOutcomeChange = new boolean[]{isEditMode};

        String currentBannerType = (wishToEdit != null && wishToEdit.getBannerType() != null)
                ? wishToEdit.getBannerType()
                : viewModel.getCurrentBannerType();
        BannerInfo bannerInfo = currentGameType.getBannerInfo(currentBannerType);
        BannerType resolvedBannerType = bannerInfo != null ? bannerInfo.getType() : BannerType.EVENT;
        boolean bannerHas5050 = bannerInfo != null && bannerInfo.hasFiftyFifty();
        boolean isCharacterBanner = resolvedBannerType == BannerType.EVENT;
        boolean isWeaponBanner = resolvedBannerType == BannerType.WEAPON;
        boolean isStandardBanner = resolvedBannerType == BannerType.STANDARD
                || resolvedBannerType == BannerType.BEGINNER;

        CatalogRepository catalogRepo = CatalogRepository.getInstance(requireContext());
        List<CatalogItem> catalogItems = catalogRepo.getItemsForGame(currentGameType);

        java.util.function.Function<LocalDate, BannerScheduleItem> resolveBannerForDate = date -> {
            if (isStandardBanner
                    || resolvedBannerType == BannerType.BANGBOO
                    || resolvedBannerType == BannerType.SPECIAL) {
                return null;
            }
            if (selectedBannerSchedule[0] != null) {
                try {
                    LocalDate start = LocalDate.parse(selectedBannerSchedule[0].getStartDate(), dbFormatter);
                    LocalDate end = LocalDate.parse(selectedBannerSchedule[0].getEndDate(), dbFormatter);
                    if (!date.isBefore(start) && !date.isAfter(end)) {
                        return selectedBannerSchedule[0];
                    }
                } catch (Exception ignored) {}
            }
            BannerScheduleRepository bannerRepo = BannerScheduleRepository.getInstance(requireContext());
            BannerScheduleItem b = bannerRepo.getBannerForDate(currentGameType, resolvedBannerType, date);
            return b != null ? b : bannerRepo.getCurrentBanner(currentGameType, resolvedBannerType);
        };

            final boolean[] isProgrammaticOutcomeCheck = new boolean[]{false};

        java.lang.Runnable updateOutcomeVisuals = () ->
                updateOutcomeButtonsVisuals(togglePityStatus, btnPityWin, btnPityLoss, btnPityGuaranteed);

        java.lang.Runnable updateOutcomeSection = () -> {
            if (!bannerHas5050 || toggleRarity.getCheckedButtonId() != R.id.btn_rare_5) {
                if (llPityStatusSection != null) llPityStatusSection.setVisibility(View.GONE);
                return;
            }
            if (llPityStatusSection != null) llPityStatusSection.setVisibility(View.VISIBLE);

            if (suppressAutoOutcomeChange[0]) {
                updateOutcomeVisuals.run();
                return;
            }

            assert editDropType != null;
            String currentName = editDropType.getText() != null ? editDropType.getText().toString().trim() : "";
            CatalogItem item = catalogRepo.findItemByName(currentGameType, currentName);
            Boolean isGuaranteed = viewModel.getIsGuaranteedLiveData().getValue();
            boolean expectsGuaranteed = Boolean.TRUE.equals(isGuaranteed);

            isProgrammaticOutcomeCheck[0] = true;
            if (item != null && item.isFiveStar()) {
                if (item.isStandard()) {
                    togglePityStatus.check(R.id.btn_pity_loss);
                } else {
                    togglePityStatus.check(expectsGuaranteed ? R.id.btn_pity_guaranteed : R.id.btn_pity_win);
                }
            } else {
                BannerScheduleItem activeBanner = resolveBannerForDate.apply(selectedDate[0]);
                List<String> featuredFives = (activeBanner != null && !isStandardBanner) ? activeBanner.getFeaturedFiveStars(requireContext()) : Collections.emptyList();
                boolean isFeatured = false;
                for (String feat : featuredFives) {
                    if (feat != null && (feat.trim().equalsIgnoreCase(currentName)
                            || CatalogRepository.cleanKey(feat).equals(CatalogRepository.cleanKey(currentName)))) {
                        isFeatured = true;
                        break;
                    }
                }
                boolean isStd = catalogRepo.isStandardFiveStar(currentGameType, currentName);

                if (isStd) {
                    togglePityStatus.check(R.id.btn_pity_loss);
                } else if (isFeatured) {
                    togglePityStatus.check(expectsGuaranteed ? R.id.btn_pity_guaranteed : R.id.btn_pity_win);
                } else if (!featuredFives.isEmpty() && !currentName.isEmpty()) {
                    togglePityStatus.check(R.id.btn_pity_loss);
                } else {
                    togglePityStatus.check(expectsGuaranteed ? R.id.btn_pity_guaranteed : R.id.btn_pity_win);
                }
            }
            isProgrammaticOutcomeCheck[0] = false;
            updateOutcomeVisuals.run();
        };

        if (togglePityStatus != null) {
            togglePityStatus.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
                if (isChecked) {
                    if (!isProgrammaticOutcomeCheck[0]) {
                        suppressAutoOutcomeChange[0] = true;
                    }
                    updateOutcomeVisuals.run();
                }
            });
        }

        java.lang.Runnable updateCatalogMatch = () -> {
            assert editDropType != null;
            String currentText = editDropType.getText() != null ? editDropType.getText().toString().trim() : "";
            if (currentText.isEmpty() || llCatalogMatchInfo == null) {
                if (llCatalogMatchInfo != null) llCatalogMatchInfo.setVisibility(View.GONE);
                return;
            }
            CatalogItem matched = catalogRepo.findItemByName(currentGameType, currentText);
            llCatalogMatchInfo.setVisibility(View.VISIBLE);
            if (matched != null) {
                String rRank = matched.isFiveStar() ? getString(R.string.five_star) : (matched.isFourStar() ? getString(R.string.four_star) : getString(R.string.three_star));
                tvMatchInfo.setText(String.format(getString(R.string.journal_catalog_matched), matched.getName(requireContext()) + " (" + rRank + ")"));
                tvMatchInfo.setTextColor(ContextCompat.getColor(requireContext(), R.color.check));
                String letter = !matched.getName(requireContext()).isEmpty() ? String.valueOf(matched.getName(requireContext()).charAt(0)).toUpperCase(java.util.Locale.ROOT) : "•";
                tvMatchLetter.setText(letter);
                AvatarImageLoader.loadAvatar(requireContext(), matched.getIconUrl(), matched.getName(requireContext()), ivMatchAvatar, tvMatchLetter);
            } else {
                tvMatchInfo.setText(R.string.journal_custom_name_hint);
                tvMatchInfo.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
                if (ivMatchAvatar != null) ivMatchAvatar.setVisibility(View.GONE);
                if (tvMatchLetter != null) {
                    tvMatchLetter.setVisibility(View.VISIBLE);
                    tvMatchLetter.setText("?");
                }
            }
        };

        java.util.function.Consumer<Integer> populateChips = rarityId -> {
            if (llDropChips == null) return;
            llDropChips.removeAllViews();

            assert editDropType != null;
            String query = editDropType.getText() != null ? editDropType.getText().toString().trim() : "";

            if (rarityId == R.id.btn_rare_3) {
                List<String> trashPresets = getTrashDropPresets(currentGameType);

                for (String trashName : trashPresets) {
                    View chipView = LayoutInflater.from(requireContext()).inflate(R.layout.item_drop_chip, llDropChips, false);
                    MaterialCardView cardChip = chipView.findViewById(R.id.card_chip);
                    TextView tvName = chipView.findViewById(R.id.tv_chip_name);
                    TextView tvLetter = chipView.findViewById(R.id.tv_chip_letter);
                    ImageView ivAvatar = chipView.findViewById(R.id.iv_chip_avatar);
                    if (ivAvatar != null) ivAvatar.setVisibility(View.GONE);

                    tvName.setText(trashName);
                    tvLetter.setText(RareType.COMMON.getDisplayRank(currentGameType, requireContext()));

                    boolean isSelected = (!query.isEmpty() && query.equalsIgnoreCase(trashName));
                    if (isSelected) {
                        cardChip.setCardBackgroundColor(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.badge_blue_bg)));
                        cardChip.setStrokeColor(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.check)));
                    } else {
                        cardChip.setCardBackgroundColor(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.pull_row_bg)));
                        cardChip.setStrokeColor(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.pull_row_stroke)));
                    }

                    cardChip.setOnClickListener(v -> {
                        isSelectingFromChip[0] = true;
                        editDropType.setText(trashName, false);
                        isSelectingFromChip[0] = false;
                        updateChipSelectionState(llDropChips, trashName, rarityId);
                        HapticHelper.performClickHaptic(requireContext(), cardChip);
                        updateOutcomeSection.run();
                        updateCatalogMatch.run();
                    });

                    llDropChips.addView(chipView);
                }
                updateOutcomeSection.run();
                updateCatalogMatch.run();
                return;
            }

            BannerScheduleItem activeBanner = resolveBannerForDate.apply(selectedDate[0]);
            List<String> featuredFives = (activeBanner != null && !isStandardBanner) ? activeBanner.getFeaturedFiveStars(requireContext()) : Collections.emptyList();
            List<String> featuredFours = (activeBanner != null && !isStandardBanner) ? activeBanner.getFeaturedFourStars(requireContext()) : Collections.emptyList();

            boolean isFive = (rarityId == R.id.btn_rare_5);
            List<CatalogItem> filtered = new ArrayList<>();
            List<CatalogItem> priorityList = new ArrayList<>();
            List<CatalogItem> others = new ArrayList<>();
            Set<String> addedNames = new HashSet<>();

            if (isFive) {
                for (String featName : featuredFives) {
                    CatalogItem featItem = catalogRepo.findItemByName(currentGameType, featName);
                    if (featItem != null && featItem.isFiveStar() && addedNames.add(featItem.getName())) {
                        priorityList.add(featItem);
                    }
                }
                List<CatalogItem> otherChars = new ArrayList<>();
                List<CatalogItem> otherNonChars = new ArrayList<>();
                for (CatalogItem item : catalogItems) {
                    if (item.isFiveStar() && item.isStandard()) {
                        if (isCharacterBanner && !item.getType().equalsIgnoreCase("CHARACTER")) continue;
                        if (isWeaponBanner && !item.getType().equalsIgnoreCase("WEAPON")) continue;
                        if (addedNames.add(item.getName())) {
                            if (item.getType().equalsIgnoreCase("CHARACTER")) {
                                otherChars.add(item);
                            } else {
                                otherNonChars.add(item);
                            }
                        }
                    }
                }
                if (isWeaponBanner) {
                    others.addAll(otherNonChars);
                    others.addAll(otherChars);
                } else {
                    others.addAll(otherChars);
                    others.addAll(otherNonChars);
                }
            } else {
                for (String fourName : featuredFours) {
                    CatalogItem fourItem = catalogRepo.findItemByName(currentGameType, fourName);
                    if (fourItem != null && fourItem.isFourStar() && addedNames.add(fourItem.getName())) {
                        priorityList.add(fourItem);
                    }
                }
                if (priorityList.isEmpty() || isStandardBanner) {
                    List<CatalogItem> otherChars = new ArrayList<>();
                    List<CatalogItem> otherNonChars = new ArrayList<>();
                    for (CatalogItem item : catalogItems) {
                        if (item.isFourStar() && item.isStandard() && addedNames.add(item.getName())) {
                            if (item.getType().equalsIgnoreCase("CHARACTER")) {
                                otherChars.add(item);
                            } else {
                                otherNonChars.add(item);
                            }
                        }
                    }
                    if (isWeaponBanner) {
                        others.addAll(otherNonChars);
                        others.addAll(otherChars);
                    } else {
                        others.addAll(otherChars);
                        others.addAll(otherNonChars);
                    }
                }
            }

            filtered.addAll(priorityList);
            filtered.addAll(others);

            int selectedBgColor = ContextCompat.getColor(requireContext(), isFive ? R.color.badge_gold_bg : R.color.badge_purple_bg);
            int selectedStrokeColor = ContextCompat.getColor(requireContext(), isFive ? R.color.rare_legendary : R.color.rare_epic);

            for (CatalogItem item : filtered) {
                View chipView = LayoutInflater.from(requireContext()).inflate(R.layout.item_drop_chip, llDropChips, false);
                MaterialCardView cardChip = chipView.findViewById(R.id.card_chip);
                TextView tvName = chipView.findViewById(R.id.tv_chip_name);
                TextView tvLetter = chipView.findViewById(R.id.tv_chip_letter);
                ImageView ivAvatar = chipView.findViewById(R.id.iv_chip_avatar);

                String itemName = item.getName(requireContext());
                tvName.setText(itemName);

                AvatarImageLoader.loadAvatar(
                        requireContext(),
                        item.getIconUrl(),
                        itemName,
                        ivAvatar,
                        tvLetter
                );

                boolean isSelected = (!query.isEmpty() && (query.equalsIgnoreCase(itemName)
                        || query.equalsIgnoreCase(item.getName())
                        || query.equalsIgnoreCase(item.getNameRu())
                        || query.equalsIgnoreCase(item.getNameEn())));
                if (isSelected) {
                    cardChip.setCardBackgroundColor(android.content.res.ColorStateList.valueOf(selectedBgColor));
                    cardChip.setStrokeColor(android.content.res.ColorStateList.valueOf(selectedStrokeColor));
                } else {
                    cardChip.setCardBackgroundColor(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.pull_row_bg)));
                    cardChip.setStrokeColor(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.pull_row_stroke)));
                }

                cardChip.setOnClickListener(v -> {
                    isSelectingFromChip[0] = true;
                    editDropType.setText(itemName, false);
                    isSelectingFromChip[0] = false;
                    updateChipSelectionState(llDropChips, itemName, rarityId);
                    suppressAutoOutcomeChange[0] = false;
                    HapticHelper.performClickHaptic(requireContext(), cardChip);
                    updateOutcomeSection.run();
                    updateCatalogMatch.run();
                });

                llDropChips.addView(chipView);
            }
            updateOutcomeSection.run();
            updateCatalogMatch.run();
        };

        if (btnToggleCustomName != null) {
            btnToggleCustomName.setOnClickListener(v -> {
                if (llCustomInputContainer != null) {
                    boolean isVis = llCustomInputContainer.getVisibility() == View.VISIBLE;

                    android.widget.FrameLayout bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
                    ViewGroup transitionParent = bottomSheet != null ? bottomSheet : (dialogView instanceof ViewGroup ? (ViewGroup) dialogView : null);
                    if (transitionParent != null) {
                        androidx.transition.TransitionSet set = new androidx.transition.TransitionSet();
                        set.addTransition(new androidx.transition.ChangeBounds());
                        set.addTransition(new androidx.transition.Fade());
                        set.setDuration(260);
                        set.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator());
                        androidx.transition.TransitionManager.beginDelayedTransition(transitionParent, set);
                    }

                    llCustomInputContainer.setVisibility(isVis ? View.GONE : View.VISIBLE);
                    if (ivCustomNameChevron != null) {
                        ivCustomNameChevron.animate().rotation(isVis ? 0f : 180f).setDuration(260).start();
                    }
                    if (!isVis) {
                        assert editDropType != null;
                        editDropType.requestFocus();
                        dialogView.postDelayed(() -> {
                            if (dialogView instanceof androidx.core.widget.NestedScrollView) {
                                ((androidx.core.widget.NestedScrollView) dialogView).smoothScrollTo(0, llCustomInputContainer.getTop());
                            }
                        }, 80);
                    }
                }
            });
        }

        assert editDropType != null;
        editDropType.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updateCatalogMatch.run();
                if (!isSelectingFromChip[0]) {
                    updateChipSelectionState(llDropChips, s != null ? s.toString().trim() : "", toggleRarity.getCheckedButtonId());
                    updateOutcomeSection.run();
                }
            }
        });

        if (isEditMode) {
            dialogTitle.setText(getString(R.string.edit_pull));
            btnDelete.setVisibility(View.VISIBLE);
            btnSave.setText(getString(R.string.save));
            isSelectingFromChip[0] = true;
            editDropType.setText(wishToEdit.getDropType());
            isSelectingFromChip[0] = false;
            if (llCustomInputContainer != null) {
                llCustomInputContainer.setVisibility(View.VISIBLE);
            }
            if (ivCustomNameChevron != null) {
                ivCustomNameChevron.setRotation(180f);
            }

            try {
                selectedDate[0] = LocalDate.parse(wishToEdit.getDateTime(), dbFormatter);
            } catch (Exception e) {
                selectedDate[0] = LocalDate.now();
            }

            RareType editRareType = RareType.from(wishToEdit.getDropRare(), currentGameType);
            if (editRareType == RareType.LEGENDARY) {
                toggleRarity.check(R.id.btn_rare_5);
            } else if (editRareType == RareType.EPIC) {
                toggleRarity.check(R.id.btn_rare_4);
            } else {
                toggleRarity.check(R.id.btn_rare_3);
            }

            PityStatus currentStatus = wishToEdit.getPityStatus();
            if (currentStatus == null || currentStatus == PityStatus.NONE) {
                boolean isStd = catalogRepo.isStandardFiveStar(currentGameType, wishToEdit.getDropType());
                currentStatus = isStd ? PityStatus.LOSS_50_50 : PityStatus.WIN_50_50;
            }
            isProgrammaticOutcomeCheck[0] = true;
            assert togglePityStatus != null;
            if (currentStatus == PityStatus.LOSS_50_50) {
                togglePityStatus.check(R.id.btn_pity_loss);
            } else if (currentStatus == PityStatus.GUARANTEED) {
                togglePityStatus.check(R.id.btn_pity_guaranteed);
            } else {
                togglePityStatus.check(R.id.btn_pity_win);
            }
            isProgrammaticOutcomeCheck[0] = false;
            updateOutcomeVisuals.run();
        } else {
            dialogTitle.setText(getString(R.string.add_pull));
            btnDelete.setVisibility(View.GONE);
            btnSave.setText(getString(R.string.add_pull));
            selectedDate[0] = LocalDate.now();

            if (getString(R.string.five_star).equalsIgnoreCase(null)) {
                toggleRarity.check(R.id.btn_rare_5);
            } else if (getString(R.string.four_star).equalsIgnoreCase(null)) {
                toggleRarity.check(R.id.btn_rare_4);
            } else {
                toggleRarity.check(R.id.btn_rare_3);
            }

            Boolean isCurrentGuaranteed = viewModel.getIsGuaranteedLiveData().getValue();
            isProgrammaticOutcomeCheck[0] = true;
            assert togglePityStatus != null;
            if (Boolean.TRUE.equals(isCurrentGuaranteed)) {
                togglePityStatus.check(R.id.btn_pity_guaranteed);
            } else {
                togglePityStatus.check(R.id.btn_pity_win);
            }
            isProgrammaticOutcomeCheck[0] = false;
            updateOutcomeVisuals.run();
            if (ivCustomNameChevron != null) {
                ivCustomNameChevron.setRotation(0f);
            }
        }

        editDate.setText(selectedDate[0].format(displayFormatter));

        CatalogAutoCompleteAdapter autoAdapter = new CatalogAutoCompleteAdapter(requireContext(), catalogItems);
        editDropType.setAdapter(autoAdapter);
        editDropType.setOnItemClickListener((parent, view1, position, id) -> {
            CatalogItem selectedItem = autoAdapter.getItem(position);
            if (selectedItem != null) {
                isSelectingFromChip[0] = true;
                editDropType.setText(selectedItem.getName(requireContext()), false);
                isSelectingFromChip[0] = false;
                suppressAutoOutcomeChange[0] = false;
                if (selectedItem.isFiveStar()) {
                    toggleRarity.check(R.id.btn_rare_5);
                } else if (selectedItem.isFourStar()) {
                    toggleRarity.check(R.id.btn_rare_4);
                } else {
                    toggleRarity.check(R.id.btn_rare_3);
                }
                updateOutcomeSection.run();
                updateCatalogMatch.run();
                HapticHelper.performClickHaptic(requireContext(), editDropType);
            }
        });

        populateChips.accept(toggleRarity.getCheckedButtonId());
        if (!isEditMode && editDropType.getText().toString().trim().isEmpty()) {
            if (llDropChips != null && llDropChips.getChildCount() > 0) {
                llDropChips.getChildAt(0).performClick();
            }
        }

        toggleRarity.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                populateChips.accept(checkedId);
            }
        });

        editDate.setOnClickListener(v -> {
            long selectionEpochMilli = selectedDate[0]
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli();

            MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText(getString(R.string.select_date))
                    .setSelection(selectionEpochMilli)
                    .setTheme(R.style.DatePicker_GachaPoint_MaterialCalendar)
                    .build();

            datePicker.addOnPositiveButtonClickListener(selection -> {
                selectedDate[0] = Instant.ofEpochMilli(selection)
                        .atZone(ZoneId.of("UTC"))
                        .toLocalDate();
                editDate.setText(selectedDate[0].format(displayFormatter));
                populateChips.accept(toggleRarity.getCheckedButtonId());
            });

            datePicker.show(getParentFragmentManager(), "DATE_PICKER");
        });

        if (btnCopyPrevDate != null) {
            boolean hasLatestPull = viewModel.getLatestPullDate() != null;
            btnCopyPrevDate.setEnabled(hasLatestPull);
            btnCopyPrevDate.setAlpha(hasLatestPull ? 1f : 0.45f);
            btnCopyPrevDate.setOnClickListener(v -> {
                LocalDate prevDate = viewModel.getLatestPullDate();
                if (prevDate != null) {
                    selectedDate[0] = prevDate;
                    editDate.setText(selectedDate[0].format(displayFormatter));
                    populateChips.accept(toggleRarity.getCheckedButtonId());
                    HapticHelper.performClickHaptic(requireContext(), btnCopyPrevDate);
                }
            });
        }

        if (btnPickBannerDate != null) {
            BannerScheduleRepository bannerRepo = BannerScheduleRepository.getInstance(requireContext());
            boolean hasBanners = !bannerRepo.getBanners(currentGameType, resolvedBannerType).isEmpty()
                    || !bannerRepo.getBanners(currentGameType).isEmpty();
            btnPickBannerDate.setEnabled(hasBanners);
            btnPickBannerDate.setAlpha(hasBanners ? 1f : 0.45f);
            btnPickBannerDate.setOnClickListener(v ->
                    showBannerDatePickerDialog(currentGameType, resolvedBannerType, selectedDate, selectedBannerSchedule, editDate, displayFormatter, populateChips, toggleRarity));
        }

        btnClose.setOnClickListener(v -> dialog.dismiss());

        if (isEditMode) {
            btnDelete.setOnClickListener(v -> {
                Context contextThemeWrapper = new ContextThemeWrapper(requireContext(), R.style.Dialog_GachaPoint_AlertDialog);
                androidx.appcompat.app.AlertDialog confirmDialog = new MaterialAlertDialogBuilder(contextThemeWrapper, R.style.Dialog_GachaPoint_AlertDialog)
                        .setTitle(R.string.warning)
                        .setMessage(R.string.delete_confirm_message)
                        .setPositiveButton(R.string.delete, (d, w) -> {
                            dialog.dismiss();
                            viewModel.deleteWish(wishToEdit.getId());
                        })
                        .setNegativeButton(R.string.cancel, null)
                        .create();

                confirmDialog.setOnShowListener(d -> {
                    Button btnPositive = confirmDialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE);
                    if (btnPositive != null) {
                        btnPositive.setTextColor(ContextCompat.getColor(requireContext(), R.color.missed));
                    }
                });
                confirmDialog.show();
            });
        }

        btnSave.setOnClickListener(v -> {
            String dropType = editDropType.getText() != null ? editDropType.getText().toString().trim() : "";
            int checkedToggleId = toggleRarity.getCheckedButtonId();

            String dropRare;
            if (checkedToggleId == R.id.btn_rare_5) {
                dropRare = RareType.LEGENDARY.getDisplayRank(currentGameType, requireContext());
            } else if (checkedToggleId == R.id.btn_rare_4) {
                dropRare = RareType.EPIC.getDisplayRank(currentGameType, requireContext());
            } else {
                dropRare = RareType.COMMON.getDisplayRank(currentGameType, requireContext());
            }

            PityStatus selectedPityStatus = getSelectedPityStatus(checkedToggleId, bannerHas5050, togglePityStatus);

            viewModel.saveWishFromUi(
                    wishToEdit,
                    selectedDate[0],
                    dropType,
                    dropRare,
                    selectedPityStatus
            );
            dialog.dismiss();
        });

        dialog.show();
    }

    private void updateOutcomeButtonsVisuals(MaterialButtonToggleGroup togglePityStatus,
                                             MaterialButton btnWin,
                                             MaterialButton btnLoss,
                                             MaterialButton btnGuaranteed) {
        if (togglePityStatus == null || getContext() == null) return;
        int checkedId = togglePityStatus.getCheckedButtonId();
        Context ctx = requireContext();

        applyOutcomeButtonStyle(btnWin, checkedId == R.id.btn_pity_win, ContextCompat.getColor(ctx, R.color.checked), ctx);
        applyOutcomeButtonStyle(btnLoss, checkedId == R.id.btn_pity_loss, ContextCompat.getColor(ctx, R.color.missed), ctx);
        applyOutcomeButtonStyle(btnGuaranteed, checkedId == R.id.btn_pity_guaranteed, ContextCompat.getColor(ctx, R.color.check), ctx);
    }

    private void applyOutcomeButtonStyle(MaterialButton button, boolean isChecked, int activeColor, Context ctx) {
        if (button == null) return;
        if (isChecked) {
            button.setBackgroundTintList(ColorStateList.valueOf(activeColor));
            button.setStrokeColor(ColorStateList.valueOf(activeColor));
            button.setTextColor(Color.WHITE);
        } else {
            button.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            button.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.check)));
            button.setTextColor(ContextCompat.getColor(ctx, R.color.text));
        }
    }

    @SuppressLint("InflateParams")
    private void showBannerDatePickerDialog(GameType gameType,
                                            BannerType bannerType,
                                            LocalDate[] selectedDate,
                                            BannerScheduleItem[] selectedBannerSchedule,
                                            TextInputEditText editDate,
                                            DateTimeFormatter displayFormatter,
                                            java.util.function.Consumer<Integer> populateChips,
                                            MaterialButtonToggleGroup toggleRarity) {
        BannerScheduleRepository bannerRepo = BannerScheduleRepository.getInstance(requireContext());
        List<BannerScheduleItem> banners = bannerRepo.getBanners(gameType, bannerType);
        if (banners.isEmpty()) {
            banners = bannerRepo.getBanners(gameType);
        }
        if (banners.isEmpty()) {
            return;
        }

        BottomSheetDialog dialog = new BottomSheetDialog(requireContext(), R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        Context ctx = requireContext();
        float density = ctx.getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, Math.round(16f * density));

        View handle = new View(ctx);
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(
                ctx.getResources().getDimensionPixelSize(R.dimen.sheet_drag_handle_width),
                ctx.getResources().getDimensionPixelSize(R.dimen.sheet_drag_handle_height));
        handleLp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        handleLp.topMargin = Math.round(12f * density);
        handleLp.bottomMargin = Math.round(12f * density);
        handle.setBackgroundResource(R.drawable.sheet_drag_handle);
        root.addView(handle, handleLp);

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        header.setPadding(Math.round(20f * density), 0, Math.round(20f * density), Math.round(8f * density));

        TextView title = new TextView(ctx);
        title.setText(R.string.journal_banners_dialog_title);
        title.setTextColor(ContextCompat.getColor(ctx, R.color.text));
        title.setTextSize(18f);
        title.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(ctx, R.font.genshin_font), android.graphics.Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageButton btnClose = new ImageButton(ctx);
        android.util.TypedValue outValue = new android.util.TypedValue();
        ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true);
        btnClose.setBackgroundResource(outValue.resourceId);
        btnClose.setContentDescription(getString(R.string.a11y_btn_close));
        int closePad = Math.round(8f * density);
        btnClose.setPadding(closePad, closePad, closePad, closePad);
        btnClose.setScaleType(ImageView.ScaleType.FIT_CENTER);
        btnClose.setImageResource(R.drawable.icon_cross);
        btnClose.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.text_secondary)));
        btnClose.setOnClickListener(v -> dialog.dismiss());
        int closeSize = Math.round(36f * density);
        header.addView(btnClose, new LinearLayout.LayoutParams(closeSize, closeSize));

        root.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        RecyclerView rvBanners = new RecyclerView(ctx);
        rvBanners.setLayoutManager(new LinearLayoutManager(ctx));
        rvBanners.setClipToPadding(false);
        rvBanners.setPadding(0, Math.round(4f * density), 0, Math.round(8f * density));
        root.addView(rvBanners, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(root);

        DateTimeFormatter dbFormatter = DateTimeFormatter.ISO_LOCAL_DATE;

        BannerPickerAdapter adapter = new BannerPickerAdapter(gameType, chosen -> {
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
            editDate.setText(selectedDate[0].format(displayFormatter));
            populateChips.accept(toggleRarity.getCheckedButtonId());
            dialog.dismiss();
        });
        adapter.setItems(banners);
        rvBanners.setAdapter(adapter);

        dialog.show();
    }

    private void updateChipSelectionState(LinearLayout llDropChips, String currentText, int rarityId) {
        if (llDropChips == null || getContext() == null) return;
        boolean isFive = (rarityId == R.id.btn_rare_5);
        int selectedBgColor = ContextCompat.getColor(requireContext(), isFive ? R.color.badge_gold_bg : (rarityId == R.id.btn_rare_4 ? R.color.badge_purple_bg : R.color.badge_blue_bg));
        int selectedStrokeColor = ContextCompat.getColor(requireContext(), isFive ? R.color.rare_legendary : (rarityId == R.id.btn_rare_4 ? R.color.rare_epic : R.color.check));
        int normalBgColor = ContextCompat.getColor(requireContext(), R.color.pull_row_bg);
        int normalStrokeColor = ContextCompat.getColor(requireContext(), R.color.pull_row_stroke);

        for (int i = 0; i < llDropChips.getChildCount(); i++) {
            View chipView = llDropChips.getChildAt(i);
            MaterialCardView cardChip = chipView.findViewById(R.id.card_chip);
            TextView tvName = chipView.findViewById(R.id.tv_chip_name);
            if (cardChip == null || tvName == null) continue;
            boolean isSelected = !currentText.isEmpty() && currentText.equalsIgnoreCase(tvName.getText().toString().trim());
            cardChip.setCardBackgroundColor(android.content.res.ColorStateList.valueOf(isSelected ? selectedBgColor : normalBgColor));
            cardChip.setStrokeColor(android.content.res.ColorStateList.valueOf(isSelected ? selectedStrokeColor : normalStrokeColor));
        }
    }

    private List<String> getTrashDropPresets(GameType gameType) {
        List<String> list = new ArrayList<>();
        list.add(getString(R.string.default_pull_content));
        boolean isRu = "ru".equalsIgnoreCase(requireContext().getResources().getConfiguration().getLocales().get(0).getLanguage());
        if (gameType == GameType.GENSHIN) {
            if (isRu) {
                list.add("Дубина переговоров");
                list.add("Черная кисть");
                list.add("Предвестник зари");
                list.add("Меч небесного всадника");
                list.add("Эпос о драконоборцах");
                list.add("Белая кисть");
            } else {
                list.add("Debate Club");
                list.add("Black Tassel");
                list.add("Harbinger of Dawn");
                list.add("Sky rider Sword");
                list.add("Thrilling Tales");
                list.add("White Tassel");
            }
        } else if (gameType == GameType.HSR) {
            if (isRu) {
                list.add("Стрела");
                list.add("Рог изобилия");
                list.add("Хор");
                list.add("Скрытая тень");
                list.add("Кукурузный початок");
            } else {
                list.add("Arrows");
                list.add("Cornucopia");
                list.add("Chorus");
                list.add("Hidden Shadow");
                list.add("Passkey");
            }
        } else if (gameType == GameType.ZZZ) {
            if (isRu) {
                list.add("Ревербератор");
                list.add("Магнитная буря");
                list.add("Лунная фаза");
                list.add("Орбита");
            } else {
                list.add("Reverberator");
                list.add("Magnetic Storm");
                list.add("Lunar Phase");
                list.add("Orbit");
            }
        }
        return list;
    }

    @NonNull
    private static PityStatus getSelectedPityStatus(int checkedToggleId, boolean bannerHas5050, MaterialButtonToggleGroup togglePityStatus) {
        if (checkedToggleId != R.id.btn_rare_5 || !bannerHas5050 || togglePityStatus == null) {
            return PityStatus.NONE;
        }
        int statusCheckedId = togglePityStatus.getCheckedButtonId();
        if (statusCheckedId == R.id.btn_pity_loss) {
            return PityStatus.LOSS_50_50;
        } else if (statusCheckedId == R.id.btn_pity_guaranteed) {
            return PityStatus.GUARANTEED;
        } else {
            return PityStatus.WIN_50_50;
        }
    }
}