package ru.menshovanton.gachapoint.ui.fragment.journal;

import android.app.Application;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.network.NetworkExecutor;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.data.network.GachaLogApiClient;
import ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.data.repository.DatabaseRepository;
import ru.menshovanton.gachapoint.data.exchange.UigfSrgfExporter;
import ru.menshovanton.gachapoint.data.exchange.UigfSrgfParser;
import ru.menshovanton.gachapoint.data.exchange.WishMergeEngine;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.domain.models.Pull;
import ru.menshovanton.gachapoint.ui.event.SingleLiveEvent;

public class JournalViewModel extends AndroidViewModel {

    public enum ImportStep {
        INPUT,
        PROGRESS,
        PREVIEW
    }

    public static class ImportProgressState {
        public final GameType gameType;
        @Nullable
        public final BannerType bannerType;
        public final int page;
        public final int totalFetched;

        public ImportProgressState(@NonNull GameType gameType,
                                   @Nullable BannerType bannerType,
                                   int page,
                                   int totalFetched) {
            this.gameType = gameType;
            this.bannerType = bannerType;
            this.page = page;
            this.totalFetched = totalFetched;
        }
    }

    public static class ImportPreviewState {
        public final GameType gameType;
        @Nullable
        public final String uid;
        public final int totalInSource;
        public final int newUniqueCount;
        public final int duplicateCount;
        public final int overlappingManualCount;
        public final boolean fromFile;

        public ImportPreviewState(@NonNull GameType gameType,
                                  @Nullable String uid,
                                  @NonNull WishMergeEngine.ImportPreview preview,
                                  boolean fromFile) {
            this.gameType = gameType;
            this.uid = uid;
            this.totalInSource = preview.getTotalInSource();
            this.newUniqueCount = preview.getNewUniqueCount();
            this.duplicateCount = preview.getDuplicateCount();
            this.overlappingManualCount = preview.getOverlappingManualCount();
            this.fromFile = fromFile;
        }
    }

    private static final int MAX_IMPORT_FILE_BYTES = 16 * 1024 * 1024;

    private final DatabaseRepository databaseRepository;
    private final CatalogRepository catalogRepository;
    private final BannerScheduleRepository bannerScheduleRepository;
    private final UigfSrgfParser uigfSrgfParser;
    private final UigfSrgfExporter uigfSrgfExporter;
    private final WishMergeEngine wishMergeEngine;
    private final GachaLogApiClient gachaLogApiClient;

    public static class JournalUiState {
        public final boolean isLoading;
        public final GameType gameType;
        public final String bannerType;
        public final List<Pull> wishes;
        public final boolean hasAnyWishes;
        public final int pity5Star;
        public final int pity4Star;
        public final boolean isGuaranteed;

        public JournalUiState(boolean isLoading,
                              @NonNull GameType gameType,
                              @NonNull String bannerType,
                              @NonNull List<Pull> wishes,
                              boolean hasAnyWishes,
                              int pity5Star,
                              int pity4Star,
                              boolean isGuaranteed) {
            this.isLoading = isLoading;
            this.gameType = gameType;
            this.bannerType = bannerType;
            this.wishes = wishes;
            this.hasAnyWishes = hasAnyWishes;
            this.pity5Star = pity5Star;
            this.pity4Star = pity4Star;
            this.isGuaranteed = isGuaranteed;
        }
    }

    private final MutableLiveData<List<Pull>> wishesLiveData = new MutableLiveData<>();
    private final MutableLiveData<JournalUiState> uiStateLiveData = new MutableLiveData<>();
    private final MutableLiveData<Integer> pity5StarLiveData = new MutableLiveData<>(0);
    private final MutableLiveData<Integer> pity4StarLiveData = new MutableLiveData<>(0);
    private final MutableLiveData<Boolean> isGuaranteedLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> currentBannerTypeLiveData = new MutableLiveData<>(BannerType.EVENT.getDbKey());

    private final SingleLiveEvent<Void> openDialogEvent = new SingleLiveEvent<>();
    private final MutableLiveData<Boolean> isLoadingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> hasSpecialBannerPullsLiveData = new MutableLiveData<>(false);

    private final MutableLiveData<ImportStep> importStepLiveData = new MutableLiveData<>(ImportStep.INPUT);
    private final MutableLiveData<ImportProgressState> importProgressLiveData = new MutableLiveData<>();
    private final MutableLiveData<ImportPreviewState> importPreviewLiveData = new MutableLiveData<>();
    private final MutableLiveData<Boolean> importFileBusyLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> exportBusyLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> commitBusyLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> importUrlErrorEvent = new MutableLiveData<>();
    private final SingleLiveEvent<String> importFileErrorEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<String> importSheetMessageEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<String> importCompletedEvent = new SingleLiveEvent<>();

    private AtomicBoolean activeImportCancellation;
    private int importRequestToken = 0;
    private GameType pendingImportGameType;
    private List<WishMergeEngine.ImportedPull> pendingImportPulls = Collections.emptyList();

    private GameType currentGameType;
    private long loadGeneration = 0;
    private List<Pull> allProcessedWishes = new ArrayList<>();
    private String currentSearchQuery = "";
    private final Set<RareType> selectedRarities = new HashSet<>();
    private final Set<String> selectedDropTypes = new HashSet<>();
    private final Set<PityStatus> selectedPityStatuses = new HashSet<>();
    private final Runnable snapshotUpdatedListener;

    public JournalViewModel(@NonNull Application application) {
        super(application);
        AppContainer container = ((App) application).getAppContainer();
        this.databaseRepository = container.getDatabaseRepository();
        this.catalogRepository = container.getCatalogRepository();
        this.bannerScheduleRepository = container.getBannerScheduleRepository();
        this.uigfSrgfParser = container.getUigfSrgfParser();
        this.uigfSrgfExporter = container.getUigfSrgfExporter();
        this.wishMergeEngine = container.getWishMergeEngine();
        this.gachaLogApiClient = container.getGachaLogApiClient();
        Preferences preferences = container.getPreferences();
        this.currentGameType = preferences.getDefaultGame();
        this.snapshotUpdatedListener = () -> {
            if (!allProcessedWishes.isEmpty() || Boolean.TRUE.equals(isLoadingLiveData.getValue()) == false) {
                refreshData(false);
            }
        };
        this.catalogRepository.addOnSnapshotUpdatedListener(snapshotUpdatedListener);
        this.bannerScheduleRepository.addOnSnapshotUpdatedListener(snapshotUpdatedListener);
    }

    @Override
    protected void onCleared() {
        cancelPendingImport();
        catalogRepository.removeOnSnapshotUpdatedListener(snapshotUpdatedListener);
        bannerScheduleRepository.removeOnSnapshotUpdatedListener(snapshotUpdatedListener);
    }

    public LiveData<List<Pull>> getWishesLiveData() { return wishesLiveData; }
    public LiveData<JournalUiState> getUiStateLiveData() { return uiStateLiveData; }
    public LiveData<Integer> getPity5StarLiveData() { return pity5StarLiveData; }
    public LiveData<Integer> getPity4StarLiveData() { return pity4StarLiveData; }
    public LiveData<Boolean> getIsGuaranteedLiveData() { return isGuaranteedLiveData; }
    public LiveData<String> getCurrentBannerTypeLiveData() { return currentBannerTypeLiveData; }
    public SingleLiveEvent<Void> getOpenDialogEvent() { return openDialogEvent; }
    public LiveData<Boolean> getIsLoadingLiveData() { return isLoadingLiveData; }
    public LiveData<Boolean> getHasSpecialBannerPullsLiveData() { return hasSpecialBannerPullsLiveData; }
    public String getSearchQuery() { return currentSearchQuery; }
    public boolean hasWishes() { return allProcessedWishes != null && !allProcessedWishes.isEmpty(); }

    public Set<RareType> getSelectedRarities() {
        return Collections.unmodifiableSet(selectedRarities);
    }

    public Set<String> getSelectedDropTypes() {
        return Collections.unmodifiableSet(selectedDropTypes);
    }

    public Set<PityStatus> getSelectedPityStatuses() {
        return Collections.unmodifiableSet(selectedPityStatuses);
    }

    public boolean isFilterActive() {
        return !selectedRarities.isEmpty() || !selectedDropTypes.isEmpty() || !selectedPityStatuses.isEmpty();
    }

    public void setFilterCriteria(Set<RareType> rarities, Set<String> types, Set<PityStatus> pityStatuses) {
        selectedRarities.clear();
        if (rarities != null) {
            selectedRarities.addAll(rarities);
        }
        selectedDropTypes.clear();
        if (types != null) {
            selectedDropTypes.addAll(types);
        }
        selectedPityStatuses.clear();
        if (pityStatuses != null) {
            selectedPityStatuses.addAll(pityStatuses);
        }
        applyFilter();
    }

    public void resetFilters() {
        selectedRarities.clear();
        selectedDropTypes.clear();
        selectedPityStatuses.clear();
        applyFilter();
    }

    public void setSearchQuery(String query) {
        this.currentSearchQuery = query != null ? query.trim() : "";
        applyFilter();
    }

    private void applyFilter() {
        List<Pull> result;
        if (allProcessedWishes == null || allProcessedWishes.isEmpty()) {
            result = new ArrayList<>();
        } else if (currentSearchQuery.isEmpty() && !isFilterActive()) {
            result = allProcessedWishes;
        } else {
            String query = currentSearchQuery.toLowerCase(Locale.ROOT);
            List<Pull> filtered = new ArrayList<>();
            Map<String, String> itemTypeCache = new HashMap<>();
            for (Pull pull : allProcessedWishes) {
                if (matchesPull(pull, query, itemTypeCache)) {
                    filtered.add(pull);
                }
            }
            result = filtered;
        }
        wishesLiveData.setValue(result);
        if (!Boolean.TRUE.equals(isLoadingLiveData.getValue())) {
            int pity5 = pity5StarLiveData.getValue() != null ? pity5StarLiveData.getValue() : 0;
            int pity4 = pity4StarLiveData.getValue() != null ? pity4StarLiveData.getValue() : 0;
            boolean guaranteed = Boolean.TRUE.equals(isGuaranteedLiveData.getValue());
            uiStateLiveData.setValue(new JournalUiState(
                    false,
                    currentGameType,
                    getCurrentBannerType(),
                    result,
                    hasWishes(),
                    pity5,
                    pity4,
                    guaranteed
            ));
        }
    }

    private boolean matchesPull(Pull pull, String query, Map<String, String> itemTypeCache) {
        if (!query.isEmpty()) {
            boolean textMatch = false;
            if (pull.getDropType() != null && pull.getDropType().toLowerCase(Locale.ROOT).contains(query)) {
                textMatch = true;
            } else if (pull.getDropRare() != null && pull.getDropRare().toLowerCase(Locale.ROOT).contains(query)) {
                textMatch = true;
            } else if (pull.getDateTime() != null && pull.getDateTime().toLowerCase(Locale.ROOT).contains(query)) {
                textMatch = true;
            }
            if (!textMatch) {
                return false;
            }
        }

        if (!selectedRarities.isEmpty()) {
            RareType rarity = RareType.from(pull.getDropRare(), currentGameType);
            if (!selectedRarities.contains(rarity)) {
                return false;
            }
        }

        if (!selectedDropTypes.isEmpty()) {
            String itemType = getItemTypeForPull(pull, itemTypeCache);
            if (!selectedDropTypes.contains(itemType)) {
                return false;
            }
        }

        if (!selectedPityStatuses.isEmpty()) {
            return selectedPityStatuses.contains(pull.getPityStatus());
        }

        return true;
    }

    interface CatalogItemLookup {
        @Nullable
        CatalogItem findItemByName(GameType gameType, String name);
    }

    private String getItemTypeForPull(Pull pull, Map<String, String> cache) {
        return resolveItemTypeForPull(pull, currentGameType, getCurrentBannerInfo(), catalogRepository::findItemByName, cache);
    }

    @NonNull
    static String resolveItemTypeForPull(
            @NonNull Pull pull,
            @NonNull GameType gameType,
            @Nullable BannerInfo bannerInfo,
            @NonNull CatalogItemLookup catalogLookup,
            @NonNull Map<String, String> cache
    ) {
        if (bannerInfo != null && bannerInfo.getType() == BannerType.BANGBOO) {
            return "BANGBOO";
        }

        RareType rarity = RareType.from(pull.getDropRare(), gameType);
        if (rarity == RareType.COMMON) {
            return "WEAPON";
        }

        String dropType = pull.getDropType();
        String bannerKey = bannerInfo != null ? bannerInfo.getType().name() : "";
        String cacheKey = gameType.name() + "|" + bannerKey + "|" + (dropType != null ? dropType : "");
        String cached = cache.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        CatalogItem item = catalogLookup.findItemByName(gameType, dropType);
        String resolved = getResolved(bannerInfo, item);
        cache.put(cacheKey, resolved);
        return resolved;
    }

    @NonNull
    private static String getResolved(@Nullable BannerInfo bannerInfo, CatalogItem item) {
        String resolved = null;
        if (item != null) {
            if (item.isCompanion()) {
                resolved = "BANGBOO";
            } else {
                String type = item.getType();
                if ("CHARACTER".equalsIgnoreCase(type)) {
                    resolved = "CHARACTER";
                } else if ("WEAPON".equalsIgnoreCase(type)) {
                    resolved = "WEAPON";
                }
            }
        }
        if (resolved == null) {
            if (bannerInfo != null && bannerInfo.getType() == BannerType.WEAPON) {
                resolved = "WEAPON";
            } else {
                resolved = "CHARACTER";
            }
        }
        return resolved;
    }

    public void setGameType(GameType gameType) {
        if (gameType != null) {
            JournalUiState currentState = uiStateLiveData.getValue();
            if (this.currentGameType == gameType && currentState != null && currentState.gameType == gameType) {
                return;
            }
            this.currentGameType = gameType;
            List<BannerInfo> bannersInfo = gameType.getBanners();
            boolean banners = false;
            for (BannerInfo banner : bannersInfo) {
                if (banner.getDbKey().equals(getCurrentBannerType())) {
                    banners = true;
                    break;
                }
            }
            if (!banners && !bannersInfo.isEmpty()) {
                currentBannerTypeLiveData.setValue(bannersInfo.get(0).getDbKey());
            }
            validateFiltersForCurrentBanner();
            refreshData(true);
        }
    }

    public GameType getCurrentGameType() {
        return currentGameType;
    }

    public List<BannerInfo> getVisibleBannersForCurrentGame() {
        List<BannerInfo> allBanners = currentGameType.getBanners();
        boolean showSpecial = Boolean.TRUE.equals(hasSpecialBannerPullsLiveData.getValue());
        List<BannerInfo> result = new ArrayList<>(allBanners.size());
        for (BannerInfo banner : allBanners) {
            if (banner.getType() == BannerType.SPECIAL && !showSpecial) {
                continue;
            }
            result.add(banner);
        }
        return result;
    }

    public BannerInfo getCurrentBannerInfo() {
        return currentGameType.getBannerInfo(getCurrentBannerType());
    }

    public void setBannerType(String bannerTypeKey) {
        if (bannerTypeKey != null && !bannerTypeKey.equals(currentBannerTypeLiveData.getValue())) {
            currentBannerTypeLiveData.setValue(bannerTypeKey);
            validateFiltersForCurrentBanner();
            refreshData();
        }
    }

    private void validateFiltersForCurrentBanner() {
        BannerInfo bannerInfo = getCurrentBannerInfo();
        if (bannerInfo == null || !bannerInfo.hasFiftyFifty()) {
            selectedPityStatuses.clear();
        }
        if (bannerInfo != null && bannerInfo.getType() == BannerType.BANGBOO) {
            selectedDropTypes.remove("CHARACTER");
            selectedDropTypes.remove("WEAPON");
            selectedRarities.remove(RareType.COMMON);
        } else {
            selectedDropTypes.remove("BANGBOO");
        }
    }

    public String getCurrentBannerType() {
        String key = currentBannerTypeLiveData.getValue();
        return key != null ? key : BannerType.EVENT.getDbKey();
    }

    public void refreshData() {
        refreshData(true);
    }

    public void refreshData(boolean showLoading) {
        if (showLoading) {
            isLoadingLiveData.setValue(true);
            allProcessedWishes = new ArrayList<>();
            wishesLiveData.setValue(Collections.emptyList());
            uiStateLiveData.setValue(new JournalUiState(
                    true,
                    currentGameType,
                    getCurrentBannerType(),
                    Collections.emptyList(),
                    false,
                    0,
                    0,
                    false
            ));
        }
        loadGeneration++;
        final long currentGen = loadGeneration;
        final GameType expectedGame = currentGameType;
        final String expectedBanner = getCurrentBannerType();

        databaseRepository.getPullsCountForBanner(expectedGame, BannerType.SPECIAL.getDbKey(), count -> {
            if (expectedGame != currentGameType) {
                return;
            }
            boolean hasSpecial = count != null && count > 0;
            if (!Boolean.valueOf(hasSpecial).equals(hasSpecialBannerPullsLiveData.getValue())) {
                hasSpecialBannerPullsLiveData.setValue(hasSpecial);
            }
            if (!hasSpecial && BannerType.SPECIAL.getDbKey().equals(getCurrentBannerType())) {
                setBannerType(BannerType.EVENT.getDbKey());
            }
        });

        databaseRepository.getPullsByBanner(expectedGame, expectedBanner, rawWishes -> {
            if (currentGen != loadGeneration || expectedGame != currentGameType || !expectedBanner.equals(getCurrentBannerType())) {
                return;
            }
            allProcessedWishes = processWishesAndCalculatePity(rawWishes);
            isLoadingLiveData.setValue(false);
            applyFilter();
        });
    }

    private List<Pull> processWishesAndCalculatePity(List<Pull> rawPulls) {
        if (rawPulls == null || rawPulls.isEmpty()) {
            pity5StarLiveData.setValue(0);
            pity4StarLiveData.setValue(0);
            isGuaranteedLiveData.setValue(false);
            return new ArrayList<>();
        }

        List<Pull> chronological = new ArrayList<>(rawPulls);
        Collections.reverse(chronological);

        int counter5 = 0;
        int counter4 = 0;
        boolean guaranteed = false;

        BannerInfo bannerInfo = getCurrentBannerInfo();
        boolean bannerHas5050 = bannerInfo != null && bannerInfo.hasFiftyFifty();

        for (Pull pull : chronological) {
            counter5++;
            counter4++;

            RareType rareType = RareType.from(pull.getDropRare(), currentGameType);

            if (rareType == RareType.LEGENDARY) {
                pull.setPityNumber(counter5);
                pull.setPity4StarNumber(counter4);

                if (bannerHas5050) {
                    PityStatus status = pull.getPityStatus();
                    if (status == null || status == PityStatus.NONE) {
                        CatalogItem item = catalogRepository.findItemByName(currentGameType, pull.getDropType());
                        boolean isStd = (item != null && item.isStandard())
                                || catalogRepository.isStandardFiveStar(currentGameType, pull.getDropType());
                        if (isStd) {
                            status = PityStatus.LOSS_50_50;
                        } else {
                            status = guaranteed ? PityStatus.GUARANTEED : PityStatus.WIN_50_50;
                        }
                        pull.setPityStatus(status);
                    }

                    if (status == PityStatus.LOSS_50_50) {
                        guaranteed = true;
                    } else if (status == PityStatus.WIN_50_50 || status == PityStatus.GUARANTEED) {
                        guaranteed = false;
                    }
                }

                counter5 = 0;
            } else if (rareType == RareType.EPIC) {
                pull.setPityNumber(counter5);
                pull.setPity4StarNumber(counter4);
                counter4 = 0;
            } else {
                pull.setPityNumber(counter5);
                pull.setPity4StarNumber(counter4);
            }
        }

        Collections.reverse(chronological);

        pity5StarLiveData.setValue(counter5);
        pity4StarLiveData.setValue(counter4);
        isGuaranteedLiveData.setValue(bannerHas5050 && guaranteed);

        return chronological;
    }

    public void saveOneWish() {
        String threeStar = getApplication().getString(R.string.three_star);
        String defaultContent = getApplication().getString(R.string.default_pull_content);

        databaseRepository.addPulls(
                LocalDate.now().toString(),
                defaultContent,
                threeStar,
                1,
                currentGameType,
                getCurrentBannerType(),
                false,
                PityStatus.NONE,
                () -> refreshData(false)
        );
    }

    public static class BatchDropSpec {
        public final String dropName;
        public final String dropRare;
        public final boolean isFiveStar;
        public final PityStatus pityStatus;
        public final int positionInBatch;

        public BatchDropSpec(String dropName, String dropRare, boolean isFiveStar, PityStatus pityStatus, int positionInBatch) {
            this.dropName = dropName;
            this.dropRare = dropRare;
            this.isFiveStar = isFiveStar;
            this.pityStatus = pityStatus != null ? pityStatus : PityStatus.NONE;
            this.positionInBatch = positionInBatch;
        }
    }

    public void saveBatchPulls(@NonNull LocalDate selectedDate, int totalPulls, @NonNull List<BatchDropSpec> rareDrops) {
        int safeTotal = Math.max(1, Math.max(totalPulls, rareDrops.size()));
        String dateForDb = selectedDate.toString();
        String bannerType = getCurrentBannerType();
        String threeStar = RareType.COMMON.getDisplayRank(currentGameType, getApplication());
        String defaultContent = getApplication().getString(R.string.default_pull_content);

        Pull[] slots = new Pull[safeTotal];
        for (BatchDropSpec drop : rareDrops) {
            int idx = Math.max(0, Math.min(safeTotal - 1, drop.positionInBatch - 1));
            if (slots[idx] != null) {
                for (int fallback = safeTotal - 1; fallback >= 0; fallback--) {
                    if (slots[fallback] == null) {
                        idx = fallback;
                        break;
                    }
                }
            }
            String finalName = TextUtils.isEmpty(drop.dropName) ? defaultContent : drop.dropName;
            slots[idx] = new Pull(0, drop.dropRare, finalName, dateForDb, bannerType, drop.isFiveStar, drop.pityStatus);
        }

        for (int i = 0; i < safeTotal; i++) {
            if (slots[i] == null) {
                slots[i] = new Pull(0, threeStar, defaultContent, dateForDb, bannerType, false, PityStatus.NONE);
            }
        }

        databaseRepository.addPullsBatch(
                currentGameType,
                bannerType,
                Arrays.asList(slots),
                () -> refreshData(false)
        );
    }

    public void saveWishFromUi(@Nullable Pull wishToEdit, @NonNull LocalDate selectedDate,
                               @Nullable String dropType, @NonNull String dropRare,
                               @NonNull PityStatus pityStatus) {
        saveWishFromUi(wishToEdit, selectedDate, dropType, dropRare, pityStatus, null);
    }

    public void saveWishFromUi(@Nullable Pull wishToEdit, @NonNull LocalDate selectedDate,
                               @Nullable String dropType, @NonNull String dropRare,
                               @NonNull PityStatus pityStatus, @Nullable Runnable onSaved) {

        String finalDropType = TextUtils.isEmpty(dropType) ? getApplication().getString(R.string.default_pull_content) : dropType;
        String dateForDb = selectedDate.toString();

        boolean isResetPity = (RareType.from(dropRare, currentGameType) == RareType.LEGENDARY);

        Runnable onComplete = () -> {
            refreshData(false);
            if (onSaved != null) {
                onSaved.run();
            }
        };

        if (wishToEdit != null) {
            String bannerType = (wishToEdit.getBannerType() != null)
                    ? wishToEdit.getBannerType()
                    : getCurrentBannerType();
            databaseRepository.updatePull(
                    wishToEdit.getId(),
                    dateForDb,
                    finalDropType,
                    dropRare,
                    currentGameType,
                    bannerType,
                    isResetPity,
                    pityStatus,
                    onComplete
            );
        } else {
            databaseRepository.addPulls(
                    dateForDb,
                    finalDropType,
                    dropRare,
                    1,
                    currentGameType,
                    getCurrentBannerType(),
                    isResetPity,
                    pityStatus,
                    onComplete
            );
        }
    }

    public void onPullsReordered(List<Pull> reorderedPulls) {
        if (reorderedPulls == null || reorderedPulls.isEmpty()) return;
        databaseRepository.updatePullsOrderBatch(reorderedPulls, () -> refreshData(false));
    }

    public void swapPullsOrder(Pull pull1, Pull pull2) {
        if (pull1 == null || pull2 == null) return;
        databaseRepository.swapPullsOrder(
                pull1.getId(), pull1.getOrderIndex(),
                pull2.getId(), pull2.getOrderIndex(),
                () -> refreshData(false)
        );
    }

    public void deleteWish(int id) {
        databaseRepository.deletePull(id, () -> refreshData(false));
    }

    public void deleteWishesBatch(List<Integer> ids) {
        databaseRepository.deletePullsBatch(ids, () -> refreshData(false));
    }

    @Nullable
    public LocalDate getLatestPullDate() {
        List<Pull> current = wishesLiveData.getValue();
        if (current != null && !current.isEmpty()) {
            for (Pull p : current) {
                if (p.getDateTime() != null && !p.getDateTime().isEmpty()) {
                    try {
                        return LocalDate.parse(p.getDateTime());
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return null;
    }

    public void duplicatePull(@NonNull Pull pull) {
        String rare = pull.getDropRare() != null ? pull.getDropRare() : getApplication().getString(R.string.three_star);
        boolean isResetPity = (RareType.from(rare, currentGameType) == RareType.LEGENDARY);
        String bannerType = pull.getBannerType() != null ? pull.getBannerType() : getCurrentBannerType();
        databaseRepository.addPulls(
                pull.getDateTime() != null ? pull.getDateTime() : LocalDate.now().toString(),
                pull.getDropType() != null ? pull.getDropType() : getApplication().getString(R.string.default_pull_content),
                rare,
                1,
                currentGameType,
                bannerType,
                isResetPity,
                pull.getPityStatus() != null ? pull.getPityStatus() : PityStatus.NONE,
                () -> refreshData(false)
        );
    }

    @Nullable
    public String getPatchForDate(@NonNull GameType gameType, @NonNull String dateIso) {
        return bannerScheduleRepository.getPatchForDate(gameType, dateIso);
    }

    @Nullable
    public String getItemIconUrl(@NonNull GameType gameType, @NonNull String itemName) {
        CatalogItem item = catalogRepository.findItemByName(gameType, itemName);
        return item != null ? item.getIconUrl() : null;
    }

    public LiveData<ImportStep> getImportStepLiveData() {
        return importStepLiveData;
    }

    public LiveData<ImportProgressState> getImportProgressLiveData() {
        return importProgressLiveData;
    }

    public LiveData<ImportPreviewState> getImportPreviewLiveData() {
        return importPreviewLiveData;
    }

    public LiveData<Boolean> getImportFileBusyLiveData() {
        return importFileBusyLiveData;
    }

    public LiveData<Boolean> getExportBusyLiveData() {
        return exportBusyLiveData;
    }

    public LiveData<Boolean> getCommitBusyLiveData() {
        return commitBusyLiveData;
    }

    public LiveData<String> getImportUrlErrorEvent() {
        return importUrlErrorEvent;
    }

    public SingleLiveEvent<String> getImportFileErrorEvent() {
        return importFileErrorEvent;
    }

    public SingleLiveEvent<String> getImportSheetMessageEvent() {
        return importSheetMessageEvent;
    }

    public SingleLiveEvent<String> getImportCompletedEvent() {
        return importCompletedEvent;
    }

    @Nullable
    public GameType detectImportGame(@NonNull String rawInput) {
        if (rawInput.trim().isEmpty()) {
            return null;
        }
        try {
            GachaLogApiClient.ParsedGachaUrl parsed = gachaLogApiClient.parseAndValidateUrl(rawInput);
            GameType detected = parsed.getGameType();
            parsed.clear();
            return detected;
        } catch (GachaLogApiClient.ApiException ignored) {
            return null;
        }
    }

    public boolean isExportSupported(@Nullable GameType gameType) {
        return UigfSrgfExporter.isExportSupported(gameType);
    }

    public void startUrlImport(@NonNull String rawInput) {
        GachaLogApiClient.ParsedGachaUrl validated;
        try {
            validated = gachaLogApiClient.parseAndValidateUrl(rawInput);
        } catch (GachaLogApiClient.ApiException e) {
            importUrlErrorEvent.setValue(resolveUrlImportErrorMessage(e, false));
            return;
        }
        GameType targetGame = validated.getGameType();
        validated.clear();

        cancelPendingImport();
        pendingImportGameType = null;
        pendingImportPulls = Collections.emptyList();
        importUrlErrorEvent.setValue(null);
        importStepLiveData.setValue(ImportStep.PROGRESS);
        importProgressLiveData.setValue(new ImportProgressState(targetGame, null, 1, 0));

        final AtomicBoolean cancellation = new AtomicBoolean(false);
        this.activeImportCancellation = cancellation;
        final int token = ++importRequestToken;

        NetworkExecutor.execute(() -> {
            try {
                GachaLogApiClient.FetchResult result = gachaLogApiClient.fetchHistory(
                        rawInput,
                        cancellation,
                        (bannerType, page, totalFetched) -> {
                            if (cancellation.get() || token != importRequestToken) {
                                return;
                            }
                            importProgressLiveData.postValue(
                                    new ImportProgressState(targetGame, bannerType, page, totalFetched)
                            );
                        }
                );

                if (cancellation.get() || token != importRequestToken) {
                    return;
                }

                WishMergeEngine.ImportPreview preview = wishMergeEngine.preview(
                        result.getGameType(),
                        result.getPulls()
                );

                AppDatabase.postToMain(() -> {
                    if (cancellation.get() || token != importRequestToken) {
                        return;
                    }
                    pendingImportGameType = result.getGameType();
                    pendingImportPulls = result.getPulls();
                    importPreviewLiveData.setValue(
                            new ImportPreviewState(result.getGameType(), result.getUid(), preview, false)
                    );
                    importStepLiveData.setValue(ImportStep.PREVIEW);
                });
            } catch (GachaLogApiClient.ApiException e) {
                if (e.getErrorCode() == GachaLogApiClient.ErrorCode.CANCELLED
                        || cancellation.get() || token != importRequestToken) {
                    return;
                }
                AppDatabase.postToMain(() -> {
                    if (token != importRequestToken) {
                        return;
                    }
                    importStepLiveData.setValue(ImportStep.INPUT);
                    importUrlErrorEvent.setValue(resolveUrlImportErrorMessage(e, true));
                });
            } catch (Exception e) {
                if (cancellation.get() || token != importRequestToken) {
                    return;
                }
                AppDatabase.postToMain(() -> {
                    if (token != importRequestToken) {
                        return;
                    }
                    importStepLiveData.setValue(ImportStep.INPUT);
                    importUrlErrorEvent.setValue(getApplication().getString(R.string.import_error_network));
                });
            }
        });
    }

    public void importFromFileUri(@NonNull Uri uri) {
        cancelPendingImport();
        pendingImportGameType = null;
        pendingImportPulls = Collections.emptyList();
        importFileErrorEvent.setValue(null);
        importFileBusyLiveData.setValue(true);

        final GameType preferredGame = currentGameType;
        final int token = ++importRequestToken;

        AppDatabase.getExecutor().execute(() -> {
            try {
                checkUriSize(uri);
                UigfSrgfParser.ParseResult parsed;
                try (InputStream is = getApplication().getContentResolver().openInputStream(uri)) {
                    if (is == null) {
                        throw new IllegalStateException("Cannot open input stream");
                    }
                    parsed = uigfSrgfParser.parse(new BoundedInputStream(is, MAX_IMPORT_FILE_BYTES), preferredGame);
                } catch (FileTooLargeIOException e) {
                    throw new UigfSrgfParser.ParseException(
                            getApplication().getString(R.string.import_file_error_too_large), e
                    );
                }
                WishMergeEngine.ImportPreview preview = wishMergeEngine.preview(
                        parsed.getGameType(),
                        parsed.getPulls()
                );

                AppDatabase.postToMain(() -> {
                    importFileBusyLiveData.setValue(false);
                    if (token != importRequestToken) {
                        return;
                    }
                    pendingImportGameType = parsed.getGameType();
                    pendingImportPulls = parsed.getPulls();
                    importPreviewLiveData.setValue(
                            new ImportPreviewState(parsed.getGameType(), parsed.getUid(), preview, true)
                    );
                    importStepLiveData.setValue(ImportStep.PREVIEW);
                });
            } catch (UigfSrgfParser.ParseException e) {
                String message = (e.getCause() instanceof FileTooLargeIOException)
                        ? getApplication().getString(R.string.import_file_error_too_large)
                        : e.getMessage();
                AppDatabase.postToMain(() -> {
                    importFileBusyLiveData.setValue(false);
                    if (token != importRequestToken) {
                        return;
                    }
                    importFileErrorEvent.setValue(message);
                });
            } catch (Exception e) {
                AppDatabase.postToMain(() -> {
                    importFileBusyLiveData.setValue(false);
                    if (token != importRequestToken) {
                        return;
                    }
                    importFileErrorEvent.setValue(getApplication().getString(R.string.import_file_error_read));
                });
            }
        });
    }

    public void exportToFileUri(@NonNull Uri uri) {
        final GameType gameType = currentGameType;
        if (!UigfSrgfExporter.isExportSupported(gameType)) {
            return;
        }
        exportBusyLiveData.setValue(true);
        final int token = ++importRequestToken;

        AppDatabase.getExecutor().execute(() -> {
            try {
                List<Pull> pulls = databaseRepository.getAllPullsForGameSync(gameType);

                try (OutputStream os = getApplication().getContentResolver().openOutputStream(uri)) {
                    if (os == null) {
                        throw new IllegalStateException("Cannot open output stream");
                    }
                    uigfSrgfExporter.exportToStream(gameType, pulls, getApplication(), os);
                    os.flush();
                }

                AppDatabase.postToMain(() -> {
                    exportBusyLiveData.setValue(false);
                    if (token != importRequestToken) {
                        return;
                    }
                    importCompletedEvent.setValue(
                            getApplication().getString(R.string.export_file_success_toast, pulls.size())
                    );
                });
            } catch (Exception e) {
                AppDatabase.postToMain(() -> {
                    exportBusyLiveData.setValue(false);
                    if (token != importRequestToken) {
                        return;
                    }
                    importSheetMessageEvent.setValue(getApplication().getString(R.string.export_file_error_write));
                });
            }
        });
    }

    public void commitPendingImport(boolean replaceOverlap) {
        final GameType gameToCommit = pendingImportGameType;
        final List<WishMergeEngine.ImportedPull> pullsToCommit = pendingImportPulls;
        if (gameToCommit == null || pullsToCommit == null || pullsToCommit.isEmpty()) {
            importCompletedEvent.setValue(null);
            return;
        }

        commitBusyLiveData.setValue(true);
        AppDatabase.getExecutor().execute(() -> {
            try {
                WishMergeEngine.ImportResult result = wishMergeEngine.commit(gameToCommit, pullsToCommit, replaceOverlap);
                AppDatabase.postToMain(() -> {
                    commitBusyLiveData.setValue(false);
                    if (currentGameType == gameToCommit) {
                        refreshData();
                    }
                    String successMsg = getApplication().getString(R.string.import_success_toast, result.getAddedCount());
                    clearImportSession();
                    importCompletedEvent.setValue(successMsg);
                });
            } catch (Exception e) {
                AppDatabase.postToMain(() -> {
                    commitBusyLiveData.setValue(false);
                    importSheetMessageEvent.setValue(getApplication().getString(R.string.import_commit_error));
                });
            }
        });
    }

    public void cancelPendingImport() {
        importRequestToken++;
        if (activeImportCancellation != null) {
            activeImportCancellation.set(true);
            activeImportCancellation = null;
        }
    }

    public void clearImportSession() {
        cancelPendingImport();
        pendingImportPulls = Collections.emptyList();
        pendingImportGameType = null;
        importPreviewLiveData.setValue(null);
        importProgressLiveData.setValue(null);
        importUrlErrorEvent.setValue(null);
        importStepLiveData.setValue(ImportStep.INPUT);
        importFileBusyLiveData.setValue(false);
        exportBusyLiveData.setValue(false);
        commitBusyLiveData.setValue(false);
    }

    @NonNull
    private String resolveUrlImportErrorMessage(@NonNull GachaLogApiClient.ApiException e, boolean isDuringFetch) {
        GachaLogApiClient.ErrorCode code = e.getErrorCode();
        if (code == GachaLogApiClient.ErrorCode.AUTHKEY_EXPIRED
                || (isDuringFetch && code == GachaLogApiClient.ErrorCode.INVALID_URL)) {
            return getApplication().getString(R.string.import_error_authkey_expired);
        }
        if (code == GachaLogApiClient.ErrorCode.MISSING_AUTHKEY) {
            return getApplication().getString(R.string.import_error_missing_authkey);
        }
        String message = e.getMessage();
        if (message != null && !message.trim().isEmpty()) {
            return message;
        }
        return getApplication().getString(R.string.import_error_invalid_url);
    }

    private void checkUriSize(@NonNull Uri uri) throws UigfSrgfParser.ParseException {
        try (Cursor cursor = getApplication().getContentResolver().query(
                uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    long size = cursor.getLong(sizeIndex);
                    if (size > MAX_IMPORT_FILE_BYTES) {
                        throw new UigfSrgfParser.ParseException(
                                getApplication().getString(R.string.import_file_error_too_large)
                        );
                    }
                }
            }
        }
    }

    private static final class FileTooLargeIOException extends IOException {
    }

    private static final class BoundedInputStream extends FilterInputStream {
        private final long maxBytes;
        private long totalBytes;

        BoundedInputStream(@NonNull InputStream in, long maxBytes) {
            super(in);
            this.maxBytes = maxBytes;
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b != -1) {
                totalBytes++;
                if (totalBytes > maxBytes) {
                    throw new FileTooLargeIOException();
                }
            }
            return b;
        }

        @Override
        public int read(@NonNull byte[] b, int off, int len) throws IOException {
            int count = super.read(b, off, len);
            if (count > 0) {
                totalBytes += count;
                if (totalBytes > maxBytes) {
                    throw new FileTooLargeIOException();
                }
            }
            return count;
        }
    }
}
