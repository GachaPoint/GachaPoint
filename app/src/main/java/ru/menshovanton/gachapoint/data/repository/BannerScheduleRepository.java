package ru.menshovanton.gachapoint.data.repository;

import android.content.Context;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.data.network.DataSyncConfig;
import ru.menshovanton.gachapoint.data.network.JsonDataLoader;
import ru.menshovanton.gachapoint.data.network.NetworkExecutor;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.domain.models.PatchInfo;

public class BannerScheduleRepository {

    private static volatile BannerScheduleRepository INSTANCE;
    private static final Gson GSON = new Gson();

    private static final class PatchRange {
        final long startEpoch;
        final long endEpoch;
        final String version;

        PatchRange(long startEpoch, long endEpoch, String version) {
            this.startEpoch = startEpoch;
            this.endEpoch = endEpoch;
            this.version = version;
        }
    }

    private static final class ScheduleSnapshot {
        final Map<Integer, List<PatchInfo>> patchCache;
        final Map<Integer, List<PatchRange>> patchRangeCache;
        final Map<Integer, List<BannerScheduleItem>> bannerCache;
        final Map<Integer, List<BannerScheduleItem>> weaponBannerCache;

        ScheduleSnapshot(
                Map<Integer, List<PatchInfo>> patchCache,
                Map<Integer, List<PatchRange>> patchRangeCache,
                Map<Integer, List<BannerScheduleItem>> bannerCache,
                Map<Integer, List<BannerScheduleItem>> weaponBannerCache
        ) {
            this.patchCache = patchCache;
            this.patchRangeCache = patchRangeCache;
            this.bannerCache = bannerCache;
            this.weaponBannerCache = weaponBannerCache;
        }

        static ScheduleSnapshot empty() {
            return new ScheduleSnapshot(
                    Collections.emptyMap(),
                    Collections.emptyMap(),
                    Collections.emptyMap(),
                    Collections.emptyMap()
            );
        }
    }

    private final Context context;
    private final Object loadLock = new Object();
    private volatile boolean isLoaded = false;
    private final AtomicInteger snapshotVersion = new AtomicInteger(0);
    private final MutableLiveData<Integer> snapshotVersionLiveData = new MutableLiveData<>(0);
    private final CopyOnWriteArrayList<Runnable> snapshotListeners = new CopyOnWriteArrayList<>();
    private volatile ScheduleSnapshot snapshot = ScheduleSnapshot.empty();

    public BannerScheduleRepository(Context context) {
        this.context = context.getApplicationContext();
        NetworkExecutor.execute(() -> reload(false));
    }

    public static BannerScheduleRepository getInstance(Context context) {
        Context appCtx = context.getApplicationContext();
        if (appCtx instanceof App) {
            AppContainer container = ((App) appCtx).getAppContainer();
            if (container != null && container.getBannerScheduleRepository() != null) {
                return container.getBannerScheduleRepository();
            }
        }
        if (INSTANCE == null) {
            synchronized (BannerScheduleRepository.class) {
                if (INSTANCE == null) {
                    INSTANCE = new BannerScheduleRepository(appCtx);
                }
            }
        }
        return INSTANCE;
    }

    public void reload(boolean forceRemote) {
        synchronized (loadLock) {
            loadSchedule(forceRemote);
            isLoaded = true;
        }
        ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(context).markBannersDirty();
        notifySnapshotUpdated();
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

    private void ensureLoaded() {
        if (isLoaded || isMainThread()) {
            return;
        }
        synchronized (loadLock) {
            if (!isLoaded) {
                loadSchedule(false);
                isLoaded = true;
            }
        }
    }

    private static boolean isMainThread() {
        try {
            Looper main = Looper.getMainLooper();
            return main != null && Looper.myLooper() == main;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Nullable
    public BannerScheduleItem getCurrentBanner(@Nullable GameType gameType) {
        return getCurrentBanner(gameType, null);
    }

    @Nullable
    public BannerScheduleItem getCurrentBanner(@Nullable GameType gameType, @Nullable BannerType bannerType) {
        if (gameType == null) return null;
        ensureLoaded();
        ScheduleSnapshot current = snapshot;
        List<BannerScheduleItem> source = bannerType == BannerType.WEAPON
                ? current.weaponBannerCache.get(gameType.getId())
                : current.bannerCache.get(gameType.getId());
        return findCurrentBanner(source, bannerType, LocalDate.now());
    }

    @Nullable
    static BannerScheduleItem findCurrentBanner(
            @Nullable List<BannerScheduleItem> banners,
            @Nullable BannerType bannerType,
            @NonNull LocalDate today
    ) {
        List<BannerScheduleItem> candidates = filterBannersForType(banners, bannerType);
        if (candidates.isEmpty()) return null;

        DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE;

        for (BannerScheduleItem banner : candidates) {
            if ("CURRENT".equalsIgnoreCase(banner.getStatus())) {
                return banner;
            }
        }

        for (BannerScheduleItem banner : candidates) {
            try {
                LocalDate start = LocalDate.parse(banner.getStartDate(), fmt);
                LocalDate end = LocalDate.parse(banner.getEndDate(), fmt);
                if (!today.isBefore(start) && !today.isAfter(end)) {
                    return banner;
                }
            } catch (Exception ignored) {}
        }

        return candidates.get(candidates.size() - 1);
    }

    @Nullable
    public BannerScheduleItem getBannerForDate(@Nullable GameType gameType, @Nullable LocalDate date) {
        return getBannerForDate(gameType, null, date);
    }

    @Nullable
    public BannerScheduleItem getBannerForDate(
            @Nullable GameType gameType,
            @Nullable BannerType bannerType,
            @Nullable LocalDate date
    ) {
        if (gameType == null || date == null) return null;
        ensureLoaded();
        ScheduleSnapshot current = snapshot;
        List<BannerScheduleItem> source = bannerType == BannerType.WEAPON
                ? current.weaponBannerCache.get(gameType.getId())
                : current.bannerCache.get(gameType.getId());
        return findBannerForDate(source, bannerType, date, LocalDate.now());
    }

    @Nullable
    static BannerScheduleItem findBannerForDate(
            @Nullable List<BannerScheduleItem> banners,
            @Nullable BannerType bannerType,
            @Nullable LocalDate date,
            @NonNull LocalDate today
    ) {
        if (date == null) return null;
        List<BannerScheduleItem> candidates = filterBannersForType(banners, bannerType);
        if (candidates.isEmpty()) return null;

        DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE;

        for (BannerScheduleItem banner : candidates) {
            try {
                LocalDate start = LocalDate.parse(banner.getStartDate(), fmt);
                LocalDate end = LocalDate.parse(banner.getEndDate(), fmt);
                if (!date.isBefore(start) && !date.isAfter(end)) {
                    return banner;
                }
            } catch (Exception ignored) {}
        }

        if (date.equals(today)) {
            return findCurrentBanner(candidates, bannerType, today);
        }

        BannerScheduleItem closest = null;
        long minDiff = Long.MAX_VALUE;
        for (BannerScheduleItem banner : candidates) {
            try {
                LocalDate start = LocalDate.parse(banner.getStartDate(), fmt);
                long diff = Math.abs(ChronoUnit.DAYS.between(start, date));
                if (diff < minDiff) {
                    minDiff = diff;
                    closest = banner;
                }
            } catch (Exception ignored) {}
        }
        return closest != null ? closest : findCurrentBanner(candidates, bannerType, today);
    }

    @NonNull
    public List<BannerScheduleItem> getBanners(@Nullable GameType gameType) {
        if (gameType == null) return Collections.emptyList();
        ensureLoaded();
        List<BannerScheduleItem> list = snapshot.bannerCache.get(gameType.getId());
        if (list == null || list.isEmpty()) return Collections.emptyList();
        List<BannerScheduleItem> result = new ArrayList<>(list);
        Collections.reverse(result);
        return result;
    }

    @NonNull
    public List<BannerScheduleItem> getWeaponBanners(@Nullable GameType gameType) {
        if (gameType == null) return Collections.emptyList();
        ensureLoaded();
        List<BannerScheduleItem> list = snapshot.weaponBannerCache.get(gameType.getId());
        if (list == null || list.isEmpty()) return Collections.emptyList();
        List<BannerScheduleItem> result = new ArrayList<>(list);
        Collections.reverse(result);
        return result;
    }

    @NonNull
    public List<BannerScheduleItem> getBanners(@Nullable GameType gameType, @Nullable BannerType bannerType) {
        if (gameType == null) return Collections.emptyList();
        if (bannerType == BannerType.WEAPON) {
            return getWeaponBanners(gameType);
        }
        ensureLoaded();
        List<BannerScheduleItem> filtered = filterBannersForType(snapshot.bannerCache.get(gameType.getId()), bannerType);
        if (filtered.isEmpty()) return Collections.emptyList();
        List<BannerScheduleItem> result = new ArrayList<>(filtered);
        Collections.reverse(result);
        return result;
    }

    @NonNull
    static List<BannerScheduleItem> filterBannersForType(
            @Nullable List<BannerScheduleItem> banners,
            @Nullable BannerType bannerType
    ) {
        if (banners == null || banners.isEmpty()) return Collections.emptyList();

        List<BannerScheduleItem> result = new ArrayList<>();
        if (bannerType == BannerType.CHRONICLE) {
            for (BannerScheduleItem banner : banners) {
                if (banner.isChronicled()) {
                    result.add(banner);
                }
            }
            return result;
        }

        List<BannerScheduleItem> secondary = new ArrayList<>();
        for (BannerScheduleItem banner : banners) {
            if (banner.isChronicled()) continue;
            if (banner.isLightrace()) {
                secondary.add(banner);
            } else {
                result.add(banner);
            }
        }
        result.addAll(secondary);
        return result;
    }

    public int getUnviewedBannersCount() {
        return getUnviewedBannersCount(null);
    }

    public int getUnviewedBannersCount(@Nullable GameType gameType) {
        ensureLoaded();
        Preferences prefs = new Preferences(context);
        java.util.Set<String> viewed = prefs.getViewedBanners();
        ScheduleSnapshot current = snapshot;
        int count = 0;
        if (gameType != null) {
            List<BannerScheduleItem> list = current.bannerCache.get(gameType.getId());
            if (list != null) {
                for (BannerScheduleItem banner : list) {
                    String st = banner.getStatus();
                    if ("CURRENT".equalsIgnoreCase(st) || "ANNOUNCED".equalsIgnoreCase(st)) {
                        if (!viewed.contains(banner.getId())) {
                            count++;
                        }
                    }
                }
            }
        } else {
            for (GameType g : prefs.getEnabledGames()) {
                List<BannerScheduleItem> list = current.bannerCache.get(g.getId());
                if (list == null) continue;
                for (BannerScheduleItem banner : list) {
                    String st = banner.getStatus();
                    if ("CURRENT".equalsIgnoreCase(st) || "ANNOUNCED".equalsIgnoreCase(st)) {
                        if (!viewed.contains(banner.getId())) {
                            count++;
                        }
                    }
                }
            }
        }
        return count;
    }

    public void markBannersAsViewed(@NonNull GameType gameType) {
        ensureLoaded();
        Preferences prefs = new Preferences(context);
        List<String> ids = new ArrayList<>();
        List<BannerScheduleItem> list = snapshot.bannerCache.get(gameType.getId());
        if (list != null) {
            for (BannerScheduleItem banner : list) {
                String st = banner.getStatus();
                if ("CURRENT".equalsIgnoreCase(st) || "ANNOUNCED".equalsIgnoreCase(st)) {
                    ids.add(banner.getId());
                }
            }
        }
        prefs.markBannersAsViewed(ids);
        ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(context).markBannersDirty();
    }

    @Nullable
    public String getPatchForDate(@Nullable GameType gameType, @Nullable String dateIso) {
        if (gameType == null || dateIso == null) return null;
        ensureLoaded();
        List<PatchRange> ranges = snapshot.patchRangeCache.get(gameType.getId());
        if (ranges == null || ranges.isEmpty()) return null;

        try {
            long epoch = LocalDate.parse(dateIso, DateTimeFormatter.ISO_LOCAL_DATE).toEpochDay();
            for (PatchRange range : ranges) {
                if (epoch >= range.startEpoch && epoch <= range.endEpoch) {
                    return context.getString(R.string.patch_format, range.version);
                }
            }
        } catch (Exception ignored) {}

        return null;
    }

    private static boolean listContainsName(List<String> list, String query) {
        if (list == null || query == null || query.trim().isEmpty()) return false;
        String cleanQuery = query.trim().toLowerCase(java.util.Locale.ROOT).replace('ё', 'е');
        for (String item : list) {
            if (item != null) {
                String cleanItem = item.trim().toLowerCase(java.util.Locale.ROOT).replace('ё', 'е');
                if (cleanItem.equals(cleanQuery) || cleanItem.contains(cleanQuery) || cleanQuery.contains(cleanItem)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isFutureBanner(@NonNull BannerScheduleItem banner, @NonNull LocalDate today) {
        try {
            LocalDate start = LocalDate.parse(banner.getStartDate(), DateTimeFormatter.ISO_LOCAL_DATE);
            return today.isBefore(start);
        } catch (Exception e) {
            return "ANNOUNCED".equalsIgnoreCase(banner.getStatus());
        }
    }

    public int getDaysSinceLastRerun(@Nullable GameType gameType, @NonNull String characterName) {
        if (gameType == null) return -1;
        ensureLoaded();
        List<BannerScheduleItem> banners = snapshot.bannerCache.get(gameType.getId());
        if (banners == null) return -1;

        LocalDate today = LocalDate.now();
        LocalDate latestEnd = null;

        for (BannerScheduleItem banner : banners) {
            if (isFutureBanner(banner, today)) {
                continue;
            }
            if (listContainsName(banner.getFeaturedFiveStars(), characterName)
                    || listContainsName(banner.getFeaturedFiveStarsRu(), characterName)
                    || listContainsName(banner.getFeaturedFiveStarsEn(), characterName)) {
                try {
                    LocalDate end = LocalDate.parse(banner.getEndDate(), DateTimeFormatter.ISO_LOCAL_DATE);
                    if (latestEnd == null || end.isAfter(latestEnd)) {
                        latestEnd = end;
                    }
                } catch (Exception ignored) {}
            }
        }

        if (latestEnd != null) {
            return (int) ChronoUnit.DAYS.between(latestEnd, today);
        }
        return -1;
    }

    @NonNull
    public List<ru.menshovanton.gachapoint.domain.models.CharacterRerunInfo> getCharacterRerunHistory(
            @Nullable GameType gameType,
            @NonNull List<ru.menshovanton.gachapoint.domain.models.CatalogItem> catalogItems
    ) {
        if (gameType == null) return Collections.emptyList();
        ensureLoaded();
        List<BannerScheduleItem> banners = snapshot.bannerCache.get(gameType.getId());
        if (banners == null) return Collections.emptyList();
        return calculateCharacterRerunHistory(gameType, banners, catalogItems, LocalDate.now());
    }

    @NonNull
    static List<ru.menshovanton.gachapoint.domain.models.CharacterRerunInfo> calculateCharacterRerunHistory(
            @NonNull GameType gameType,
            @NonNull List<BannerScheduleItem> banners,
            @NonNull List<ru.menshovanton.gachapoint.domain.models.CatalogItem> catalogItems,
            @NonNull LocalDate today
    ) {
        List<ru.menshovanton.gachapoint.domain.models.CharacterRerunInfo> result = new ArrayList<>();

        for (ru.menshovanton.gachapoint.domain.models.CatalogItem item : catalogItems) {
            if (!item.isFiveStar() || item.isStandard() || !"CHARACTER".equalsIgnoreCase(item.getType())) {
                continue;
            }

            String charName = item.getName();
            LocalDate latestEnd = null;
            String latestVersion = null;

            for (BannerScheduleItem banner : banners) {
                if (isFutureBanner(banner, today)) {
                    continue;
                }
                boolean matches = listContainsName(banner.getFeaturedFiveStars(), charName)
                        || listContainsName(banner.getFeaturedFiveStars(), item.getNameRu())
                        || listContainsName(banner.getFeaturedFiveStars(), item.getNameEn())
                        || listContainsName(banner.getFeaturedFiveStarsRu(), charName)
                        || listContainsName(banner.getFeaturedFiveStarsRu(), item.getNameRu())
                        || listContainsName(banner.getFeaturedFiveStarsEn(), item.getNameEn());

                if (matches) {
                    try {
                        LocalDate end = LocalDate.parse(banner.getEndDate(), DateTimeFormatter.ISO_LOCAL_DATE);
                        if (latestEnd == null || end.isAfter(latestEnd)) {
                            latestEnd = end;
                            latestVersion = banner.getVersion();
                        }
                    } catch (Exception ignored) {}
                }
            }

            int days = (latestEnd != null) ? (int) ChronoUnit.DAYS.between(latestEnd, today) : 999;
            String endDateStr = (latestEnd != null) ? latestEnd.toString() : null;
            String nameRu = !item.getNameRu().isEmpty() ? item.getNameRu() : charName;
            String nameEn = !item.getNameEn().isEmpty() ? item.getNameEn() : charName;
            result.add(new ru.menshovanton.gachapoint.domain.models.CharacterRerunInfo(
                    nameRu,
                    nameEn,
                    gameType.getId(),
                    days,
                    latestVersion,
                    endDateStr
            ));
        }

        if (result.isEmpty() && !banners.isEmpty()) {
            Map<String, LocalDate> charLastDates = new HashMap<>();
            Map<String, String> charLastVersions = new HashMap<>();
            Map<String, String> charNamesRu = new HashMap<>();
            Map<String, String> charNamesEn = new HashMap<>();
            for (BannerScheduleItem b : banners) {
                if (isFutureBanner(b, today)) {
                    continue;
                }
                LocalDate bEnd = null;
                try {
                    bEnd = LocalDate.parse(b.getEndDate(), DateTimeFormatter.ISO_LOCAL_DATE);
                } catch (Exception ignored) {}
                List<String> ruList = b.getFeaturedFiveStarsRu();
                List<String> enList = b.getFeaturedFiveStarsEn();
                int count = Math.max(ruList.size(), enList.size());
                for (int i = 0; i < count; i++) {
                    String nameRu = i < ruList.size() ? ruList.get(i) : "";
                    String nameEn = i < enList.size() ? enList.get(i) : "";
                    String key = !nameEn.isEmpty() ? nameEn : nameRu;
                    if (key.isEmpty()) continue;
                    charNamesRu.put(key, !nameRu.isEmpty() ? nameRu : key);
                    charNamesEn.put(key, !nameEn.isEmpty() ? nameEn : key);
                    if (bEnd != null) {
                        LocalDate prev = charLastDates.get(key);
                        if (prev == null || bEnd.isAfter(prev)) {
                            charLastDates.put(key, bEnd);
                            charLastVersions.put(key, b.getVersion());
                        }
                    }
                }
            }
            for (Map.Entry<String, LocalDate> entry : charLastDates.entrySet()) {
                int days = (int) ChronoUnit.DAYS.between(entry.getValue(), today);
                String key = entry.getKey();
                result.add(new ru.menshovanton.gachapoint.domain.models.CharacterRerunInfo(
                        Objects.requireNonNull(charNamesRu.getOrDefault(key, key)),
                        Objects.requireNonNull(charNamesEn.getOrDefault(key, key)),
                        gameType.getId(),
                        days,
                        charLastVersions.get(key),
                        entry.getValue().toString()
                ));
            }
        }

        result.sort((a, b) -> Integer.compare(b.getDaysSinceLastRerun(), a.getDaysSinceLastRerun()));
        return result;
    }

    private void loadSchedule(boolean forceRemote) {
        ScheduleSnapshot previous = snapshot;
        Map<Integer, List<PatchInfo>> newPatchCache = new HashMap<>(previous.patchCache);
        Map<Integer, List<BannerScheduleItem>> newBannerCache = new HashMap<>(previous.bannerCache);
        Map<Integer, List<BannerScheduleItem>> newWeaponBannerCache = new HashMap<>(previous.weaponBannerCache);

        String json = JsonDataLoader.loadJsonData(
                context,
                DataSyncConfig.BANNERS_REMOTE_URL,
                DataSyncConfig.CACHE_BANNERS,
                DataSyncConfig.ASSET_BANNERS,
                forceRemote
        );

        if (!json.trim().isEmpty()) {
            try {
                Map<Integer, List<PatchInfo>> parsedPatches = new HashMap<>(newPatchCache);
                Map<Integer, List<BannerScheduleItem>> parsedBanners = new HashMap<>(newBannerCache);
                parseScheduleJson(json, parsedPatches, parsedBanners);
                newPatchCache = parsedPatches;
                newBannerCache = parsedBanners;
            } catch (Exception e) {
                AppLogger.e("BannerScheduleRepository", "Failed to parse banners schedule JSON", e);
            }
        }

        String weaponJson = JsonDataLoader.loadJsonData(
                context,
                DataSyncConfig.WEAPON_BANNERS_REMOTE_URL,
                DataSyncConfig.CACHE_WEAPON_BANNERS,
                DataSyncConfig.ASSET_WEAPON_BANNERS,
                forceRemote
        );

        if (!weaponJson.trim().isEmpty()) {
            try {
                Map<Integer, List<BannerScheduleItem>> parsedWeapons = new HashMap<>(newWeaponBannerCache);
                parseScheduleJson(weaponJson, new HashMap<>(), parsedWeapons);
                newWeaponBannerCache = parsedWeapons;
            } catch (Exception e) {
                AppLogger.e("BannerScheduleRepository", "Failed to parse weapon banners JSON", e);
            }
        }

        Map<Integer, List<PatchRange>> newPatchRangeCache = buildPatchRanges(newPatchCache);
        snapshot = new ScheduleSnapshot(
                Collections.unmodifiableMap(newPatchCache),
                Collections.unmodifiableMap(newPatchRangeCache),
                Collections.unmodifiableMap(newBannerCache),
                Collections.unmodifiableMap(newWeaponBannerCache)
        );
    }

    private Map<Integer, List<PatchRange>> buildPatchRanges(Map<Integer, List<PatchInfo>> patchMap) {
        Map<Integer, List<PatchRange>> result = new HashMap<>();
        for (Map.Entry<Integer, List<PatchInfo>> entry : patchMap.entrySet()) {
            List<PatchInfo> patches = entry.getValue();
            List<PatchRange> ranges = new ArrayList<>(patches.size());
            for (PatchInfo patch : patches) {
                try {
                    long startEpoch = LocalDate.parse(patch.getStartDate(), DateTimeFormatter.ISO_LOCAL_DATE).toEpochDay();
                    long endEpoch = LocalDate.parse(patch.getEndDate(), DateTimeFormatter.ISO_LOCAL_DATE).toEpochDay();
                    ranges.add(new PatchRange(startEpoch, endEpoch, patch.getVersion()));
                } catch (Exception ignored) {}
            }
            result.put(entry.getKey(), ranges);
        }
        return result;
    }

    static void parseScheduleJson(
            @NonNull String json,
            @NonNull Map<Integer, List<PatchInfo>> patchTarget,
            @NonNull Map<Integer, List<BannerScheduleItem>> bannerTarget
    ) {
        JsonObject root = GSON.fromJson(json, JsonObject.class);
        if (root == null || !root.has("games")) return;

        JsonArray games = root.getAsJsonArray("games");
        for (JsonElement gElem : games) {
            if (!gElem.isJsonObject()) continue;
            JsonObject gObj = gElem.getAsJsonObject();
            int gameType = optInt(gObj, "game_type", 0);

            List<PatchInfo> patchList = new ArrayList<>();
            if (gObj.has("patches") && gObj.get("patches").isJsonArray()) {
                for (JsonElement pElem : gObj.getAsJsonArray("patches")) {
                    if (!pElem.isJsonObject()) continue;
                    JsonObject pObj = pElem.getAsJsonObject();
                    patchList.add(new PatchInfo(
                            optString(pObj, "version", ""),
                            optString(pObj, "title", ""),
                            optString(pObj, "start_date", ""),
                            optString(pObj, "end_date", "")
                    ));
                }
            }
            patchTarget.put(gameType, patchList);

            List<BannerScheduleItem> bannerList = new ArrayList<>();
            if (gObj.has("banners") && gObj.get("banners").isJsonArray()) {
                for (JsonElement bElem : gObj.getAsJsonArray("banners")) {
                    if (!bElem.isJsonObject()) continue;
                    JsonObject bObj = bElem.getAsJsonObject();

                    List<String> fiveStarsRu = safeStringList(bObj, "featured_five_stars_ru");
                    List<String> fiveStarsEn = safeStringList(bObj, "featured_five_stars_en");
                    List<String> fiveStars = !fiveStarsRu.isEmpty() ? fiveStarsRu : fiveStarsEn;

                    List<String> fourStarsRu = safeStringList(bObj, "featured_four_stars_ru");
                    List<String> fourStarsEn = safeStringList(bObj, "featured_four_stars_en");
                    List<String> fourStars = !fourStarsRu.isEmpty() ? fourStarsRu : fourStarsEn;

                    String bannerImageUrl = bObj.has("banner_image_url") && !bObj.get("banner_image_url").isJsonNull()
                            ? optString(bObj, "banner_image_url", null) : null;

                    bannerList.add(new BannerScheduleItem(
                            optString(bObj, "id", ""),
                            gameType,
                            optString(bObj, "version", ""),
                            optInt(bObj, "phase", 1),
                            optString(bObj, "start_date", ""),
                            optString(bObj, "end_date", ""),
                            optString(bObj, "status", "PAST"),
                            optString(bObj, "type", "CHARACTER"),
                            fiveStars,
                            fourStars,
                            fiveStarsRu,
                            fiveStarsEn,
                            fourStarsRu,
                            fourStarsEn,
                            bannerImageUrl
                    ));
                }
            }
            bannerTarget.put(gameType, bannerList);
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

    private static int optInt(@NonNull JsonObject obj, @NonNull String key, int defVal) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) return defVal;
        try {
            return obj.get(key).getAsInt();
        } catch (Exception e) {
            return defVal;
        }
    }

    @NonNull
    private static List<String> safeStringList(@NonNull JsonObject obj, @NonNull String key) {
        List<String> list = new ArrayList<>();
        if (obj.has(key) && obj.get(key).isJsonArray()) {
            for (JsonElement elem : obj.getAsJsonArray(key)) {
                if (elem != null && !elem.isJsonNull()) {
                    try {
                        String s = elem.getAsString().trim();
                        if (!s.isEmpty()) {
                            list.add(s);
                        }
                    } catch (Exception ignored) {}
                }
            }
        }
        return list;
    }
}
