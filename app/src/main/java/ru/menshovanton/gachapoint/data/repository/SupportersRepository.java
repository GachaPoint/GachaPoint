package ru.menshovanton.gachapoint.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.data.network.DataSyncConfig;
import ru.menshovanton.gachapoint.data.network.JsonDataLoader;
import ru.menshovanton.gachapoint.data.network.NetworkExecutor;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.domain.models.SupportersData;

public class SupportersRepository {

    private static volatile SupportersRepository INSTANCE;

    private final Context context;
    private final Object loadLock = new Object();
    private volatile SupportersData cachedData;
    private volatile boolean isLoaded = false;

    public SupportersRepository(@NonNull Context context) {
        this.context = context.getApplicationContext();
        NetworkExecutor.execute(() -> reload(false));
    }

    public static SupportersRepository getInstance(@NonNull Context context) {
        Context appCtx = context.getApplicationContext();
        if (appCtx instanceof App) {
            AppContainer container = ((App) appCtx).getAppContainer();
            if (container != null && container.getSupportersRepository() != null) {
                return container.getSupportersRepository();
            }
        }
        if (INSTANCE == null) {
            synchronized (SupportersRepository.class) {
                if (INSTANCE == null) {
                    INSTANCE = new SupportersRepository(appCtx);
                }
            }
        }
        return INSTANCE;
    }

    public void reload(boolean forceRemote) {
        loadSupporters(forceRemote);
    }

    @NonNull
    public SupportersData getSupportersData() {
        SupportersData data = cachedData;
        return data != null ? data : new SupportersData();
    }

    @NonNull
    public SupportersData getOrLoadSupportersData(boolean forceRemote) {
        if (!isLoaded || forceRemote) {
            loadSupporters(forceRemote);
        }
        return getSupportersData();
    }

    private void loadSupporters(boolean forceRemote) {
        synchronized (loadLock) {
            if (!forceRemote && isLoaded) {
                return;
            }
            String json = JsonDataLoader.loadJsonData(
                    context,
                    DataSyncConfig.SUPPORTERS_REMOTE_URL,
                    DataSyncConfig.CACHE_SUPPORTERS,
                    DataSyncConfig.ASSET_SUPPORTERS,
                    forceRemote
            );

            if (!json.trim().isEmpty()) {
                try {
                    SupportersData parsed = parseJson(json);
                    if (parsed != null) {
                        cachedData = parsed;
                    }
                } catch (Exception e) {
                    AppLogger.e("SupportersRepository", "Failed to parse supporters JSON", e);
                }
            }
            isLoaded = true;
        }
    }

    @Nullable
    static SupportersData parseJson(@NonNull String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        if (root == null || !root.has("supporters")) return null;
        Gson gson = new Gson();
        return gson.fromJson(root.get("supporters"), SupportersData.class);
    }
}
