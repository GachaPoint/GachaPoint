package ru.menshovanton.gachapoint.data.exchange;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.db.dao.PullDao;
import ru.menshovanton.gachapoint.data.db.entities.PullEntity;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.di.DataRevisionManager;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;

public class WishMergeEngine {

    private static final int DELETE_BATCH_SIZE = 500;
    private static final long MIN_EPOCH_MILLIS_THRESHOLD = 1_000_000_000_000L;

    public interface PullStore {
        List<PullEntity> getAllPullsForGame(int gameType);
        void deletePullsBatch(List<Integer> ids);
        void updateAll(List<PullEntity> pulls);
        void insertAll(List<PullEntity> pulls);
        void runInTransaction(Runnable action);
    }

    public interface StandardFiveStarChecker {
        boolean isStandardFiveStar(@NonNull GameType gameType, @Nullable String itemName);
    }

    public static class ImportedPull {
        private final GameType gameType;
        private final BannerType bannerType;
        private final String recordId;
        private final String uid;
        private final String itemId;
        private final String itemName;
        private final RareType rarity;
        private final long timestamp;

        public ImportedPull(@NonNull GameType gameType,
                            @NonNull BannerType bannerType,
                            @Nullable String recordId,
                            @Nullable String uid,
                            @Nullable String itemId,
                            @NonNull String itemName,
                            @NonNull RareType rarity,
                            long timestamp,
                            @Nullable String patch) {
            this.gameType = gameType;
            this.bannerType = bannerType;
            this.recordId = recordId;
            this.uid = uid;
            this.itemId = itemId;
            this.itemName = itemName;
            this.rarity = rarity;
            this.timestamp = timestamp;
        }

        public ImportedPull(@NonNull GameType gameType,
                            @NonNull BannerType bannerType,
                            @Nullable String recordId,
                            @Nullable String uid,
                            @Nullable String itemId,
                            @NonNull String itemName,
                            @NonNull RareType rarity,
                            long timestamp) {
            this(gameType, bannerType, recordId, uid, itemId, itemName, rarity, timestamp, null);
        }

        @NonNull
        public GameType getGameType() {
            return gameType;
        }

        @NonNull
        public BannerType getBannerType() {
            return bannerType;
        }

        @Nullable
        public String getRecordId() {
            return recordId;
        }

        @Nullable
        public String getUid() {
            return uid;
        }

        @Nullable
        public String getItemId() {
            return itemId;
        }

        @NonNull
        public String getItemName() {
            return itemName;
        }

        @NonNull
        public RareType getRarity() {
            return rarity;
        }

        public long getTimestamp() {
            return timestamp;
        }
    }

    public static class ImportPreview {
        private final int totalInSource;
        private final int newUniqueCount;
        private final int duplicateCount;
        private final int overlappingManualCount;

        public ImportPreview(int totalInSource,
                             int newUniqueCount,
                             int duplicateCount,
                             int overlappingManualCount,
                             long minTimestamp,
                             long maxTimestamp) {
            this.totalInSource = totalInSource;
            this.newUniqueCount = newUniqueCount;
            this.duplicateCount = duplicateCount;
            this.overlappingManualCount = overlappingManualCount;
        }

        public int getTotalInSource() {
            return totalInSource;
        }

        public int getNewUniqueCount() {
            return newUniqueCount;
        }

        public int getDuplicateCount() {
            return duplicateCount;
        }

        public int getOverlappingManualCount() {
            return overlappingManualCount;
        }
    }

    public static class ImportResult {
        private final int totalInSource;
        private final int addedCount;
        private final int duplicateCount;
        private final int removedManualCount;

        public ImportResult(int totalInSource,
                            int addedCount,
                            int duplicateCount,
                            int removedManualCount,
                            int updatedExistingCount) {
            this.totalInSource = totalInSource;
            this.addedCount = addedCount;
            this.duplicateCount = duplicateCount;
            this.removedManualCount = removedManualCount;
        }

        public int getTotalInSource() {
            return totalInSource;
        }

        public int getAddedCount() {
            return addedCount;
        }

        public int getDuplicateCount() {
            return duplicateCount;
        }

        public int getRemovedManualCount() {
            return removedManualCount;
        }
    }

    private static class MergeNode {
        final PullEntity entity;
        final long sortTimestamp;
        final int originalOrder;
        final boolean isNew;
        final long prevOrderIndex;
        final String prevPityStatus;
        final boolean prevIsResetPity;

        MergeNode(PullEntity entity, long sortTimestamp, int originalOrder, boolean isNew) {
            this.entity = entity;
            this.sortTimestamp = sortTimestamp;
            this.originalOrder = originalOrder;
            this.isNew = isNew;
            this.prevOrderIndex = entity.orderIndex;
            this.prevPityStatus = entity.pityStatus;
            this.prevIsResetPity = entity.isResetPity;
        }
    }

    private final PullStore pullStore;
    private final StandardFiveStarChecker standardFiveStarChecker;
    @Nullable
    private final Context context;

    public WishMergeEngine(@NonNull Context context) {
        this(context, CatalogRepository.getInstance(context));
    }

    public WishMergeEngine(@NonNull Context context, @NonNull CatalogRepository catalogRepository) {
        Context appContext = context.getApplicationContext();
        this.context = appContext;
        AppDatabase db = AppDatabase.getInstance(appContext);
        PullDao pullDao = db.pullDao();
        this.pullStore = new PullStore() {
            @Override
            public List<PullEntity> getAllPullsForGame(int gameType) {
                return pullDao.getAllPullsForGame(gameType);
            }

            @Override
            public void deletePullsBatch(List<Integer> ids) {
                pullDao.deletePullsBatch(ids);
            }

            @Override
            public void updateAll(List<PullEntity> pulls) {
                pullDao.updateAll(pulls);
            }

            @Override
            public void insertAll(List<PullEntity> pulls) {
                pullDao.insertAll(pulls);
            }

            @Override
            public void runInTransaction(Runnable action) {
                db.runInTransaction(action);
            }
        };
        this.standardFiveStarChecker = catalogRepository::isStandardFiveStar;
    }

    public WishMergeEngine(@NonNull PullStore pullStore,
                           @NonNull StandardFiveStarChecker standardFiveStarChecker,
                           @Nullable Context context) {
        this.pullStore = pullStore;
        this.standardFiveStarChecker = standardFiveStarChecker;
        this.context = context != null ? context.getApplicationContext() : null;
    }

    @NonNull
    public ImportPreview preview(@NonNull GameType gameType, @Nullable List<ImportedPull> importedPulls) {
        List<ImportedPull> sourceForGame = filterByGame(gameType, importedPulls);
        if (sourceForGame.isEmpty()) {
            return new ImportPreview(0, 0, 0, 0, 0L, 0L);
        }

        List<PullEntity> existing = pullStore.getAllPullsForGame(gameType.getCode());
        List<ImportedPull> uniqueNew = filterNewUniquePulls(existing, sourceForGame);

        int totalInSource = sourceForGame.size();
        int newUniqueCount = uniqueNew.size();
        int duplicateCount = totalInSource - newUniqueCount;

        if (uniqueNew.isEmpty()) {
            return new ImportPreview(totalInSource, 0, duplicateCount, 0, 0L, 0L);
        }

        long minTs = Long.MAX_VALUE;
        long maxTs = Long.MIN_VALUE;
        Set<String> affectedBanners = new HashSet<>();
        for (ImportedPull pull : uniqueNew) {
            if (pull.getTimestamp() < minTs) minTs = pull.getTimestamp();
            if (pull.getTimestamp() > maxTs) maxTs = pull.getTimestamp();
            affectedBanners.add(pull.getBannerType().getDbKey());
        }

        List<Integer> overlappingIds = findOverlappingManualIds(existing, affectedBanners, minTs, maxTs);
        return new ImportPreview(totalInSource, newUniqueCount, duplicateCount, overlappingIds.size(), minTs, maxTs);
    }

    @NonNull
    public ImportResult commit(@NonNull GameType gameType,
                               @Nullable List<ImportedPull> importedPulls,
                               boolean replaceManualOverlap) {
        List<ImportedPull> sourceForGame = filterByGame(gameType, importedPulls);
        if (sourceForGame.isEmpty()) {
            return new ImportResult(0, 0, 0, 0, 0);
        }

        final ImportResult[] resultHolder = new ImportResult[1];
        final boolean[] hasChanges = {false};
        pullStore.runInTransaction(() -> {
            List<PullEntity> existing = pullStore.getAllPullsForGame(gameType.getCode());
            List<ImportedPull> uniqueNew = filterNewUniquePulls(existing, sourceForGame);

            int totalInSource = sourceForGame.size();
            int duplicateCount = totalInSource - uniqueNew.size();

            if (uniqueNew.isEmpty()) {
                resultHolder[0] = new ImportResult(totalInSource, 0, duplicateCount, 0, 0);
                return;
            }

            long minTs = Long.MAX_VALUE;
            long maxTs = Long.MIN_VALUE;
            Set<String> affectedBanners = new HashSet<>();
            for (ImportedPull pull : uniqueNew) {
                if (pull.getTimestamp() < minTs) minTs = pull.getTimestamp();
                if (pull.getTimestamp() > maxTs) maxTs = pull.getTimestamp();
                affectedBanners.add(pull.getBannerType().getDbKey());
            }

            List<Integer> idsToDelete = replaceManualOverlap
                    ? findOverlappingManualIds(existing, affectedBanners, minTs, maxTs)
                    : Collections.emptyList();
            Set<Integer> deleteSet = new HashSet<>(idsToDelete);

            Map<String, List<MergeNode>> groupedByBanner = new LinkedHashMap<>();
            int seq = 0;

            for (PullEntity entity : existing) {
                if (deleteSet.contains(entity.id)) {
                    continue;
                }
                String bannerKey = normalizeBannerKey(entity.bannerType);
                long ts = resolveEntityTimestamp(entity);
                groupedByBanner
                        .computeIfAbsent(bannerKey, k -> new ArrayList<>())
                        .add(new MergeNode(entity, ts, seq++, false));
            }

            for (ImportedPull pull : uniqueNew) {
                PullEntity entity = toEntity(gameType, pull);
                String bannerKey = normalizeBannerKey(entity.bannerType);
                groupedByBanner
                        .computeIfAbsent(bannerKey, k -> new ArrayList<>())
                        .add(new MergeNode(entity, pull.getTimestamp(), seq++, true));
            }

            List<PullEntity> toUpdate = new ArrayList<>();
            List<PullEntity> toInsert = new ArrayList<>();

            for (Map.Entry<String, List<MergeNode>> entry : groupedByBanner.entrySet()) {
                String bannerKey = entry.getKey();
                List<MergeNode> nodes = entry.getValue();
                sortChronologically(nodes);
                recalculateBannerPityAndOrder(gameType, bannerKey, nodes);
                for (MergeNode node : nodes) {
                    if (node.isNew) {
                        toInsert.add(node.entity);
                    } else if (node.entity.orderIndex != node.prevOrderIndex
                            || !Objects.equals(node.entity.pityStatus, node.prevPityStatus)
                            || node.entity.isResetPity != node.prevIsResetPity) {
                        toUpdate.add(node.entity);
                    }
                }
            }

            if (!idsToDelete.isEmpty()) {
                deleteInBatches(idsToDelete);
            }
            if (!toUpdate.isEmpty()) {
                pullStore.updateAll(toUpdate);
            }
            if (!toInsert.isEmpty()) {
                pullStore.insertAll(toInsert);
            }
            hasChanges[0] = !idsToDelete.isEmpty() || !toUpdate.isEmpty() || !toInsert.isEmpty();

            resultHolder[0] = new ImportResult(
                    totalInSource,
                    toInsert.size(),
                    duplicateCount,
                    idsToDelete.size(),
                    toUpdate.size()
            );
        });

        if (context != null && hasChanges[0]) {
            DataRevisionManager.getInstance(context).markPullsDirty();
        }

        return resultHolder[0];
    }

    private void deleteInBatches(@NonNull List<Integer> ids) {
        for (int i = 0; i < ids.size(); i += DELETE_BATCH_SIZE) {
            int end = Math.min(i + DELETE_BATCH_SIZE, ids.size());
            pullStore.deletePullsBatch(new ArrayList<>(ids.subList(i, end)));
        }
    }

    @NonNull
    private List<ImportedPull> filterByGame(@NonNull GameType gameType, @Nullable List<ImportedPull> importedPulls) {
        if (importedPulls == null || importedPulls.isEmpty()) {
            return Collections.emptyList();
        }
        List<ImportedPull> result = new ArrayList<>();
        for (ImportedPull pull : importedPulls) {
            if (pull != null && pull.getGameType() == gameType) {
                result.add(pull);
            }
        }
        return result;
    }

    @NonNull
    private List<ImportedPull> filterNewUniquePulls(@NonNull List<PullEntity> existing,
                                                    @NonNull List<ImportedPull> sourceForGame) {
        Set<String> seenRecordIds = new HashSet<>();
        Map<String, Integer> exactExistingCounts = new HashMap<>();
        for (PullEntity entity : existing) {
            String rid = normalizeNonEmpty(entity.recordId);
            if (rid != null) {
                seenRecordIds.add(rid);
                if (entity.orderIndex >= MIN_EPOCH_MILLIS_THRESHOLD) {
                    String exactKey = buildMultisetKey(
                            normalizeBannerKey(entity.bannerType),
                            entity.orderIndex / 1000L,
                            entity.dropType
                    );
                    exactExistingCounts.compute(exactKey, (k, existingCount) -> (existingCount != null ? existingCount : 0) + 1);
                }
            }
        }

        List<ImportedPull> uniqueNew = new ArrayList<>();
        for (ImportedPull pull : sourceForGame) {
            String rid = normalizeNonEmpty(pull.getRecordId());
            if (rid != null) {
                if (seenRecordIds.contains(rid)) {
                    continue;
                }
                if (rid.startsWith(PaimonMoeLocalDataParser.PAIMON_RECORD_ID_PREFIX)) {
                    String exactKey = buildMultisetKey(
                            pull.getBannerType().getDbKey(),
                            pull.getTimestamp() / 1000L,
                            pull.getItemName()
                    );
                    Integer existingRemaining = exactExistingCounts.get(exactKey);
                    int remaining = existingRemaining != null ? existingRemaining : 0;
                    if (remaining > 0) {
                        exactExistingCounts.put(exactKey, remaining - 1);
                        seenRecordIds.add(rid);
                        continue;
                    }
                }
                seenRecordIds.add(rid);
                uniqueNew.add(pull);
            } else {
                uniqueNew.add(pull);
            }
        }
        return uniqueNew;
    }

    @NonNull
    private static String buildMultisetKey(@NonNull String bannerKey, long timestampSeconds, @Nullable String itemName) {
        return bannerKey + ":" + timestampSeconds + ":" + CatalogRepository.cleanKey(itemName);
    }

    @NonNull
    private List<Integer> findOverlappingManualIds(@NonNull List<PullEntity> existing,
                                                   @NonNull Set<String> affectedBanners,
                                                   long minTimestamp,
                                                   long maxTimestamp) {
        LocalDate minDate = toLocalDate(minTimestamp);
        LocalDate maxDate = toLocalDate(maxTimestamp);
        List<Integer> overlappingIds = new ArrayList<>();

        for (PullEntity entity : existing) {
            if (normalizeNonEmpty(entity.recordId) != null) {
                continue;
            }
            String bannerKey = normalizeBannerKey(entity.bannerType);
            if (!affectedBanners.contains(bannerKey)) {
                continue;
            }
            LocalDate entityDate = parseDateSafe(entity.dateTime);
            if (entityDate != null) {
                if (!entityDate.isBefore(minDate) && !entityDate.isAfter(maxDate)) {
                    overlappingIds.add(entity.id);
                }
            } else {
                long ts = resolveEntityTimestamp(entity);
                if (ts >= minTimestamp && ts <= maxTimestamp) {
                    overlappingIds.add(entity.id);
                }
            }
        }
        return overlappingIds;
    }

    private void sortChronologically(@NonNull List<MergeNode> nodes) {
        nodes.sort((a, b) -> {
            int tsCmp = Long.compare(a.sortTimestamp, b.sortTimestamp);
            if (tsCmp != 0) {
                return tsCmp;
            }
            int ridCmp = compareRecordIds(a.entity.recordId, b.entity.recordId);
            if (ridCmp != 0) {
                return ridCmp;
            }
            int idCmp = Integer.compare(a.entity.id, b.entity.id);
            if (idCmp != 0) {
                return idCmp;
            }
            return Integer.compare(a.originalOrder, b.originalOrder);
        });
    }

    private void recalculateBannerPityAndOrder(@NonNull GameType gameType,
                                               @NonNull String bannerKey,
                                               @NonNull List<MergeNode> chronologicalNodes) {
        BannerInfo bannerInfo = gameType.getBannerInfo(bannerKey);
        boolean bannerHas5050 = bannerInfo != null && bannerInfo.hasFiftyFifty();
        boolean guaranteed = false;

        for (MergeNode node : chronologicalNodes) {
            PullEntity entity = node.entity;
            entity.orderIndex = node.sortTimestamp;
            RareType rarity = RareType.from(entity.dropRare, gameType);

            if (rarity == RareType.LEGENDARY) {
                entity.isResetPity = true;
                if (bannerHas5050) {
                    PityStatus status = PityStatus.fromName(entity.pityStatus);
                    if (normalizeNonEmpty(entity.recordId) != null || status == PityStatus.NONE) {
                        boolean isStd = standardFiveStarChecker.isStandardFiveStar(gameType, entity.dropType);
                        if (isStd) {
                            status = PityStatus.LOSS_50_50;
                        } else {
                            status = guaranteed ? PityStatus.GUARANTEED : PityStatus.WIN_50_50;
                        }
                        entity.pityStatus = status.name();
                    }
                    if (status == PityStatus.LOSS_50_50) {
                        guaranteed = true;
                    } else if (status == PityStatus.WIN_50_50 || status == PityStatus.GUARANTEED) {
                        guaranteed = false;
                    }
                } else {
                    entity.pityStatus = PityStatus.NONE.name();
                }
            } else {
                entity.isResetPity = false;
                entity.pityStatus = PityStatus.NONE.name();
            }
        }
    }

    @NonNull
    private PullEntity toEntity(@NonNull GameType gameType, @NonNull ImportedPull pull) {
        PullEntity entity = new PullEntity();
        entity.gameType = gameType.getCode();
        entity.dateTime = toLocalDate(pull.getTimestamp()).toString();
        entity.dropRare = formatDisplayRank(pull.getRarity(), gameType);
        entity.dropType = pull.getItemName();
        entity.bannerType = pull.getBannerType().getDbKey();
        entity.isResetPity = pull.getRarity() == RareType.LEGENDARY;
        entity.pityStatus = PityStatus.NONE.name();
        entity.orderIndex = pull.getTimestamp();
        entity.recordId = normalizeNonEmpty(pull.getRecordId());
        entity.uid = normalizeNonEmpty(pull.getUid());
        entity.itemId = normalizeNonEmpty(pull.getItemId());
        return entity;
    }

    @NonNull
    private String formatDisplayRank(@NonNull RareType rarity, @NonNull GameType gameType) {
        if (context != null) {
            return rarity.getDisplayRank(gameType, context);
        }
        boolean usesRanks = (gameType == GameType.ZZZ || gameType == GameType.HI3);
        switch (rarity) {
            case LEGENDARY:
                return usesRanks ? "S" : "5★";
            case EPIC:
                return usesRanks ? "A" : "4★";
            case COMMON:
            default:
                return usesRanks ? "B" : "3★";
        }
    }

    private static long resolveEntityTimestamp(@NonNull PullEntity entity) {
        if (normalizeNonEmpty(entity.recordId) != null && entity.orderIndex >= MIN_EPOCH_MILLIS_THRESHOLD) {
            return entity.orderIndex;
        }
        LocalDate date = parseDateSafe(entity.dateTime);
        if (date != null) {
            return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        }
        return entity.orderIndex;
    }

    private static int compareRecordIds(@Nullable String a, @Nullable String b) {
        String na = normalizeNonEmpty(a);
        String nb = normalizeNonEmpty(b);
        if (na == null && nb == null) {
            return 0;
        }
        if (na == null) {
            return -1;
        }
        if (nb == null) {
            return 1;
        }
        if (na.startsWith(PaimonMoeLocalDataParser.PAIMON_RECORD_ID_PREFIX)
                && nb.startsWith(PaimonMoeLocalDataParser.PAIMON_RECORD_ID_PREFIX)) {
            return 0;
        }
        if (na.length() != nb.length() && isAllDigits(na) && isAllDigits(nb)) {
            return Integer.compare(na.length(), nb.length());
        }
        return na.compareTo(nb);
    }

    private static boolean isAllDigits(@NonNull String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return !s.isEmpty();
    }

    @NonNull
    private static LocalDate toLocalDate(long timestamp) {
        return Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    @Nullable
    private static LocalDate parseDateSafe(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    @NonNull
    private static String normalizeBannerKey(@Nullable String bannerType) {
        return (bannerType != null && !bannerType.trim().isEmpty())
                ? bannerType
                : BannerType.EVENT.getDbKey();
    }

    @Nullable
    private static String normalizeNonEmpty(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
