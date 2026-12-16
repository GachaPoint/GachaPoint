package ru.menshovanton.gachapoint;

import android.app.Application;

import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.data.local.Preferences;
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
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
                appContainer.getPreferences().getIntPreference(Preferences.APP_THEME)
        );

        ru.menshovanton.gachapoint.data.network.NetworkExecutor.execute(() -> {
            ru.menshovanton.gachapoint.worker.DataSyncWorker.enqueuePeriodicWork(this);
            ru.menshovanton.gachapoint.worker.PromocodeSyncTask.checkStreamPromocodesAsync(this);
        });
    }

    public AppContainer getAppContainer() {
        return appContainer;
    }
}
