package ru.menshovanton.gachapoint.ui.fragment.tracker;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.LocaleList;
import android.text.Editable;
import android.text.TextWatcher;
import android.transition.ChangeBounds;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import ru.menshovanton.gachapoint.ui.common.HapticHelper;
import ru.menshovanton.gachapoint.ui.common.UiMessageHelper;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.Chip;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.ui.common.ConfirmBottomSheetDialog;
import ru.menshovanton.gachapoint.data.repository.CalendarRepository;
import ru.menshovanton.gachapoint.domain.enums.DayState;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.TrackerMode;
import ru.menshovanton.gachapoint.domain.models.Statistic;
import ru.menshovanton.gachapoint.ui.animation.CarouselAnimator;
import ru.menshovanton.gachapoint.ui.animation.NumberCountAnimator;
import ru.menshovanton.gachapoint.ui.animation.TextAnimator;
import ru.menshovanton.gachapoint.ui.fragment.tracker.model.CalendarCellUiModel;
import ru.menshovanton.gachapoint.ui.main.GamesConfigBottomSheetDialog;
import ru.menshovanton.gachapoint.ui.main.MainActivityView;
import ru.menshovanton.gachapoint.ui.main.PillsAdapter;

public class TrackerView extends Fragment {

    private TrackerViewModel viewModel;

    private TextView subsCounterView;
    private CalendarGrid calendarGrid;

    private RecyclerView rvGameTypes;
    private PillsAdapter pillsAdapter;
    private LinearLayoutManager layoutManager;

    private ImageView gemIcon;
    private TextView subsCountTitle;
    private ImageView wishIcon;

    private TextView monthHeader;
    private TextView yearHeader;

    private MaterialCardView cardModeSub;
    private MaterialCardView cardModeDailies;
    private TextView tvModeSubTitle;
    private TextView tvModeSubSubtitle;
    private ImageView ivModeSubIcon;
    private TextView tvModeDailiesTitle;
    private TextView tvModeDailiesSubtitle;
    private ImageView ivModeDailiesIcon;

    private MaterialButton checkButton;
    private TextView statsHeader;
    private MaterialCardView mcvStatsCard;
    private View llTrackerSubEmpty;
    private View clTrackerStatsActive;
    private MaterialButton btnTrackerAddSubEmpty;
    private MaterialButton btnTrackerRestoreSubEmpty;

    private FrameLayout flActionsContainer;
    private LinearLayout llActions;
    private LinearLayout llSelectionActions;
    private MaterialButton btnSelectionMark;
    private MaterialButton btnSelectionUnmark;
    private ImageButton btnSelectAll;
    private ImageButton btnCloseSelection;
    private OnBackPressedCallback backPressedCallback;

    private TextView claimPrimogems;
    private TextView missedPrimogems;
    private TextView claimWishes;
    private TextView missedWishes;
    private TextView laterPrimogems;
    private TextView laterWishes;

    private boolean isAnimatingMonth = false;
    private int pendingMonthDirection = 0;
    private boolean isSlideOutFinished = false;
    private List<CalendarCellUiModel> pendingCells = null;
    private int lastActiveRows = -1;
    private boolean isFirstRender = true;
    private boolean isFirstLaunch = true;
    private long lastLoadedRevision = -1L;
    private GameType lastRenderedGame = null;

    private final List<View> cellViewsPool = new ArrayList<>(42);

    private SoundPool soundPool;
    private int successSound;
    private BottomSheetDialog activeCalendarSheet;
    private FrameLayout activeCalendarSheetContainer;
    private BottomSheetDialog activeDayDetailsSheet;
    private boolean suppressDailySwitchChange = false;
    private boolean suppressSubSwitchChange = false;
    private boolean isCalendarMoreMenuInStack = false;

    public TrackerView() {}

    public static TrackerView newInstance() {
        return new TrackerView();
    }

    private MainActivityView mainActivityView;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mainActivityView = (MainActivityView) getActivity();
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        soundPool = new SoundPool.Builder()
                .setMaxStreams(5)
                .setAudioAttributes(audioAttributes)
                .build();

        successSound = soundPool.load(requireContext(), R.raw.success, 1);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mainActivityView = (MainActivityView) getActivity();
        View view = inflater.inflate(R.layout.fragment_tracker, container, false);

        subsCounterView = view.findViewById(R.id.tv_sub_counter);
        calendarGrid = view.findViewById(R.id.cg_calendar_grid);
        checkButton = view.findViewById(R.id.btn_mark_today);
        ImageButton moreButton = view.findViewById(R.id.btn_more);

        ImageButton btnPrevMonth = view.findViewById(R.id.btn_prev_month);
        ImageButton btnNextMonth = view.findViewById(R.id.btn_next_month);

        cardModeSub = view.findViewById(R.id.card_mode_sub);
        cardModeDailies = view.findViewById(R.id.card_mode_dailies);
        tvModeSubTitle = view.findViewById(R.id.tv_mode_sub_title);
        tvModeSubSubtitle = view.findViewById(R.id.tv_mode_sub_subtitle);
        ivModeSubIcon = view.findViewById(R.id.iv_mode_sub_icon);
        tvModeDailiesTitle = view.findViewById(R.id.tv_mode_dailies_title);
        tvModeDailiesSubtitle = view.findViewById(R.id.tv_mode_dailies_subtitle);
        ivModeDailiesIcon = view.findViewById(R.id.iv_mode_dailies_icon);

        gemIcon = view.findViewById(R.id.iv_gem);
        subsCountTitle = view.findViewById(R.id.tv_sub_counter_label);
        wishIcon = view.findViewById(R.id.iv_pull);

        monthHeader = view.findViewById(R.id.tv_month);
        yearHeader = view.findViewById(R.id.tv_year);
        statsHeader = view.findViewById(R.id.tv_stats_header);
        mcvStatsCard = view.findViewById(R.id.mcv_stats_card);
        llTrackerSubEmpty = view.findViewById(R.id.ll_tracker_sub_empty);
        clTrackerStatsActive = view.findViewById(R.id.cl_tracker_stats_active);
        btnTrackerAddSubEmpty = view.findViewById(R.id.btn_tracker_add_sub_empty);
        btnTrackerRestoreSubEmpty = view.findViewById(R.id.btn_tracker_restore_sub_empty);

        if (btnTrackerAddSubEmpty != null) {
            btnTrackerAddSubEmpty.setOnClickListener(v -> showAddSubscriptionDialog(LocalDate.now()));
        }
        if (btnTrackerRestoreSubEmpty != null) {
            btnTrackerRestoreSubEmpty.setOnClickListener(v -> viewModel.onRestoreClick());
        }

        claimPrimogems = view.findViewById(R.id.tv_received_gems);
        missedPrimogems = view.findViewById(R.id.tv_omitted_gems);
        claimWishes = view.findViewById(R.id.tv_received_pulls);
        missedWishes = view.findViewById(R.id.tv_omitted_pulls);
        laterPrimogems = view.findViewById(R.id.tv_upcoming_gems);
        laterWishes = view.findViewById(R.id.tv_upcoming_pulls);

        viewModel = new ViewModelProvider(this).get(TrackerViewModel.class);

        initCalendarGrid();
        initGameTypePills(view);

        checkButton.setOnClickListener(v -> {
            checkButton.animate()
                    .scaleX(0.96f)
                    .scaleY(0.96f)
                    .setDuration(70)
                    .withEndAction(() -> {
                        if (isAdded() && checkButton != null) {
                            checkButton.animate().scaleX(1.0f).scaleY(1.0f).setDuration(90).start();
                        }
                    })
                    .start();
            viewModel.onCheckClick();
        });

        moreButton.setOnClickListener(v -> {
            moreButton.animate()
                    .scaleX(0.92f)
                    .scaleY(0.92f)
                    .setDuration(70)
                    .withEndAction(() -> {
                        if (isAdded() && moreButton.isAttachedToWindow()) {
                            moreButton.animate().scaleX(1.0f).scaleY(1.0f).setDuration(90).start();
                        }
                    })
                    .start();
            showMoreMenu(v);
        });

        btnPrevMonth.setOnClickListener(v -> {
            btnPrevMonth.animate()
                    .scaleX(0.85f)
                    .scaleY(0.85f)
                    .setDuration(60)
                    .withEndAction(() -> {
                        if (isAdded() && btnPrevMonth.isAttachedToWindow()) {
                            btnPrevMonth.animate().scaleX(1.0f).scaleY(1.0f).setDuration(80).start();
                        }
                    })
                    .start();
            animateMonthChange(false);
        });

        btnNextMonth.setOnClickListener(v -> {
            btnNextMonth.animate()
                    .scaleX(0.85f)
                    .scaleY(0.85f)
                    .setDuration(60)
                    .withEndAction(() -> {
                        if (isAdded() && btnNextMonth.isAttachedToWindow()) {
                            btnNextMonth.animate().scaleX(1.0f).scaleY(1.0f).setDuration(80).start();
                        }
                    })
                    .start();
            animateMonthChange(true);
        });

        cardModeSub.setOnClickListener(v -> viewModel.setTrackerMode(TrackerMode.SUBSCRIPTION));
        cardModeDailies.setOnClickListener(v -> viewModel.setTrackerMode(TrackerMode.DAILIES));

        flActionsContainer = view.findViewById(R.id.fl_actions_container);
        llActions = view.findViewById(R.id.ll_actions);
        llSelectionActions = view.findViewById(R.id.ll_selection_actions);
        btnSelectionMark = view.findViewById(R.id.btn_selection_mark);
        btnSelectionUnmark = view.findViewById(R.id.btn_selection_unmark);
        btnSelectAll = view.findViewById(R.id.btn_select_all);
        btnCloseSelection = view.findViewById(R.id.btn_close_selection);

        btnSelectionMark.setOnClickListener(v -> {
            btnSelectionMark.animate()
                    .scaleX(0.96f)
                    .scaleY(0.96f)
                    .setDuration(70)
                    .withEndAction(() -> {
                        if (isAdded() && btnSelectionMark != null) {
                            btnSelectionMark.animate().scaleX(1.0f).scaleY(1.0f).setDuration(90).start();
                        }
                    })
                    .start();
            applySelectionWithFutureCheck(true);
        });

        btnSelectionUnmark.setOnClickListener(v -> {
            btnSelectionUnmark.animate()
                    .scaleX(0.96f)
                    .scaleY(0.96f)
                    .setDuration(70)
                    .withEndAction(() -> {
                        if (isAdded() && btnSelectionUnmark != null) {
                            btnSelectionUnmark.animate().scaleX(1.0f).scaleY(1.0f).setDuration(90).start();
                        }
                    })
                    .start();
            applySelectionWithFutureCheck(false);
        });

        btnSelectAll.setOnClickListener(v -> {
            btnSelectAll.animate()
                    .scaleX(0.88f)
                    .scaleY(0.88f)
                    .setDuration(60)
                    .withEndAction(() -> {
                        if (isAdded() && btnSelectAll != null) {
                            btnSelectAll.animate().scaleX(1.0f).scaleY(1.0f).setDuration(80).start();
                        }
                    })
                    .start();
            viewModel.selectAllCurrentMonth(viewModel.getCalendarCellsLiveData().getValue());
        });

        btnCloseSelection.setOnClickListener(v -> {
            btnCloseSelection.animate()
                    .scaleX(0.88f)
                    .scaleY(0.88f)
                    .setDuration(60)
                    .withEndAction(() -> {
                        if (isAdded() && btnCloseSelection != null) {
                            btnCloseSelection.animate().scaleX(1.0f).scaleY(1.0f).setDuration(80).start();
                        }
                    })
                    .start();
            viewModel.exitSelectionMode();
        });

        backPressedCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                viewModel.exitSelectionMode();
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), backPressedCallback);

        calendarGrid.setOnSwipeListener(new CalendarGrid.OnSwipeListener() {
            @Override public void onSwipeLeft() { animateMonthChange(true); }
            @Override public void onSwipeRight() { animateMonthChange(false); }
        });

        observeViewModel();
        isFirstLaunch = true;
        lastLoadedRevision = ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(requireContext()).getTrackerRevision();
        viewModel.refreshData();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        updatePillsVisibility(true);
        long currentRevision = ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(requireContext()).getTrackerRevision();
        boolean gameChanged = syncGameOnVisible();
        if (!isFirstLaunch && !gameChanged && viewModel != null && currentRevision != lastLoadedRevision) {
            viewModel.refreshData();
        }
        lastLoadedRevision = currentRevision;
        isFirstLaunch = false;
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            updatePillsVisibility(true);
            long currentRevision = ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(requireContext()).getTrackerRevision();
            boolean gameChanged = syncGameOnVisible();
            if (!gameChanged && viewModel != null && currentRevision != lastLoadedRevision) {
                viewModel.refreshData();
            }
            lastLoadedRevision = currentRevision;
        }
    }

    private boolean syncGameOnVisible() {
        if (mainActivityView == null || mainActivityView.getSubType() == null || viewModel == null) {
            return false;
        }
        GameType current = mainActivityView.getSubType();
        if (pillsAdapter != null) {
            pillsAdapter.setSelectedGame(current);
            CarouselAnimator.alignSelectedGame(rvGameTypes, pillsAdapter, current, false);
        }
        boolean hasStaleGame = lastRenderedGame != null && lastRenderedGame != current;
        if (hasStaleGame) {
            hideStaleGameContent();
            updateGameTypeUi(current);
        }
        if (viewModel.getCurrentGameType() != current) {
            viewModel.setGameType(current);
            return true;
        }
        if (hasStaleGame) {
            viewModel.refreshData();
            return true;
        }
        return false;
    }

    private void hideStaleGameContent() {
        if (calendarGrid != null) {
            calendarGrid.animate().cancel();
            calendarGrid.setAlpha(0f);
        }
        if (mcvStatsCard != null) {
            mcvStatsCard.animate().cancel();
            mcvStatsCard.setAlpha(0f);
        }
        if (tvModeSubSubtitle != null) {
            tvModeSubSubtitle.setText("");
        }
        if (tvModeDailiesSubtitle != null) {
            tvModeDailiesSubtitle.setText("");
        }
        if (subsCounterView != null) {
            subsCounterView.setText("");
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (backPressedCallback != null) {
            backPressedCallback.remove();
            backPressedCallback = null;
        }
        isAnimatingMonth = false;
        pendingMonthDirection = 0;
        isSlideOutFinished = false;
        pendingCells = null;
        isFirstRender = true;
        lastRenderedGame = null;
        cellViewsPool.clear();
        if (calendarGrid != null) {
            calendarGrid.animate().cancel();
            calendarGrid.removeCallbacks(null);
            calendarGrid = null;
        }
        if (mcvStatsCard != null) {
            mcvStatsCard.animate().cancel();
        }
        if (checkButton != null) {
            checkButton.animate().cancel();
        }
        if (btnSelectionMark != null) {
            btnSelectionMark.animate().cancel();
        }
        if (btnSelectionUnmark != null) {
            btnSelectionUnmark.animate().cancel();
        }
        if (btnSelectAll != null) {
            btnSelectAll.animate().cancel();
        }
        if (btnCloseSelection != null) {
            btnCloseSelection.animate().cancel();
        }
        if (activeCalendarSheet != null) {
            activeCalendarSheet.dismiss();
            activeCalendarSheet = null;
        }
        activeCalendarSheetContainer = null;
        if (activeDayDetailsSheet != null) {
            activeDayDetailsSheet.dismiss();
            activeDayDetailsSheet = null;
        }
        isCalendarMoreMenuInStack = false;
        mainActivityView = null;
        subsCounterView = null;
        rvGameTypes = null;
        pillsAdapter = null;
        layoutManager = null;
        gemIcon = null;
        subsCountTitle = null;
        wishIcon = null;
        monthHeader = null;
        yearHeader = null;
        cardModeSub = null;
        cardModeDailies = null;
        tvModeSubTitle = null;
        tvModeSubSubtitle = null;
        ivModeSubIcon = null;
        tvModeDailiesTitle = null;
        tvModeDailiesSubtitle = null;
        ivModeDailiesIcon = null;
        checkButton = null;
        statsHeader = null;
        mcvStatsCard = null;
        llTrackerSubEmpty = null;
        clTrackerStatsActive = null;
        btnTrackerAddSubEmpty = null;
        btnTrackerRestoreSubEmpty = null;
        flActionsContainer = null;
        llActions = null;
        llSelectionActions = null;
        btnSelectionMark = null;
        btnSelectionUnmark = null;
        btnSelectAll = null;
        btnCloseSelection = null;
        claimPrimogems = null;
        missedPrimogems = null;
        claimWishes = null;
        missedWishes = null;
        laterPrimogems = null;
        laterWishes = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
    }

    private void observeViewModel() {
        ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(requireContext())
                .getTrackerRevisionLiveData()
                .observe(getViewLifecycleOwner(), rev -> {
                    if (rev != null && rev != lastLoadedRevision) {
                        lastLoadedRevision = rev;
                        if (viewModel != null) {
                            viewModel.refreshData();
                        }
                    }
                });
        viewModel.getGameTypeLiveData().observe(getViewLifecycleOwner(), this::updateGameTypeUi);
        viewModel.getTrackerModeLiveData().observe(getViewLifecycleOwner(), this::updateTrackerModeUi);
        viewModel.getSelectedMonthLiveData().observe(getViewLifecycleOwner(), this::updateHeaderMonth);
        viewModel.getSelectedYearLiveData().observe(getViewLifecycleOwner(), year -> {
            String yearStr = String.valueOf(year);
            if (!isFirstRender) {
                TextAnimator.crossfade(yearHeader, yearStr);
            } else {
                yearHeader.setText(yearStr);
            }
        });
        viewModel.getRenderStateLiveData().observe(getViewLifecycleOwner(), state -> {
            if (state == null || !isAdded()) return;
            if (viewModel != null && state.gameType != viewModel.getCurrentGameType()) return;
            boolean isGameSwitch = lastRenderedGame != null && lastRenderedGame != state.gameType;
            lastRenderedGame = state.gameType;
            if (calendarGrid != null && calendarGrid.getVisibility() != View.VISIBLE) {
                calendarGrid.setVisibility(View.VISIBLE);
            }
            if (mcvStatsCard != null && mcvStatsCard.getVisibility() != View.VISIBLE) {
                mcvStatsCard.setVisibility(View.VISIBLE);
            }
            updateSubsCountUi(state.subsCount);
            updateDailiesProgressUi(state.dailiesProgress);
            updateStatisticsUi(state.statistic);
            renderCalendarGrid(state.cells);
            if (isGameSwitch || (mcvStatsCard != null && mcvStatsCard.getAlpha() < 0.99f)) {
                if (calendarGrid != null && !isAnimatingMonth) {
                    calendarGrid.animate()
                            .alpha(1f)
                            .setDuration(280)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                }
                if (mcvStatsCard != null) {
                    mcvStatsCard.animate()
                            .alpha(1f)
                            .setDuration(280)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                }
            }
        });
        viewModel.getOpenDayDetailsEvent().observe(getViewLifecycleOwner(), this::showDayDetailsSheet);

        viewModel.getToastMessageEvent().observe(getViewLifecycleOwner(), resId -> {
            if (resId != null) {
                UiMessageHelper.show(this, resId);
            }
        });

        viewModel.getOpenAddSubscriptionDialogEvent().observe(getViewLifecycleOwner(), this::showAddSubscriptionDialog);
        viewModel.getOpenRestoreSubscriptionDialogEvent().observe(getViewLifecycleOwner(), unused -> showRestoreSubscriptionDialog());

        getParentFragmentManager().setFragmentResultListener(
                "tracker_confirm_add_sub",
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    if (!result.getBoolean(ConfirmBottomSheetDialog.RESULT_KEY_CONFIRMED, false)) return;
                    showAddSubscriptionDialog(LocalDate.now());
                }
        );

        getParentFragmentManager().setFragmentResultListener(
                "tracker_confirm_future_daily",
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    int year = result.getInt("year", -1);
                    int dayOfYear = result.getInt("day_of_year", -1);
                    boolean isChecked = result.getBoolean("is_checked", false);
                    if (result.getBoolean(ConfirmBottomSheetDialog.RESULT_KEY_CONFIRMED, false)) {
                        if (year != -1 && dayOfYear != -1) {
                            viewModel.toggleDailyStatus(year, dayOfYear, isChecked);
                        }
                    } else if (activeDayDetailsSheet != null && activeDayDetailsSheet.isShowing()) {
                        MaterialSwitch sw = activeDayDetailsSheet.findViewById(R.id.switch_daily);
                        if (sw != null) {
                            suppressDailySwitchChange = true;
                            sw.setChecked(!isChecked);
                            suppressDailySwitchChange = false;
                        }
                    }
                }
        );

        getParentFragmentManager().setFragmentResultListener(
                "tracker_confirm_future_sub",
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    int year = result.getInt("year", -1);
                    int dayOfYear = result.getInt("day_of_year", -1);
                    boolean isChecked = result.getBoolean("is_checked", false);
                    if (result.getBoolean(ConfirmBottomSheetDialog.RESULT_KEY_CONFIRMED, false)) {
                        if (year != -1 && dayOfYear != -1) {
                            viewModel.toggleSubStatus(year, dayOfYear, isChecked);
                        }
                    } else if (activeDayDetailsSheet != null && activeDayDetailsSheet.isShowing()) {
                        MaterialSwitch sw = activeDayDetailsSheet.findViewById(R.id.switch_sub);
                        if (sw != null) {
                            suppressSubSwitchChange = true;
                            sw.setChecked(!isChecked);
                            suppressSubSwitchChange = false;
                        }
                    }
                }
        );

        getParentFragmentManager().setFragmentResultListener(
                "tracker_confirm_add_sub_date",
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    if (!result.getBoolean(ConfirmBottomSheetDialog.RESULT_KEY_CONFIRMED, false)) return;
                    int count = result.getInt("count", -1);
                    long epochDay = result.getLong("epoch_day", Long.MIN_VALUE);
                    if (count > 0 && epochDay != Long.MIN_VALUE) {
                        if (activeCalendarSheet != null && activeCalendarSheet.isShowing()) {
                            activeCalendarSheet.dismiss();
                        }
                        viewModel.addSubscriptionChain(count, LocalDate.ofEpochDay(epochDay));
                    }
                }
        );

        getParentFragmentManager().setFragmentResultListener(
                "tracker_confirm_delete_sub",
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    if (!result.getBoolean(ConfirmBottomSheetDialog.RESULT_KEY_CONFIRMED, false)) return;
                    viewModel.deletingSub();
                }
        );

        getParentFragmentManager().setFragmentResultListener(
                "tracker_confirm_future_selection",
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    if (!result.getBoolean(ConfirmBottomSheetDialog.RESULT_KEY_CONFIRMED, false)) return;
                    boolean mark = result.getBoolean("mark", false);
                    viewModel.markSelectedDays(mark);
                }
        );

        viewModel.getOpenSubAddingDialogEvent().observe(getViewLifecycleOwner(), unused -> {
            if (isAdded()) {
                showAddingSubDialog(requireContext());
            }
        });

        viewModel.getOpenSubDeletingDialogEvent().observe(getViewLifecycleOwner(), unused -> {
            Context context = getContext();
            if (context != null) {
                showDeletingSubDialog(context);
            }
        });

        viewModel.getVibrateEvent().observe(getViewLifecycleOwner(), unused -> triggerVibration());
        viewModel.getPlaySoundEvent().observe(getViewLifecycleOwner(), this::playSound);
        viewModel.getIsSelectionModeLiveData().observe(getViewLifecycleOwner(), this::updateSelectionModeUi);
        viewModel.getSelectedDatesLiveData().observe(getViewLifecycleOwner(), this::updateSelectedDatesUi);

        if (mainActivityView != null) {
            mainActivityView.getMainActivityViewModel().getEnabledGamesLiveData().observe(getViewLifecycleOwner(), games ->
                    updatePillsVisibility(true));
            mainActivityView.getMainActivityViewModel().getSubTypeLiveData().observe(getViewLifecycleOwner(), game -> {
                if (pillsAdapter != null) {
                    pillsAdapter.setSelectedGame(game);
                    CarouselAnimator.alignSelectedGame(rvGameTypes, pillsAdapter, game, rvGameTypes != null && rvGameTypes.isLaidOut());
                }
                if (lastRenderedGame != null && lastRenderedGame != game) {
                    hideStaleGameContent();
                    updateGameTypeUi(game);
                }
                if (viewModel != null && viewModel.getCurrentGameType() != game) {
                    viewModel.setGameType(game);
                }
            });
        }
    }

    private void updateSelectionModeUi(boolean isSelectionMode) {
        if (backPressedCallback != null) {
            backPressedCallback.setEnabled(isSelectionMode);
        }
        if (flActionsContainer != null) {
            TransitionManager.beginDelayedTransition(flActionsContainer, new Fade().setDuration(160));
            llActions.setVisibility(isSelectionMode ? View.GONE : View.VISIBLE);
            llSelectionActions.setVisibility(isSelectionMode ? View.VISIBLE : View.GONE);
        }
        updateSelectedDatesUi(viewModel.getSelectedDatesLiveData().getValue());
    }

    private void updateSelectedDatesUi(Set<LocalDate> selectedDates) {
        if (!isAdded()) return;
        int count = (selectedDates != null) ? selectedDates.size() : 0;
        if (btnSelectionMark != null) {
            btnSelectionMark.setText(count > 0 ? getString(R.string.btn_selection_mark_count, count) : getString(R.string.btn_selection_mark));
        }
        if (btnSelectionUnmark != null) {
            btnSelectionUnmark.setText(count > 0 ? getString(R.string.btn_selection_unmark_count, count) : getString(R.string.btn_selection_unmark));
        }

        List<CalendarCellUiModel> cells = viewModel.getCalendarCellsLiveData().getValue();
        if (cells == null || cellViewsPool.isEmpty()) return;

        boolean isSelectionMode = viewModel.isSelectionMode();
        for (int i = 0; i < Math.min(cells.size(), cellViewsPool.size()); i++) {
            View cellView = cellViewsPool.get(i);
            View overlay = cellView.findViewById(R.id.view_selection_overlay);
            if (overlay == null) continue;

            CalendarCellUiModel model = cells.get(i);
            if (!model.isVisible || !isSelectionMode) {
                overlay.setVisibility(View.GONE);
            } else {
                LocalDate cellDate = LocalDate.of(model.year, model.month, model.dayOfMonth);
                boolean isSelected = selectedDates != null && selectedDates.contains(cellDate);
                if (isSelected) {
                    if (overlay.getVisibility() != View.VISIBLE) {
                        overlay.setVisibility(View.VISIBLE);
                        overlay.setScaleX(0.7f);
                        overlay.setScaleY(0.7f);
                        overlay.animate().scaleX(1.0f).scaleY(1.0f).setDuration(120).start();
                    }
                } else {
                    overlay.setVisibility(View.GONE);
                }
            }
        }
    }

    private void updateTrackerModeUi(TrackerMode mode) {
        if (getContext() == null) return;
        Context context = requireContext();
        float density = getResources().getDisplayMetrics().density;

        if (mode == TrackerMode.SUBSCRIPTION) {
            cardModeSub.setStrokeColor(ContextCompat.getColor(context, R.color.check));
            cardModeSub.setStrokeWidth((int) (2 * density));
            tvModeSubTitle.setTextColor(ContextCompat.getColor(context, R.color.text));
            ivModeSubIcon.setColorFilter(ContextCompat.getColor(context, R.color.check));

            cardModeDailies.setStrokeColor(ContextCompat.getColor(context, R.color.divider_color));
            cardModeDailies.setStrokeWidth((int) (1 * density));
            tvModeDailiesTitle.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            ivModeDailiesIcon.setColorFilter(ContextCompat.getColor(context, R.color.text_secondary));

            statsHeader.setText(R.string.stat_header_sub);
            GameType game = viewModel.getCurrentGameType();
            subsCountTitle.setText(game.getSubTitleResId());
            Integer count = viewModel.getSubsCountLiveData().getValue();
            subsCounterView.setText(String.valueOf(count != null ? count : 0));
        } else {
            cardModeDailies.setStrokeColor(ContextCompat.getColor(context, R.color.check));
            cardModeDailies.setStrokeWidth((int) (2 * density));
            tvModeDailiesTitle.setTextColor(ContextCompat.getColor(context, R.color.text));
            ivModeDailiesIcon.setColorFilter(ContextCompat.getColor(context, R.color.check));

            cardModeSub.setStrokeColor(ContextCompat.getColor(context, R.color.divider_color));
            cardModeSub.setStrokeWidth((int) (1 * density));
            tvModeSubTitle.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            ivModeSubIcon.setColorFilter(ContextCompat.getColor(context, R.color.text_secondary));

            statsHeader.setText(R.string.stat_header_dailies);
            subsCountTitle.setText(R.string.sheet_status_completed);
            int[] progress = viewModel.getDailiesProgressLiveData().getValue();
            if (progress != null && progress.length >= 2) {
                subsCounterView.setText(getString(R.string.tracker_mode_dailies_subtitle, progress[0], progress[1]));
            }
        }
        if (viewModel.getSubsCountLiveData().getValue() != null) {
            updateTrackerSubscriptionStateUi();
        }
    }

    private void updateSubsCountUi(Integer count) {
        int cnt = (count != null) ? count : 0;
        tvModeSubSubtitle.setText(getString(R.string.tracker_mode_sub_subtitle, cnt));
        if (viewModel.getCurrentMode() == TrackerMode.SUBSCRIPTION) {
            subsCounterView.setText(String.valueOf(cnt));
        }
        if (viewModel.getSubsCountLiveData().getValue() != null) {
            updateTrackerSubscriptionStateUi();
        }
    }

    private void updateTrackerSubscriptionStateUi() {
        if (getContext() == null || checkButton == null) return;
        TrackerMode mode = viewModel.getCurrentMode();
        Integer count = viewModel.getSubsCountLiveData().getValue();
        int cnt = (count != null) ? count : 0;
        float density = getResources().getDisplayMetrics().density;

        boolean isSubMode = (mode == TrackerMode.SUBSCRIPTION);
        boolean isSubEmpty = isSubMode && (cnt <= 0);

        if (isSubMode) {
            if (isSubEmpty) {
                if (llTrackerSubEmpty != null) llTrackerSubEmpty.setVisibility(View.VISIBLE);
                if (clTrackerStatsActive != null) clTrackerStatsActive.setVisibility(View.GONE);
                checkButton.setText(R.string.tracker_btn_add_sub);
                checkButton.setIconResource(R.drawable.icon_plus);
                checkButton.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
                checkButton.setIconPadding((int) (8 * density));
            } else {
                if (llTrackerSubEmpty != null) llTrackerSubEmpty.setVisibility(View.GONE);
                if (clTrackerStatsActive != null) clTrackerStatsActive.setVisibility(View.VISIBLE);
                checkButton.setText(R.string.btn_mark_sub);
                checkButton.setIcon(null);
            }
        } else {
            if (llTrackerSubEmpty != null) llTrackerSubEmpty.setVisibility(View.GONE);
            if (clTrackerStatsActive != null) clTrackerStatsActive.setVisibility(View.VISIBLE);
            checkButton.setText(R.string.btn_mark_dailies);
            checkButton.setIcon(null);
        }
    }

    private void updateDailiesProgressUi(int[] progress) {
        if (progress == null || progress.length < 2) return;
        tvModeDailiesSubtitle.setText(getString(R.string.tracker_mode_dailies_subtitle, progress[0], progress[1]));
        if (viewModel.getCurrentMode() == TrackerMode.DAILIES) {
            subsCounterView.setText(getString(R.string.tracker_mode_dailies_subtitle, progress[0], progress[1]));
        }
    }

    private void triggerVibration() {
        Context context = getContext();
        if (context == null) return;
        HapticHelper.vibrate(context, 60);
    }

    private void initGameTypePills(View view) {
        rvGameTypes = view.findViewById(R.id.rv_game_types);

        layoutManager = new LinearLayoutManager(getActivity(), LinearLayoutManager.HORIZONTAL, false);
        rvGameTypes.setLayoutManager(layoutManager);

        List<GameType> enabledGames = mainActivityView != null ? mainActivityView.getEnabledGames() : Collections.singletonList(GameType.GENSHIN);

        GameType currentType = (mainActivityView != null && mainActivityView.getSubType() != null)
                ? mainActivityView.getSubType()
                : viewModel.getCurrentGameType();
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
                })
        );

        CarouselAnimator.setupItemAnimator(rvGameTypes);
        rvGameTypes.setAdapter(pillsAdapter);
        viewModel.setGameTypeSilently(currentType);
        updatePillsVisibility(false);
    }

    private void updatePillsVisibility(boolean allowRefresh) {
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
                if (allowRefresh) {
                    viewModel.setGameType(monoGame);
                } else {
                    viewModel.setGameTypeSilently(monoGame);
                }
            }
        }
        if (pillsAdapter != null) {
            pillsAdapter.updateData(enabled, mainActivityView.getSubType());
            if (isMultiGame) {
                CarouselAnimator.alignSelectedGame(rvGameTypes, pillsAdapter, mainActivityView.getSubType(), false);
            }
        }
    }

    private void updateGameTypeUi(GameType gameType) {
        gemIcon.setImageResource(gameType.getCurrencyIconResId());
        wishIcon.setImageResource(gameType.getPullIconResId());
        if (viewModel.getCurrentMode() == TrackerMode.SUBSCRIPTION) {
            subsCountTitle.setText(gameType.getSubTitleResId());
        }
    }

    private void animateMonthChange(boolean isNext) {
        if (isAnimatingMonth) return;
        isAnimatingMonth = true;
        pendingMonthDirection = isNext ? 1 : -1;
        isSlideOutFinished = false;
        pendingCells = null;

        int width = calendarGrid.getWidth();
        if (width == 0) {
            notifyViewModelMonthChange(isNext);
            isAnimatingMonth = false;
            pendingMonthDirection = 0;
            return;
        }

        float targetOutX = isNext ? -width * 0.35f : width * 0.35f;

        calendarGrid.animate()
                .translationX(targetOutX)
                .alpha(0f)
                .setDuration(120)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (!isAdded() || calendarGrid == null) return;
                    isSlideOutFinished = true;
                    if (pendingCells != null) {
                        applyCellsAndSlideIn(pendingCells, pendingMonthDirection);
                        pendingCells = null;
                    }
                })
                .start();

        notifyViewModelMonthChange(isNext);
    }

    private void notifyViewModelMonthChange(boolean isNext) {
        if (isNext) {
            viewModel.nextMonth();
        } else {
            viewModel.previousMonth();
        }
    }

    private void renderCalendarGrid(List<CalendarCellUiModel> cells) {
        if (!isAdded() || getContext() == null || cells == null || cells.size() < 42) return;

        if (isAnimatingMonth && !isSlideOutFinished) {
            pendingCells = cells;
            return;
        }

        if (isAnimatingMonth) {
            applyCellsAndSlideIn(cells, pendingMonthDirection);
            return;
        }

        bindCellData(cells);
    }

    private void applyCellsAndSlideIn(List<CalendarCellUiModel> cells, int direction) {
        int width = calendarGrid.getWidth();
        float startInX = direction > 0 ? width * 0.35f : -width * 0.35f;

        calendarGrid.setTranslationX(startInX);
        calendarGrid.setAlpha(0f);

        bindCellData(cells);

        calendarGrid.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(160)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    if (!isAdded() || calendarGrid == null) return;
                    isAnimatingMonth = false;
                    pendingMonthDirection = 0;
                    isSlideOutFinished = false;
                })
                .start();
    }

    private void bindCellData(List<CalendarCellUiModel> cells) {
        Context context = requireContext();
        boolean hasSixthRow = false;
        for (int i = 35; i < 42; i++) {
            if (cells.get(i).isVisible) {
                hasSixthRow = true;
                break;
            }
        }
        int activeRows = hasSixthRow ? 6 : 5;

        if (!isFirstRender && lastActiveRows != -1 && lastActiveRows != activeRows) {
            ViewGroup parent = (ViewGroup) calendarGrid.getParent();
            if (parent != null && parent.getParent() instanceof ViewGroup) {
                ViewGroup rootContainer = (ViewGroup) parent.getParent();
                TransitionSet set = new TransitionSet();
                set.addTransition(new ChangeBounds());
                set.addTransition(new Fade());
                set.setDuration(220);
                set.setInterpolator(new AccelerateDecelerateInterpolator());
                TransitionManager.beginDelayedTransition(rootContainer, set);
            }
        }
        lastActiveRows = activeRows;
        boolean wasFirstRender = isFirstRender;
        isFirstRender = false;

        if (wasFirstRender && !isAnimatingMonth && calendarGrid.getAlpha() < 0.99f) {
            calendarGrid.animate()
                    .alpha(1f)
                    .setDuration(160)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }

        Set<LocalDate> selectedDates = viewModel.getSelectedDatesLiveData().getValue();
        boolean isSelectionMode = viewModel.isSelectionMode();

        for (int i = 0; i < 42; i++) {
            View cellView = cellViewsPool.get(i);
            TextView tvDay = cellView.findViewById(R.id.tv_day_number);
            View overlay = cellView.findViewById(R.id.view_selection_overlay);
            CalendarCellUiModel model = cells.get(i);

            if (i >= 35 && activeRows == 5) {
                cellView.setVisibility(View.GONE);
                tvDay.setText("");
                tvDay.setBackground(null);
                if (overlay != null) overlay.setVisibility(View.GONE);
                cellView.setOnClickListener(null);
                cellView.setOnLongClickListener(null);
                continue;
            }

            if (!model.isVisible) {
                cellView.setVisibility(View.INVISIBLE);
                tvDay.setText("");
                tvDay.setBackground(null);
                if (overlay != null) overlay.setVisibility(View.GONE);
                cellView.setOnClickListener(null);
                cellView.setOnLongClickListener(null);
            } else {
                cellView.setVisibility(View.VISIBLE);
                tvDay.setText(String.valueOf(model.dayOfMonth));
                if (model.backgroundRes != 0) {
                    tvDay.setBackgroundResource(model.backgroundRes);
                } else {
                    tvDay.setBackground(null);
                }
                tvDay.setTextColor(ContextCompat.getColor(context, model.textColorRes));

                LocalDate cellDate = LocalDate.of(model.year, model.month, model.dayOfMonth);
                String dateDesc = cellDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()));
                cellView.setContentDescription(dateDesc);

                boolean isSelected = isSelectionMode && selectedDates != null && selectedDates.contains(cellDate);
                if (overlay != null) {
                    overlay.setVisibility(isSelected ? View.VISIBLE : View.GONE);
                }

                cellView.setOnClickListener(v -> {
                    if (viewModel.isSelectionMode()) {
                        viewModel.toggleDateSelection(cellDate);
                    } else {
                        viewModel.onCellClick(model);
                    }
                });

                cellView.setOnLongClickListener(v -> {
                    if (!viewModel.isSelectionMode()) {
                        viewModel.enterSelectionMode(cellDate);
                    } else {
                        viewModel.toggleDateSelection(cellDate);
                    }
                    return true;
                });
            }
        }
    }

    private void updateStatisticsUi(Statistic statistic) {
        if (statistic == null) return;

        NumberCountAnimator.animate(claimPrimogems, statistic.claimGems);
        NumberCountAnimator.animate(missedPrimogems, statistic.missedGems);
        NumberCountAnimator.animate(claimWishes, statistic.claimWishes);
        NumberCountAnimator.animate(missedWishes, statistic.missedWishes);

        NumberCountAnimator.animate(laterPrimogems, Math.max(0, statistic.laterGems));
        NumberCountAnimator.animate(laterWishes, Math.max(0, statistic.laterWishes));
    }

    @SuppressLint("SetTextI18n")
    private void updateHeaderMonth(int month) {
        Month monthObj = Month.of(month);
        Locale locale = LocaleList.getDefault().get(0);
        String printMonth = monthObj.getDisplayName(TextStyle.FULL_STANDALONE, locale);
        String formattedMonth = printMonth.substring(0, 1).toUpperCase(locale) + printMonth.substring(1);
        if (!isFirstRender) {
            TextAnimator.crossfade(monthHeader, formattedMonth);
        } else {
            monthHeader.setText(formattedMonth);
        }
    }

    private void initCalendarGrid() {
        if (!cellViewsPool.isEmpty() && calendarGrid.getChildCount() == 42) return;

        calendarGrid.removeAllViews();
        cellViewsPool.clear();

        Context context = requireContext();
        float density = getResources().getDisplayMetrics().density;
        int cellHeightInPx = getResources().getDimensionPixelSize(R.dimen.calendar_cell_min_height);
        int marginInPx = getResources().getDimensionPixelSize(R.dimen.calendar_cell_margin);
        int tvSizePx = getResources().getDimensionPixelSize(R.dimen.calendar_day_number_size);
        Typeface customTypeface = ResourcesCompat.getFont(context, R.font.genshin_font);

        TypedValue typedValue = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, typedValue, true);
        int rippleResId = typedValue.resourceId;

        for (int i = 0; i < 42; i++) {
            FrameLayout cellView = new FrameLayout(context);
            cellView.setClickable(true);
            cellView.setFocusable(true);
            if (rippleResId != 0) {
                cellView.setBackgroundResource(rippleResId);
            }

            TextView tvDay = new TextView(context);
            tvDay.setId(R.id.tv_day_number);
            FrameLayout.LayoutParams tvParams = new FrameLayout.LayoutParams(tvSizePx, tvSizePx, Gravity.CENTER);
            tvDay.setLayoutParams(tvParams);
            tvDay.setGravity(Gravity.CENTER);
            tvDay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            tvDay.setTypeface(customTypeface != null ? customTypeface : Typeface.DEFAULT, Typeface.BOLD);
            tvDay.setTextColor(ContextCompat.getColor(context, R.color.text));
            cellView.addView(tvDay);

            View selectionOverlay = new View(context);
            selectionOverlay.setId(R.id.view_selection_overlay);
            FrameLayout.LayoutParams overlayParams = new FrameLayout.LayoutParams(tvSizePx, tvSizePx, Gravity.CENTER);
            selectionOverlay.setLayoutParams(overlayParams);
            selectionOverlay.setBackgroundResource(R.drawable.bg_calendar_cell_selected);
            selectionOverlay.setVisibility(View.GONE);
            cellView.addView(selectionOverlay);

            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = cellHeightInPx;
            params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            params.setMargins(marginInPx, marginInPx, marginInPx, marginInPx);
            cellView.setLayoutParams(params);

            cellView.setVisibility(i < 35 ? View.INVISIBLE : View.GONE);
            calendarGrid.addView(cellView);
            cellViewsPool.add(cellView);
        }
        calendarGrid.setAlpha(0f);
    }

    private void showDayDetailsSheet(CalendarCellUiModel cell) {
        if (cell == null || !isAdded()) return;

        Context context = requireContext();
        if (activeDayDetailsSheet != null) {
            activeDayDetailsSheet.dismiss();
        }
        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        activeDayDetailsSheet = dialog;
        dialog.setOnDismissListener(d -> {
            if (activeDayDetailsSheet == dialog) {
                activeDayDetailsSheet = null;
            }
        });
        dialog.setContentView(R.layout.dialog_day_details_sheet);

        TextView tvDate = dialog.findViewById(R.id.tv_sheet_date);
        TextView tvFutureBadge = dialog.findViewById(R.id.tv_future_date_badge);
        TextView tvGame = dialog.findViewById(R.id.tv_sheet_game);
        View rowDaily = dialog.findViewById(R.id.row_daily);
        MaterialSwitch switchDaily = dialog.findViewById(R.id.switch_daily);
        View rowSub = dialog.findViewById(R.id.row_sub);
        View rowAddMoreSub = dialog.findViewById(R.id.row_add_more_sub);
        View rowStartSub = dialog.findViewById(R.id.row_start_sub);
        MaterialSwitch switchSub = dialog.findViewById(R.id.switch_sub);
        TextView tvSubTitle = dialog.findViewById(R.id.tv_sub_row_title);
        TextView tvSubSubtitle = dialog.findViewById(R.id.tv_sub_row_subtitle);
        ImageView ivSubIcon = dialog.findViewById(R.id.iv_sub_icon);

        LocalDate dateObj = LocalDate.of(cell.year, cell.month, cell.dayOfMonth);
        boolean isFuture = dateObj.isAfter(LocalDate.now());
        Locale locale = LocaleList.getDefault().get(0);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", locale);
        String formattedDate = dateObj.format(formatter);
        formattedDate = formattedDate.substring(0, 1).toUpperCase(locale) + formattedDate.substring(1);

        if (tvDate != null) tvDate.setText(formattedDate);
        if (tvFutureBadge != null) {
            tvFutureBadge.setVisibility(isFuture ? View.VISIBLE : View.GONE);
        }
        if (tvGame != null) tvGame.setText(getString(viewModel.getCurrentGameType().getNameResId()));

        final String finalFormattedDate = formattedDate;

        if (switchDaily != null) {
            suppressDailySwitchChange = true;
            switchDaily.setChecked(cell.dailyStatus == 1);
            switchDaily.jumpDrawablesToCurrentState();
            suppressDailySwitchChange = false;
            switchDaily.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (suppressDailySwitchChange) return;
                if (isFuture) {
                    Bundle payload = new Bundle();
                    payload.putInt("year", cell.year);
                    payload.putInt("day_of_year", cell.dayOfYear);
                    payload.putBoolean("is_checked", isChecked);
                    ConfirmBottomSheetDialog.newInstance(
                                    "tracker_confirm_future_daily",
                                    getString(R.string.future_date_warning_title),
                                    getString(R.string.future_date_action_confirm_message, finalFormattedDate),
                                    getString(R.string.ok_button),
                                    getString(R.string.cancel),
                                    false,
                                    payload)
                            .show(getParentFragmentManager(), "confirm_future_daily");
                } else {
                    viewModel.toggleDailyStatus(cell.year, cell.dayOfYear, isChecked);
                }
            });
            if (rowDaily != null) {
                rowDaily.setOnClickListener(v -> switchDaily.toggle());
            }
        }

        GameType currentGame = viewModel.getCurrentGameType();
        if (ivSubIcon != null) {
            ivSubIcon.setImageResource(currentGame.getCurrencyIconResId());
        }

        int currentSubs = viewModel.getSubsCountLiveData().getValue() != null ? viewModel.getSubsCountLiveData().getValue() : 0;

        if (cell.subDaysRemaining > 0) {
            if (rowSub != null) rowSub.setVisibility(View.VISIBLE);
            if (rowStartSub != null) rowStartSub.setVisibility(View.GONE);

            if (rowAddMoreSub != null) {
                if (currentSubs < 6) {
                    rowAddMoreSub.setVisibility(View.VISIBLE);
                    rowAddMoreSub.setOnClickListener(v -> {
                        dialog.dismiss();
                        showAddSubscriptionDialog(LocalDate.now());
                    });
                } else {
                    rowAddMoreSub.setVisibility(View.GONE);
                }
            }

            if (tvSubTitle != null) {
                tvSubTitle.setText(currentGame.getSubscriptionNameResId());
            }
            if (tvSubSubtitle != null) {
                String subInfo = getString(R.string.sheet_sub_reward) + " • " + getString(R.string.sheet_sub_remaining, cell.subDaysRemaining);
                tvSubSubtitle.setText(subInfo);
            }
            if (switchSub != null) {
                boolean isClaimed = (cell.status == DayState.STATUS_RECEIVED || cell.status == DayState.STATUS_OLD_RECEIVED);
                suppressSubSwitchChange = true;
                switchSub.setChecked(isClaimed);
                switchSub.jumpDrawablesToCurrentState();
                suppressSubSwitchChange = false;
                switchSub.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    if (suppressSubSwitchChange) return;
                    if (isFuture) {
                        Bundle payload = new Bundle();
                        payload.putInt("year", cell.year);
                        payload.putInt("day_of_year", cell.dayOfYear);
                        payload.putBoolean("is_checked", isChecked);
                        ConfirmBottomSheetDialog.newInstance(
                                        "tracker_confirm_future_sub",
                                        getString(R.string.future_date_warning_title),
                                        getString(R.string.future_date_action_confirm_message, finalFormattedDate),
                                        getString(R.string.ok_button),
                                        getString(R.string.cancel),
                                        false,
                                        payload)
                                .show(getParentFragmentManager(), "confirm_future_sub");
                    } else {
                        viewModel.toggleSubStatus(cell.year, cell.dayOfYear, isChecked);
                    }
                });
                if (rowSub != null) {
                    rowSub.setOnClickListener(v -> switchSub.toggle());
                }
            }
        } else {
            if (rowSub != null) rowSub.setVisibility(View.GONE);
            if (rowAddMoreSub != null) rowAddMoreSub.setVisibility(View.GONE);
            if (rowStartSub != null) {
                rowStartSub.setVisibility(View.VISIBLE);
                rowStartSub.setOnClickListener(v -> {
                    dialog.dismiss();
                    showAddSubscriptionDialog(dateObj);
                });
            }
        }

        dialog.show();
    }

    private boolean ensureCalendarSheet(@NonNull Context context) {
        if (activeCalendarSheet != null && activeCalendarSheet.isShowing() && activeCalendarSheetContainer != null) {
            return true;
        }
        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        FrameLayout container = new FrameLayout(context);
        container.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        dialog.setContentView(container);
        dialog.setOnShowListener(d -> {
            BottomSheetDialog bsd = (BottomSheetDialog) d;
            FrameLayout bottomSheet = bsd.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });
        dialog.setOnDismissListener(d -> {
            if (activeCalendarSheet == dialog) {
                activeCalendarSheet = null;
                activeCalendarSheetContainer = null;
                isCalendarMoreMenuInStack = false;
            }
        });
        activeCalendarSheet = dialog;
        activeCalendarSheetContainer = container;
        return false;
    }

    private void setCalendarSheetContent(@NonNull View nextView, boolean animateTransition) {
        if (activeCalendarSheet == null || activeCalendarSheetContainer == null) return;
        if (animateTransition) {
            FrameLayout bottomSheet = activeCalendarSheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            ViewGroup target = bottomSheet != null ? bottomSheet : activeCalendarSheetContainer;
            TransitionSet transition = new TransitionSet()
                    .addTransition(new ChangeBounds())
                    .addTransition(new Fade(Fade.IN | Fade.OUT))
                    .setDuration(240)
                    .setInterpolator(new AccelerateDecelerateInterpolator());
            TransitionManager.beginDelayedTransition(target, transition);
        }
        activeCalendarSheetContainer.removeAllViews();
        activeCalendarSheetContainer.addView(nextView);
        if (!activeCalendarSheet.isShowing()) {
            activeCalendarSheet.show();
        }
    }

    private void showMoreMenu(@Nullable View view) {
        if (!isAdded()) return;
        Context context = requireContext();
        boolean isTransition = ensureCalendarSheet(context);
        isCalendarMoreMenuInStack = true;
        View sheetView = LayoutInflater.from(context).inflate(R.layout.calendar_more_sheet, activeCalendarSheetContainer, false);

        View btnClose = sheetView.findViewById(R.id.btn_close_calendar_more);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> {
                if (activeCalendarSheet != null) activeCalendarSheet.dismiss();
            });
        }

        View llMultiSelect = sheetView.findViewById(R.id.ll_multi_select);
        if (llMultiSelect != null) {
            llMultiSelect.setOnClickListener(v -> {
                if (activeCalendarSheet != null) activeCalendarSheet.dismiss();
                viewModel.enterSelectionMode(null);
            });
        }

        View llAdd = sheetView.findViewById(R.id.ll_add);
        if (llAdd != null) {
            llAdd.setOnClickListener(v -> {
                int subsCount = viewModel.getSubsCountLiveData().getValue() != null ? viewModel.getSubsCountLiveData().getValue() : 0;
                if (subsCount >= viewModel.getCurrentGameType().getMaxSubs() && activeCalendarSheet != null) {
                    activeCalendarSheet.dismiss();
                }
                viewModel.onAddClick();
            });
        }

        View llRestore = sheetView.findViewById(R.id.ll_restore_sub);
        if (llRestore != null) {
            llRestore.setOnClickListener(v -> {
                int subsCount = viewModel.getSubsCountLiveData().getValue() != null ? viewModel.getSubsCountLiveData().getValue() : 0;
                if (subsCount > 0 && activeCalendarSheet != null) {
                    activeCalendarSheet.dismiss();
                }
                viewModel.onRestoreClick();
            });
        }

        View llDelete = sheetView.findViewById(R.id.ll_delete);
        if (llDelete != null) {
            llDelete.setOnClickListener(v -> {
                if (activeCalendarSheet != null) activeCalendarSheet.dismiss();
                viewModel.onDelClick();
            });
        }

        View llRecovery = sheetView.findViewById(R.id.ll_mark_up_missed_day);
        if (llRecovery != null) {
            llRecovery.setOnClickListener(v -> {
                if (activeCalendarSheet != null) activeCalendarSheet.dismiss();
                viewModel.recoveryMissDay();
            });
        }

        View llCancel = sheetView.findViewById(R.id.ll_cancel_mark);
        if (llCancel != null) {
            llCancel.setOnClickListener(v -> {
                if (activeCalendarSheet != null) activeCalendarSheet.dismiss();
                viewModel.onCancelCheck();
            });
        }

        setCalendarSheetContent(sheetView, isTransition);
    }

    public void showAddingSubDialog(Context context) {
        if (!isAdded()) return;
        if (getParentFragmentManager().findFragmentByTag("tracker_confirm_add_sub") != null) return;
        ConfirmBottomSheetDialog.newInstance(
                "tracker_confirm_add_sub",
                getString(R.string.check_button_text),
                getString(R.string.active_subs_null_question),
                getString(R.string.confirm),
                getString(R.string.cancel),
                false
        ).show(getParentFragmentManager(), "tracker_confirm_add_sub");
    }

    public void showAddSubscriptionDialog(@Nullable LocalDate startDate) {
        if (!isAdded()) return;
        Context context = requireContext();

        final LocalDate effectiveStartDate = (startDate != null) ? startDate : LocalDate.now();
        GameType currentGame = viewModel.getCurrentGameType();
        int currentSubs = viewModel.getSubsCountLiveData().getValue() != null ? viewModel.getSubsCountLiveData().getValue() : 0;
        int maxSubs = currentGame.getMaxSubs();
        int maxAllowed = Math.max(1, maxSubs - currentSubs);

        boolean isTransition = ensureCalendarSheet(context);
        BottomSheetDialog dialog = activeCalendarSheet;
        View sheetView = LayoutInflater.from(context).inflate(R.layout.dialog_add_subscription, activeCalendarSheetContainer, false);

        ImageView ivCurrency = sheetView.findViewById(R.id.iv_dialog_currency);
        TextView tvTitle = sheetView.findViewById(R.id.tv_dialog_title);
        TextView tvGame = sheetView.findViewById(R.id.tv_dialog_game);
        TextView tvChainStatus = sheetView.findViewById(R.id.tv_dialog_chain_status);
        TextView tvDuration = sheetView.findViewById(R.id.tv_preview_duration);
        TextView tvReward = sheetView.findViewById(R.id.tv_preview_reward);
        TextView tvStartDate = sheetView.findViewById(R.id.tv_preview_start_date);
        View btnOpenRestore = sheetView.findViewById(R.id.btn_open_restore_sub);
        MaterialButton btnCancel = sheetView.findViewById(R.id.btn_cancel_add_sub);
        MaterialButton btnConfirm = sheetView.findViewById(R.id.btn_confirm_add_sub);
        ImageButton btnCloseAddSub = sheetView.findViewById(R.id.btn_close_add_sub);

        if (btnCloseAddSub != null) {
            btnCloseAddSub.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnOpenRestore != null) {
            btnOpenRestore.setVisibility(currentSubs == 0 ? View.VISIBLE : View.GONE);
            btnOpenRestore.setOnClickListener(v -> viewModel.onRestoreClick());
        }

        if (ivCurrency != null) ivCurrency.setImageResource(currentGame.getCurrencyIconResId());
        if (tvTitle != null) tvTitle.setText(currentGame.getSubscriptionNameResId());
        if (tvGame != null) tvGame.setText(currentGame.getNameResId());

        if (tvChainStatus != null) {
            if (currentSubs > 0) {
                tvChainStatus.setText(getString(R.string.dialog_add_sub_current_chain, currentSubs, maxSubs));
            } else {
                tvChainStatus.setText(R.string.dialog_add_sub_no_active);
            }
        }

        Chip[] chips = new Chip[6];
        chips[0] = sheetView.findViewById(R.id.chip_1);
        chips[1] = sheetView.findViewById(R.id.chip_2);
        chips[2] = sheetView.findViewById(R.id.chip_3);
        chips[3] = sheetView.findViewById(R.id.chip_4);
        chips[4] = sheetView.findViewById(R.id.chip_5);
        chips[5] = sheetView.findViewById(R.id.chip_6);

        int[][] chipStates = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        ColorStateList chipBgColors = new ColorStateList(chipStates, new int[]{
                ContextCompat.getColor(context, R.color.check),
                ContextCompat.getColor(context, R.color.card_bg)
        });
        ColorStateList chipStrokeColors = new ColorStateList(chipStates, new int[]{
                ContextCompat.getColor(context, R.color.check),
                ContextCompat.getColor(context, R.color.card_stroke)
        });

        for (int i = 0; i < 6; i++) {
            if (chips[i] != null) {
                chips[i].setChipBackgroundColor(chipBgColors);
                chips[i].setChipStrokeColor(chipStrokeColors);
                int countVal = i + 1;
                if (countVal > maxSubs) {
                    chips[i].setVisibility(View.GONE);
                } else if (countVal > maxAllowed) {
                    chips[i].setVisibility(View.VISIBLE);
                    chips[i].setEnabled(false);
                    chips[i].setAlpha(0.35f);
                } else {
                    chips[i].setVisibility(View.VISIBLE);
                    chips[i].setEnabled(true);
                    chips[i].setAlpha(1.0f);
                }
            }
        }

        final int[] selectedCount = {1};
        final boolean[] animateNumbers = {false};

        Runnable updatePreview = () -> {
            int count = selectedCount[0];
            int subDays = currentGame.getSubscriptionDurationDays();
            int addedDays = count * subDays;
            int totalGems = count * currentGame.getSubscriptionTotalCurrency();
            int pullCost = currentGame.getPullCost();

            if (tvDuration != null) {
                NumberCountAnimator.Formatter durationFormatter = val -> {
                    int totalChainDays = currentSubs * subDays + val;
                    return getString(R.string.dialog_add_sub_preview_duration, val, totalChainDays);
                };
                if (animateNumbers[0]) {
                    NumberCountAnimator.animate(tvDuration, addedDays, durationFormatter);
                } else {
                    NumberCountAnimator.setImmediate(tvDuration, addedDays, durationFormatter);
                }
            }
            if (tvReward != null) {
                NumberCountAnimator.Formatter rewardFormatter = val -> {
                    String formattedGems = String.format(Locale.getDefault(), "%,d", val).replace(',', ' ');
                    int pulls = val / pullCost;
                    return getString(R.string.dialog_add_sub_preview_reward, formattedGems, pulls);
                };
                if (animateNumbers[0]) {
                    NumberCountAnimator.animate(tvReward, totalGems, rewardFormatter);
                } else {
                    NumberCountAnimator.setImmediate(tvReward, totalGems, rewardFormatter);
                }
            }
            if (tvStartDate != null) {
                Locale locale = LocaleList.getDefault().get(0);
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("d MMMM yyyy", locale);
                tvStartDate.setText(getString(R.string.dialog_add_sub_start_date, effectiveStartDate.format(formatter)));
            }
        };

        for (int i = 0; i < 6; i++) {
            final int index = i;
            if (chips[i] != null) {
                chips[i].setOnClickListener(v -> {
                    for (int j = 0; j < 6; j++) {
                        if (chips[j] != null) {
                            chips[j].setChecked(j == index);
                        }
                    }
                    selectedCount[0] = index + 1;
                    updatePreview.run();
                });
            }
        }

        updatePreview.run();
        animateNumbers[0] = true;

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> {
                if (isCalendarMoreMenuInStack) {
                    showMoreMenu(null);
                } else {
                    dialog.dismiss();
                }
            });
        }

        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                LocalDate today = LocalDate.now();
                LocalDate endDate = effectiveStartDate.plusDays((long) selectedCount[0] * currentGame.getSubscriptionDurationDays() - 1);
                boolean isFutureStart = effectiveStartDate.isAfter(today);
                boolean isExpiredPast = endDate.isBefore(today);

                if (isFutureStart || isExpiredPast) {
                    Locale locale = LocaleList.getDefault().get(0);
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("d MMMM yyyy", locale);
                    int titleRes = isFutureStart ? R.string.future_date_warning_title : R.string.past_sub_warning_title;
                    String message = isFutureStart
                            ? getString(R.string.future_sub_confirm_message, effectiveStartDate.format(formatter))
                            : getString(R.string.past_sub_confirm_message, effectiveStartDate.format(formatter), endDate.format(formatter));

                    Bundle payload = new Bundle();
                    payload.putInt("count", selectedCount[0]);
                    payload.putLong("epoch_day", effectiveStartDate.toEpochDay());
                    ConfirmBottomSheetDialog.newInstance(
                                    "tracker_confirm_add_sub_date",
                                    getString(titleRes),
                                    message,
                                    getString(R.string.ok_button),
                                    getString(R.string.cancel),
                                    false,
                                    payload)
                            .show(getParentFragmentManager(), "confirm_add_sub_date");
                } else {
                    dialog.dismiss();
                    viewModel.addSubscriptionChain(selectedCount[0], effectiveStartDate);
                }
            });
        }

        setCalendarSheetContent(sheetView, isTransition);
    }

    public void showRestoreSubscriptionDialog() {
        if (!isAdded()) return;
        Context context = requireContext();
        GameType currentGame = viewModel.getCurrentGameType();
        int maxTotalDays = currentGame.getMaxSubs() * currentGame.getSubscriptionDurationDays();

        boolean isTransition = ensureCalendarSheet(context);
        BottomSheetDialog dialog = activeCalendarSheet;
        View sheetView = LayoutInflater.from(context).inflate(R.layout.dialog_restore_subscription, activeCalendarSheetContainer, false);

        ViewGroup llRestoreRoot = sheetView.findViewById(R.id.ll_restore_root);
        View btnClose = sheetView.findViewById(R.id.btn_close_restore_sub);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        ImageView ivCurrency = sheetView.findViewById(R.id.iv_restore_currency);
        TextView tvGame = sheetView.findViewById(R.id.tv_restore_game);
        MaterialButton btnDaysMinus = sheetView.findViewById(R.id.btn_restore_days_minus);
        MaterialButton btnDaysPlus = sheetView.findViewById(R.id.btn_restore_days_plus);
        EditText etDays = sheetView.findViewById(R.id.et_restore_remaining_days);
        TextView tvDaysError = sheetView.findViewById(R.id.tv_restore_days_error);
        View llPastSection = sheetView.findViewById(R.id.ll_restore_past_section);
        Chip chipTodayYes = sheetView.findViewById(R.id.chip_restore_today_yes);
        Chip chipTodayNo = sheetView.findViewById(R.id.chip_restore_today_no);
        Chip chipPastAllClaimed = sheetView.findViewById(R.id.chip_restore_past_all_claimed);
        Chip chipPastSomeMissed = sheetView.findViewById(R.id.chip_restore_past_some_missed);
        Chip chipPastAllMissed = sheetView.findViewById(R.id.chip_restore_past_all_missed);
        LinearLayout llMissedStepper = sheetView.findViewById(R.id.ll_restore_missed_stepper);
        MaterialButton btnMissedMinus = sheetView.findViewById(R.id.btn_restore_missed_minus);
        TextView tvMissedCount = sheetView.findViewById(R.id.tv_restore_missed_count);
        MaterialButton btnMissedPlus = sheetView.findViewById(R.id.btn_restore_missed_plus);
        View llPiggyBankRow = sheetView.findViewById(R.id.ll_restore_piggy_bank_row);
        MaterialCheckBox cbPiggyBank = sheetView.findViewById(R.id.cb_restore_piggy_bank);
        TextView tvPreviewChain = sheetView.findViewById(R.id.tv_restore_preview_chain);
        TextView tvPreviewDates = sheetView.findViewById(R.id.tv_restore_preview_dates);
        TextView tvPreviewPast = sheetView.findViewById(R.id.tv_restore_preview_past);
        MaterialButton btnCancel = sheetView.findViewById(R.id.btn_cancel_restore_sub);
        MaterialButton btnConfirm = sheetView.findViewById(R.id.btn_confirm_restore_sub);

        if (llPiggyBankRow != null && cbPiggyBank != null) {
            llPiggyBankRow.setOnClickListener(v -> cbPiggyBank.toggle());
        }

        if (ivCurrency != null) ivCurrency.setImageResource(currentGame.getCurrencyIconResId());
        if (tvGame != null) tvGame.setText(currentGame.getNameResId());

        final int[] remainingDays = {15};
        final boolean[] claimedToday = {true};
        final int[] pastMode = {0};
        final int[] customMissed = {1};
        final boolean[] updatingText = {false};
        final boolean[] animateTransitions = {false};
        final boolean[] animateNumbers = {false};
        final int subDays = currentGame.getSubscriptionDurationDays();

        Locale locale = LocaleList.getDefault().get(0);
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", locale);
        LocalDate today = LocalDate.now();

        Runnable beginSmoothTransition = () -> {
            if (!animateTransitions[0]) return;
            ViewGroup sheetContainer = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            ViewGroup target = sheetContainer != null ? sheetContainer : llRestoreRoot;
            if (target != null) {
                TransitionSet transition = new TransitionSet()
                        .addTransition(new ChangeBounds())
                        .addTransition(new Fade(Fade.IN | Fade.OUT))
                        .setDuration(220)
                        .setInterpolator(new AccelerateDecelerateInterpolator());
                TransitionManager.beginDelayedTransition(target, transition);
            }
        };

        Runnable refreshUi = () -> {
            beginSmoothTransition.run();
            int minDays = claimedToday[0] ? 0 : 1;
            int maxDays = claimedToday[0] ? (maxTotalDays - 1) : maxTotalDays;

            int rawDays = -1;
            if (etDays != null && etDays.getText() != null) {
                String txt = etDays.getText().toString().trim();
                if (!txt.isEmpty()) {
                    try {
                        rawDays = Integer.parseInt(txt);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            boolean valid = rawDays >= minDays && rawDays <= maxDays;
            if (tvDaysError != null) {
                if (valid) {
                    tvDaysError.setVisibility(View.GONE);
                } else {
                    tvDaysError.setVisibility(View.VISIBLE);
                    tvDaysError.setText(getString(R.string.dialog_restore_sub_days_error, minDays, maxDays));
                }
            }
            if (btnConfirm != null) {
                btnConfirm.setEnabled(valid);
                btnConfirm.setAlpha(valid ? 1.0f : 0.4f);
            }

            if (!valid) {
                if (llPastSection != null) llPastSection.setVisibility(View.GONE);
                if (tvPreviewChain != null) tvPreviewChain.setText("");
                if (tvPreviewDates != null) tvPreviewDates.setText("");
                if (tvPreviewPast != null) tvPreviewPast.setVisibility(View.GONE);
                return;
            }

            remainingDays[0] = rawDays;
            CalendarRepository.RestorePlan basePlan = CalendarRepository.calculateRestorePlan(
                    currentGame, today, rawDays, claimedToday[0], 0
            );
            if (basePlan == null) return;

            int pastDays = basePlan.pastDaysCount;
            if (llPastSection != null) {
                llPastSection.setVisibility(pastDays > 0 ? View.VISIBLE : View.GONE);
            }

            if (pastDays > 0) {
                if (customMissed[0] > pastDays) customMissed[0] = pastDays;
                if (customMissed[0] < 1) customMissed[0] = 1;
            }
            if (tvMissedCount != null) {
                if (animateNumbers[0]) {
                    NumberCountAnimator.animate(tvMissedCount, customMissed[0]);
                } else {
                    NumberCountAnimator.setImmediate(tvMissedCount, customMissed[0]);
                }
            }
            if (llMissedStepper != null) {
                llMissedStepper.setVisibility(pastMode[0] == 1 && pastDays > 0 ? View.VISIBLE : View.GONE);
            }

            int effectiveMissed = 0;
            if (pastDays > 0) {
                if (pastMode[0] == 1) {
                    effectiveMissed = customMissed[0];
                } else if (pastMode[0] == 2) {
                    effectiveMissed = pastDays;
                }
            }

            CalendarRepository.RestorePlan plan = CalendarRepository.calculateRestorePlan(
                    currentGame, today, rawDays, claimedToday[0], effectiveMissed
            );
            if (plan == null) return;

            if (tvPreviewChain != null) {
                NumberCountAnimator.Formatter chainFormatter = val -> {
                    int subs = Math.max(1, (val + subDays - 1) / subDays);
                    return getString(R.string.dialog_restore_sub_preview_chain, subs, val);
                };
                if (animateNumbers[0]) {
                    NumberCountAnimator.animate(tvPreviewChain, plan.totalDays, chainFormatter);
                } else {
                    NumberCountAnimator.setImmediate(tvPreviewChain, plan.totalDays, chainFormatter);
                }
            }
            if (tvPreviewDates != null) {
                tvPreviewDates.setText(getString(
                        R.string.dialog_restore_sub_preview_dates,
                        plan.startDate.format(dateFormatter),
                        plan.endDate.format(dateFormatter)
                ));
            }
            if (tvPreviewPast != null) {
                if (plan.pastDaysCount == 0) {
                    tvPreviewPast.setVisibility(View.GONE);
                } else {
                    tvPreviewPast.setVisibility(View.VISIBLE);
                    final int totalPast = plan.pastDaysCount;
                    NumberCountAnimator.Formatter pastFormatter = val -> getString(
                            R.string.dialog_restore_sub_preview_past,
                            val,
                            Math.max(0, totalPast - val)
                    );
                    if (animateNumbers[0]) {
                        NumberCountAnimator.animate(tvPreviewPast, plan.pastClaimedCount, pastFormatter);
                    } else {
                        NumberCountAnimator.setImmediate(tvPreviewPast, plan.pastClaimedCount, pastFormatter);
                    }
                }
            }
        };

        if (etDays != null) {
            etDays.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override
                public void afterTextChanged(Editable s) {
                    if (!updatingText[0]) {
                        refreshUi.run();
                    }
                }
            });
        }

        if (btnDaysMinus != null) {
            btnDaysMinus.setOnClickListener(v -> {
                int minDays = claimedToday[0] ? 0 : 1;
                int next = Math.max(minDays, remainingDays[0] - 1);
                remainingDays[0] = next;
                if (etDays != null) {
                    updatingText[0] = true;
                    etDays.setText(String.valueOf(next));
                    etDays.setSelection(etDays.getText() != null ? etDays.getText().length() : 0);
                    updatingText[0] = false;
                }
                refreshUi.run();
            });
        }

        if (btnDaysPlus != null) {
            btnDaysPlus.setOnClickListener(v -> {
                int maxDays = claimedToday[0] ? (maxTotalDays - 1) : maxTotalDays;
                int next = Math.min(maxDays, remainingDays[0] + 1);
                remainingDays[0] = next;
                if (etDays != null) {
                    updatingText[0] = true;
                    etDays.setText(String.valueOf(next));
                    etDays.setSelection(etDays.getText() != null ? etDays.getText().length() : 0);
                    updatingText[0] = false;
                }
                refreshUi.run();
            });
        }

        if (chipTodayYes != null) {
            chipTodayYes.setOnClickListener(v -> {
                chipTodayYes.setChecked(true);
                if (chipTodayNo != null) chipTodayNo.setChecked(false);
                claimedToday[0] = true;
                refreshUi.run();
            });
        }
        if (chipTodayNo != null) {
            chipTodayNo.setOnClickListener(v -> {
                if (chipTodayYes != null) chipTodayYes.setChecked(false);
                chipTodayNo.setChecked(true);
                claimedToday[0] = false;
                refreshUi.run();
            });
        }

        View.OnClickListener pastChipListener = v -> {
            int id = v.getId();
            if (chipPastAllClaimed != null) chipPastAllClaimed.setChecked(id == R.id.chip_restore_past_all_claimed);
            if (chipPastSomeMissed != null) chipPastSomeMissed.setChecked(id == R.id.chip_restore_past_some_missed);
            if (chipPastAllMissed != null) chipPastAllMissed.setChecked(id == R.id.chip_restore_past_all_missed);
            if (id == R.id.chip_restore_past_all_claimed) {
                pastMode[0] = 0;
            } else if (id == R.id.chip_restore_past_some_missed) {
                pastMode[0] = 1;
            } else if (id == R.id.chip_restore_past_all_missed) {
                pastMode[0] = 2;
            }
            refreshUi.run();
        };
        if (chipPastAllClaimed != null) chipPastAllClaimed.setOnClickListener(pastChipListener);
        if (chipPastSomeMissed != null) chipPastSomeMissed.setOnClickListener(pastChipListener);
        if (chipPastAllMissed != null) chipPastAllMissed.setOnClickListener(pastChipListener);

        if (btnMissedMinus != null) {
            btnMissedMinus.setOnClickListener(v -> {
                if (customMissed[0] > 1) {
                    customMissed[0]--;
                    refreshUi.run();
                }
            });
        }

        if (btnMissedPlus != null) {
            btnMissedPlus.setOnClickListener(v -> {
                customMissed[0]++;
                refreshUi.run();
            });
        }

        refreshUi.run();
        animateTransitions[0] = true;
        animateNumbers[0] = true;

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> {
                if (isCalendarMoreMenuInStack) {
                    showMoreMenu(null);
                } else {
                    dialog.dismiss();
                }
            });
        }

        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                CalendarRepository.RestorePlan basePlan = CalendarRepository.calculateRestorePlan(
                        currentGame, today, remainingDays[0], claimedToday[0], 0
                );
                if (basePlan == null) return;
                int missed = 0;
                if (basePlan.pastDaysCount > 0) {
                    if (pastMode[0] == 1) {
                        missed = Math.min(customMissed[0], basePlan.pastDaysCount);
                    } else if (pastMode[0] == 2) {
                        missed = basePlan.pastDaysCount;
                    }
                }
                boolean addToPiggy = cbPiggyBank != null && cbPiggyBank.isChecked();
                dialog.dismiss();
                viewModel.restoreSubscription(remainingDays[0], claimedToday[0], missed, addToPiggy);
            });
        }

        setCalendarSheetContent(sheetView, isTransition);
    }

    public void showDeletingSubDialog(Context context) {
        ConfirmBottomSheetDialog.newInstance(
                        "tracker_confirm_delete_sub",
                        getString(R.string.warning),
                        getString(R.string.delete_sub_confirm_message),
                        getString(R.string.delete),
                        getString(R.string.cancel),
                        true)
                .show(getParentFragmentManager(), "confirm_delete_sub");
    }

    private void applySelectionWithFutureCheck(boolean mark) {
        Set<LocalDate> selected = viewModel.getSelectedDatesLiveData().getValue();
        if (selected == null || selected.isEmpty()) return;

        LocalDate today = LocalDate.now();
        boolean hasFuture = false;
        for (LocalDate d : selected) {
            if (d.isAfter(today)) {
                hasFuture = true;
                break;
            }
        }

        if (hasFuture) {
            Bundle payload = new Bundle();
            payload.putBoolean("mark", mark);
            ConfirmBottomSheetDialog.newInstance(
                            "tracker_confirm_future_selection",
                            getString(R.string.future_date_warning_title),
                            getString(R.string.future_selection_confirm_message),
                            getString(R.string.ok_button),
                            getString(R.string.cancel),
                            false,
                            payload)
                    .show(getParentFragmentManager(), "confirm_future_selection");
        } else {
            viewModel.markSelectedDays(mark);
        }
    }

    private void playSound(int resId) {
        Context context = getContext();
        if (context == null) return;

        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am != null) {
            boolean isSilent = am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL;
            if (!isSilent && soundPool != null) {
                soundPool.play(successSound, 1.0f, 1.0f, 0, 0, 1.0f);
            }
        }
    }
}
