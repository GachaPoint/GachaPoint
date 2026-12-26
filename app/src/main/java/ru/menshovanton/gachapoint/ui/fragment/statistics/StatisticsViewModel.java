package ru.menshovanton.gachapoint.ui.fragment.statistics;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.db.entities.PullEntity;
import ru.menshovanton.gachapoint.data.db.entities.SubscriptionEntity;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.data.repository.PiggyBankRepository;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.domain.calculator.StatisticsCalculator;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.Pull;
import ru.menshovanton.gachapoint.ui.event.SingleLiveEvent;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.BannerFilter;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.EconomyStatisticsData;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.PullsStatisticsData;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.StatisticsScreenState;
import ru.menshovanton.gachapoint.ui.fragment.statistics.share.StatisticsShareSheetDialog;
import ru.menshovanton.gachapoint.ui.fragment.statistics.share.StatsReportGenerator;

public class StatisticsViewModel extends AndroidViewModel {

    private static final ExecutorService CALC_EXECUTOR = Executors.newSingleThreadExecutor();

    private final PiggyBankRepository piggyBankRepository;
    private final CatalogRepository catalogRepository;
    private final AtomicInteger loadGeneration = new AtomicInteger(0);

    private final MutableLiveData<StatisticsScreenState> screenStateLiveData = new MutableLiveData<>(
            new StatisticsScreenState(
                    StatisticsScreenState.UiState.LOADING,
                    GameType.GENSHIN,
                    BannerFilter.all(),
                    Collections.emptyList(),
                    null,
                    null
            )
    );
    private final SingleLiveEvent<Intent> shareIntentEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<Void> saveToGallerySuccessEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<String> errorEvent = new SingleLiveEvent<>();

    private volatile GameType currentGameType;
    private volatile GameType activeLoadingGame = null;
    private volatile BannerFilter selectedBannerFilter = BannerFilter.all();
    private volatile List<Pull> cachedPulls = Collections.emptyList();
    private volatile List<SubscriptionEntity> cachedSubs = Collections.emptyList();
    private volatile int cachedDailiesCount = 0;
    private volatile EconomyStatisticsData cachedEconomyData = null;
    private volatile boolean hasLoadedOnce = false;
    private final Runnable catalogSnapshotListener;

    public StatisticsViewModel(@NonNull Application application) {
        super(application);
        AppContainer container = ((App) application).getAppContainer();
        this.piggyBankRepository = container.getPiggyBankRepository();
        this.catalogRepository = container.getCatalogRepository();
        this.currentGameType = container.getPreferences().getDefaultGame();
        this.catalogSnapshotListener = () -> {
            if (hasLoadedOnce && currentGameType != null) {
                loadStatistics(currentGameType);
            }
        };
        this.catalogRepository.addOnSnapshotUpdatedListener(catalogSnapshotListener);
    }

    @Override
    protected void onCleared() {
        catalogRepository.removeOnSnapshotUpdatedListener(catalogSnapshotListener);
    }

    public LiveData<StatisticsScreenState> getScreenStateLiveData() { return screenStateLiveData; }
    public GameType getCurrentGameType() { return currentGameType; }
    public BannerFilter getSelectedBannerFilter() { return selectedBannerFilter; }
    public SingleLiveEvent<Intent> getShareIntentEvent() { return shareIntentEvent; }
    public SingleLiveEvent<Void> getSaveToGallerySuccessEvent() { return saveToGallerySuccessEvent; }
    public SingleLiveEvent<String> getErrorEvent() { return errorEvent; }

    public void initAndLoad(GameType initialGame) {
        GameType targetGame = initialGame != null ? initialGame : GameType.GENSHIN;
        if (currentGameType == targetGame && (hasLoadedOnce || activeLoadingGame == targetGame)) {
            return;
        }
        currentGameType = targetGame;
        selectedBannerFilter = BannerFilter.all();
        loadStatistics(targetGame);
    }

    public void setGameType(GameType gameType) {
        if (gameType != null && (gameType != currentGameType || (!hasLoadedOnce && activeLoadingGame != gameType))) {
            currentGameType = gameType;
            selectedBannerFilter = BannerFilter.all();
            loadStatistics(gameType);
        }
    }

    public void setBannerFilter(BannerFilter filter) {
        BannerFilter safeFilter = filter != null ? filter : BannerFilter.all();
        if (!safeFilter.equals(selectedBannerFilter)) {
            selectedBannerFilter = safeFilter;
            GameType targetGame = currentGameType;
            int gen = loadGeneration.get();
            List<Pull> pullsSnapshot = cachedPulls;
            EconomyStatisticsData economySnapshot = cachedEconomyData;
            StatisticsScreenState currentSnapshot = screenStateLiveData.getValue();
            StatisticsScreenState.UiState currentUiState = currentSnapshot != null
                    ? currentSnapshot.getUiState()
                    : StatisticsScreenState.UiState.CONTENT;

            CALC_EXECUTOR.execute(() -> {
                if (gen != loadGeneration.get()) return;
                PullsStatisticsData pullsData = StatisticsCalculator.calculatePullsStatistics(
                        targetGame,
                        pullsSnapshot,
                        safeFilter,
                        catalogRepository::findItemByName
                );
                if (gen != loadGeneration.get()) return;
                screenStateLiveData.postValue(new StatisticsScreenState(
                        currentUiState,
                        targetGame,
                        safeFilter,
                        pullsData.getAvailableFilters(),
                        pullsData,
                        economySnapshot
                ));
            });
        }
    }

    public void loadStatistics(GameType gameType) {
        GameType targetGame = gameType != null ? gameType : GameType.GENSHIN;
        int gen = loadGeneration.incrementAndGet();
        activeLoadingGame = targetGame;
        screenStateLiveData.setValue(new StatisticsScreenState(
                StatisticsScreenState.UiState.LOADING,
                targetGame,
                selectedBannerFilter,
                Collections.emptyList(),
                null,
                null
        ));

        AppDatabase.getExecutor().execute(() -> {
            if (gen != loadGeneration.get()) return;

            AppDatabase db = AppDatabase.getInstance(getApplication());
            int code = targetGame.getCode();
            List<PullEntity> entities = db.pullDao().getAllPullsForGame(code);
            List<Pull> pulls = new ArrayList<>(entities != null ? entities.size() : 0);
            if (entities != null) {
                for (PullEntity entity : entities) {
                    pulls.add(entity.toWishModel());
                }
            }
            List<SubscriptionEntity> subs = db.subscriptionDao().getAllSubscriptionsForGame(code);
            int dailiesCount = db.calendarDao().getCompletedDailiesCount(code);

            if (gen != loadGeneration.get()) return;

            cachedPulls = Collections.unmodifiableList(pulls);
            cachedSubs = subs != null ? Collections.unmodifiableList(subs) : Collections.emptyList();
            cachedDailiesCount = dailiesCount;

            BannerFilter safeFilter = selectedBannerFilter != null ? selectedBannerFilter : BannerFilter.all();

            CALC_EXECUTOR.execute(() -> {
                if (gen != loadGeneration.get()) return;

                PullsStatisticsData pullsData = StatisticsCalculator.calculatePullsStatistics(
                        targetGame,
                        cachedPulls,
                        safeFilter,
                        catalogRepository::findItemByName
                );

                long overallCurrencySpent = (long) cachedPulls.size() * targetGame.getPullCost();
                int target = piggyBankRepository.getTarget(targetGame);
                int totalProgress = piggyBankRepository.getTotalProgress(targetGame);
                int manualProgress = piggyBankRepository.getManualProgress(targetGame) + piggyBankRepository.getExtraPullsFromGems(targetGame);
                int subsProgress = piggyBankRepository.getSubsProgress(targetGame);
                int dailiesProgress = piggyBankRepository.getDailiesProgress(targetGame);

                EconomyStatisticsData economyData = StatisticsCalculator.calculateEconomyStatistics(
                        targetGame,
                        cachedSubs,
                        cachedDailiesCount,
                        target,
                        totalProgress,
                        manualProgress,
                        subsProgress,
                        dailiesProgress,
                        overallCurrencySpent
                );

                if (gen != loadGeneration.get()) return;

                cachedEconomyData = economyData;
                hasLoadedOnce = true;
                activeLoadingGame = null;

                StatisticsScreenState.UiState nextState = (cachedPulls.isEmpty() && cachedSubs.isEmpty() && totalProgress == 0)
                        ? StatisticsScreenState.UiState.EMPTY
                        : StatisticsScreenState.UiState.CONTENT;

                screenStateLiveData.postValue(new StatisticsScreenState(
                        nextState,
                        targetGame,
                        safeFilter,
                        pullsData.getAvailableFilters(),
                        pullsData,
                        economyData
                ));
            });
        });
    }

    public void calculatePullsForShare(BannerFilter filter, StatisticsShareSheetDialog.PullsDataCallback callback) {
        BannerFilter safeFilter = filter != null ? filter : BannerFilter.all();
        StatisticsScreenState currentState = screenStateLiveData.getValue();
        if (currentState != null
                && currentState.getPullsData() != null
                && safeFilter.equals(currentState.getSelectedBannerFilter())) {
            if (callback != null) callback.onDataReady(currentState.getPullsData());
            return;
        }
        GameType targetGame = currentGameType;
        List<Pull> pullsSnapshot = cachedPulls;
        CALC_EXECUTOR.execute(() -> {
            PullsStatisticsData pullsData = StatisticsCalculator.calculatePullsStatistics(
                    targetGame,
                    pullsSnapshot,
                    safeFilter,
                    catalogRepository::findItemByName
            );
            AppDatabase.postToMain(() -> {
                if (callback != null) callback.onDataReady(pullsData);
            });
        });
    }

    public void shareBitmap(Context context, Bitmap bitmap, GameType gameType) {
        StatsReportGenerator.shareBitmap(context, bitmap, gameType, new StatsReportGenerator.ShareCallback() {
            @Override
            public void onSuccess(Intent shareIntent) {
                shareIntentEvent.setValue(shareIntent);
            }

            @Override
            public void onError(Exception e) {
                errorEvent.setValue(e != null ? e.getMessage() : getApplication().getString(R.string.error_generating_report));
            }
        });
    }

    public void saveBitmapToGallery(Context context, Bitmap bitmap, GameType gameType) {
        StatsReportGenerator.saveBitmapToGallery(context, bitmap, gameType, new StatsReportGenerator.SaveGalleryCallback() {
            @Override
            public void onSuccess() {
                saveToGallerySuccessEvent.call();
            }

            @Override
            public void onError(Exception e) {
                errorEvent.setValue(e != null ? e.getMessage() : getApplication().getString(R.string.error_saving_report_to_gallery));
            }
        });
    }
}
