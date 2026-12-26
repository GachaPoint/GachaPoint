package ru.menshovanton.gachapoint.ui.fragment.banners;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import androidx.annotation.Nullable;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.network.DataSyncConfig;
import ru.menshovanton.gachapoint.data.network.JsonDataLoader;
import ru.menshovanton.gachapoint.data.network.NetworkExecutor;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.domain.models.CharacterRerunInfo;
import ru.menshovanton.gachapoint.ui.event.SingleLiveEvent;

public class BannersViewModel extends AndroidViewModel {

    public enum DisplayMode {
        SCHEDULE,
        RERUNS
    }

    public enum ScheduleCategory {
        CHARACTERS,
        WEAPONS
    }

    public enum ScheduleFilter {
        ALL,
        CURRENT,
        FUTURE,
        PAST
    }

    public enum RerunFilter {
        ALL,
        ACTIVE,
        OVERDUE,
        NEVER
    }

    private final BannerScheduleRepository bannerRepo;
    private final CatalogRepository catalogRepo;
    private final Preferences preferences;

    private final MutableLiveData<GameType> selectedGameType = new MutableLiveData<>(GameType.GENSHIN);
    private final MutableLiveData<DisplayMode> displayMode = new MutableLiveData<>(DisplayMode.SCHEDULE);
    private final MutableLiveData<List<BannerScheduleItem>> bannersList = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<CharacterRerunInfo>> rerunList = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<Set<GameType>> badgeGames = new MutableLiveData<>(Collections.emptySet());
    private final MutableLiveData<Boolean> isOfflineNotice = new MutableLiveData<>(false);
    private final SingleLiveEvent<Void> badgeUpdatedEvent = new SingleLiveEvent<>();

    private final JsonDataLoader.OnDataSyncResultListener syncResultListener = (cacheFileName, status) -> {
        if (!DataSyncConfig.CACHE_BANNERS.equals(cacheFileName)
                && !DataSyncConfig.CACHE_WEAPON_BANNERS.equals(cacheFileName)) {
            return;
        }
        isLoading.postValue(false);
        isOfflineNotice.postValue(status == JsonDataLoader.SyncStatus.OFFLINE
                || status == JsonDataLoader.SyncStatus.ERROR);
    };

    private List<BannerScheduleItem> allBanners = Collections.emptyList();
    private List<BannerScheduleItem> allWeaponBanners = Collections.emptyList();
    private List<CharacterRerunInfo> allReruns = Collections.emptyList();
    private String currentSearchQuery = "";
    private ScheduleCategory scheduleCategory = ScheduleCategory.CHARACTERS;
    private ScheduleFilter scheduleFilter = ScheduleFilter.ALL;
    private RerunFilter rerunFilter = RerunFilter.ALL;
    private final Runnable snapshotUpdatedListener;

    public BannersViewModel(@NonNull Application application) {
        super(application);
        AppContainer container = application instanceof App ? ((App) application).getAppContainer() : null;
        this.bannerRepo = container != null ? container.getBannerScheduleRepository() : BannerScheduleRepository.getInstance(application);
        this.catalogRepo = container != null ? container.getCatalogRepository() : CatalogRepository.getInstance(application);
        this.preferences = container != null ? container.getPreferences() : new Preferences(application);
        this.selectedGameType.setValue(this.preferences.getDefaultGame());
        JsonDataLoader.addSyncResultListener(syncResultListener);
        this.snapshotUpdatedListener = () -> {
            loadData(false);
            refreshBadgeGames();
        };
        this.bannerRepo.addOnSnapshotUpdatedListener(snapshotUpdatedListener);
        this.catalogRepo.addOnSnapshotUpdatedListener(snapshotUpdatedListener);
        refreshNetworkStatus();
        loadData(false);
        refreshBadgeGames();
    }

    @Override
    protected void onCleared() {
        JsonDataLoader.removeSyncResultListener(syncResultListener);
        bannerRepo.removeOnSnapshotUpdatedListener(snapshotUpdatedListener);
        catalogRepo.removeOnSnapshotUpdatedListener(snapshotUpdatedListener);
    }

    public LiveData<GameType> getSelectedGameType() { return selectedGameType; }
    public LiveData<DisplayMode> getDisplayMode() { return displayMode; }
    public LiveData<List<BannerScheduleItem>> getBannersList() { return bannersList; }
    public LiveData<List<CharacterRerunInfo>> getRerunList() { return rerunList; }
    public LiveData<Boolean> getIsLoading() { return isLoading; }
    public LiveData<Set<GameType>> getBadgeGames() { return badgeGames; }
    public LiveData<Boolean> getIsOfflineNotice() { return isOfflineNotice; }
    public LiveData<Void> getBadgeUpdatedEvent() { return badgeUpdatedEvent; }

    public List<GameType> getEnabledGames() {
        return preferences.getEnabledGames();
    }

    public void refreshNetworkStatus() {
        isOfflineNotice.setValue(!JsonDataLoader.isNetworkAvailable(getApplication()));
    }

    @Nullable
    public String getItemIconUrl(@Nullable GameType gameType, @NonNull String itemName) {
        CatalogItem item = catalogRepo.findItemByName(gameType, itemName);
        return item != null ? item.getIconUrl() : null;
    }

    public void markBannersAsViewed(@NonNull GameType gameType) {
        NetworkExecutor.execute(() -> {
            bannerRepo.markBannersAsViewed(gameType);
            Set<GameType> badges = computeBadgeGames();
            badgeGames.postValue(badges);
            AppDatabase.postToMain(badgeUpdatedEvent::call);
        });
    }

    public void refreshBadgeGames() {
        NetworkExecutor.execute(() -> badgeGames.postValue(computeBadgeGames()));
    }

    private Set<GameType> computeBadgeGames() {
        Set<GameType> badges = new HashSet<>();
        for (GameType g : preferences.getEnabledGames()) {
            if (bannerRepo.getUnviewedBannersCount(g) > 0) {
                badges.add(g);
            }
        }
        return badges;
    }
    public String getSearchQuery() { return currentSearchQuery; }
    public ScheduleCategory getScheduleCategory() { return scheduleCategory; }
    public ScheduleFilter getScheduleFilter() { return scheduleFilter; }
    public RerunFilter getRerunFilter() { return rerunFilter; }

    public boolean isFilterActive() {
        DisplayMode mode = displayMode.getValue();
        if (mode == DisplayMode.RERUNS) {
            return rerunFilter != RerunFilter.ALL;
        }
        return scheduleCategory != ScheduleCategory.CHARACTERS || scheduleFilter != ScheduleFilter.ALL;
    }

    public void selectGameType(GameType gameType) {
        if (selectedGameType.getValue() != gameType) {
            selectedGameType.setValue(gameType);
            loadData(false);
        }
    }

    public void setDisplayMode(DisplayMode mode) {
        if (displayMode.getValue() != mode) {
            displayMode.setValue(mode);
        }
    }

    public void setScheduleFilters(ScheduleCategory category, ScheduleFilter filter) {
        ScheduleCategory targetCategory = category != null ? category : ScheduleCategory.CHARACTERS;
        ScheduleFilter targetFilter = filter != null ? filter : ScheduleFilter.ALL;
        if (this.scheduleCategory != targetCategory || this.scheduleFilter != targetFilter) {
            this.scheduleCategory = targetCategory;
            this.scheduleFilter = targetFilter;
            applyFilter();
        }
    }

    public void setRerunFilter(RerunFilter filter) {
        RerunFilter target = filter != null ? filter : RerunFilter.ALL;
        if (this.rerunFilter != target) {
            this.rerunFilter = target;
            applyFilter();
        }
    }

    public void resetCurrentFilters() {
        DisplayMode mode = displayMode.getValue();
        if (mode == DisplayMode.RERUNS) {
            setRerunFilter(RerunFilter.ALL);
        } else {
            setScheduleFilters(ScheduleCategory.CHARACTERS, ScheduleFilter.ALL);
        }
    }

    public void setSearchQuery(String query) {
        this.currentSearchQuery = query != null ? query.trim() : "";
        applyFilter();
    }

    private void applyFilter() {
        String query = currentSearchQuery.toLowerCase(Locale.ROOT);

        List<BannerScheduleItem> sourceBanners =
                scheduleCategory == ScheduleCategory.WEAPONS ? allWeaponBanners : allBanners;
        List<BannerScheduleItem> filteredBanners = new ArrayList<>();
        for (BannerScheduleItem item : sourceBanners) {
            if (!matchesScheduleFilter(item, scheduleFilter)) continue;
            if (!query.isEmpty() && !matchesBanner(item, query)) continue;
            filteredBanners.add(item);
        }

        List<CharacterRerunInfo> filteredReruns = new ArrayList<>();
        for (CharacterRerunInfo item : allReruns) {
            if (!matchesRerunFilter(item, rerunFilter)) continue;
            if (!query.isEmpty() && !matchesRerun(item, query)) continue;
            filteredReruns.add(item);
        }

        bannersList.setValue(filteredBanners);
        rerunList.setValue(filteredReruns);
    }

    private boolean matchesScheduleFilter(BannerScheduleItem banner, ScheduleFilter filter) {
        if (filter == ScheduleFilter.ALL) return true;
        try {
            LocalDate today = LocalDate.now();
            DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE;
            LocalDate start = LocalDate.parse(banner.getStartDate(), fmt);
            LocalDate end = LocalDate.parse(banner.getEndDate(), fmt);
            String bannerStatus = banner.getStatus();
            boolean isCurrent = "CURRENT".equalsIgnoreCase(bannerStatus) || (!today.isBefore(start) && !today.isAfter(end));
            boolean isAnnounced = !isCurrent && ("ANNOUNCED".equalsIgnoreCase(bannerStatus) || today.isBefore(start));
            boolean isPast = !isCurrent && !isAnnounced;

            if (filter == ScheduleFilter.CURRENT) return isCurrent;
            if (filter == ScheduleFilter.FUTURE) return isAnnounced;
            if (filter == ScheduleFilter.PAST) return isPast;
        } catch (Exception e) {
            String bannerStatus = banner.getStatus();
            if (filter == ScheduleFilter.CURRENT) return "CURRENT".equalsIgnoreCase(bannerStatus);
            if (filter == ScheduleFilter.FUTURE) return "ANNOUNCED".equalsIgnoreCase(bannerStatus);
            if (filter == ScheduleFilter.PAST) return "PAST".equalsIgnoreCase(bannerStatus);
        }
        return true;
    }

    private boolean matchesRerunFilter(CharacterRerunInfo rerun, RerunFilter filter) {
        if (filter == RerunFilter.ALL) return true;
        int days = rerun.getDaysSinceLastRerun();
        boolean isNever = (days == 999 || rerun.getLastVersion() == null);
        boolean isActive = !isNever && days <= 0;
        boolean isOverdue = !isNever && days > 180;

        if (filter == RerunFilter.ACTIVE) return isActive;
        if (filter == RerunFilter.OVERDUE) return isOverdue;
        if (filter == RerunFilter.NEVER) return isNever;
        return true;
    }

    private boolean matchesBanner(BannerScheduleItem item, String query) {
        if (item.getVersion().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        for (String name : item.getFeaturedFiveStarsRu()) {
            if (name.toLowerCase(Locale.ROOT).contains(query)) return true;
        }
        for (String name : item.getFeaturedFiveStarsEn()) {
            if (name.toLowerCase(Locale.ROOT).contains(query)) return true;
        }
        for (String name : item.getFeaturedFourStarsRu()) {
            if (name.toLowerCase(Locale.ROOT).contains(query)) return true;
        }
        for (String name : item.getFeaturedFourStarsEn()) {
            if (name.toLowerCase(Locale.ROOT).contains(query)) return true;
        }
        return false;
    }

    private boolean matchesRerun(CharacterRerunInfo item, String query) {
        if (item.getCharacterNameRu().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        if (item.getCharacterNameEn().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        return item.getLastVersion() != null && item.getLastVersion().toLowerCase(Locale.ROOT).contains(query);
    }

    public void loadData(boolean forceRemote) {
        isLoading.setValue(true);
        GameType game = selectedGameType.getValue();
        NetworkExecutor.execute(() -> {
            if (forceRemote) {
                bannerRepo.reload(true);
                catalogRepo.reload(true);
            }
            List<BannerScheduleItem> banners = bannerRepo.getBanners(game);
            List<BannerScheduleItem> weaponBanners = bannerRepo.getWeaponBanners(game);
            List<CatalogItem> items = catalogRepo.getItemsForGame(game);
            List<CharacterRerunInfo> reruns = bannerRepo.getCharacterRerunHistory(game, items);
            Set<GameType> badges = computeBadgeGames();

            AppDatabase.postToMain(() -> {
                allBanners = banners;
                allWeaponBanners = weaponBanners;
                allReruns = reruns;
                applyFilter();
                badgeGames.setValue(badges);
                isLoading.setValue(false);
            });
        });
    }
}
