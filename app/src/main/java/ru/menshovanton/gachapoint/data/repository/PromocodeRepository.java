package ru.menshovanton.gachapoint.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.db.dao.PromocodeDao;
import ru.menshovanton.gachapoint.data.db.entities.PromocodeStatusEntity;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.data.network.DataSyncConfig;
import ru.menshovanton.gachapoint.data.network.JsonDataLoader;
import ru.menshovanton.gachapoint.data.network.NetworkExecutor;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.di.DataRevisionManager;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.PromoCode;

public class PromocodeRepository {

    private static volatile PromocodeRepository INSTANCE;
    private static final Gson GSON = new Gson();

    private final Context context;
    private final Preferences preferences;
    private final Object statusLock = new Object();
    private final Object loadLock = new Object();
    private final Map<String, PromocodeStatusEntity> statusCache = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile boolean isStatusesLoaded = false;
    private volatile List<PromoCode> cachedAllCodes;

    public PromocodeRepository(Context context) {
        this(context, new Preferences(context.getApplicationContext()));
    }

    public PromocodeRepository(Context context, Preferences preferences) {
        this.context = context.getApplicationContext();
        this.preferences = preferences;
        JsonDataLoader.addDataUpdatedListener(cacheFileName -> {
            if (DataSyncConfig.CACHE_PROMOCODES.equals(cacheFileName)) {
                synchronized (loadLock) {
                    cachedAllCodes = null;
                }
                DataRevisionManager.getInstance(this.context).markPromocodesDirty();
            }
        });
    }

    public static PromocodeRepository getInstance(Context context) {
        Context appCtx = context.getApplicationContext();
        if (appCtx instanceof App) {
            AppContainer container = ((App) appCtx).getAppContainer();
            if (container != null && container.getPromocodeRepository() != null) {
                return container.getPromocodeRepository();
            }
        }
        if (INSTANCE == null) {
            synchronized (PromocodeRepository.class) {
                if (INSTANCE == null) {
                    INSTANCE = new PromocodeRepository(appCtx);
                }
            }
        }
        return INSTANCE;
    }

    private PromocodeDao getPromocodeDao() {
        return AppDatabase.getInstance(context).promocodeDao();
    }

    public void clearStatusCache() {
        synchronized (statusLock) {
            statusCache.clear();
            isStatusesLoaded = false;
        }
    }

    private Map<String, PromocodeStatusEntity> getStatusMap(boolean forceRefresh) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            return statusCache;
        }
        if (!isStatusesLoaded || forceRefresh) {
            synchronized (statusLock) {
                if (!isStatusesLoaded || forceRefresh) {
                    try {
                        List<PromocodeStatusEntity> statuses = getPromocodeDao().getAllStatusesSync();
                        statusCache.clear();
                        if (statuses != null) {
                            for (PromocodeStatusEntity s : statuses) {
                                statusCache.put(s.codeId, s);
                            }
                        }
                        isStatusesLoaded = true;
                    } catch (Exception e) {
                        AppLogger.e("PromocodeRepository", "Error syncing promocode statuses from DB", e);
                    }
                }
            }
        }
        return statusCache;
    }

    private List<PromoCode> getAllCodesCached(boolean forceRefresh) {
        if (!forceRefresh) {
            List<PromoCode> existing = cachedAllCodes;
            if (existing != null) {
                return existing;
            }
        }
        synchronized (loadLock) {
            if (!forceRefresh) {
                List<PromoCode> existing = cachedAllCodes;
                if (existing != null) {
                    return existing;
                }
            }
            String json = JsonDataLoader.loadJsonData(
                    context,
                    DataSyncConfig.PROMOCODES_REMOTE_URL,
                    DataSyncConfig.CACHE_PROMOCODES,
                    DataSyncConfig.ASSET_PROMOCODES,
                    forceRefresh
            );
            List<PromoCode> parsed = parsePromoCodes(json, -1);
            cachedAllCodes = parsed;
            return parsed;
        }
    }

    public List<PromoCode> getPromoCodes(GameType gameType, boolean forceRefresh) {
        List<PromoCode> allCodes = getAllCodesCached(forceRefresh);
        int targetId = gameType != null ? gameType.getId() : -1;
        List<PromoCode> result = new ArrayList<>(allCodes.size());

        try {
            Map<String, PromocodeStatusEntity> statusMap = getStatusMap(forceRefresh);

            for (PromoCode code : allCodes) {
                if (targetId != -1 && code.getGameType() != targetId) {
                    continue;
                }
                PromocodeStatusEntity st = statusMap.get(code.getId());
                boolean isRedeemed = st != null && st.isRedeemed;
                boolean isExpiredByUser = st != null && st.isExpiredByUser;
                result.add(code.copyWithStatus(isRedeemed, isExpiredByUser));
            }
        } catch (Exception e) {
            AppLogger.e("PromocodeRepository", "Error syncing promocode statuses from DB", e);
        }

        return result;
    }

    public void setRedeemed(@NonNull String codeId, boolean isRedeemed) {
        long now = System.currentTimeMillis();
        PromocodeStatusEntity cached = statusCache.get(codeId);
        if (cached != null) {
            cached.isRedeemed = isRedeemed;
            cached.redeemedAt = now;
        } else {
            statusCache.put(codeId, new PromocodeStatusEntity(codeId, isRedeemed, now, false));
        }

        AppDatabase.getExecutor().execute(() -> {
            try {
                PromocodeStatusEntity entity = getPromocodeDao().getStatusSync(codeId);
                if (entity == null) {
                    entity = new PromocodeStatusEntity(codeId, isRedeemed, now, false);
                    getPromocodeDao().insertOrUpdate(entity);
                } else {
                    getPromocodeDao().updateRedeemed(codeId, isRedeemed, now);
                }
                DataRevisionManager.getInstance(context).markPromocodesDirty();
            } catch (Exception e) {
                AppLogger.e("PromocodeRepository", "Error saving redeemed status for " + codeId, e);
            }
        });
    }

    public void setExpiredByUser(@NonNull String codeId, boolean isExpiredByUser) {
        PromocodeStatusEntity cached = statusCache.get(codeId);
        if (cached != null) {
            cached.isExpiredByUser = isExpiredByUser;
        } else {
            statusCache.put(codeId, new PromocodeStatusEntity(codeId, false, 0, false, isExpiredByUser));
        }
        AppDatabase.getExecutor().execute(() -> {
            try {
                PromocodeStatusEntity entity = getPromocodeDao().getStatusSync(codeId);
                if (entity == null) {
                    entity = new PromocodeStatusEntity(codeId, false, 0, false, isExpiredByUser);
                    getPromocodeDao().insertOrUpdate(entity);
                } else {
                    getPromocodeDao().updateExpiredByUser(codeId, isExpiredByUser);
                }
                DataRevisionManager.getInstance(context).markPromocodesDirty();
            } catch (Exception e) {
                AppLogger.e("PromocodeRepository", "Error saving expired_by_user status for " + codeId, e);
            }
        });
    }

    public List<PromoCode> getUnnotifiedStreamCodes() {
        return getUnnotifiedStreamCodes(false);
    }

    public List<PromoCode> getUnnotifiedStreamCodes(boolean forceRefresh) {
        String json = JsonDataLoader.loadJsonData(
                context,
                DataSyncConfig.PROMOCODES_REMOTE_URL,
                DataSyncConfig.CACHE_PROMOCODES,
                DataSyncConfig.ASSET_PROMOCODES,
                forceRefresh
        );

        List<PromoCode> allCodes = parsePromoCodes(json, -1);
        List<PromoCode> streamCodes = new ArrayList<>();

        try {
            Map<String, PromocodeStatusEntity> statusMap = getStatusMap(false);

            for (PromoCode code : allCodes) {
                if (code.isStream() && code.isActive()) {
                    PromocodeStatusEntity st = statusMap.get(code.getId());
                    boolean redeemed = st != null && st.isRedeemed;
                    boolean notified = st != null && st.isNotified;
                    boolean expiredByUser = st != null && st.isExpiredByUser;
                    if (!redeemed && !notified && !expiredByUser) {
                        streamCodes.add(code);
                    }
                }
            }
        } catch (Exception e) {
            AppLogger.e("PromocodeRepository", "Error checking stream codes", e);
        }

        return streamCodes;
    }

    public void markAsNotified(@NonNull String codeId) {
        PromocodeStatusEntity cached = statusCache.get(codeId);
        if (cached != null) {
            cached.isNotified = true;
        } else {
            statusCache.put(codeId, new PromocodeStatusEntity(codeId, false, 0, true));
        }

        AppDatabase.getExecutor().execute(() -> {
            try {
                PromocodeStatusEntity entity = getPromocodeDao().getStatusSync(codeId);
                if (entity == null) {
                    entity = new PromocodeStatusEntity(codeId, false, 0, true);
                    getPromocodeDao().insertOrUpdate(entity);
                } else {
                    getPromocodeDao().markAsNotified(codeId);
                }
                DataRevisionManager.getInstance(context).markPromocodesDirty();
            } catch (Exception e) {
                AppLogger.e("PromocodeRepository", "Error marking code as notified", e);
            }
        });
    }

    public int getUnviewedPromoCodesCount() {
        return getUnviewedPromoCodesCount(null);
    }

    public int getUnviewedPromoCodesCount(@Nullable GameType gameType) {
        Set<String> viewed = preferences.getViewedPromocodes();

        List<PromoCode> allCodes = getAllCodesCached(false);
        Set<Integer> enabledGameCodes = null;
        if (gameType == null) {
            enabledGameCodes = new HashSet<>();
            for (GameType g : preferences.getEnabledGames()) {
                enabledGameCodes.add(g.getCode());
            }
        }
        int unviewedCount = 0;

        try {
            Map<String, PromocodeStatusEntity> statusMap = getStatusMap(false);

            for (PromoCode code : allCodes) {
                if (gameType != null && code.getGameType() != gameType.getCode()) {
                    continue;
                }
                if (enabledGameCodes != null && !enabledGameCodes.contains(code.getGameType())) {
                    continue;
                }
                if (code.isActive() && !code.isPermanent()) {
                    PromocodeStatusEntity st = statusMap.get(code.getId());
                    boolean isRedeemed = st != null && st.isRedeemed;
                    boolean isExpiredByUser = st != null && st.isExpiredByUser;
                    if (!isRedeemed && !isExpiredByUser && !viewed.contains(code.getId()) && !viewed.contains(code.getCode())) {
                        unviewedCount++;
                    }
                }
            }
        } catch (Exception e) {
            AppLogger.e("PromocodeRepository", "Error calculating unviewed promocodes count", e);
        }

        return unviewedCount;
    }

    public void markPromocodesAsViewed(@NonNull GameType gameType) {
        markPromocodesAsViewed(gameType, null);
    }

    public void markPromocodesAsViewed(@NonNull GameType gameType, @Nullable Runnable onComplete) {
        AppDatabase.getExecutor().execute(() -> {
            try {
                String json = JsonDataLoader.loadJsonData(
                        context,
                        DataSyncConfig.PROMOCODES_REMOTE_URL,
                        DataSyncConfig.CACHE_PROMOCODES,
                        DataSyncConfig.ASSET_PROMOCODES,
                        false
                );
                List<PromoCode> allCodes = parsePromoCodes(json, gameType.getCode());
                Set<String> ids = new HashSet<>();
                for (PromoCode code : allCodes) {
                    if (code.getGameType() == gameType.getCode()) {
                        ids.add(code.getId());
                        ids.add(code.getCode());
                    }
                }
                preferences.markPromocodesAsViewed(ids);
                DataRevisionManager.getInstance(context).markPromocodesDirty();
            } catch (Exception e) {
                AppLogger.e("PromocodeRepository", "Error marking game promocodes as viewed", e);
            } finally {
                if (onComplete != null) {
                    AppDatabase.postToMain(onComplete);
                }
            }
        });
    }

    @NonNull
    private List<PromoCode> parsePromoCodes(String json, int targetGameType) {
        try {
            return parseJson(json, targetGameType);
        } catch (Exception e) {
            AppLogger.e("PromocodeRepository", "Failed to parse promocodes JSON", e);
            return Collections.emptyList();
        }
    }

    @NonNull
    static List<PromoCode> parseJson(@Nullable String json, int targetGameType) {
        if (json == null || json.trim().isEmpty()) {
            return Collections.emptyList();
        }

        List<PromoCode> list = new ArrayList<>();
        JsonObject root = GSON.fromJson(json, JsonObject.class);
        if (root != null && root.has("codes")) {
            JsonArray array = root.getAsJsonArray("codes");
            for (JsonElement elem : array) {
                if (!elem.isJsonObject()) continue;
                JsonObject obj = elem.getAsJsonObject();

                int gameType = obj.has("game_type") ? obj.get("game_type").getAsInt() : 0;
                if (targetGameType != -1 && gameType != targetGameType) {
                    continue;
                }

                String id = obj.has("id") ? obj.get("id").getAsString() : "";
                String rawCode = obj.has("code") ? obj.get("code").getAsString() : "";
                if (!DataSyncConfig.isValidCode(rawCode)) {
                    continue;
                }
                String code = DataSyncConfig.sanitizeCode(rawCode);

                String rewardsRu = obj.has("rewards_description_ru") ? obj.get("rewards_description_ru").getAsString() : "";
                String rewardsEn = obj.has("rewards_description_en") ? obj.get("rewards_description_en").getAsString() : "";
                String rewards = !rewardsRu.isEmpty() ? rewardsRu : rewardsEn;
                String status = obj.has("status") ? obj.get("status").getAsString() : "NEW";
                String expiresAt = obj.has("expires_at") && !obj.get("expires_at").isJsonNull()
                        ? obj.get("expires_at").getAsString() : null;
                String createdAt = obj.has("created_at") && !obj.get("created_at").isJsonNull()
                        ? obj.get("created_at").getAsString() : null;
                boolean isStream = obj.has("is_stream") && obj.get("is_stream").getAsBoolean();
                boolean isActive = !obj.has("is_active") || obj.get("is_active").getAsBoolean();

                List<String> rewardTypes = new ArrayList<>();
                if (obj.has("reward_types") && obj.get("reward_types").isJsonArray()) {
                    for (JsonElement t : obj.getAsJsonArray("reward_types")) {
                        rewardTypes.add(t.getAsString());
                    }
                }

                list.add(new PromoCode(id, gameType, code, rewards, rewardsRu, rewardsEn, rewardTypes, status, expiresAt, createdAt, isStream, isActive, false, false));
            }
        }
        return list;
    }
}
