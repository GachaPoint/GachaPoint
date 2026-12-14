package ru.menshovanton.gachapoint.ui.fragment.home;

import android.app.Application;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.local.DataSyncConfig;
import ru.menshovanton.gachapoint.data.local.JsonDataLoader;
import ru.menshovanton.gachapoint.data.local.NetworkExecutor;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository;
import ru.menshovanton.gachapoint.data.repository.CalendarRepository;
import ru.menshovanton.gachapoint.data.repository.DatabaseRepository;
import ru.menshovanton.gachapoint.data.repository.PiggyBankRepository;
import ru.menshovanton.gachapoint.data.repository.PromocodeRepository;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.DayState;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.domain.models.PromoCode;
import ru.menshovanton.gachapoint.domain.models.Pull;
import ru.menshovanton.gachapoint.domain.models.Statistic;
import ru.menshovanton.gachapoint.ui.fragment.home.model.HomeWidgetItem;

public class HomeViewModel extends AndroidViewModel {

    public static class HomeSavingsState {
        public final int progress;
        public final int target;
        public final int totalGems;

        public HomeSavingsState(int progress, int target, int totalGems) {
            this.progress = progress;
            this.target = target;
            this.totalGems = totalGems;
        }
    }

    public static class HomePityState {
        public final int pity5Star;
        public final int maxPity;
        public final boolean isGuaranteed;

        public HomePityState(int pity5Star, int maxPity, boolean isGuaranteed) {
            this.pity5Star = pity5Star;
            this.maxPity = maxPity;
            this.isGuaranteed = isGuaranteed;
        }
    }

    public static class MultiCheckinGameState {
        public final GameType gameType;
        public final boolean isDailyDone;
        public final boolean isSubClaimed;
        public final int subDaysRemaining;

        public MultiCheckinGameState(GameType gameType, boolean isDailyDone, boolean isSubClaimed, int subDaysRemaining) {
            this.gameType = gameType;
            this.isDailyDone = isDailyDone;
            this.isSubClaimed = isSubClaimed;
            this.subDaysRemaining = subDaysRemaining;
        }
    }

    public static class CurrentBannerState {
        @Nullable public final BannerScheduleItem banner;
        public final long daysLeft;
        public final long hoursLeft;

        public CurrentBannerState(@Nullable BannerScheduleItem banner, long daysLeft, long hoursLeft) {
            this.banner = banner;
            this.daysLeft = daysLeft;
            this.hoursLeft = hoursLeft;
        }
    }

    public static class PromoSummaryState {
        public final int activeCount;
        public final int totalGems;

        public PromoSummaryState(int activeCount, int totalGems) {
            this.activeCount = activeCount;
            this.totalGems = totalGems;
        }
    }

    public static class DailyChecklistItem {
        public final String id;
        public final String title;
        public boolean checked;

        public DailyChecklistItem(String id, String title, boolean checked) {
            this.id = id;
            this.title = title;
            this.checked = checked;
        }
    }

    public static final int MAX_CHECKLIST_ITEMS = 5;
    private static final Gson GSON = new Gson();
    private static final Pattern GEM_AMOUNT_PATTERN = Pattern.compile(
            "(\\d+)\\s*(?:primogem|камн|stellar\\s*jade|jade|нефрит|polychrome|полихром|crystal|кристалл)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private final CalendarRepository calendarRepository;
    private final PiggyBankRepository piggyBankRepository;
    private final DatabaseRepository databaseRepository;
    private final Preferences preferences;
    private final BannerScheduleRepository bannerScheduleRepository;
    private final PromocodeRepository promocodeRepository;

    private final MutableLiveData<GameType> gameTypeLiveData = new MutableLiveData<>(GameType.GENSHIN);
    private final MutableLiveData<Integer> subsCountLiveData = new MutableLiveData<>(0);
    private final MutableLiveData<Statistic> statisticLiveData = new MutableLiveData<>();

    private final MutableLiveData<HomeSavingsState> savingsStateLiveData = new MutableLiveData<>();
    private final MutableLiveData<HomePityState> pityStateLiveData = new MutableLiveData<>();

    private final MutableLiveData<Integer> piggyProgressLiveData = new MutableLiveData<>();
    private final MutableLiveData<Integer> piggyTargetLiveData = new MutableLiveData<>();
    private final MutableLiveData<Integer> piggyGemsLiveData = new MutableLiveData<>();

    private final MutableLiveData<Boolean> isDailyDoneTodayLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isSubClaimedTodayLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> subDaysRemainingTodayLiveData = new MutableLiveData<>(0);

    private final MutableLiveData<int[]> dailiesMonthProgressLiveData = new MutableLiveData<>(new int[]{0, 30});

    private final MutableLiveData<Integer> pity5StarLiveData = new MutableLiveData<>(0);
    private final MutableLiveData<Integer> maxPityLiveData = new MutableLiveData<>(90);
    private final MutableLiveData<Boolean> isGuaranteedLiveData = new MutableLiveData<>(false);

    private final MutableLiveData<List<HomeWidgetItem>> widgetsConfigLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<MultiCheckinGameState>> multiCheckinLiveData = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> multiCheckinHideInactiveLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<CurrentBannerState> currentBannerLiveData = new MutableLiveData<>();
    private final MutableLiveData<PromoSummaryState> promoSummaryLiveData = new MutableLiveData<>(new PromoSummaryState(0, 0));
    private final MutableLiveData<List<DailyChecklistItem>> dailyChecklistLiveData = new MutableLiveData<>(Collections.emptyList());

    private final Map<GameType, HomePityState> pityCache = new EnumMap<>(GameType.class);

    private long loadGeneration = 0;

    private final JsonDataLoader.OnDataUpdatedListener dataUpdatedListener;

    public HomeViewModel(@NonNull Application application) {
        super(application);
        ru.menshovanton.gachapoint.di.AppContainer container = ((ru.menshovanton.gachapoint.App) application).getAppContainer();
        this.calendarRepository = container.getCalendarRepository();
        this.piggyBankRepository = container.getPiggyBankRepository();
        this.databaseRepository = container.getDatabaseRepository();
        this.preferences = container.getPreferences();
        this.bannerScheduleRepository = BannerScheduleRepository.getInstance(application);
        this.promocodeRepository = PromocodeRepository.getInstance(application);

        this.dataUpdatedListener = cacheFileName -> {
            GameType current = gameTypeLiveData.getValue();
            if (current == null) current = GameType.GENSHIN;
            if (DataSyncConfig.CACHE_BANNERS.equals(cacheFileName)) {
                bannerScheduleRepository.reload(false);
                loadCurrentBannerData(current);
            } else if (DataSyncConfig.CACHE_PROMOCODES.equals(cacheFileName)) {
                loadPromoSummaryData(current);
            }
        };

        JsonDataLoader.addDataUpdatedListener(dataUpdatedListener);
        multiCheckinHideInactiveLiveData.setValue(
                preferences.getBooleanPreference(Preferences.HOME_MULTI_CHECKIN_HIDE_INACTIVE, false)
        );
        loadDailyChecklist();
        loadWidgetsConfig();
        loadData();
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        JsonDataLoader.removeDataUpdatedListener(dataUpdatedListener);
    }

    public void setGameType(GameType gameType) {
        gameTypeLiveData.setValue(gameType);
        loadData();
    }

    public void loadWidgetsConfig() {
        String configStr = preferences.getHomeWidgetsConfig();
        List<HomeWidgetItem> parsed = HomeWidgetItem.parseConfig(configStr);
        widgetsConfigLiveData.setValue(parsed);
        GameType current = gameTypeLiveData.getValue();
        if (current == null) current = GameType.GENSHIN;
        loadOptionalWidgetsData(current);
    }

    public void saveWidgetsConfig(List<HomeWidgetItem> items) {
        String configStr = HomeWidgetItem.toConfigString(items);
        preferences.saveHomeWidgetsConfig(configStr);
        widgetsConfigLiveData.setValue(items);
    }

    public void resetWidgetsConfig() {
        preferences.saveHomeWidgetsConfig(Preferences.DEFAULT_HOME_WIDGETS);
        widgetsConfigLiveData.setValue(HomeWidgetItem.parseConfig(Preferences.DEFAULT_HOME_WIDGETS));
    }

    public void loadData() {
        GameType gameType = gameTypeLiveData.getValue();
        if (gameType == null) gameType = GameType.GENSHIN;
        final GameType finalGameType = gameType;

        loadGeneration++;
        final long currentGen = loadGeneration;

        LocalDate today = LocalDate.now();
        int currentYear = today.getYear();
        int currentMonth = today.getMonthValue();
        int dayOfYear = today.getDayOfYear();

        if (piggyBankRepository.isLoaded()) {
            int totalProgress = piggyBankRepository.getTotalProgress(gameType);
            int target = piggyBankRepository.getTarget(gameType);
            int totalGems = piggyBankRepository.getTotalGems(gameType);
            int initialProgress = target > 0 ? totalProgress : 0;
            int initialGems = target > 0 ? totalGems : 0;
            savingsStateLiveData.setValue(new HomeSavingsState(initialProgress, target, initialGems));
            piggyTargetLiveData.setValue(target);
            piggyProgressLiveData.setValue(initialProgress);
            piggyGemsLiveData.setValue(initialGems);
        }

        HomePityState cachedPity = pityCache.get(gameType);
        if (cachedPity != null) {
            pityStateLiveData.setValue(cachedPity);
            maxPityLiveData.setValue(cachedPity.maxPity);
            pity5StarLiveData.setValue(cachedPity.pity5Star);
            isGuaranteedLiveData.setValue(cachedPity.isGuaranteed);
        } else {
            BannerInfo bannerInfo = gameType.getBannerInfo(BannerType.EVENT.getDbKey());
            int defaultMaxPity = bannerInfo != null ? bannerInfo.getMaxPity5Star() : 90;
            HomePityState initialPity = new HomePityState(0, defaultMaxPity, false);
            pityStateLiveData.setValue(initialPity);
            maxPityLiveData.setValue(defaultMaxPity);
            pity5StarLiveData.setValue(0);
            isGuaranteedLiveData.setValue(false);
        }

        calendarRepository.init(gameType, currentYear, () -> {
            if (currentGen != loadGeneration || gameTypeLiveData.getValue() != finalGameType) {
                return;
            }
            subsCountLiveData.setValue(calendarRepository.getSubsCount(finalGameType));
            int total = piggyBankRepository.getTotalProgress(finalGameType);
            int updatedTarget = piggyBankRepository.getTarget(finalGameType);
            int updatedGems = piggyBankRepository.getTotalGems(finalGameType);
            int newProgress = updatedTarget > 0 ? total : 0;
            int newGems = updatedTarget > 0 ? updatedGems : 0;
            savingsStateLiveData.setValue(new HomeSavingsState(newProgress, updatedTarget, newGems));
            piggyTargetLiveData.setValue(updatedTarget);
            piggyProgressLiveData.setValue(newProgress);
            piggyGemsLiveData.setValue(newGems);
        });

        calendarRepository.getStatistic(gameType, currentYear, stat -> {
            if (currentGen == loadGeneration && gameTypeLiveData.getValue() == finalGameType) {
                statisticLiveData.setValue(stat);
            }
        });

        calendarRepository.getDay(currentYear, dayOfYear, gameType, date -> {
            if (currentGen != loadGeneration || gameTypeLiveData.getValue() != finalGameType) {
                return;
            }
            if (date != null) {
                isDailyDoneTodayLiveData.setValue(date.dailyStatus == 1);
                boolean claimed = (date.status == DayState.STATUS_RECEIVED || date.status == DayState.STATUS_OLD_RECEIVED);
                isSubClaimedTodayLiveData.setValue(claimed);
                subDaysRemainingTodayLiveData.setValue(date.subDaysRemaining);
            } else {
                isDailyDoneTodayLiveData.setValue(false);
                isSubClaimedTodayLiveData.setValue(false);
                subDaysRemainingTodayLiveData.setValue(0);
            }
        });

        int daysInMonth = YearMonth.of(currentYear, currentMonth).lengthOfMonth();
        calendarRepository.getMonthDailiesCompletedCount(currentYear, currentMonth, gameType, completed -> {
            if (currentGen != loadGeneration || gameTypeLiveData.getValue() != finalGameType) {
                return;
            }
            int safeCompleted = completed != null ? completed : 0;
            dailiesMonthProgressLiveData.setValue(new int[]{safeCompleted, daysInMonth});
        });

        BannerInfo bannerInfo = gameType.getBannerInfo(BannerType.EVENT.getDbKey());
        int defaultMaxPity = bannerInfo != null ? bannerInfo.getMaxPity5Star() : 90;

        databaseRepository.getRecentPullsByBanner(gameType, BannerType.EVENT.getDbKey(), 200, rawPulls -> {
            if (currentGen != loadGeneration || gameTypeLiveData.getValue() != finalGameType) {
                return;
            }
            calculatePityForHome(rawPulls, finalGameType);
        });

        loadOptionalWidgetsData(finalGameType);
    }

    private void calculatePityForHome(List<Pull> rawPulls, GameType gameType) {
        BannerInfo bannerInfo = gameType.getBannerInfo(BannerType.EVENT.getDbKey());
        int maxPity = bannerInfo != null ? bannerInfo.getMaxPity5Star() : 90;

        if (rawPulls == null || rawPulls.isEmpty()) {
            HomePityState emptyState = new HomePityState(0, maxPity, false);
            pityCache.put(gameType, emptyState);
            pityStateLiveData.setValue(emptyState);
            maxPityLiveData.setValue(maxPity);
            pity5StarLiveData.setValue(0);
            isGuaranteedLiveData.setValue(false);
            return;
        }

        int counter5 = 0;
        boolean guaranteed = false;
        boolean bannerHas5050 = bannerInfo != null && bannerInfo.hasFiftyFifty();
        Pull lastLegendary = null;

        for (Pull pull : rawPulls) {
            RareType rareType = RareType.from(pull.getDropRare(), getApplication());
            if (rareType == RareType.LEGENDARY) {
                lastLegendary = pull;
                break;
            }
            counter5++;
        }

        if (bannerHas5050 && lastLegendary != null) {
            PityStatus status = lastLegendary.getPityStatus();
            if (status == null || status == PityStatus.NONE) {
                ru.menshovanton.gachapoint.data.repository.CatalogRepository catalogRepo =
                        ru.menshovanton.gachapoint.data.repository.CatalogRepository.getInstance(getApplication());
                ru.menshovanton.gachapoint.domain.models.CatalogItem item =
                        catalogRepo.findItemByName(gameType, lastLegendary.getDropType());
                guaranteed = (item != null && item.isStandard())
                        || catalogRepo.isStandardFiveStar(gameType, lastLegendary.getDropType());
            } else {
                guaranteed = (status == PityStatus.LOSS_50_50);
            }
        }

        HomePityState state = new HomePityState(counter5, maxPity, bannerHas5050 && guaranteed);
        pityCache.put(gameType, state);
        pityStateLiveData.setValue(state);
        maxPityLiveData.setValue(maxPity);
        pity5StarLiveData.setValue(counter5);
        isGuaranteedLiveData.setValue(bannerHas5050 && guaranteed);
    }

    public void markDailyToday(@Nullable java.util.function.Consumer<Boolean> onComplete) {
        LocalDate today = LocalDate.now();
        GameType gameType = gameTypeLiveData.getValue();
        if (gameType == null) gameType = GameType.GENSHIN;

        Boolean currentDone = isDailyDoneTodayLiveData.getValue();
        boolean newDone = !(currentDone != null && currentDone);
        int newStatus = newDone ? 1 : 0;
        isDailyDoneTodayLiveData.setValue(newDone);

        calendarRepository.setDayDailyStatus(today.getYear(), today.getDayOfYear(), gameType, newStatus, () -> {
            loadData();
            if (onComplete != null) onComplete.accept(newDone);
        });
    }

    public void markSubToday(@Nullable java.util.function.Consumer<Boolean> onComplete) {
        LocalDate today = LocalDate.now();
        GameType gameType = gameTypeLiveData.getValue();
        if (gameType == null) gameType = GameType.GENSHIN;

        Integer rem = subDaysRemainingTodayLiveData.getValue();
        if (rem == null || rem <= 0) {
            if (onComplete != null) onComplete.accept(null);
            return;
        }

        Boolean currentClaimed = isSubClaimedTodayLiveData.getValue();
        boolean newClaimed = !(currentClaimed != null && currentClaimed);
        int newStatus = newClaimed ? DayState.STATUS_RECEIVED : DayState.STATUS_MISSED;
        isSubClaimedTodayLiveData.setValue(newClaimed);

        calendarRepository.setDayStatus(today.getYear(), today.getDayOfYear(), gameType, newStatus, () -> {
            loadData();
            if (onComplete != null) onComplete.accept(newClaimed);
        });
    }

    public LiveData<GameType> getGameTypeLiveData() { return gameTypeLiveData; }
    public LiveData<Integer> getSubsCountLiveData() { return subsCountLiveData; }
    public LiveData<Statistic> getStatisticLiveData() { return statisticLiveData; }
    public LiveData<HomeSavingsState> getSavingsStateLiveData() { return savingsStateLiveData; }
    public LiveData<HomePityState> getPityStateLiveData() { return pityStateLiveData; }
    public LiveData<Integer> getPiggyProgressLiveData() { return piggyProgressLiveData; }
    public LiveData<Integer> getPiggyTargetLiveData() { return piggyTargetLiveData; }
    public LiveData<Integer> getPiggyGemsLiveData() { return piggyGemsLiveData; }

    public LiveData<Boolean> getIsDailyDoneTodayLiveData() { return isDailyDoneTodayLiveData; }
    public LiveData<Boolean> getIsSubClaimedTodayLiveData() { return isSubClaimedTodayLiveData; }
    public LiveData<Integer> getSubDaysRemainingTodayLiveData() { return subDaysRemainingTodayLiveData; }
    public LiveData<int[]> getDailiesMonthProgressLiveData() { return dailiesMonthProgressLiveData; }

    public LiveData<Integer> getPity5StarLiveData() { return pity5StarLiveData; }
    public LiveData<Integer> getMaxPityLiveData() { return maxPityLiveData; }
    public LiveData<Boolean> getIsGuaranteedLiveData() { return isGuaranteedLiveData; }

    public LiveData<List<HomeWidgetItem>> getWidgetsConfigLiveData() { return widgetsConfigLiveData; }
    public LiveData<List<MultiCheckinGameState>> getMultiCheckinLiveData() { return multiCheckinLiveData; }
    public LiveData<Boolean> getMultiCheckinHideInactiveLiveData() { return multiCheckinHideInactiveLiveData; }
    public LiveData<CurrentBannerState> getCurrentBannerLiveData() { return currentBannerLiveData; }
    public LiveData<PromoSummaryState> getPromoSummaryLiveData() { return promoSummaryLiveData; }
    public LiveData<List<DailyChecklistItem>> getDailyChecklistLiveData() { return dailyChecklistLiveData; }

    private boolean isWidgetEnabled(HomeWidgetItem.Type type) {
        List<HomeWidgetItem> items = widgetsConfigLiveData.getValue();
        if (items == null) return false;
        for (HomeWidgetItem item : items) {
            if (item.type == type) return item.isVisible;
        }
        return false;
    }

    public void loadOptionalWidgetsData(GameType gameType) {
        if (isWidgetEnabled(HomeWidgetItem.Type.MULTI_CHECKIN)) {
            loadMultiCheckinData();
        }
        if (isWidgetEnabled(HomeWidgetItem.Type.CURRENT_BANNERS)) {
            loadCurrentBannerData(gameType);
        }
        if (isWidgetEnabled(HomeWidgetItem.Type.PROMO_CODES)) {
            loadPromoSummaryData(gameType);
        }
        if (isWidgetEnabled(HomeWidgetItem.Type.DAILY_CHECKLIST)) {
            loadDailyChecklist();
        }
    }

    public void loadMultiCheckinData() {
        List<GameType> games = preferences.getEnabledGames();
        if (games.isEmpty()) {
            multiCheckinLiveData.setValue(Collections.emptyList());
            return;
        }
        LocalDate today = LocalDate.now();
        int year = today.getYear();
        int dayOfYear = today.getDayOfYear();
        final Map<GameType, MultiCheckinGameState> map = new EnumMap<>(GameType.class);
        final AtomicInteger remaining = new AtomicInteger(games.size());

        for (GameType g : games) {
            calendarRepository.getDay(year, dayOfYear, g, date -> {
                boolean dailyDone = date != null && date.dailyStatus == 1;
                boolean subClaimed = date != null && (date.status == DayState.STATUS_RECEIVED || date.status == DayState.STATUS_OLD_RECEIVED);
                int subDays = date != null ? date.subDaysRemaining : 0;
                synchronized (map) {
                    map.put(g, new MultiCheckinGameState(g, dailyDone, subClaimed, subDays));
                }
                if (remaining.decrementAndGet() == 0) {
                    List<MultiCheckinGameState> ordered = new ArrayList<>(games.size());
                    for (GameType orderedGame : games) {
                        MultiCheckinGameState st = map.get(orderedGame);
                        if (st != null) ordered.add(st);
                    }
                    multiCheckinLiveData.setValue(ordered);
                }
            });
        }
    }

    public void toggleMultiCheckinFilter() {
        boolean current = Boolean.TRUE.equals(multiCheckinHideInactiveLiveData.getValue());
        boolean next = !current;
        preferences.saveBooleanPreference(Preferences.HOME_MULTI_CHECKIN_HIDE_INACTIVE, next);
        multiCheckinHideInactiveLiveData.setValue(next);
    }

    public void toggleMultiCheckinDaily(@NonNull GameType gameType, boolean currentDone) {
        LocalDate today = LocalDate.now();
        int newStatus = currentDone ? 0 : 1;
        calendarRepository.setDayDailyStatus(today.getYear(), today.getDayOfYear(), gameType, newStatus, () -> {
            loadMultiCheckinData();
            if (gameType == gameTypeLiveData.getValue()) {
                loadData();
            }
        });
    }

    public void toggleMultiCheckinSub(@NonNull GameType gameType, boolean currentClaimed, int subDaysRemaining) {
        if (subDaysRemaining <= 0) return;
        LocalDate today = LocalDate.now();
        int newStatus = currentClaimed ? DayState.STATUS_MISSED : DayState.STATUS_RECEIVED;
        calendarRepository.setDayStatus(today.getYear(), today.getDayOfYear(), gameType, newStatus, () -> {
            loadMultiCheckinData();
            if (gameType == gameTypeLiveData.getValue()) {
                loadData();
            }
        });
    }

    public void loadCurrentBannerData(@NonNull GameType gameType) {
        NetworkExecutor.execute(() -> {
            BannerScheduleItem banner = bannerScheduleRepository.getCurrentBanner(gameType, BannerType.EVENT);
            long daysLeft = 0;
            long hoursLeft = 0;
            if (banner != null) {
                try {
                    LocalDate end = LocalDate.parse(banner.getEndDate(), DateTimeFormatter.ISO_LOCAL_DATE);
                    LocalDateTime endTime = end.plusDays(1).atStartOfDay();
                    Duration diff = Duration.between(LocalDateTime.now(), endTime);
                    if (!diff.isNegative()) {
                        daysLeft = diff.toDays();
                        hoursLeft = diff.minusDays(daysLeft).toHours();
                    }
                } catch (Exception ignored) {}
            }
            CurrentBannerState state = new CurrentBannerState(banner, daysLeft, hoursLeft);
            AppDatabase.postToMain(() -> {
                if (gameType == gameTypeLiveData.getValue()) {
                    currentBannerLiveData.setValue(state);
                }
            });
        });
    }

    public void loadPromoSummaryData(@NonNull GameType gameType) {
        NetworkExecutor.execute(() -> {
            List<PromoCode> codes = promocodeRepository.getPromoCodes(gameType, false);
            int activeCount = 0;
            int totalGems = 0;
            if (codes != null) {
                for (PromoCode code : codes) {
                    if (code != null && !code.isExpired() && !code.isRedeemed()) {
                        activeCount++;
                        if (code.hasGems()) {
                            totalGems += extractGemsFromPromo(code);
                        }
                    }
                }
            }
            PromoSummaryState state = new PromoSummaryState(activeCount, totalGems);
            AppDatabase.postToMain(() -> {
                if (gameType == gameTypeLiveData.getValue()) {
                    promoSummaryLiveData.setValue(state);
                }
            });
        });
    }

    private int extractGemsFromPromo(@NonNull PromoCode code) {
        String[] candidates = new String[]{
                code.getRewardsDescription(),
                code.getRewardsDescription(getApplication())
        };
        for (String text : candidates) {
            if (TextUtils.isEmpty(text)) continue;
            Matcher m = GEM_AMOUNT_PATTERN.matcher(text);
            if (m.find()) {
                try {
                    return Integer.parseInt(m.group(1));
                } catch (NumberFormatException ignored) {}
            }
        }
        return 0;
    }

    public void loadDailyChecklist() {
        String todayStr = LocalDate.now().toString();
        String savedDate = preferences.getStringPreference(Preferences.HOME_DAILY_CHECKLIST_DATE, "");
        String rawJson = preferences.getStringPreference(Preferences.HOME_DAILY_CHECKLIST_ITEMS, null);

        List<DailyChecklistItem> items;
        if (rawJson == null) {
            items = new ArrayList<>();
            items.add(new DailyChecklistItem(UUID.randomUUID().toString(), getApplication().getString(R.string.home_checklist_default_1), false));
            items.add(new DailyChecklistItem(UUID.randomUUID().toString(), getApplication().getString(R.string.home_checklist_default_2), false));
            saveDailyChecklist(items, todayStr);
        } else {
            try {
                Type listType = new TypeToken<List<DailyChecklistItem>>() {}.getType();
                items = GSON.fromJson(rawJson, listType);
                if (items == null) items = new ArrayList<>();
            } catch (Exception e) {
                items = new ArrayList<>();
            }
            if (!todayStr.equals(savedDate)) {
                for (DailyChecklistItem item : items) {
                    item.checked = false;
                }
                saveDailyChecklist(items, todayStr);
            }
        }
        dailyChecklistLiveData.setValue(items);
    }

    public void addChecklistItem(@NonNull String rawTitle) {
        String title = rawTitle.trim();
        if (title.isEmpty()) return;
        List<DailyChecklistItem> current = dailyChecklistLiveData.getValue();
        List<DailyChecklistItem> updated = current != null ? new ArrayList<>(current) : new ArrayList<>();
        if (updated.size() >= MAX_CHECKLIST_ITEMS) return;
        updated.add(new DailyChecklistItem(UUID.randomUUID().toString(), title, false));
        saveDailyChecklist(updated, LocalDate.now().toString());
        dailyChecklistLiveData.setValue(updated);
    }

    public void toggleChecklistItem(@NonNull String id) {
        List<DailyChecklistItem> current = dailyChecklistLiveData.getValue();
        if (current == null) return;
        List<DailyChecklistItem> updated = new ArrayList<>(current.size());
        for (DailyChecklistItem item : current) {
            boolean nextChecked = item.id.equals(id) ? !item.checked : item.checked;
            updated.add(new DailyChecklistItem(item.id, item.title, nextChecked));
        }
        saveDailyChecklist(updated, LocalDate.now().toString());
        dailyChecklistLiveData.setValue(updated);
    }

    public void removeChecklistItem(@NonNull String id) {
        List<DailyChecklistItem> current = dailyChecklistLiveData.getValue();
        if (current == null) return;
        List<DailyChecklistItem> updated = new ArrayList<>(current.size());
        for (DailyChecklistItem item : current) {
            if (!item.id.equals(id)) {
                updated.add(new DailyChecklistItem(item.id, item.title, item.checked));
            }
        }
        saveDailyChecklist(updated, LocalDate.now().toString());
        dailyChecklistLiveData.setValue(updated);
    }

    private void saveDailyChecklist(@NonNull List<DailyChecklistItem> items, @NonNull String dateStr) {
        preferences.saveStringPreference(Preferences.HOME_DAILY_CHECKLIST_ITEMS, GSON.toJson(items));
        preferences.saveStringPreference(Preferences.HOME_DAILY_CHECKLIST_DATE, dateStr);
    }
}