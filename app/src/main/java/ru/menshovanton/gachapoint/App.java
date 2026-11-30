package ru.menshovanton.gachapoint;

import android.app.Application;

import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.worker.DailyNotificationWorker;

public class App extends Application {

    private AppContainer appContainer;

    @Override
    public void onCreate() {
        super.onCreate();
        AppLogger.init(this);

        Thread.UncaughtExceptionHandler defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            AppLogger.e("FatalCrash", "Uncaught exception on thread: " + thread.getName(), throwable);
            if (defaultHandler != null) {
                defaultHandler.uncaughtException(thread, throwable);
            }
        });

        DailyNotificationWorker.createNotificationChannels(this);
        ru.menshovanton.gachapoint.worker.PromocodeSyncTask.createNotificationChannel(this);

        appContainer = new AppContainer(this);

        ru.menshovanton.gachapoint.data.local.NetworkExecutor.execute(() -> {
            ru.menshovanton.gachapoint.worker.DataSyncWorker.enqueuePeriodicWork(this);
            ru.menshovanton.gachapoint.worker.PromocodeSyncTask.checkStreamPromocodesAsync(this);
            ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository.getInstance(this);
            ru.menshovanton.gachapoint.data.repository.CatalogRepository.getInstance(this);
        });
    }

    public AppContainer getAppContainer() {
        return appContainer;
    }
}
