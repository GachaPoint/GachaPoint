package ru.menshovanton.gachapoint.ui.main;

import android.app.Application;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.List;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.data.network.DataSyncConfig;
import ru.menshovanton.gachapoint.data.network.JsonDataLoader;
import ru.menshovanton.gachapoint.data.network.NetworkExecutor;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository;
import ru.menshovanton.gachapoint.data.repository.PromocodeRepository;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.domain.enums.GameType;

public class MainActivityViewModel extends AndroidViewModel {

    private final Preferences preferences;
    private final PromocodeRepository promocodeRepository;
    private final BannerScheduleRepository bannerScheduleRepository;
    private final MutableLiveData<GameType> subType;
    private final MutableLiveData<List<GameType>> enabledGamesLiveData;
    private final MutableLiveData<Boolean> isDbReadyLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> menuBadgeCountLiveData = new MutableLiveData<>(0);

    private final JsonDataLoader.OnDataUpdatedListener dataUpdatedListener = cacheFileName -> {
        if (DataSyncConfig.CACHE_PROMOCODES.equals(cacheFileName)) {
            refreshMenuBadgeCount(false);
        } else if (DataSyncConfig.CACHE_BANNERS.equals(cacheFileName)) {
            refreshMenuBadgeCount(true);
        }
    };

    public MainActivityViewModel(@NonNull Application application) {
        super(application);
        AppContainer container = application instanceof App ? ((App) application).getAppContainer() : null;
        this.preferences = container != null ? container.getPreferences() : new Preferences(application);
        this.promocodeRepository = container != null ? container.getPromocodeRepository() : PromocodeRepository.getInstance(application);
        this.bannerScheduleRepository = container != null ? container.getBannerScheduleRepository() : BannerScheduleRepository.getInstance(application);
        GameType defaultGame = preferences.getDefaultGame();
        subType = new MutableLiveData<>(defaultGame);
        enabledGamesLiveData = new MutableLiveData<>(preferences.getEnabledGames());
        JsonDataLoader.addDataUpdatedListener(dataUpdatedListener);
        this.bannerScheduleRepository.addOnSnapshotUpdatedListener(bannerSnapshotListener);
        ensureDatabaseInitialized();
    }

    private final Runnable bannerSnapshotListener = () -> refreshMenuBadgeCount(false);

    @Override
    protected void onCleared() {
        JsonDataLoader.removeDataUpdatedListener(dataUpdatedListener);
        bannerScheduleRepository.removeOnSnapshotUpdatedListener(bannerSnapshotListener);
    }

    public int getAppTheme() {
        return preferences.getIntPreference(Preferences.APP_THEME);
    }

    public String getAppLanguage() {
        return preferences.getStringPreference(Preferences.APP_LANGUAGE, "sys");
    }

    public boolean isOnboardingCompleted() {
        return preferences.isOnboardingCompleted();
    }

    public LiveData<Integer> getMenuBadgeCountLiveData() {
        return menuBadgeCountLiveData;
    }

    public void refreshMenuBadgeCount(boolean reloadBannersFromCache) {
        NetworkExecutor.execute(() -> {
            if (reloadBannersFromCache) {
                bannerScheduleRepository.reload(false);
            }
            int unviewedCodes = promocodeRepository.getUnviewedPromoCodesCount();
            int unviewedBanners = bannerScheduleRepository.getUnviewedBannersCount();
            menuBadgeCountLiveData.postValue(unviewedCodes + unviewedBanners);
        });
    }

    public LiveData<GameType> getSubTypeLiveData() {
        return subType;
    }

    public GameType getSubType() {
        return subType.getValue() != null ? subType.getValue() : GameType.GENSHIN;
    }

    public void setSubType(GameType type) {
        if (type != null) {
            subType.setValue(type);
        }
    }

    public void setSubType(int code) {
        setSubType(GameType.fromCode(code));
    }

    public LiveData<List<GameType>> getEnabledGamesLiveData() {
        return enabledGamesLiveData;
    }

    public List<GameType> getEnabledGames() {
        List<GameType> val = enabledGamesLiveData.getValue();
        if (val == null || val.isEmpty()) {
            return preferences.getEnabledGames();
        }
        return val;
    }

    public void refreshEnabledGames() {
        List<GameType> enabled = preferences.getEnabledGames();
        enabledGamesLiveData.setValue(enabled);

        GameType current = subType.getValue();
        if (current == null || !enabled.contains(current)) {
            setSubType(preferences.getDefaultGame());
        }
    }

    public LiveData<Boolean> isDbReady() {
        return isDbReadyLiveData;
    }

    private void ensureDatabaseInitialized() {
        Context context = getApplication().getApplicationContext();
        AppDatabase.getExecutor().execute(() -> {
            try {
                AppDatabase.getInstance(context).getOpenHelper().getWritableDatabase();
            } catch (Throwable t) {
                AppLogger.e("MainActivityViewModel", "Error initializing database on startup", t);
            } finally {
                AppDatabase.postToMain(() -> isDbReadyLiveData.setValue(true));
            }
        });
    }
}
