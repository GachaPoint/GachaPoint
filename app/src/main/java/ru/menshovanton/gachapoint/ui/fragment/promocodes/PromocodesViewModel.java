package ru.menshovanton.gachapoint.ui.fragment.promocodes;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.network.DataSyncConfig;
import ru.menshovanton.gachapoint.data.network.JsonDataLoader;
import ru.menshovanton.gachapoint.data.network.NetworkExecutor;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.data.repository.PromocodeRepository;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.PromoCode;
import ru.menshovanton.gachapoint.ui.event.SingleLiveEvent;

public class PromocodesViewModel extends AndroidViewModel {

    public enum FilterMode {
        ACTIVE,
        WITH_GEMS,
        NO_GEMS,
        STREAM,
        PERMANENT,
        EXPIRED,
        ALL,
        REDEEMED
    }

    public static class FilterCounts {
        public final int allCount;
        public final int activeCount;
        public final int withGemsCount;
        public final int noGemsCount;
        public final int streamCount;
        public final int permanentCount;
        public final int expiredCount;
        public final int redeemedCount;

        public FilterCounts(int allCount, int activeCount, int withGemsCount, int noGemsCount, int streamCount, int permanentCount, int expiredCount, int redeemedCount) {
            this.allCount = allCount;
            this.activeCount = activeCount;
            this.withGemsCount = withGemsCount;
            this.noGemsCount = noGemsCount;
            this.streamCount = streamCount;
            this.permanentCount = permanentCount;
            this.expiredCount = expiredCount;
            this.redeemedCount = redeemedCount;
        }
    }

    private final PromocodeRepository repository;
    private final Preferences preferences;
    private final MutableLiveData<GameType> selectedGameType = new MutableLiveData<>(GameType.GENSHIN);
    private final MutableLiveData<FilterMode> filterMode = new MutableLiveData<>(FilterMode.ACTIVE);
    private final MutableLiveData<List<PromoCode>> displayedCodes = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<FilterCounts> filterCounts = new MutableLiveData<>(new FilterCounts(0, 0, 0, 0, 0, 0, 0, 0));
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<Set<GameType>> badgeGames = new MutableLiveData<>(Collections.emptySet());
    private final MutableLiveData<Boolean> isOfflineNotice = new MutableLiveData<>(false);
    private final SingleLiveEvent<Void> badgeUpdatedEvent = new SingleLiveEvent<>();

    private List<PromoCode> rawCodes = new ArrayList<>();

    private final JsonDataLoader.OnDataUpdatedListener dataUpdatedListener = cacheFileName -> {
        if (DataSyncConfig.CACHE_PROMOCODES.equals(cacheFileName)) {
            loadPromocodes(false);
        }
    };

    private final JsonDataLoader.OnDataSyncResultListener syncResultListener = (cacheFileName, status) -> {
        if (!DataSyncConfig.CACHE_PROMOCODES.equals(cacheFileName)) {
            return;
        }
        isLoading.postValue(false);
        isOfflineNotice.postValue(status == JsonDataLoader.SyncStatus.OFFLINE
                || status == JsonDataLoader.SyncStatus.ERROR);
    };

    public PromocodesViewModel(@NonNull Application application) {
        super(application);
        AppContainer container = application instanceof App ? ((App) application).getAppContainer() : null;
        this.repository = container != null ? container.getPromocodeRepository() : PromocodeRepository.getInstance(application);
        this.preferences = container != null ? container.getPreferences() : new Preferences(application);
        this.selectedGameType.setValue(this.preferences.getDefaultGame());
        JsonDataLoader.addDataUpdatedListener(dataUpdatedListener);
        JsonDataLoader.addSyncResultListener(syncResultListener);
        refreshNetworkStatus();
        loadPromocodes(false);
        refreshBadgeGames();
    }

    @Override
    protected void onCleared() {
        JsonDataLoader.removeDataUpdatedListener(dataUpdatedListener);
        JsonDataLoader.removeSyncResultListener(syncResultListener);
    }

    public LiveData<GameType> getSelectedGameType() { return selectedGameType; }
    public LiveData<FilterMode> getFilterMode() { return filterMode; }
    public LiveData<List<PromoCode>> getDisplayedCodes() { return displayedCodes; }
    public LiveData<FilterCounts> getFilterCounts() { return filterCounts; }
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

    public void markPromocodesAsViewed(@NonNull GameType gameType) {
        repository.markPromocodesAsViewed(gameType, () -> {
            refreshBadgeGames();
            badgeUpdatedEvent.call();
        });
    }

    public void refreshBadgeGames() {
        List<GameType> enabled = preferences.getEnabledGames();
        NetworkExecutor.execute(() -> {
            Set<GameType> badges = new HashSet<>();
            for (GameType g : enabled) {
                if (repository.getUnviewedPromoCodesCount(g) > 0) {
                    badges.add(g);
                }
            }
            badgeGames.postValue(badges);
        });
    }

    public void selectGameType(GameType gameType) {
        if (selectedGameType.getValue() != gameType) {
            selectedGameType.setValue(gameType);
            loadPromocodes(false);
        }
    }

    public void setFilterMode(FilterMode mode) {
        if (filterMode.getValue() != mode) {
            filterMode.setValue(mode);
            applyFilter();
        }
    }

    public void loadPromocodes(boolean forceRemote) {
        isLoading.setValue(true);
        GameType game = selectedGameType.getValue();
        NetworkExecutor.execute(() -> {
            List<PromoCode> list = repository.getPromoCodes(game, forceRemote);
            AppDatabase.postToMain(() -> {
                rawCodes = list != null ? list : Collections.emptyList();
                applyFilter();
                isLoading.setValue(false);
            });
        });
    }

    public void setRedeemed(PromoCode promoCode, boolean isRedeemed) {
        promoCode.setRedeemed(isRedeemed);
        repository.setRedeemed(promoCode.getId(), isRedeemed);
        applyFilter();
    }

    public void setExpiredByUser(PromoCode promoCode, boolean isExpiredByUser) {
        promoCode.setExpiredByUser(isExpiredByUser);
        repository.setExpiredByUser(promoCode.getId(), isExpiredByUser);
        applyFilter();
    }

    @Nullable
    public PromoCode findPromoCodeById(@Nullable String id) {
        if (id == null) return null;
        for (PromoCode code : rawCodes) {
            if (id.equals(code.getId())) {
                return code;
            }
        }
        return null;
    }

    private void applyFilter() {
        FilterMode mode = filterMode.getValue();
        if (mode == null) mode = FilterMode.ACTIVE;

        int allCount = rawCodes.size();
        int activeCount = 0;
        int withGemsCount = 0;
        int noGemsCount = 0;
        int streamCount = 0;
        int permanentCount = 0;
        int expiredCount = 0;
        int redeemedCount = 0;

        for (PromoCode code : rawCodes) {
            boolean isExp = code.isExpired();
            boolean isRed = code.isRedeemed();
            boolean isStr = code.isStream() || "STREAM".equalsIgnoreCase(code.getStatus());
            boolean isPerm = code.isPermanent();
            boolean hasGems = code.hasGems();

            if (!isExp && !isRed) {
                activeCount++;
                if (hasGems) {
                    withGemsCount++;
                } else {
                    noGemsCount++;
                }
            }
            if (isStr && !isExp && !isRed) {
                streamCount++;
            }
            if (isPerm && !isExp && !isRed) {
                permanentCount++;
            }
            if (isExp) {
                expiredCount++;
            }
            if (isRed) {
                redeemedCount++;
            }
        }
        filterCounts.setValue(new FilterCounts(allCount, activeCount, withGemsCount, noGemsCount, streamCount, permanentCount, expiredCount, redeemedCount));

        List<PromoCode> filtered = new ArrayList<>();
        for (PromoCode code : rawCodes) {
            boolean isExp = code.isExpired();
            boolean isRed = code.isRedeemed();
            boolean isStr = code.isStream() || "STREAM".equalsIgnoreCase(code.getStatus());
            boolean isPerm = code.isPermanent();

            if (mode == FilterMode.ACTIVE) {
                if (isExp || isRed) continue;
            } else if (mode == FilterMode.WITH_GEMS) {
                if (isExp || isRed || !code.hasGems()) continue;
            } else if (mode == FilterMode.NO_GEMS) {
                if (isExp || isRed || code.hasGems()) continue;
            } else if (mode == FilterMode.STREAM) {
                if (!isStr || isExp || isRed) continue;
            } else if (mode == FilterMode.PERMANENT) {
                if (!isPerm || isExp || isRed) continue;
            } else if (mode == FilterMode.EXPIRED) {
                if (!isExp) continue;
            } else if (mode == FilterMode.REDEEMED) {
                if (!isRed) continue;
            }
            filtered.add(code);
        }

        filtered.sort(this::compareCodes);

        displayedCodes.setValue(filtered);
    }

    private int compareCodes(PromoCode c1, PromoCode c2) {
        int p1 = getCodePriority(c1);
        int p2 = getCodePriority(c2);
        if (p1 != p2) {
            return Integer.compare(p1, p2);
        }

        if (c1.isStream() && c2.isStream()) {
            long rem1 = c1.getRemainingHours();
            long rem2 = c2.getRemainingHours();
            if (rem1 > 0 && rem2 > 0 && rem1 != rem2) {
                return Long.compare(rem1, rem2);
            }
        }

        if (c1.isExpired() && c2.isExpired()) {
            String e1 = c1.getExpiresAt() != null ? c1.getExpiresAt() : (c1.getCreatedAt() != null ? c1.getCreatedAt() : "");
            String e2 = c2.getExpiresAt() != null ? c2.getExpiresAt() : (c2.getCreatedAt() != null ? c2.getCreatedAt() : "");
            return e2.compareTo(e1);
        }

        if (c1.isNew() != c2.isNew()) {
            return c1.isNew() ? -1 : 1;
        }

        String d1 = c1.getCreatedAt() != null ? c1.getCreatedAt() : "";
        String d2 = c2.getCreatedAt() != null ? c2.getCreatedAt() : "";
        int dateCmp = d2.compareTo(d1);
        if (dateCmp != 0) {
            return dateCmp;
        }

        return c1.getCode().compareTo(c2.getCode());
    }

    private int getCodePriority(PromoCode code) {
        if (code.isExpired()) {
            return 4;
        }
        if (code.isRedeemed()) {
            return 3;
        }
        if (code.isStream() || "STREAM".equalsIgnoreCase(code.getStatus())) {
            return 0;
        }
        if (code.isPermanent()) {
            return 2;
        }
        return 1;
    }
}
