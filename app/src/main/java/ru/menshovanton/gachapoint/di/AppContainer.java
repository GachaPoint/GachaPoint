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
import ru.menshovanton.gachapoint.data.repository.SupportersRepository;
import ru.menshovanton.gachapoint.data.exchange.UigfSrgfExporter;
import ru.menshovanton.gachapoint.data.exchange.UigfSrgfParser;
import ru.menshovanton.gachapoint.data.exchange.WishMergeEngine;

public class AppContainer {

    private final Preferences preferences;
    private final DatabaseRepository databaseRepository;
    private final PiggyBankRepository piggyBankRepository;
    private final CalendarRepository calendarRepository;
    private final CatalogRepository catalogRepository;
    private final BannerScheduleRepository bannerScheduleRepository;
    private final PromocodeRepository promocodeRepository;
    private final SupportersRepository supportersRepository;
    private final UigfSrgfParser uigfSrgfParser;
    private final UigfSrgfExporter uigfSrgfExporter;
    private final WishMergeEngine wishMergeEngine;
    private final GachaLogApiClient gachaLogApiClient;

    public AppContainer(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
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
        this.catalogRepository = new CatalogRepository(appContext);
        this.bannerScheduleRepository = new BannerScheduleRepository(appContext);
        this.promocodeRepository = new PromocodeRepository(appContext, this.preferences);
        this.supportersRepository = new SupportersRepository(appContext);
        this.uigfSrgfParser = new UigfSrgfParser(appContext, this.catalogRepository);
        this.uigfSrgfExporter = new UigfSrgfExporter();
        this.wishMergeEngine = new WishMergeEngine(appContext, this.catalogRepository);
        this.gachaLogApiClient = new GachaLogApiClient(appContext);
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
        return catalogRepository;
    }

    public BannerScheduleRepository getBannerScheduleRepository() {
        return bannerScheduleRepository;
    }

    public PromocodeRepository getPromocodeRepository() {
        return promocodeRepository;
    }

    public SupportersRepository getSupportersRepository() {
        return supportersRepository;
    }

    public UigfSrgfParser getUigfSrgfParser() {
        return uigfSrgfParser;
    }

    public UigfSrgfExporter getUigfSrgfExporter() {
        return uigfSrgfExporter;
    }

    public WishMergeEngine getWishMergeEngine() {
        return wishMergeEngine;
    }

    public GachaLogApiClient getGachaLogApiClient() {
        return gachaLogApiClient;
    }

    public void reload(Runnable onComplete) {
        calendarRepository.clearCache();
        promocodeRepository.clearStatusCache();
        piggyBankRepository.resetCache();
        piggyBankRepository.loadFromDatabase(onComplete);
    }
}
