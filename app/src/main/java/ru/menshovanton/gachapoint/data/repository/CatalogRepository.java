package ru.menshovanton.gachapoint.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.data.network.DataSyncConfig;
import ru.menshovanton.gachapoint.data.network.JsonDataLoader;
import ru.menshovanton.gachapoint.data.network.NetworkExecutor;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;

public class CatalogRepository {

    private static volatile CatalogRepository INSTANCE;
    private static final Gson GSON = new Gson();

    private static final class CatalogSnapshot {
        final Map<Integer, List<CatalogItem>> catalogCache;
        final Map<Integer, Map<String, CatalogItem>> lookupIndex;

        CatalogSnapshot(Map<Integer, List<CatalogItem>> catalogCache, Map<Integer, Map<String, CatalogItem>> lookupIndex) {
            this.catalogCache = catalogCache;
            this.lookupIndex = lookupIndex;
        }
    }

    private final Context context;
    private final Object loadLock = new Object();
    private volatile boolean isLoaded = false;
    private final AtomicInteger snapshotVersion = new AtomicInteger(0);
    private final MutableLiveData<Integer> snapshotVersionLiveData = new MutableLiveData<>(0);
    private final CopyOnWriteArrayList<Runnable> snapshotListeners = new CopyOnWriteArrayList<>();
    private volatile CatalogSnapshot snapshot = new CatalogSnapshot(Collections.emptyMap(), Collections.emptyMap());

    public CatalogRepository(Context context) {
        this.context = context.getApplicationContext();
        NetworkExecutor.execute(() -> reload(false));
    }

    public static CatalogRepository getInstance(Context context) {
        Context appCtx = context.getApplicationContext();
        if (appCtx instanceof App) {
            AppContainer container = ((App) appCtx).getAppContainer();
            if (container != null && container.getCatalogRepository() != null) {
                return container.getCatalogRepository();
            }
        }
        if (INSTANCE == null) {
            synchronized (CatalogRepository.class) {
                if (INSTANCE == null) {
                    INSTANCE = new CatalogRepository(appCtx);
                }
            }
        }
        return INSTANCE;
    }

    public void reload(boolean forceRemote) {
        loadCatalog(forceRemote);
    }

    public boolean isLoaded() {
        return isLoaded;
    }

    public int getSnapshotVersion() {
        return snapshotVersion.get();
    }

    @NonNull
    public LiveData<Integer> getSnapshotVersionLiveData() {
        return snapshotVersionLiveData;
    }

    public void addOnSnapshotUpdatedListener(@NonNull Runnable listener) {
        snapshotListeners.addIfAbsent(listener);
    }

    public void removeOnSnapshotUpdatedListener(@NonNull Runnable listener) {
        snapshotListeners.remove(listener);
    }

    private void notifySnapshotUpdated() {
        int version = snapshotVersion.incrementAndGet();
        snapshotVersionLiveData.postValue(version);
        if (!snapshotListeners.isEmpty()) {
            AppDatabase.postToMain(() -> {
                for (Runnable listener : snapshotListeners) {
                    listener.run();
                }
            });
        }
    }

    @NonNull
    public List<CatalogItem> getItemsForGame(@Nullable GameType gameType) {
        if (gameType == null) return Collections.emptyList();
        List<CatalogItem> items = snapshot.catalogCache.get(gameType.getId());
        return items != null ? new ArrayList<>(items) : Collections.emptyList();
    }

    private static String normalizeName(@Nullable String s) {
        if (s == null) return "";
        return s.trim().toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    public static String cleanKey(@Nullable String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = Character.toLowerCase(s.charAt(i));
            if (c == 'ё') {
                c = 'е';
            }
            if ((c >= 'a' && c <= 'z') || (c >= 'а' && c <= 'я') || (c >= '0' && c <= '9')) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public boolean isStandardFiveStar(@Nullable GameType gameType, @Nullable String itemName) {
        if (gameType == null || itemName == null || itemName.trim().isEmpty()) {
            return false;
        }
        CatalogItem item = findItemByName(gameType, itemName);
        return item != null && item.isFiveStar() && item.isStandard();
    }

    @Nullable
    public CatalogItem findItemByNormalizedKey(@Nullable GameType gameType, @Nullable String key) {
        if (key == null || key.trim().isEmpty()) return null;
        String queryClean = cleanKey(key);
        if (queryClean.isEmpty()) return null;
        CatalogSnapshot current = snapshot;

        if (gameType != null) {
            Map<String, CatalogItem> index = current.lookupIndex.get(gameType.getId());
            if (index != null) {
                return index.get(queryClean);
            }
            return null;
        }

        for (Map<String, CatalogItem> index : current.lookupIndex.values()) {
            if (index != null) {
                CatalogItem direct = index.get(queryClean);
                if (direct != null) return direct;
            }
        }
        return null;
    }

    @Nullable
    public CatalogItem findItemByName(@Nullable GameType gameType, @Nullable String name) {
        if (name == null || name.trim().isEmpty()) return null;
        String queryNorm = normalizeName(name);
        String queryClean = cleanKey(name);
        CatalogSnapshot current = snapshot;

        if (gameType != null) {
            Map<String, CatalogItem> index = current.lookupIndex.get(gameType.getId());
            if (index != null) {
                CatalogItem direct = index.get(queryClean);
                if (direct != null) return direct;
            }

            List<CatalogItem> items = current.catalogCache.get(gameType.getId());
            if (items != null) {
                for (CatalogItem item : items) {
                    if (normalizeName(item.getName()).equals(queryNorm)
                            || normalizeName(item.getNameRu()).equals(queryNorm)
                            || normalizeName(item.getNameEn()).equals(queryNorm)) {
                        return item;
                    }
                    for (String alias : item.getAliases()) {
                        if (normalizeName(alias).equals(queryNorm)) {
                            return item;
                        }
                    }
                }
                if (queryClean.length() >= 3) {
                    for (CatalogItem item : items) {
                        String itemClean = cleanKey(item.getNameRu());
                        String enClean = cleanKey(item.getNameEn());
                        if ((!itemClean.isEmpty() && (itemClean.contains(queryClean) || queryClean.contains(itemClean)))
                                || (!enClean.isEmpty() && (enClean.contains(queryClean) || queryClean.contains(enClean)))) {
                            return item;
                        }
                    }
                }
            }
        } else {
            for (Map<String, CatalogItem> index : current.lookupIndex.values()) {
                if (index != null) {
                    CatalogItem direct = index.get(queryClean);
                    if (direct != null) return direct;
                }
            }
            for (List<CatalogItem> items : current.catalogCache.values()) {
                if (items != null) {
                    for (CatalogItem item : items) {
                        if (normalizeName(item.getName()).equals(queryNorm)
                                || normalizeName(item.getNameRu()).equals(queryNorm)
                                || normalizeName(item.getNameEn()).equals(queryNorm)) {
                            return item;
                        }
                    }
                }
            }
        }
        return null;
    }

    private void loadCatalog(boolean forceRemote) {
        synchronized (loadLock) {
            String json = JsonDataLoader.loadJsonData(
                    context,
                    DataSyncConfig.CATALOG_REMOTE_URL,
                    DataSyncConfig.CACHE_CATALOG,
                    DataSyncConfig.ASSET_CATALOG,
                    forceRemote
            );

            if (json.trim().isEmpty()) return;

            try {
                Map<Integer, List<CatalogItem>> newCatalog = new HashMap<>();
                Map<Integer, Map<String, CatalogItem>> newLookup = new HashMap<>();
                parseJson(json, newCatalog, newLookup);
                snapshot = new CatalogSnapshot(newCatalog, newLookup);
                isLoaded = true;
                notifySnapshotUpdated();
            } catch (Exception e) {
                AppLogger.e("CatalogRepository", "Failed to parse catalog JSON", e);
            }
        }
    }

    static void parseJson(
            @NonNull String json,
            @NonNull Map<Integer, List<CatalogItem>> catalogTarget,
            @NonNull Map<Integer, Map<String, CatalogItem>> lookupTarget
    ) {
        JsonObject root = GSON.fromJson(json, JsonObject.class);
        if (root == null || !root.has("games")) return;

        JsonArray games = root.getAsJsonArray("games");
        for (JsonElement gElem : games) {
            if (!gElem.isJsonObject()) continue;
            JsonObject gObj = gElem.getAsJsonObject();
            int gameType = optInt(gObj);

            List<CatalogItem> itemList = new ArrayList<>();
            Map<String, CatalogItem> gameLookup = new HashMap<>();

            if (gObj.has("items") && gObj.get("items").isJsonArray()) {
                JsonArray items = gObj.getAsJsonArray("items");
                for (JsonElement iElem : items) {
                    if (!iElem.isJsonObject()) continue;
                    JsonObject iObj = iElem.getAsJsonObject();

                    String nameRu = optString(iObj, "name_ru", "");
                    String nameEn = optString(iObj, "name_en", "");
                    if (nameRu.isEmpty() && nameEn.isEmpty()) continue;

                    String name = !nameRu.isEmpty() ? nameRu : nameEn;
                    String iconUrl = DataSyncConfig.resolveRemotePath(optString(iObj, "icon_path", null));
                    String rarity = optString(iObj, "rarity", "3★");
                    String type = optString(iObj, "type", "CHARACTER");
                    boolean isStandard = iObj.has("is_standard") && !iObj.get("is_standard").isJsonNull()
                            && iObj.get("is_standard").getAsBoolean();

                    List<String> aliases = new ArrayList<>();
                    if (iObj.has("aliases") && iObj.get("aliases").isJsonArray()) {
                        JsonArray aliasArr = iObj.getAsJsonArray("aliases");
                        for (JsonElement aElem : aliasArr) {
                            if (aElem.isJsonPrimitive()) {
                                aliases.add(aElem.getAsString());
                            }
                        }
                    }

                    CatalogItem catalogItem = new CatalogItem(name, nameRu, nameEn, aliases, rarity, type, isStandard, iconUrl);
                    itemList.add(catalogItem);

                    putCleanKey(gameLookup, name, catalogItem);
                    putCleanKey(gameLookup, nameRu, catalogItem);
                    putCleanKey(gameLookup, nameEn, catalogItem);
                    for (String alias : aliases) {
                        putCleanKey(gameLookup, alias, catalogItem);
                    }
                }
            }
            catalogTarget.put(gameType, itemList);
            lookupTarget.put(gameType, gameLookup);
        }
    }

    private static void putCleanKey(@NonNull Map<String, CatalogItem> map, @Nullable String key, @NonNull CatalogItem item) {
        String clean = cleanKey(key);
        if (!clean.isEmpty()) {
            map.put(clean, item);
        }
    }

    private static String optString(@NonNull JsonObject obj, @NonNull String key, @Nullable String defVal) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) return defVal;
        try {
            return obj.get(key).getAsString();
        } catch (Exception e) {
            return defVal;
        }
    }

    private static int optInt(@NonNull JsonObject obj) {
        if (!obj.has("game_type") || obj.get("game_type").isJsonNull()) return 0;
        try {
            return obj.get("game_type").getAsInt();
        } catch (Exception e) {
            return 0;
        }
    }
}
