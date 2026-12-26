package ru.menshovanton.gachapoint.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import ru.menshovanton.gachapoint.data.db.entities.PullEntity;
import ru.menshovanton.gachapoint.data.exchange.WishMergeEngine;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;

public class WishMergeEngineTest {

    private static class InMemoryPullStore implements WishMergeEngine.PullStore {
        final List<PullEntity> rows = new ArrayList<>();
        final List<Integer> deleteBatchSizes = new ArrayList<>();
        int nextId = 1;
        int transactionCount = 0;
        boolean failOnInsert = false;

        PullEntity addExisting(PullEntity e) {
            e.id = nextId++;
            rows.add(e);
            return e;
        }

        private PullEntity copyEntity(PullEntity row) {
            PullEntity copy = new PullEntity(row.gameType, row.dateTime, row.dropRare, row.dropType, row.bannerType, row.isResetPity, row.pityStatus, row.orderIndex);
            copy.id = row.id;
            copy.recordId = row.recordId;
            copy.uid = row.uid;
            copy.itemId = row.itemId;
            return copy;
        }

        @Override
        public List<PullEntity> getAllPullsForGame(int gameType) {
            List<PullEntity> out = new ArrayList<>();
            for (PullEntity row : rows) {
                if (row.gameType == gameType) {
                    PullEntity copy = new PullEntity(row.gameType, row.dateTime, row.dropRare, row.dropType, row.bannerType, row.isResetPity, row.pityStatus, row.orderIndex);
                    copy.id = row.id;
                    copy.recordId = row.recordId;
                    copy.uid = row.uid;
                    copy.itemId = row.itemId;
                    out.add(copy);
                }
            }
            out.sort(Comparator.comparingLong((PullEntity p) -> p.orderIndex).thenComparingInt(p -> p.id));
            return out;
        }

        @Override
        public void deletePullsBatch(List<Integer> ids) {
            deleteBatchSizes.add(ids.size());
            Set<Integer> toDelete = new HashSet<>(ids);
            rows.removeIf(r -> toDelete.contains(r.id));
        }

        @Override
        public void updateAll(List<PullEntity> pulls) {
            for (PullEntity updated : pulls) {
                for (int i = 0; i < rows.size(); i++) {
                    if (rows.get(i).id == updated.id) {
                        rows.set(i, updated);
                        break;
                    }
                }
            }
        }

        @Override
        public void insertAll(List<PullEntity> pulls) {
            if (failOnInsert) {
                throw new IllegalStateException("Simulated insert failure");
            }
            for (PullEntity p : pulls) {
                p.id = nextId++;
                rows.add(p);
            }
        }

        @Override
        public void runInTransaction(Runnable action) {
            transactionCount++;
            List<PullEntity> snapshot = new ArrayList<>(rows.size());
            for (PullEntity row : rows) {
                snapshot.add(copyEntity(row));
            }
            int savedNextId = nextId;
            try {
                action.run();
            } catch (RuntimeException e) {
                rows.clear();
                rows.addAll(snapshot);
                nextId = savedNextId;
                throw e;
            }
        }
    }

    private static long millisAt(int year, int month, int day, int hour) {
        return LocalDate.of(year, month, day).atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    @Test
    public void preview_countsDuplicatesAndManualOverlapsAccurately() {
        InMemoryPullStore store = new InMemoryPullStore();

        PullEntity existingImported = new PullEntity(GameType.GENSHIN.getCode(), "2026-05-01", "3★", "Debate Club", BannerType.EVENT.getDbKey(), false, "NONE", millisAt(2026, 5, 1, 10));
        existingImported.recordId = "1001";
        store.addExisting(existingImported);

        store.addExisting(new PullEntity(GameType.GENSHIN.getCode(), "2026-05-02", "4★", "Bennett", BannerType.EVENT.getDbKey(), false, "NONE", 2L));
        store.addExisting(new PullEntity(GameType.GENSHIN.getCode(), "2026-04-01", "3★", "Slingshot", BannerType.EVENT.getDbKey(), false, "NONE", 3L));
        store.addExisting(new PullEntity(GameType.GENSHIN.getCode(), "2026-05-02", "3★", "Thrilling Tales", BannerType.STANDARD.getDbKey(), false, "NONE", 4L));

        WishMergeEngine engine = new WishMergeEngine(store, (g, name) -> "Diluc".equals(name), null);

        List<WishMergeEngine.ImportedPull> source = Arrays.asList(
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "1001", "700001", "11", "Debate Club", RareType.COMMON, millisAt(2026, 5, 1, 10)),
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "1002", "700001", "12", "Diluc", RareType.LEGENDARY, millisAt(2026, 5, 2, 12)),
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "1002", "700001", "12", "Diluc", RareType.LEGENDARY, millisAt(2026, 5, 2, 12)),
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "1003", "700001", "13", "Furina", RareType.LEGENDARY, millisAt(2026, 5, 5, 15))
        );

        WishMergeEngine.ImportPreview preview = engine.preview(GameType.GENSHIN, source);

        assertEquals(4, preview.getTotalInSource());
        assertEquals(2, preview.getNewUniqueCount());
        assertEquals(2, preview.getDuplicateCount());
        assertEquals(1, preview.getOverlappingManualCount());
        assertEquals(0, store.transactionCount);
    }

    @Test
    public void commit_replacesOverlapSortsChronologicallyAndRecalculatesFiftyFifty() {
        InMemoryPullStore store = new InMemoryPullStore();
        PullEntity overlapManual = store.addExisting(new PullEntity(GameType.GENSHIN.getCode(), "2026-05-02", "4★", "ManualOverlap", BannerType.EVENT.getDbKey(), false, "NONE", 9999999999999L));
        PullEntity olderManual = store.addExisting(new PullEntity(GameType.GENSHIN.getCode(), "2026-04-10", "5★", "Keqing", BannerType.EVENT.getDbKey(), true, "LOSS_50_50", 9999999999998L));

        WishMergeEngine engine = new WishMergeEngine(store, (g, name) -> "Diluc".equals(name) || "Keqing".equals(name), null);

        long sameTime = millisAt(2026, 5, 2, 12);
        List<WishMergeEngine.ImportedPull> source = Arrays.asList(
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "2002", "700001", "102", "Neuvillette", RareType.LEGENDARY, sameTime),
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "2001", "700001", "101", "Furina", RareType.LEGENDARY, sameTime),
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "2003", "700001", "103", "Diluc", RareType.LEGENDARY, millisAt(2026, 5, 3, 12)),
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.STANDARD, "3001", "700001", "103", "Diluc", RareType.LEGENDARY, millisAt(2026, 5, 3, 14))
        );

        WishMergeEngine.ImportResult result = engine.commit(GameType.GENSHIN, source, true);

        assertEquals(1, store.transactionCount);
        assertEquals(4, result.getAddedCount());
        assertEquals(1, result.getRemovedManualCount());
        assertEquals(0, result.getDuplicateCount());

        List<PullEntity> eventPulls = new ArrayList<>();
        List<PullEntity> stdPulls = new ArrayList<>();
        for (PullEntity e : store.getAllPullsForGame(GameType.GENSHIN.getCode())) {
            assertNotEquals(e.id, overlapManual.id);
            if (BannerType.EVENT.getDbKey().equals(e.bannerType)) {
                eventPulls.add(e);
            } else if (BannerType.STANDARD.getDbKey().equals(e.bannerType)) {
                stdPulls.add(e);
            }
        }

        assertEquals(4, eventPulls.size());
        assertEquals(olderManual.id, eventPulls.get(0).id);
        assertEquals("LOSS_50_50", eventPulls.get(0).pityStatus);

        assertEquals("2001", eventPulls.get(1).recordId);
        assertEquals("GUARANTEED", eventPulls.get(1).pityStatus);

        assertEquals("2002", eventPulls.get(2).recordId);
        assertEquals("WIN_50_50", eventPulls.get(2).pityStatus);

        assertEquals("2003", eventPulls.get(3).recordId);
        assertEquals("LOSS_50_50", eventPulls.get(3).pityStatus);

        assertEquals(1, stdPulls.size());
        assertEquals("NONE", stdPulls.get(0).pityStatus);
        assertTrue(stdPulls.get(0).isResetPity);
    }

    @Test
    public void commit_whenReplaceOverlapFalse_keepsManualPulls() {
        InMemoryPullStore store = new InMemoryPullStore();
        store.addExisting(new PullEntity(GameType.HSR.getCode(), "2026-06-01", "4★", "Tingyun", BannerType.EVENT.getDbKey(), false, "NONE", 10L));

        WishMergeEngine engine = new WishMergeEngine(store, (g, name) -> false, null);
        List<WishMergeEngine.ImportedPull> source = Collections.singletonList(
                new WishMergeEngine.ImportedPull(GameType.HSR, BannerType.EVENT, "5001", "800001", "1205", "Blade", RareType.LEGENDARY, millisAt(2026, 6, 1, 18))
        );

        WishMergeEngine.ImportResult result = engine.commit(GameType.HSR, source, false);

        assertEquals(1, result.getAddedCount());
        assertEquals(0, result.getRemovedManualCount());
        assertEquals(2, store.getAllPullsForGame(GameType.HSR.getCode()).size());
    }

    @Test
    public void previewAndCommit_nullRecordIds_areNotDeduplicated() {
        InMemoryPullStore store = new InMemoryPullStore();
        WishMergeEngine engine = new WishMergeEngine(store, (g, name) -> false, null);

        List<WishMergeEngine.ImportedPull> source = Arrays.asList(
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, null, "700001", "11", "Debate Club", RareType.COMMON, millisAt(2026, 5, 1, 10)),
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, null, "700001", "11", "Debate Club", RareType.COMMON, millisAt(2026, 5, 1, 11))
        );

        WishMergeEngine.ImportPreview preview = engine.preview(GameType.GENSHIN, source);
        assertEquals(2, preview.getNewUniqueCount());
        assertEquals(0, preview.getDuplicateCount());

        WishMergeEngine.ImportResult result = engine.commit(GameType.GENSHIN, source, false);
        assertEquals(2, result.getAddedCount());
        assertEquals(0, result.getDuplicateCount());
        assertEquals(2, store.getAllPullsForGame(GameType.GENSHIN.getCode()).size());
    }

    @Test
    public void commit_duplicatesWithinSameImportFile_keepsFirstAndCountsDuplicates() {
        InMemoryPullStore store = new InMemoryPullStore();
        WishMergeEngine engine = new WishMergeEngine(store, (g, name) -> false, null);

        long ts = millisAt(2026, 5, 1, 12);
        List<WishMergeEngine.ImportedPull> source = Arrays.asList(
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "777", "700001", "101", "Furina", RareType.LEGENDARY, ts),
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "777", "700001", "101", "Furina", RareType.LEGENDARY, ts),
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "777", "700001", "101", "Furina", RareType.LEGENDARY, ts)
        );

        WishMergeEngine.ImportResult result = engine.commit(GameType.GENSHIN, source, false);
        assertEquals(1, result.getAddedCount());
        assertEquals(2, result.getDuplicateCount());
        assertEquals(1, store.getAllPullsForGame(GameType.GENSHIN.getCode()).size());
    }

    @Test
    public void commit_largeOverlapOver500_deletesInBatchesOf500() {
        InMemoryPullStore store = new InMemoryPullStore();
        for (int i = 0; i < 1150; i++) {
            store.addExisting(new PullEntity(GameType.GENSHIN.getCode(), "2026-05-02", "3★", "Manual " + i, BannerType.EVENT.getDbKey(), false, "NONE", i + 1L));
        }

        WishMergeEngine engine = new WishMergeEngine(store, (g, name) -> false, null);
        List<WishMergeEngine.ImportedPull> source = Collections.singletonList(
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "9001", "700001", "11", "Slingshot", RareType.COMMON, millisAt(2026, 5, 2, 12))
        );

        WishMergeEngine.ImportResult result = engine.commit(GameType.GENSHIN, source, true);
        assertEquals(1150, result.getRemovedManualCount());
        assertEquals(Arrays.asList(500, 500, 150), store.deleteBatchSizes);
        assertEquals(1, store.getAllPullsForGame(GameType.GENSHIN.getCode()).size());
    }

    @Test
    public void commit_transactionFailure_rollsBackAndRethrows() {
        InMemoryPullStore store = new InMemoryPullStore();
        PullEntity existing = store.addExisting(new PullEntity(GameType.GENSHIN.getCode(), "2026-05-02", "4★", "Manual", BannerType.EVENT.getDbKey(), false, "NONE", 10L));
        store.failOnInsert = true;

        WishMergeEngine engine = new WishMergeEngine(store, (g, name) -> false, null);
        List<WishMergeEngine.ImportedPull> source = Collections.singletonList(
                new WishMergeEngine.ImportedPull(GameType.GENSHIN, BannerType.EVENT, "9002", "700001", "11", "Furina", RareType.LEGENDARY, millisAt(2026, 5, 2, 12))
        );

        try {
            engine.commit(GameType.GENSHIN, source, true);
        } catch (IllegalStateException expected) {
            assertEquals("Simulated insert failure", expected.getMessage());
        }

        List<PullEntity> remaining = store.getAllPullsForGame(GameType.GENSHIN.getCode());
        assertEquals(1, remaining.size());
        assertEquals(existing.id, remaining.get(0).id);
    }
}
