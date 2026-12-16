package ru.menshovanton.gachapoint.data.network;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ru.menshovanton.gachapoint.data.db.AppDatabase;

public final class NetworkExecutor {

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3);

    private NetworkExecutor() {}

    public static ExecutorService getExecutor() {
        return EXECUTOR;
    }

    public static void execute(Runnable task) {
        EXECUTOR.execute(task);
    }

    public static void postToMain(Runnable task) {
        AppDatabase.postToMain(task);
    }
}
