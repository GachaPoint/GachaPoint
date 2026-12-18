package ru.menshovanton.gachapoint.ui.fragment.journal.dialog;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.FragmentManager;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.transition.ChangeBounds;
import androidx.transition.Fade;
import androidx.transition.TransitionManager;
import androidx.transition.TransitionSet;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.slider.Slider;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.ui.common.BottomSheetHelper;
import ru.menshovanton.gachapoint.ui.common.DatePickerBottomSheetDialog;
import ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.ui.common.AvatarImageLoader;
import ru.menshovanton.gachapoint.ui.common.HapticHelper;
import ru.menshovanton.gachapoint.ui.fragment.journal.JournalViewModel;
import ru.menshovanton.gachapoint.ui.fragment.journal.adapter.BannerPickerAdapter;

public class BatchAddPullsBottomSheet {

    private static final int MAX_PULLS_COUNT = 9999;
    private static final int[] PRESET_COUNTS = {1, 10, 50, 100};

    private static class RareDropEntry {
        String name;
        @Nullable String iconUrl;
        boolean isFiveStar;
        PityStatus pityStatus;
        int positionInBatch;
    }

    private final Context context;
    private final JournalViewModel viewModel;
    private final GameType gameType;
    private final BannerType resolvedBannerType;
    private final boolean bannerHas5050;
    private final boolean isCharacterBanner;
    private final boolean isWeaponBanner;
    private final boolean isStandardBanner;
    private final CatalogRepository catalogRepo;
    private final List<CatalogItem> catalogItems;
    private final DateTimeFormatter displayFormatter;
    private final DateTimeFormatter dbFormatter;

    private BottomSheetDialog dialog;
    private View dialogView;
    private View llMainView;
    private View llPickerView;
    private View llBannerPickerView;

    private TextView tvDate;
    private MaterialButton btnCountMinus;
    private EditText etCountCustom;
    private MaterialButton btnCountPlus;
    private final MaterialCardView[] presetChips = new MaterialCardView[PRESET_COUNTS.length];
    private final TextView[] presetLabels = new TextView[PRESET_COUNTS.length];
    private LinearLayout llRareDropsList;
    private LinearLayout llSummaryPills;
    private MaterialButton btnSave;

    private static class PickerEntry {
        final CatalogItem item;
        final boolean isFeatured;

        PickerEntry(@NonNull CatalogItem item, boolean isFeatured) {
            this.item = item;
            this.isFeatured = isFeatured;
        }
    }

    private TextView tvPickerTitle;
    private EditText etPickerSearch;
    private ImageButton btnPickerSearchClear;
    private RecyclerView rvPickerDrops;
    private PickerDropAdapter pickerDropAdapter;
    private RecyclerView rvBannerPicker;
    private BannerPickerAdapter bannerPickerAdapter;
    private final List<PickerEntry> allPickerEntries = new ArrayList<>();

    private LocalDate selectedDate = LocalDate.now();
    private BannerScheduleItem selectedBannerSchedule;
    private int totalPulls;
    private int expandedDropIndex = -1;
    private boolean isProgrammaticCountUpdate = false;
    private boolean pickerIsFiveStar = true;
    private final List<RareDropEntry> rareDrops = new ArrayList<>();

    private BatchAddPullsBottomSheet(@NonNull Context context,
                                     @NonNull FragmentManager fragmentManager,
                                     @NonNull JournalViewModel viewModel,
                                     int initialCount) {
        this.context = context;
        this.viewModel = viewModel;
        GameType resolvedGame = viewModel.getCurrentGameType();
        if (resolvedGame == null) {
            resolvedGame = new ru.menshovanton.gachapoint.data.local.Preferences(context).getDefaultGame();
        }
        this.gameType = resolvedGame;
        BannerInfo bannerInfo = this.gameType.getBannerInfo(viewModel.getCurrentBannerType());
        this.resolvedBannerType = bannerInfo != null ? bannerInfo.getType() : BannerType.EVENT;
        this.bannerHas5050 = bannerInfo != null && bannerInfo.hasFiftyFifty();
        this.isCharacterBanner = resolvedBannerType == BannerType.EVENT;
        this.isWeaponBanner = resolvedBannerType == BannerType.WEAPON;
        this.isStandardBanner = resolvedBannerType == BannerType.STANDARD
                || resolvedBannerType == BannerType.BEGINNER;
        this.catalogRepo = CatalogRepository.getInstance(context);
        this.catalogItems = catalogRepo.getItemsForGame(this.gameType);
        this.displayFormatter = DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.getDefault());
        this.dbFormatter = DateTimeFormatter.ISO_LOCAL_DATE;
        this.totalPulls = Math.max(1, Math.min(MAX_PULLS_COUNT, initialCount));
    }

    public static BatchAddPullsBottomSheet show(@NonNull Context context,
                            @NonNull FragmentManager fragmentManager,
                            @NonNull JournalViewModel viewModel,
                            int initialCount) {
        BatchAddPullsBottomSheet sheet = new BatchAddPullsBottomSheet(context, fragmentManager, viewModel, initialCount);
        sheet.showInternal();
        return sheet;
    }

    public void dismiss() {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    @SuppressLint("InflateParams")
    private void showInternal() {
        dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_batch_add_pulls, null);
        dialog.setContentView(dialogView);

        BottomSheetHelper.applyImeInsets(dialog, dialogView);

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

        bindViews();
        setupDateSection();
        setupCountSection();
        setupRareDropButtons();
        setupPickerView();
        setupBannerPickerView();
        setupSaveButton();

        syncCountUi();
        renderRareDropsList();
        updateSaveButtonText();

        dialog.show();
    }

    private void bindViews() {
        llMainView = dialogView.findViewById(R.id.ll_batch_main_view);
        llPickerView = dialogView.findViewById(R.id.ll_batch_picker_view);
        llBannerPickerView = dialogView.findViewById(R.id.ll_batch_banner_picker_view);

        ImageButton btnClose = dialogView.findViewById(R.id.btn_batch_close);
        btnClose.setOnClickListener(v -> dialog.dismiss());

        tvDate = dialogView.findViewById(R.id.tv_batch_date);
        btnCountMinus = dialogView.findViewById(R.id.btn_count_minus);
        etCountCustom = dialogView.findViewById(R.id.et_count_custom);
        btnCountPlus = dialogView.findViewById(R.id.btn_count_plus);

        presetChips[0] = dialogView.findViewById(R.id.chip_preset_1);
        presetChips[1] = dialogView.findViewById(R.id.chip_preset_10);
        presetChips[2] = dialogView.findViewById(R.id.chip_preset_50);
        presetChips[3] = dialogView.findViewById(R.id.chip_preset_100);
        presetLabels[0] = dialogView.findViewById(R.id.tv_preset_1);
        presetLabels[1] = dialogView.findViewById(R.id.tv_preset_10);
        presetLabels[2] = dialogView.findViewById(R.id.tv_preset_50);
        presetLabels[3] = dialogView.findViewById(R.id.tv_preset_100);

        llRareDropsList = dialogView.findViewById(R.id.ll_rare_drops_list);
        llSummaryPills = dialogView.findViewById(R.id.ll_batch_summary_pills);
        btnSave = dialogView.findViewById(R.id.btn_batch_save);

        tvPickerTitle = dialogView.findViewById(R.id.tv_picker_title);
        etPickerSearch = dialogView.findViewById(R.id.et_picker_search);
        btnPickerSearchClear = dialogView.findViewById(R.id.btn_picker_search_clear);
        rvPickerDrops = dialogView.findViewById(R.id.rv_picker_drops);
        rvBannerPicker = dialogView.findViewById(R.id.rv_batch_banner_picker);
    }

    private void setupDateSection() {
        tvDate.setText(selectedDate.format(displayFormatter));

        View cardDate = dialogView.findViewById(R.id.card_batch_date);
        cardDate.setOnClickListener(v -> DatePickerBottomSheetDialog.show(
                context,
                selectedDate,
                true,
                date -> {
                    selectedDate = date;
                    tvDate.setText(selectedDate.format(displayFormatter));
                }
        ));

        MaterialButton btnCopyPrevDate = dialogView.findViewById(R.id.btn_batch_copy_prev_date);
        boolean hasLatestPull = viewModel.getLatestPullDate() != null;
        btnCopyPrevDate.setEnabled(hasLatestPull);
        btnCopyPrevDate.setAlpha(hasLatestPull ? 1f : 0.45f);
        btnCopyPrevDate.setOnClickListener(v -> {
            LocalDate prevDate = viewModel.getLatestPullDate();
            if (prevDate != null) {
                selectedDate = prevDate;
                tvDate.setText(selectedDate.format(displayFormatter));
                HapticHelper.performClickHaptic(context, btnCopyPrevDate);
            }
        });

        MaterialButton btnPickBannerDate = dialogView.findViewById(R.id.btn_batch_pick_banner_date);
        BannerScheduleRepository bannerRepo = BannerScheduleRepository.getInstance(context);
        boolean hasBanners = !bannerRepo.getBanners(gameType, resolvedBannerType).isEmpty()
                || !bannerRepo.getBanners(gameType).isEmpty();
        btnPickBannerDate.setEnabled(hasBanners);
        btnPickBannerDate.setAlpha(hasBanners ? 1f : 0.45f);
        btnPickBannerDate.setOnClickListener(v -> openBannerPicker());
    }

    private void setupBannerPickerView() {
        ImageButton btnBack = dialogView.findViewById(R.id.btn_banner_picker_back);
        ImageButton btnClose = dialogView.findViewById(R.id.btn_banner_picker_close);

        btnBack.setOnClickListener(v -> closeBannerPicker());
        btnClose.setOnClickListener(v -> dialog.dismiss());

        rvBannerPicker.setLayoutManager(new LinearLayoutManager(context));
        bannerPickerAdapter = new BannerPickerAdapter(gameType, chosen -> {
            selectedBannerSchedule = chosen;
            try {
                LocalDate start = LocalDate.parse(chosen.getStartDate(), dbFormatter);
                LocalDate end = LocalDate.parse(chosen.getEndDate(), dbFormatter);
                LocalDate now = LocalDate.now();
                if (!now.isBefore(start) && !now.isAfter(end)) {
                    selectedDate = now;
                } else {
                    selectedDate = start;
                }
            } catch (Exception e) {
                selectedDate = LocalDate.now();
            }
            tvDate.setText(selectedDate.format(displayFormatter));
            closeBannerPicker();
        });
        rvBannerPicker.setAdapter(bannerPickerAdapter);
    }

    private void openBannerPicker() {
        BannerScheduleRepository bannerRepo = BannerScheduleRepository.getInstance(context);
        List<BannerScheduleItem> banners = bannerRepo.getBanners(gameType, resolvedBannerType);
        if (banners.isEmpty()) {
            banners = bannerRepo.getBanners(gameType);
        }
        if (banners.isEmpty()) {
            return;
        }
        List<BannerScheduleItem> sortedBanners = new ArrayList<>(banners);
        sortedBanners.sort(this::compareBannersDesc);
        bannerPickerAdapter.setItems(sortedBanners);
        rvBannerPicker.scrollToPosition(0);

        beginSheetTransition();
        llMainView.setVisibility(View.GONE);
        llPickerView.setVisibility(View.GONE);
        llBannerPickerView.setVisibility(View.VISIBLE);
    }

    private void closeBannerPicker() {
        beginSheetTransition();
        llBannerPickerView.setVisibility(View.GONE);
        llMainView.setVisibility(View.VISIBLE);
    }

    private int compareBannersDesc(BannerScheduleItem a, BannerScheduleItem b) {
        LocalDate dateA = parseStartDate(a != null ? a.getStartDate() : null);
        LocalDate dateB = parseStartDate(b != null ? b.getStartDate() : null);
        int dateCmp = dateB.compareTo(dateA);
        if (dateCmp != 0) {
            return dateCmp;
        }
        int versionCmp = compareVersionsDesc(
                a != null ? a.getVersion() : null,
                b != null ? b.getVersion() : null
        );
        if (versionCmp != 0) {
            return versionCmp;
        }
        int phaseA = a != null ? a.getPhase() : 0;
        int phaseB = b != null ? b.getPhase() : 0;
        return Integer.compare(phaseB, phaseA);
    }

    private LocalDate parseStartDate(String rawDate) {
        if (rawDate == null || rawDate.trim().isEmpty()) {
            return LocalDate.MIN;
        }
        try {
            return LocalDate.parse(rawDate.trim(), dbFormatter);
        } catch (Exception e) {
            return LocalDate.MIN;
        }
    }

    private int compareVersionsDesc(String vA, String vB) {
        String cleanA = vA != null ? vA.trim().replaceAll("^[vV]+", "") : "";
        String cleanB = vB != null ? vB.trim().replaceAll("^[vV]+", "") : "";
        String[] partsA = cleanA.isEmpty() ? new String[0] : cleanA.split("\\.");
        String[] partsB = cleanB.isEmpty() ? new String[0] : cleanB.split("\\.");
        int maxLen = Math.max(partsA.length, partsB.length);
        for (int i = 0; i < maxLen; i++) {
            int numA = i < partsA.length ? parseVersionPart(partsA[i]) : 0;
            int numB = i < partsB.length ? parseVersionPart(partsB[i]) : 0;
            if (numA != numB) {
                return Integer.compare(numB, numA);
            }
        }
        return cleanB.compareToIgnoreCase(cleanA);
    }

    private int parseVersionPart(String part) {
        try {
            String digits = part.replaceAll("[^0-9]", "");
            return digits.isEmpty() ? 0 : Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void setupCountSection() {
        for (int i = 0; i < PRESET_COUNTS.length; i++) {
            final int preset = PRESET_COUNTS[i];
            presetChips[i].setOnClickListener(v -> {
                applyTotalPulls(preset, true);
                HapticHelper.performClickHaptic(context, v);
            });
        }

        btnCountMinus.setOnClickListener(v -> {
            int minAllowed = Math.max(1, rareDrops.size());
            if (totalPulls > minAllowed) {
                applyTotalPulls(totalPulls - 1, true);
                HapticHelper.performClickHaptic(context, btnCountMinus);
            }
        });

        btnCountPlus.setOnClickListener(v -> {
            if (totalPulls < MAX_PULLS_COUNT) {
                applyTotalPulls(totalPulls + 1, true);
                HapticHelper.performClickHaptic(context, btnCountPlus);
            }
        });

        etCountCustom.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (isProgrammaticCountUpdate) return;
                String raw = s != null ? s.toString().trim() : "";
                if (raw.isEmpty()) return;
                try {
                    int parsed = Integer.parseInt(raw);
                    int minAllowed = Math.max(1, rareDrops.size());
                    int clamped = Math.max(minAllowed, Math.min(MAX_PULLS_COUNT, parsed));
                    if (clamped != totalPulls) {
                        applyTotalPulls(clamped, false);
                    }
                } catch (NumberFormatException ignored) {}
            }
        });

        etCountCustom.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                int minAllowed = Math.max(1, rareDrops.size());
                if (totalPulls < minAllowed) {
                    totalPulls = minAllowed;
                }
                syncCountUi();
            }
        });
    }

    private void applyTotalPulls(int newCount, boolean updateEditText) {
        int minAllowed = Math.max(1, rareDrops.size());
        totalPulls = Math.max(minAllowed, Math.min(MAX_PULLS_COUNT, newCount));
        if (totalPulls == 1) {
            expandedDropIndex = -1;
        }
        normalizeDropPositions();
        if (updateEditText) {
            updateCustomEditText(totalPulls);
        }
        updateStepperButtons();
        updatePresetChipsState();
        renderRareDropsList();
        updateSaveButtonText();
    }

    private void syncCountUi() {
        updateCustomEditText(totalPulls);
        updateStepperButtons();
        updatePresetChipsState();
    }

    private void updatePresetChipsState() {
        int activeBg = ContextCompat.getColor(context, R.color.badge_blue_bg);
        int activeStroke = ContextCompat.getColor(context, R.color.check);
        int normalBg = ContextCompat.getColor(context, R.color.pull_row_bg);
        int normalStroke = ContextCompat.getColor(context, R.color.pull_row_stroke);
        int normalText = ContextCompat.getColor(context, R.color.text);

        for (int i = 0; i < PRESET_COUNTS.length; i++) {
            boolean isActive = totalPulls == PRESET_COUNTS[i];
            presetChips[i].setCardBackgroundColor(ColorStateList.valueOf(isActive ? activeBg : normalBg));
            presetChips[i].setStrokeColor(ColorStateList.valueOf(isActive ? activeStroke : normalStroke));
            presetLabels[i].setTextColor(isActive ? activeStroke : normalText);
        }
    }

    private void updateCustomEditText(int value) {
        isProgrammaticCountUpdate = true;
        String text = String.valueOf(value);
        if (!text.equals(etCountCustom.getText().toString())) {
            etCountCustom.setText(text);
            etCountCustom.setSelection(text.length());
        }
        isProgrammaticCountUpdate = false;
    }

    private void updateStepperButtons() {
        int minAllowed = Math.max(1, rareDrops.size());
        boolean canMinus = totalPulls > minAllowed;
        btnCountMinus.setEnabled(canMinus);
        btnCountMinus.setAlpha(canMinus ? 1f : 0.45f);
        boolean canPlus = totalPulls < MAX_PULLS_COUNT;
        btnCountPlus.setEnabled(canPlus);
        btnCountPlus.setAlpha(canPlus ? 1f : 0.45f);
    }

    private void setupRareDropButtons() {
        MaterialButton btnFive = dialogView.findViewById(R.id.btn_add_five_star);
        MaterialButton btnFour = dialogView.findViewById(R.id.btn_add_four_star);

        String fiveLabel = RareType.LEGENDARY.getDisplayRank(gameType, context);
        String fourLabel = RareType.EPIC.getDisplayRank(gameType, context);

        btnFive.setText(context.getString(R.string.batch_add_rarity_format, fiveLabel));
        btnFive.setTextColor(ContextCompat.getColor(context, R.color.rare_legendary));
        btnFour.setText(context.getString(R.string.batch_add_rarity_format, fourLabel));
        btnFour.setTextColor(ContextCompat.getColor(context, R.color.rare_epic));

        btnFive.setOnClickListener(v -> openItemPicker(true));
        btnFour.setOnClickListener(v -> openItemPicker(false));
    }

    private void setupPickerView() {
        ImageButton btnBack = dialogView.findViewById(R.id.btn_picker_back);
        ImageButton btnClose = dialogView.findViewById(R.id.btn_picker_close);

        btnBack.setOnClickListener(v -> closeItemPicker());
        btnClose.setOnClickListener(v -> dialog.dismiss());

        rvPickerDrops.setLayoutManager(new LinearLayoutManager(context));
        pickerDropAdapter = new PickerDropAdapter(context, new PickerDropAdapter.OnDropClickListener() {
            @Override
            public void onItemClick(@NonNull CatalogItem item, boolean isFive) {
                addRareDropToCart(item.getName(context), item.getIconUrl(), isFive);
                closeItemPicker();
            }

            @Override
            public void onCustomClick(@NonNull String customName, boolean isFive) {
                confirmCustomPickerEntry(customName);
            }
        });
        rvPickerDrops.setAdapter(pickerDropAdapter);

        etPickerSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                String query = s != null ? s.toString() : "";
                btnPickerSearchClear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                applyPickerFilter(query);
            }
        });

        btnPickerSearchClear.setOnClickListener(v -> {
            etPickerSearch.setText("");
            HapticHelper.performClickHaptic(context, btnPickerSearchClear);
        });

        etPickerSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                String query = etPickerSearch.getText() != null ? etPickerSearch.getText().toString().trim() : "";
                if (!query.isEmpty()) {
                    confirmCustomPickerEntry(query);
                }
                return true;
            }
            return false;
        });
    }

    private void openItemPicker(boolean isFiveStar) {
        this.pickerIsFiveStar = isFiveStar;
        String rarityRank = (isFiveStar ? RareType.LEGENDARY : RareType.EPIC).getDisplayRank(gameType, context);
        tvPickerTitle.setText(context.getString(R.string.batch_picker_title_format, rarityRank));

        etPickerSearch.setText("");
        btnPickerSearchClear.setVisibility(View.GONE);

        populatePickerChips(isFiveStar);

        beginSheetTransition();
        llMainView.setVisibility(View.GONE);
        llPickerView.setVisibility(View.VISIBLE);
    }

    private void closeItemPicker() {
        beginSheetTransition();
        llPickerView.setVisibility(View.GONE);
        llMainView.setVisibility(View.VISIBLE);
    }

    private void confirmCustomPickerEntry(@NonNull String rawName) {
        String trimmed = rawName.trim();
        if (trimmed.isEmpty()) {
            trimmed = context.getString(R.string.default_pull_content);
        }
        CatalogItem matched = catalogRepo.findItemByName(gameType, trimmed);
        String finalName = matched != null ? matched.getName(context) : trimmed;
        String iconUrl = matched != null ? matched.getIconUrl() : null;
        addRareDropToCart(finalName, iconUrl, pickerIsFiveStar);
        closeItemPicker();
    }

    private void applyPickerFilter(@NonNull String rawQuery) {
        String query = rawQuery.trim();
        String queryLower = query.toLowerCase(Locale.ROOT);
        List<PickerEntry> filtered = new ArrayList<>();
        boolean hasExactMatch = false;

        for (PickerEntry entry : allPickerEntries) {
            if (matchesSearchQuery(entry.item, queryLower)) {
                filtered.add(entry);
            }
            if (!query.isEmpty() && (entry.item.getName(context).equalsIgnoreCase(query)
                    || entry.item.getName().equalsIgnoreCase(query))) {
                hasExactMatch = true;
            }
        }

        String customActionName = (!query.isEmpty() && !hasExactMatch) ? query : null;
        pickerDropAdapter.submitList(filtered, customActionName, pickerIsFiveStar);
        rvPickerDrops.scrollToPosition(0);
    }

    private boolean matchesSearchQuery(@NonNull CatalogItem item, @NonNull String queryLower) {
        if (queryLower.isEmpty()) {
            return true;
        }
        if (item.getName(context).toLowerCase(Locale.ROOT).contains(queryLower)
                || item.getNameRu().toLowerCase(Locale.ROOT).contains(queryLower)
                || item.getNameEn().toLowerCase(Locale.ROOT).contains(queryLower)) {
            return true;
        }
        for (String alias : item.getAliases()) {
            if (alias.toLowerCase(Locale.ROOT).contains(queryLower)) {
                return true;
            }
        }
        return false;
    }

    private void populatePickerChips(boolean isFive) {
        BannerScheduleItem activeBanner = resolveBannerForDate(selectedDate);
        List<String> featuredFives = (activeBanner != null && !isStandardBanner) ? activeBanner.getFeaturedFiveStars(context) : Collections.emptyList();
        List<String> featuredFours = (activeBanner != null && !isStandardBanner) ? activeBanner.getFeaturedFourStars(context) : Collections.emptyList();

        List<CatalogItem> priorityList = new ArrayList<>();
        List<CatalogItem> others = new ArrayList<>();
        Set<String> addedNames = new HashSet<>();

        if (isFive) {
            for (String featName : featuredFives) {
                CatalogItem featItem = catalogRepo.findItemByName(gameType, featName);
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
                CatalogItem fourItem = catalogRepo.findItemByName(gameType, fourName);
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

        allPickerEntries.clear();
        for (CatalogItem item : priorityList) {
            allPickerEntries.add(new PickerEntry(item, true));
        }
        for (CatalogItem item : others) {
            allPickerEntries.add(new PickerEntry(item, false));
        }

        applyPickerFilter("");
    }

    private static class PickerDropAdapter extends RecyclerView.Adapter<PickerDropAdapter.ViewHolder> {

        interface OnDropClickListener {
            void onItemClick(@NonNull CatalogItem item, boolean isFiveStar);
            void onCustomClick(@NonNull String customName, boolean isFiveStar);
        }

        private final Context context;
        private final OnDropClickListener listener;
        private final List<PickerEntry> entries = new ArrayList<>();
        @Nullable private String customActionName;
        private boolean isFiveStar = true;

        PickerDropAdapter(@NonNull Context context, @NonNull OnDropClickListener listener) {
            this.context = context;
            this.listener = listener;
        }

        @SuppressLint("NotifyDataSetChanged")
        void submitList(@NonNull List<PickerEntry> newEntries,
                        @Nullable String customActionName,
                        boolean isFiveStar) {
            this.entries.clear();
            this.entries.addAll(newEntries);
            this.customActionName = customActionName;
            this.isFiveStar = isFiveStar;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_batch_picker_drop, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            boolean hasCustom = customActionName != null;
            if (hasCustom && position == 0) {
                String query = customActionName;
                holder.tvLetter.setVisibility(View.GONE);
                holder.ivAvatar.setVisibility(View.GONE);
                holder.ivCustomIcon.setVisibility(View.VISIBLE);
                holder.tvName.setText(context.getString(R.string.batch_picker_select_custom_format, query));
                holder.tvName.setTextColor(ContextCompat.getColor(context, R.color.check));
                holder.cardEventBadge.setVisibility(View.GONE);
                holder.row.setOnClickListener(v -> {
                    HapticHelper.performClickHaptic(context, holder.row);
                    listener.onCustomClick(query, isFiveStar);
                });
            } else {
                int entryIndex = hasCustom ? position - 1 : position;
                PickerEntry entry = entries.get(entryIndex);
                CatalogItem item = entry.item;
                String itemName = item.getName(context);

                holder.ivCustomIcon.setVisibility(View.GONE);
                holder.tvName.setText(itemName);
                holder.tvName.setTextColor(ContextCompat.getColor(context, R.color.text));
                AvatarImageLoader.loadAvatar(context, item.getIconUrl(), itemName, holder.ivAvatar, holder.tvLetter);

                holder.cardEventBadge.setVisibility(entry.isFeatured ? View.VISIBLE : View.GONE);
                holder.row.setOnClickListener(v -> {
                    HapticHelper.performClickHaptic(context, holder.row);
                    listener.onItemClick(item, isFiveStar);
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
            final View cardEventBadge;
            final View divider;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                row = itemView.findViewById(R.id.ll_picker_drop_row);
                tvName = itemView.findViewById(R.id.tv_picker_drop_name);
                tvLetter = itemView.findViewById(R.id.tv_picker_drop_letter);
                ivAvatar = itemView.findViewById(R.id.iv_picker_drop_avatar);
                ivCustomIcon = itemView.findViewById(R.id.iv_picker_drop_custom_icon);
                cardEventBadge = itemView.findViewById(R.id.card_picker_drop_event_badge);
                divider = itemView.findViewById(R.id.v_picker_drop_divider);
            }
        }
    }

    @Nullable
    private BannerScheduleItem resolveBannerForDate(LocalDate date) {
        if (isStandardBanner
                || resolvedBannerType == BannerType.BANGBOO
                || resolvedBannerType == BannerType.SPECIAL) {
            return null;
        }
        if (selectedBannerSchedule != null) {
            try {
                LocalDate start = LocalDate.parse(selectedBannerSchedule.getStartDate(), dbFormatter);
                LocalDate end = LocalDate.parse(selectedBannerSchedule.getEndDate(), dbFormatter);
                if (!date.isBefore(start) && !date.isAfter(end)) {
                    return selectedBannerSchedule;
                }
            } catch (Exception ignored) {}
        }
        BannerScheduleRepository bannerRepo = BannerScheduleRepository.getInstance(context);
        BannerScheduleItem b = bannerRepo.getBannerForDate(gameType, resolvedBannerType, date);
        return b != null ? b : bannerRepo.getCurrentBanner(gameType, resolvedBannerType);
    }

    private void addRareDropToCart(@NonNull String name, @Nullable String iconUrl, boolean isFiveStar) {
        int newSize = rareDrops.size() + 1;
        if (newSize > totalPulls) {
            totalPulls = Math.min(MAX_PULLS_COUNT, newSize);
            syncCountUi();
        }

        int pos = findNextFreePosition();
        PityStatus defaultStatus = isFiveStar ? computeDefaultPityStatus(name, pos) : PityStatus.NONE;

        RareDropEntry entry = new RareDropEntry();
        entry.name = name;
        entry.iconUrl = iconUrl;
        entry.isFiveStar = isFiveStar;
        entry.pityStatus = defaultStatus;
        entry.positionInBatch = pos;
        rareDrops.add(entry);

        updateStepperButtons();
        renderRareDropsList();
        updateSaveButtonText();
    }

    private int findNextFreePosition() {
        Set<Integer> used = new HashSet<>();
        for (RareDropEntry entry : rareDrops) {
            used.add(entry.positionInBatch);
        }
        for (int pos = totalPulls; pos >= 1; pos--) {
            if (!used.contains(pos)) {
                return pos;
            }
        }
        return 1;
    }

    private void normalizeDropPositions() {
        Set<Integer> used = new HashSet<>();
        List<RareDropEntry> needReassign = new ArrayList<>();
        for (RareDropEntry entry : rareDrops) {
            if (entry.positionInBatch >= 1 && entry.positionInBatch <= totalPulls && !used.contains(entry.positionInBatch)) {
                used.add(entry.positionInBatch);
            } else {
                needReassign.add(entry);
            }
        }
        for (RareDropEntry entry : needReassign) {
            for (int pos = totalPulls; pos >= 1; pos--) {
                if (!used.contains(pos)) {
                    entry.positionInBatch = pos;
                    used.add(pos);
                    break;
                }
            }
        }
    }

    private PityStatus computeDefaultPityStatus(@NonNull String dropName, int newPosition) {
        if (!bannerHas5050) {
            return PityStatus.NONE;
        }
        boolean expectsGuaranteed = Boolean.TRUE.equals(viewModel.getIsGuaranteedLiveData().getValue());
        List<RareDropEntry> sortedFiveStars = new ArrayList<>();
        for (RareDropEntry entry : rareDrops) {
            if (entry.isFiveStar && entry.positionInBatch < newPosition) {
                sortedFiveStars.add(entry);
            }
        }
        sortedFiveStars.sort(Comparator.comparingInt(e -> e.positionInBatch));
        for (RareDropEntry prior : sortedFiveStars) {
            if (prior.pityStatus == PityStatus.LOSS_50_50) {
                expectsGuaranteed = true;
            } else if (prior.pityStatus == PityStatus.WIN_50_50 || prior.pityStatus == PityStatus.GUARANTEED) {
                expectsGuaranteed = false;
            }
        }

        CatalogItem item = catalogRepo.findItemByName(gameType, dropName);
        if (item != null && item.isFiveStar()) {
            if (item.isStandard()) {
                return PityStatus.LOSS_50_50;
            }
            return expectsGuaranteed ? PityStatus.GUARANTEED : PityStatus.WIN_50_50;
        }

        BannerScheduleItem activeBanner = resolveBannerForDate(selectedDate);
        List<String> featuredFives = (activeBanner != null && !isStandardBanner)
                ? activeBanner.getFeaturedFiveStars(context)
                : Collections.emptyList();
        boolean isFeatured = false;
        for (String feat : featuredFives) {
            if (feat != null && (feat.trim().equalsIgnoreCase(dropName)
                    || CatalogRepository.cleanKey(feat).equals(CatalogRepository.cleanKey(dropName)))) {
                isFeatured = true;
                break;
            }
        }
        boolean isStd = catalogRepo.isStandardFiveStar(gameType, dropName);

        if (isStd) {
            return PityStatus.LOSS_50_50;
        }
        if (isFeatured) {
            return expectsGuaranteed ? PityStatus.GUARANTEED : PityStatus.WIN_50_50;
        }
        if (!featuredFives.isEmpty() && !dropName.isEmpty()) {
            return PityStatus.LOSS_50_50;
        }
        return expectsGuaranteed ? PityStatus.GUARANTEED : PityStatus.WIN_50_50;
    }

    private void renderRareDropsList() {
        if (rareDrops.isEmpty()) {
            expandedDropIndex = -1;
            llRareDropsList.setVisibility(View.GONE);
            llRareDropsList.removeAllViews();
            return;
        }

        if (expandedDropIndex >= rareDrops.size()) {
            expandedDropIndex = -1;
        }

        llRareDropsList.setVisibility(View.VISIBLE);
        llRareDropsList.removeAllViews();

        for (int i = 0; i < rareDrops.size(); i++) {
            RareDropEntry entry = rareDrops.get(i);
            View row = LayoutInflater.from(context).inflate(R.layout.item_batch_rare_drop, llRareDropsList, false);

            ImageView ivAvatar = row.findViewById(R.id.iv_drop_avatar);
            TextView tvLetter = row.findViewById(R.id.tv_drop_letter);
            TextView tvName = row.findViewById(R.id.tv_drop_name);
            TextView tvRarity = row.findViewById(R.id.tv_drop_rarity);
            MaterialCardView badgePity = row.findViewById(R.id.badge_drop_pity_status);
            TextView tvPity = row.findViewById(R.id.tv_drop_pity_status);
            MaterialCardView badgePos = row.findViewById(R.id.badge_drop_position);
            TextView tvPos = row.findViewById(R.id.tv_drop_position);
            ImageButton btnRemove = row.findViewById(R.id.btn_remove_drop);
            View llPickerContainer = row.findViewById(R.id.ll_position_picker_container);

            tvName.setText(entry.name);
            AvatarImageLoader.loadAvatar(context, entry.iconUrl, entry.name, ivAvatar, tvLetter);

            RareType rarityEnum = entry.isFiveStar ? RareType.LEGENDARY : RareType.EPIC;
            tvRarity.setText(rarityEnum.getDisplayRank(gameType, context));
            tvRarity.setTextColor(ContextCompat.getColor(context, entry.isFiveStar ? R.color.rare_legendary : R.color.rare_epic));

            if (entry.isFiveStar && bannerHas5050) {
                badgePity.setVisibility(View.VISIBLE);
                applyPityBadgeStyle(badgePity, tvPity, entry.pityStatus);
                badgePity.setOnClickListener(v -> {
                    entry.pityStatus = nextPityStatus(entry.pityStatus);
                    applyPityBadgeStyle(badgePity, tvPity, entry.pityStatus);
                    HapticHelper.performClickHaptic(context, badgePity);
                });
            } else {
                badgePity.setVisibility(View.GONE);
            }

            final int index = i;
            if (totalPulls > 1) {
                badgePos.setVisibility(View.VISIBLE);
                tvPos.setText(context.getString(R.string.batch_position_format, entry.positionInBatch));
                boolean isExpanded = (expandedDropIndex == index);
                badgePos.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(
                        context, isExpanded ? R.color.badge_blue_bg : R.color.pull_pity_badge_bg)));
                tvPos.setTextColor(ContextCompat.getColor(
                        context, isExpanded ? R.color.check : R.color.text_secondary));

                badgePos.setOnClickListener(v -> {
                    beginSheetTransition();
                    expandedDropIndex = (expandedDropIndex == index) ? -1 : index;
                    HapticHelper.performClickHaptic(context, badgePos);
                    renderRareDropsList();
                });

                if (isExpanded) {
                    llPickerContainer.setVisibility(View.VISIBLE);
                    setupInlinePositionPicker(row, entry, tvPos);
                } else {
                    llPickerContainer.setVisibility(View.GONE);
                }
            } else {
                badgePos.setVisibility(View.GONE);
                llPickerContainer.setVisibility(View.GONE);
            }

            btnRemove.setOnClickListener(v -> {
                beginSheetTransition();
                rareDrops.remove(index);
                if (expandedDropIndex == index) {
                    expandedDropIndex = -1;
                } else if (expandedDropIndex > index) {
                    expandedDropIndex--;
                }
                updateStepperButtons();
                renderRareDropsList();
                updateSaveButtonText();
            });

            llRareDropsList.addView(row);
        }
    }

    private void setupInlinePositionPicker(@NonNull View row, @NonNull RareDropEntry target, @NonNull TextView tvPosBadge) {
        View llGrid = row.findViewById(R.id.ll_position_grid);
        View llSliderContainer = row.findViewById(R.id.ll_position_slider_container);

        if (totalPulls <= 10) {
            llGrid.setVisibility(View.VISIBLE);
            llSliderContainer.setVisibility(View.GONE);
            populatePositionGrid(row, target);
        } else {
            llGrid.setVisibility(View.GONE);
            llSliderContainer.setVisibility(View.VISIBLE);
            setupPositionSliderAndStepper(row, target, tvPosBadge);
        }
    }

    private void populatePositionGrid(@NonNull View row, @NonNull RareDropEntry target) {
        LinearLayout row1 = row.findViewById(R.id.ll_pos_row_1);
        LinearLayout row2 = row.findViewById(R.id.ll_pos_row_2);
        row1.removeAllViews();
        row2.removeAllViews();
        row2.setVisibility(totalPulls > 5 ? View.VISIBLE : View.GONE);

        int activeBg = ContextCompat.getColor(context, R.color.badge_blue_bg);
        int activeStroke = ContextCompat.getColor(context, R.color.check);
        int occupiedBg = ContextCompat.getColor(context, R.color.pull_pity_badge_bg);
        int occupiedStroke = ContextCompat.getColor(context, R.color.pull_row_stroke);
        int normalBg = ContextCompat.getColor(context, R.color.pull_row_bg);
        int normalStroke = ContextCompat.getColor(context, R.color.pull_row_stroke);
        int normalText = ContextCompat.getColor(context, R.color.text);
        int secondaryText = ContextCompat.getColor(context, R.color.text_secondary);

        float density = context.getResources().getDisplayMetrics().density;
        int heightPx = (int) (34 * density);
        int gapPx = (int) (6 * density);
        int radiusPx = (int) (10 * density);

        int row1Count = Math.min(5, totalPulls);
        for (int pos = 1; pos <= totalPulls; pos++) {
            LinearLayout parentRow = pos <= 5 ? row1 : row2;
            int colIndex = pos <= 5 ? pos - 1 : pos - 6;
            int rowSize = pos <= 5 ? row1Count : 5;

            MaterialCardView cell = new MaterialCardView(context);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, heightPx, 1f);
            if (colIndex < rowSize - 1) {
                lp.setMarginEnd(gapPx);
            }
            cell.setLayoutParams(lp);
            cell.setRadius(radiusPx);
            cell.setCardElevation(0f);
            cell.setStrokeWidth((int) density);
            cell.setClickable(true);
            cell.setFocusable(true);

            RareDropEntry occupant = findDropAtPosition(pos);
            boolean isCurrent = pos == target.positionInBatch;
            boolean isOccupiedByOther = occupant != null && occupant != target;

            cell.setCardBackgroundColor(ColorStateList.valueOf(
                    isCurrent ? activeBg : (isOccupiedByOther ? occupiedBg : normalBg)));
            cell.setStrokeColor(ColorStateList.valueOf(
                    isCurrent ? activeStroke : (isOccupiedByOther ? occupiedStroke : normalStroke)));

            TextView tv = new TextView(context);
            tv.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            tv.setGravity(Gravity.CENTER);
            tv.setText(String.valueOf(pos));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tv.setTypeface(tvPosTypeface(), android.graphics.Typeface.BOLD);
            tv.setIncludeFontPadding(false);
            tv.setTextColor(isCurrent ? activeStroke : (isOccupiedByOther ? secondaryText : normalText));
            cell.addView(tv);

            final int chosenPos = pos;
            cell.setOnClickListener(v -> {
                swapTargetPosition(target, chosenPos);
                HapticHelper.performClickHaptic(context, cell);
                renderRareDropsList();
            });

            parentRow.addView(cell);
        }

        if (totalPulls > 5 && totalPulls < 10) {
            for (int empty = totalPulls + 1; empty <= 10; empty++) {
                View spacer = new View(context);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, heightPx, 1f);
                if (empty < 10) {
                    lp.setMarginEnd(gapPx);
                }
                spacer.setLayoutParams(lp);
                row2.addView(spacer);
            }
        }
    }

    private android.graphics.Typeface tvPosTypeface() {
        return tvDate != null ? tvDate.getTypeface() : null;
    }

    private void setupPositionSliderAndStepper(@NonNull View row, @NonNull RareDropEntry target, @NonNull TextView tvPosBadge) {
        Slider slider = row.findViewById(R.id.slider_position);
        MaterialButton btnMinus = row.findViewById(R.id.btn_pos_minus);
        EditText etPos = row.findViewById(R.id.et_pos_custom);
        MaterialButton btnPlus = row.findViewById(R.id.btn_pos_plus);

        final boolean[] isProgrammatic = {true};
        slider.setValueFrom(1f);
        slider.setValueTo((float) totalPulls);
        slider.setValue((float) Math.max(1, Math.min(totalPulls, target.positionInBatch)));
        etPos.setText(String.valueOf(target.positionInBatch));
        isProgrammatic[0] = false;

        Runnable updateButtonsState = () -> {
            int pos = target.positionInBatch;
            btnMinus.setEnabled(pos > 1);
            btnMinus.setAlpha(pos > 1 ? 1f : 0.45f);
            btnPlus.setEnabled(pos < totalPulls);
            btnPlus.setAlpha(pos < totalPulls ? 1f : 0.45f);
        };
        updateButtonsState.run();

        slider.addOnChangeListener((s, value, fromUser) -> {
            if (!fromUser || isProgrammatic[0]) return;
            int pos = Math.max(1, Math.min(totalPulls, Math.round(value)));
            tvPosBadge.setText(context.getString(R.string.batch_position_format, pos));
            isProgrammatic[0] = true;
            etPos.setText(String.valueOf(pos));
            etPos.setSelection(etPos.getText().length());
            isProgrammatic[0] = false;
        });

        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(@NonNull Slider s) {}

            @Override
            public void onStopTrackingTouch(@NonNull Slider s) {
                int chosenPos = Math.max(1, Math.min(totalPulls, Math.round(s.getValue())));
                if (chosenPos != target.positionInBatch) {
                    swapTargetPosition(target, chosenPos);
                    renderRareDropsList();
                }
            }
        });

        btnMinus.setOnClickListener(v -> {
            if (target.positionInBatch > 1) {
                swapTargetPosition(target, target.positionInBatch - 1);
                HapticHelper.performClickHaptic(context, btnMinus);
                renderRareDropsList();
            }
        });

        btnPlus.setOnClickListener(v -> {
            if (target.positionInBatch < totalPulls) {
                swapTargetPosition(target, target.positionInBatch + 1);
                HapticHelper.performClickHaptic(context, btnPlus);
                renderRareDropsList();
            }
        });

        etPos.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (isProgrammatic[0]) return;
                String raw = s != null ? s.toString().trim() : "";
                if (raw.isEmpty()) return;
                try {
                    int parsed = Integer.parseInt(raw);
                    int clamped = Math.max(1, Math.min(totalPulls, parsed));
                    if (clamped != target.positionInBatch) {
                        swapTargetPosition(target, clamped);
                        isProgrammatic[0] = true;
                        slider.setValue((float) clamped);
                        tvPosBadge.setText(context.getString(R.string.batch_position_format, clamped));
                        isProgrammatic[0] = false;
                        updateButtonsState.run();
                    }
                } catch (NumberFormatException ignored) {}
            }
        });

        etPos.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                renderRareDropsList();
                return true;
            }
            return false;
        });
    }

    private void swapTargetPosition(@NonNull RareDropEntry target, int chosenPos) {
        int clamped = Math.max(1, Math.min(totalPulls, chosenPos));
        RareDropEntry previousOccupant = findDropAtPosition(clamped);
        if (previousOccupant != null && previousOccupant != target) {
            previousOccupant.positionInBatch = target.positionInBatch;
        }
        target.positionInBatch = clamped;
    }

    @Nullable
    private RareDropEntry findDropAtPosition(int position) {
        for (RareDropEntry entry : rareDrops) {
            if (entry.positionInBatch == position) {
                return entry;
            }
        }
        return null;
    }

    private void applyPityBadgeStyle(MaterialCardView badge, TextView tv, PityStatus status) {
        int bgColor;
        int textColor;
        int labelRes;
        if (status == PityStatus.LOSS_50_50) {
            bgColor = R.color.badge_red_bg;
            textColor = R.color.missed;
            labelRes = R.string.pity_status_loss;
        } else if (status == PityStatus.GUARANTEED) {
            bgColor = R.color.badge_blue_bg;
            textColor = R.color.check;
            labelRes = R.string.pity_status_guaranteed;
        } else {
            bgColor = R.color.badge_green_bg;
            textColor = R.color.checked;
            labelRes = R.string.pity_status_win;
        }
        badge.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, bgColor)));
        tv.setTextColor(ContextCompat.getColor(context, textColor));
        tv.setText(labelRes);
    }

    private PityStatus nextPityStatus(PityStatus current) {
        if (current == PityStatus.WIN_50_50) {
            return PityStatus.LOSS_50_50;
        }
        if (current == PityStatus.LOSS_50_50) {
            return PityStatus.GUARANTEED;
        }
        return PityStatus.WIN_50_50;
    }

    private void updateSaveButtonText() {
        int fiveCount = 0;
        int fourCount = 0;
        for (RareDropEntry entry : rareDrops) {
            if (entry.isFiveStar) {
                fiveCount++;
            } else {
                fourCount++;
            }
        }
        int threeCount = Math.max(0, totalPulls - fiveCount - fourCount);

        String pullsWord = context.getResources().getQuantityString(R.plurals.batch_pulls_word, totalPulls, totalPulls);
        btnSave.setText(context.getString(R.string.batch_save_title_format, pullsWord));

        llSummaryPills.removeAllViews();
        if (fiveCount > 0) {
            String fiveLabel = RareType.LEGENDARY.getDisplayRank(gameType, context);
            addSummaryPill(
                    context.getString(R.string.batch_drop_count_format, fiveCount, fiveLabel),
                    ContextCompat.getColor(context, R.color.rare_legendary)
            );
        }
        if (fourCount > 0) {
            String fourLabel = RareType.EPIC.getDisplayRank(gameType, context);
            addSummaryPill(
                    context.getString(R.string.batch_drop_count_format, fourCount, fourLabel),
                    ContextCompat.getColor(context, R.color.rare_epic)
            );
        }
        if (threeCount > 0) {
            String threeLabel = RareType.COMMON.getDisplayRank(gameType, context);
            addSummaryPill(
                    context.getString(R.string.batch_drop_count_format, threeCount, threeLabel),
                    ContextCompat.getColor(context, R.color.check)
            );
        }
    }

    private void addSummaryPill(@NonNull String text, int accentColor) {
        float density = context.getResources().getDisplayMetrics().density;
        int padH = (int) (8 * density);
        int padV = (int) (3 * density);
        int gap = (int) (6 * density);

        MaterialCardView pill = new MaterialCardView(context);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(gap);
        pill.setLayoutParams(lp);
        pill.setRadius(8 * density);
        pill.setCardElevation(0f);
        pill.setStrokeWidth(0);
        pill.setCardBackgroundColor(ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, 31)));

        TextView tv = new TextView(context);
        tv.setPadding(padH, padV, padH, padV);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(tvPosTypeface(), android.graphics.Typeface.BOLD);
        tv.setIncludeFontPadding(false);
        tv.setTextColor(accentColor);
        pill.addView(tv);

        llSummaryPills.addView(pill);
    }

    private void setupSaveButton() {
        btnSave.setOnClickListener(v -> {
            List<JournalViewModel.BatchDropSpec> specs = new ArrayList<>(rareDrops.size());
            for (RareDropEntry entry : rareDrops) {
                String dropRare = (entry.isFiveStar ? RareType.LEGENDARY : RareType.EPIC).getDisplayRank(gameType, context);
                specs.add(new JournalViewModel.BatchDropSpec(
                        entry.name,
                        dropRare,
                        entry.isFiveStar,
                        entry.isFiveStar && bannerHas5050 ? entry.pityStatus : PityStatus.NONE,
                        entry.positionInBatch
                ));
            }
            viewModel.saveBatchPulls(selectedDate, totalPulls, specs);
            dialog.dismiss();
        });
    }

    private void beginSheetTransition() {
        FrameLayout bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        ViewGroup transitionParent = bottomSheet != null ? bottomSheet : (dialogView instanceof ViewGroup ? (ViewGroup) dialogView : null);
        if (transitionParent != null) {
            TransitionSet set = new TransitionSet();
            set.addTransition(new ChangeBounds());
            set.addTransition(new Fade());
            set.setDuration(220);
            set.setInterpolator(new FastOutSlowInInterpolator());
            TransitionManager.beginDelayedTransition(transitionParent, set);
        }
    }
}
