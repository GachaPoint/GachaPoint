package ru.menshovanton.gachapoint.di;

import android.content.Context;

import androidx.annotation.NonNull;

import ru.menshovanton.gachapoint.data.calendar.Calendar;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.data.network.GachaLogApiClient;
import ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository;
import ru.menshovanton.gachapoint.data.repository.CalendarRepository;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.data.repository.DatabaseRepository;
import ru.menshovanton.gachapoint.data.repository.PiggyBankRepository;
import ru.menshovanton.gachapoint.data.repository.PromocodeRepository;
import ru.menshovanton.gachapoint.data.exchange.UigfSrgfExporter;
import ru.menshovanton.gachapoint.data.exchange.UigfSrgfParser;
import ru.menshovanton.gachapoint.data.exchange.WishMergeEngine;

public class AppContainer {

    private final Context appContext;
    private final DataRevisionManager dataRevisionManager;
    private final Preferences preferences;
    private final DatabaseRepository databaseRepository;
    private final PiggyBankRepository piggyBankRepository;
    private final CalendarRepository calendarRepository;
    private volatile CatalogRepository catalogRepository;
    private volatile BannerScheduleRepository bannerScheduleRepository;
    private volatile PromocodeRepository promocodeRepository;
    private volatile UigfSrgfParser uigfSrgfParser;
    private final UigfSrgfExporter uigfSrgfExporter;
    private volatile WishMergeEngine wishMergeEngine;
    private volatile GachaLogApiClient gachaLogApiClient;

    public AppContainer(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.dataRevisionManager = new DataRevisionManager();
        this.preferences = new Preferences(appContext);
        this.databaseRepository = new DatabaseRepository(appContext);
        this.piggyBankRepository = new PiggyBankRepository(appContext, this.databaseRepository, this.preferences);
        Calendar calendar = new Calendar(this.databaseRepository);
        this.calendarRepository = new CalendarRepository(
                calendar,
                this.piggyBankRepository,
                this.databaseRepository,
                this.preferences
        );
        this.uigfSrgfExporter = new UigfSrgfExporter();
    }

    public DataRevisionManager getDataRevisionManager() {
        return dataRevisionManager;
    }

    public void warmUpUiRepositories() {
        getCatalogRepository();
        getBannerScheduleRepository();
        getPromocodeRepository();
    }

    public Preferences getPreferences() {
        return preferences;
    }

    public DatabaseRepository getDatabaseRepository() {
        return databaseRepository;
    }

    public PiggyBankRepository getPiggyBankRepository() {
        return piggyBankRepository;
    }

    public CalendarRepository getCalendarRepository() {
        return calendarRepository;
    }

    public CatalogRepository getCatalogRepository() {
        if (catalogRepository == null) {
            synchronized (this) {
                if (catalogRepository == null) {
                    catalogRepository = new CatalogRepository(appContext);
                }
            }
        }
        return catalogRepository;
    }

    public BannerScheduleRepository getBannerScheduleRepository() {
        if (bannerScheduleRepository == null) {
            synchronized (this) {
                if (bannerScheduleRepository == null) {
                    bannerScheduleRepository = new BannerScheduleRepository(appContext);
                }
            }
        }
        return bannerScheduleRepository;
    }

    public PromocodeRepository getPromocodeRepository() {
        if (promocodeRepository == null) {
            synchronized (this) {
                if (promocodeRepository == null) {
                    promocodeRepository = new PromocodeRepository(appContext, preferences);
                }
            }
        }
        return promocodeRepository;
    }

    public UigfSrgfParser getUigfSrgfParser() {
        if (uigfSrgfParser == null) {
            synchronized (this) {
                if (uigfSrgfParser == null) {
                    uigfSrgfParser = new UigfSrgfParser(appContext, getCatalogRepository());
                }
            }
        }
        return uigfSrgfParser;
    }

    public UigfSrgfExporter getUigfSrgfExporter() {
        return uigfSrgfExporter;
    }

    public WishMergeEngine getWishMergeEngine() {
        if (wishMergeEngine == null) {
            synchronized (this) {
                if (wishMergeEngine == null) {
                    wishMergeEngine = new WishMergeEngine(appContext, getCatalogRepository());
                }
            }
        }
        return wishMergeEngine;
    }

    public GachaLogApiClient getGachaLogApiClient() {
        if (gachaLogApiClient == null) {
            synchronized (this) {
                if (gachaLogApiClient == null) {
                    gachaLogApiClient = new GachaLogApiClient(appContext);
                }
            }
        }
        return gachaLogApiClient;
    }

    public void reload(Runnable onComplete) {
        dataRevisionManager.markAllDirty();
        calendarRepository.clearCache();
        if (promocodeRepository != null) {
            promocodeRepository.clearStatusCache();
        }
        piggyBankRepository.resetCache();
        piggyBankRepository.loadFromDatabase(onComplete);
    }
}
