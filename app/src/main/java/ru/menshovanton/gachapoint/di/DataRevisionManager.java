package ru.menshovanton.gachapoint.di;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.concurrent.atomic.AtomicLong;

import ru.menshovanton.gachapoint.App;

public final class DataRevisionManager {

    private static volatile DataRevisionManager FALLBACK_INSTANCE;

    private final AtomicLong pullsRevision = new AtomicLong(0);
    private final AtomicLong trackerRevision = new AtomicLong(0);
    private final AtomicLong piggyBankRevision = new AtomicLong(0);
    private final AtomicLong promocodesRevision = new AtomicLong(0);
    private final AtomicLong bannersRevision = new AtomicLong(0);
    private final AtomicLong gamesConfigRevision = new AtomicLong(0);

    private final MutableLiveData<Long> homeRevisionLiveData = new MutableLiveData<>(0L);
    private final MutableLiveData<Long> journalRevisionLiveData = new MutableLiveData<>(0L);
    private final MutableLiveData<Long> trackerRevisionLiveData = new MutableLiveData<>(0L);
    private final MutableLiveData<Long> piggyBankRevisionLiveData = new MutableLiveData<>(0L);
    private final MutableLiveData<Long> moreBadgesRevisionLiveData = new MutableLiveData<>(0L);
    private final MutableLiveData<Long> statisticsRevisionLiveData = new MutableLiveData<>(0L);

    public DataRevisionManager() {
    }

    public static DataRevisionManager getInstance(@Nullable Context context) {
        if (context != null) {
            Context appCtx = context.getApplicationContext();
            if (appCtx instanceof App) {
                AppContainer container = ((App) appCtx).getAppContainer();
                if (container != null) {
                    return container.getDataRevisionManager();
                }
            }
        }
        if (FALLBACK_INSTANCE == null) {
            synchronized (DataRevisionManager.class) {
                if (FALLBACK_INSTANCE == null) {
                    FALLBACK_INSTANCE = new DataRevisionManager();
                }
            }
        }
        return FALLBACK_INSTANCE;
    }

    public void markPullsDirty() {
        pullsRevision.incrementAndGet();
        safePostValue(homeRevisionLiveData, getHomeRevision());
        safePostValue(journalRevisionLiveData, getJournalRevision());
        safePostValue(statisticsRevisionLiveData, getStatisticsRevision());
    }

    public void markTrackerDirty() {
        trackerRevision.incrementAndGet();
        safePostValue(homeRevisionLiveData, getHomeRevision());
        safePostValue(trackerRevisionLiveData, getTrackerRevision());
        safePostValue(piggyBankRevisionLiveData, getPiggyBankRevision());
        safePostValue(statisticsRevisionLiveData, getStatisticsRevision());
    }

    public void markPiggyBankDirty() {
        piggyBankRevision.incrementAndGet();
        safePostValue(homeRevisionLiveData, getHomeRevision());
        safePostValue(piggyBankRevisionLiveData, getPiggyBankRevision());
        safePostValue(statisticsRevisionLiveData, getStatisticsRevision());
    }

    public void markPromocodesDirty() {
        promocodesRevision.incrementAndGet();
        safePostValue(homeRevisionLiveData, getHomeRevision());
        safePostValue(moreBadgesRevisionLiveData, getMoreBadgesRevision());
    }

    public void markBannersDirty() {
        bannersRevision.incrementAndGet();
        safePostValue(homeRevisionLiveData, getHomeRevision());
        safePostValue(moreBadgesRevisionLiveData, getMoreBadgesRevision());
    }

    public void markGamesConfigDirty() {
        gamesConfigRevision.incrementAndGet();
        notifyAllRevisions();
    }

    public void markAllDirty() {
        pullsRevision.incrementAndGet();
        trackerRevision.incrementAndGet();
        piggyBankRevision.incrementAndGet();
        promocodesRevision.incrementAndGet();
        bannersRevision.incrementAndGet();
        gamesConfigRevision.incrementAndGet();
        notifyAllRevisions();
    }

    private void notifyAllRevisions() {
        safePostValue(homeRevisionLiveData, getHomeRevision());
        safePostValue(journalRevisionLiveData, getJournalRevision());
        safePostValue(trackerRevisionLiveData, getTrackerRevision());
        safePostValue(piggyBankRevisionLiveData, getPiggyBankRevision());
        safePostValue(moreBadgesRevisionLiveData, getMoreBadgesRevision());
        safePostValue(statisticsRevisionLiveData, getStatisticsRevision());
    }

    private static void safePostValue(MutableLiveData<Long> liveData, long value) {
        try {
            liveData.postValue(value);
        } catch (RuntimeException ignored) {
        }
    }

    public long getHomeRevision() {
        return pullsRevision.get()
                + trackerRevision.get()
                + piggyBankRevision.get()
                + promocodesRevision.get()
                + bannersRevision.get()
                + gamesConfigRevision.get();
    }

    public long getJournalRevision() {
        return pullsRevision.get() + gamesConfigRevision.get();
    }

    public long getTrackerRevision() {
        return trackerRevision.get() + gamesConfigRevision.get();
    }

    public long getPiggyBankRevision() {
        return piggyBankRevision.get() + trackerRevision.get() + gamesConfigRevision.get();
    }

    public long getMoreBadgesRevision() {
        return promocodesRevision.get() + bannersRevision.get() + gamesConfigRevision.get();
    }

    public long getStatisticsRevision() {
        return pullsRevision.get()
                + trackerRevision.get()
                + piggyBankRevision.get()
                + gamesConfigRevision.get();
    }

    @NonNull
    public LiveData<Long> getHomeRevisionLiveData() {
        return homeRevisionLiveData;
    }

    @NonNull
    public LiveData<Long> getJournalRevisionLiveData() {
        return journalRevisionLiveData;
    }

    @NonNull
    public LiveData<Long> getTrackerRevisionLiveData() {
        return trackerRevisionLiveData;
    }

    @NonNull
    public LiveData<Long> getPiggyBankRevisionLiveData() {
        return piggyBankRevisionLiveData;
    }

    @NonNull
    public LiveData<Long> getMoreBadgesRevisionLiveData() {
        return moreBadgesRevisionLiveData;
    }

    @NonNull
    public LiveData<Long> getStatisticsRevisionLiveData() {
        return statisticsRevisionLiveData;
    }
}
