package ru.menshovanton.gachapoint.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import androidx.annotation.NonNull;

import org.junit.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ru.menshovanton.gachapoint.data.db.entities.PullEntity;
import ru.menshovanton.gachapoint.data.exchange.PaimonMoeLocalDataParser;
import ru.menshovanton.gachapoint.data.exchange.UigfSrgfParser;
import ru.menshovanton.gachapoint.data.exchange.WishMergeEngine;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;

public class PaimonMoeLocalDataParserTest {

    private static class FakeCatalog implements PaimonMoeLocalDataParser.ItemLookup {
        private final Map<String, CatalogItem> byCleanKey = new HashMap<>();

        FakeCatalog add(String nameRu, String nameEn, String rarity, String type, boolean isStandard) {
            CatalogItem item = new CatalogItem(nameEn, nameRu, nameEn, rarity, type, isStandard, null);
            byCleanKey.put(CatalogRepository.cleanKey(nameEn), item);
            byCleanKey.put(CatalogRepository.cleanKey(nameRu), item);
            return this;
        }

        @Override
        public CatalogItem findBySlug(@NonNull GameType gameType, @NonNull String slug) {
            if (gameType != GameType.GENSHIN) {
                return null;
            }
            return byCleanKey.get(CatalogRepository.cleanKey(slug));
        }
    }

    private static class InMemoryPullStore implements WishMergeEngine.PullStore {
        final List<PullEntity> rows = new ArrayList<>();
        int nextId = 1;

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
            for (PullEntity p : pulls) {
                p.id = nextId++;
                rows.add(p);
            }
        }

        @Override
        public void runInTransaction(Runnable action) {
            action.run();
        }
    }

    private static FakeCatalog defaultCatalog() {
        return new FakeCatalog()
                .add("Фурина", "Furina", "5★", "CHARACTER", false)
                .add("Алёша", "Alyosha", "4★", "CHARACTER", true)
                .add("Драконий рык", "Lion's Roar", "4★", "WEAPON", true)
                .add("Церемониальные мемуары", "Sacrificial Fragments", "4★", "WEAPON", true)
                .add("Дождерез", "Rainslasher", "4★", "WEAPON", true)
                .add("Блеск тихих вод", "Splendor of Tranquil Waters", "5★", "WEAPON", false)
                .add("Дилюк", "Diluc", "5★", "CHARACTER", true);
    }

    private static long millisAt() {
        return LocalDateTime.of(2026, 5, 10, 15, 30, 45).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    @Test
    public void parse_eventWeaponStandard_mapsBannersAndIgnoresServiceKeys() throws Exception {
        String json = "{"
                + "\"ar\":60,\"wl\":9,\"server\":\"os_euro\",\"wish-uid\":\"700111222\","
                + "\"todos\":[],\"converted\":true,\"update-time\":123456,\"collectables-updated\":true,"
                + "\"characters\":{\"furina\":{\"manual\":1}},\"weapons\":{\"lions_roar\":{\"manual\":1}},"
                + "\"wish-counter-setting\":{\"firstTime\":false,\"manualInput\":false},"
                + "\"wish-counter-character-event\":{\"total\":2,\"legendary\":10,\"rare\":1,\"guaranteed\":true,\"rateoff\":true,\"pulls\":["
                + "{\"type\":\"character\",\"code\":\"301\",\"id\":\"furina\",\"time\":\"2026-05-01 12:00:00\",\"pity\":75,\"rate\":1},"
                + "{\"type\":\"weapon\",\"code\":\"400\",\"id\":\"lions_roar\",\"time\":\"2026-05-01 12:00:01\",\"pity\":1,\"rate\":0}"
                + "]},"
                + "\"wish-counter-weapon-event\":{\"total\":1,\"legendary\":0,\"rare\":0,\"pulls\":["
                + "{\"type\":\"weapon\",\"code\":\"302\",\"id\":\"splendor_of_tranquil_waters\",\"time\":\"2026-05-02 10:00:00\",\"pity\":65,\"rate\":1}"
                + "]},"
                + "\"wish-counter-standard\":{\"total\":1,\"legendary\":1,\"rare\":1,\"pulls\":["
                + "{\"type\":\"character\",\"code\":\"200\",\"id\":\"diluc\",\"time\":\"2026-05-03 08:30:00\",\"pity\":40}"
                + "]}"
                + "}";

        UigfSrgfParser parser = new UigfSrgfParser(null, defaultCatalog());
        UigfSrgfParser.ParseResult result = parser.parse(json, GameType.GENSHIN);

        assertEquals(GameType.GENSHIN, result.getGameType());
        assertNull(result.getUid());
        assertEquals(0, result.getUnrecognizedCount());
        assertEquals(4, result.getPulls().size());

        assertEquals(BannerType.EVENT, result.getPulls().get(0).getBannerType());
        assertEquals("Furina", result.getPulls().get(0).getItemName());
        assertEquals(RareType.LEGENDARY, result.getPulls().get(0).getRarity());

        assertEquals(BannerType.EVENT, result.getPulls().get(1).getBannerType());
        assertEquals("Lion's Roar", result.getPulls().get(1).getItemName());
        assertEquals(RareType.EPIC, result.getPulls().get(1).getRarity());

        assertEquals(BannerType.WEAPON, result.getPulls().get(2).getBannerType());
        assertEquals("Splendor of Tranquil Waters", result.getPulls().get(2).getItemName());
        assertEquals(RareType.LEGENDARY, result.getPulls().get(2).getRarity());

        assertEquals(BannerType.STANDARD, result.getPulls().get(3).getBannerType());
        assertEquals("Diluc", result.getPulls().get(3).getItemName());
        assertEquals(RareType.LEGENDARY, result.getPulls().get(3).getRarity());
    }

    @Test
    public void parse_serializedStringSectionAndUnknownSlug_parsesSafelyWithoutDropping() throws Exception {
        String json = getJson();

        UigfSrgfParser parser = new UigfSrgfParser(null, defaultCatalog());
        UigfSrgfParser.ParseResult result = parser.parse(json, GameType.GENSHIN);

        assertEquals(2, result.getPulls().size());
        assertEquals("Клятва стрелка", result.getPulls().get(0).getItemName());
        assertEquals(RareType.COMMON, result.getPulls().get(0).getRarity());
        assertEquals("Breezeborne Refrain", result.getPulls().get(1).getItemName());
        assertEquals(RareType.COMMON, result.getPulls().get(1).getRarity());
        assertEquals("breezeborne_refrain", result.getPulls().get(1).getItemId());
        assertEquals(1, result.getUnrecognizedCount());
    }

    @NonNull
    private static String getJson() {
        String inner = "{\"total\":2,\"pulls\":["
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"sharpshooters_oath\",\"time\":\"2026-05-01 12:00:00\",\"pity\":1},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"breezeborne_refrain\",\"time\":\"2026-05-01 12:00:01\",\"pity\":1}"
                + "]}";
        return "{"
                + "\"wish-counter-setting\":{\"firstTime\":false},"
                + "\"wish-counter-character-event\":\"" + inner.replace("\"", "\\\"") + "\""
                + "}";
    }

    @Test
    public void parse_emptyExportWithMetadataOnly_throwsNoPullsError() {
        String json = "{"
                + "\"ar\":55,\"wl\":8,\"server\":\"os_euro\","
                + "\"wish-counter-setting\":{\"firstTime\":false},"
                + "\"characters\":{},\"weapons\":{}"
                + "}";

        UigfSrgfParser parser = new UigfSrgfParser(null, defaultCatalog());
        try {
            parser.parse(json, GameType.GENSHIN);
            fail("Expected ParseException for Paimon.moe export without pulls");
        } catch (UigfSrgfParser.ParseException e) {
            assertNotNull(e.getMessage());
            assertTrue(e.getMessage().toLowerCase().contains("wish history")
                    || e.getMessage().toLowerCase().contains("истории круток"));
        }
    }

    @Test
    public void parse_fourStarWithPityOne_preservesCatalogRarity() throws Exception {
        String json = "{"
                + "\"wish-counter-character-event\":{\"pulls\":["
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"sacrificial_fragments\",\"time\":\"2026-05-01 12:00:00\",\"pity\":1},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"rainslasher\",\"time\":\"2026-05-01 12:00:01\",\"pity\":1},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"unknown_3_star\",\"time\":\"2026-05-01 12:00:02\",\"pity\":1}"
                + "]}}";

        UigfSrgfParser parser = new UigfSrgfParser(null, defaultCatalog());
        UigfSrgfParser.ParseResult result = parser.parse(json, GameType.GENSHIN);

        assertEquals(3, result.getPulls().size());
        assertEquals(RareType.EPIC, result.getPulls().get(0).getRarity());
        assertEquals(RareType.EPIC, result.getPulls().get(1).getRarity());
        assertEquals(RareType.COMMON, result.getPulls().get(2).getRarity());
        assertEquals("Unknown 3 Star", result.getPulls().get(2).getItemName());
        assertEquals(1, result.getUnrecognizedCount());
    }

    @Test
    public void parseAndMerge_tenPullWithDuplicatesInSameSecond_keepsAllAndDeduplicatesOnReimport() throws Exception {
        String json = getString();

        UigfSrgfParser parser = new UigfSrgfParser(null, defaultCatalog());
        UigfSrgfParser.ParseResult parsed = parser.parse(json, GameType.GENSHIN);
        assertEquals(10, parsed.getPulls().size());

        InMemoryPullStore store = new InMemoryPullStore();
        WishMergeEngine engine = new WishMergeEngine(store, (g, name) -> "Diluc".equals(name), null);

        WishMergeEngine.ImportResult firstImport = engine.commit(GameType.GENSHIN, parsed.getPulls(), false);
        assertEquals(10, firstImport.getAddedCount());
        assertEquals(0, firstImport.getDuplicateCount());

        List<PullEntity> saved = store.getAllPullsForGame(GameType.GENSHIN.getCode());
        assertEquals(10, saved.size());
        assertEquals("Alyosha", saved.get(0).dropType);
        assertEquals("Лук ворона", saved.get(1).dropType);
        assertEquals("Дубина переговоров", saved.get(2).dropType);
        assertEquals("Клятва стрелка", saved.get(9).dropType);

        WishMergeEngine.ImportResult secondImport = engine.commit(GameType.GENSHIN, parsed.getPulls(), false);
        assertEquals(0, secondImport.getAddedCount());
        assertEquals(10, secondImport.getDuplicateCount());
        assertEquals(10, store.getAllPullsForGame(GameType.GENSHIN.getCode()).size());
    }

    @NonNull
    private static String getString() {
        String t = "2026-05-10 15:30:45";
        return "{"
                + "\"wish-counter-character-event\":{\"pulls\":["
                + "{\"type\":\"character\",\"code\":\"301\",\"id\":\"alyosha\",\"time\":\"" + t + "\",\"pity\":1},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"raven_bow\",\"time\":\"" + t + "\",\"pity\":1},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"debate_club\",\"time\":\"" + t + "\",\"pity\":1},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"raven_bow\",\"time\":\"" + t + "\",\"pity\":2},"
                + "{\"type\":\"character\",\"code\":\"301\",\"id\":\"alyosha\",\"time\":\"" + t + "\",\"pity\":1},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"debate_club\",\"time\":\"" + t + "\",\"pity\":1},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"harbinger_of_dawn\",\"time\":\"" + t + "\",\"pity\":2},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"raven_bow\",\"time\":\"" + t + "\",\"pity\":3},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"debate_club\",\"time\":\"" + t + "\",\"pity\":4},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"sharpshooters_oath\",\"time\":\"" + t + "\",\"pity\":5}"
                + "]}}";
    }

    @Test
    public void merge_existingGetGachaLogRecords_deduplicatesByMultiset() throws Exception {
        InMemoryPullStore store = new InMemoryPullStore();
        long ts = millisAt();
        PullEntity existing1 = new PullEntity(GameType.GENSHIN.getCode(), "2026-05-10", "3★", "Лук ворона", BannerType.EVENT.getDbKey(), false, "NONE", ts);
        existing1.recordId = "1700000000000000001";
        PullEntity existing2 = new PullEntity(GameType.GENSHIN.getCode(), "2026-05-10", "3★", "Лук ворона", BannerType.EVENT.getDbKey(), false, "NONE", ts);
        existing2.recordId = "1700000000000000002";
        store.rows.add(existing1);
        store.rows.add(existing2);
        existing1.id = 1;
        existing2.id = 2;
        store.nextId = 3;

        String json = "{"
                + "\"wish-counter-character-event\":{\"pulls\":["
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"raven_bow\",\"time\":\"2026-05-10 15:30:45\",\"pity\":1},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"raven_bow\",\"time\":\"2026-05-10 15:30:45\",\"pity\":2},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"raven_bow\",\"time\":\"2026-05-10 15:30:45\",\"pity\":3}"
                + "]}}";

        UigfSrgfParser parser = new UigfSrgfParser(null, defaultCatalog());
        UigfSrgfParser.ParseResult parsed = parser.parse(json, GameType.GENSHIN);

        WishMergeEngine engine = new WishMergeEngine(store, (g, name) -> false, null);
        WishMergeEngine.ImportResult result = engine.commit(GameType.GENSHIN, parsed.getPulls(), false);

        assertEquals(1, result.getAddedCount());
        assertEquals(2, result.getDuplicateCount());
        assertEquals(3, store.getAllPullsForGame(GameType.GENSHIN.getCode()).size());
    }

    @Test
    public void parse_standardThreeStarWeapons_resolveRuAndEnWithoutUnrecognizedIncrement() throws Exception {
        String json = "{"
                + "\"wish-counter-character-event\":{\"pulls\":["
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"sharpshooters_oath\",\"time\":\"2026-05-01 12:00:00\",\"pity\":1},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"harbinger_of_dawn\",\"time\":\"2026-05-01 12:00:01\",\"pity\":2},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"thrilling_tales_of_dragon_slayers\",\"time\":\"2026-05-01 12:00:02\",\"pity\":3},"
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"black_tassel\",\"time\":\"2026-05-01 12:00:03\",\"pity\":4}"
                + "]}}";

        UigfSrgfParser parser = new UigfSrgfParser(null, (g, slug) -> null);
        UigfSrgfParser.ParseResult result = parser.parse(json, GameType.GENSHIN);

        assertEquals(0, result.getUnrecognizedCount());
        assertEquals(4, result.getPulls().size());

        assertEquals("Клятва стрелка", result.getPulls().get(0).getItemName());
        assertEquals(RareType.COMMON, result.getPulls().get(0).getRarity());
        assertEquals("Предвестник зари", result.getPulls().get(1).getItemName());
        assertEquals(RareType.COMMON, result.getPulls().get(1).getRarity());
        assertEquals("Эпос о драконоборцах", result.getPulls().get(2).getItemName());
        assertEquals(RareType.COMMON, result.getPulls().get(2).getRarity());
        assertEquals("Чёрная кисть", result.getPulls().get(3).getItemName());
        assertEquals(RareType.COMMON, result.getPulls().get(3).getRarity());

        CatalogItem sharpshooter = PaimonMoeLocalDataParser.findStandardThreeStarWeapon("sharpshooters_oath");
        assertNotNull(sharpshooter);
        assertEquals("Клятва стрелка", sharpshooter.getNameRu());
        assertEquals("Sharpshooter's Oath", sharpshooter.getNameEn());

        CatalogItem harbinger = PaimonMoeLocalDataParser.findStandardThreeStarWeapon("harbinger_of_dawn");
        assertNotNull(harbinger);
        assertEquals("Предвестник зари", harbinger.getNameRu());
        assertEquals("Harbinger of Dawn", harbinger.getNameEn());

        CatalogItem thrillingTales = PaimonMoeLocalDataParser.findStandardThreeStarWeapon("thrilling_tales_of_dragon_slayers");
        assertNotNull(thrillingTales);
        assertEquals("Эпос о драконоборцах", thrillingTales.getNameRu());
        assertEquals("Thrilling Tales of Dragon Slayers", thrillingTales.getNameEn());

        CatalogItem blackTassel = PaimonMoeLocalDataParser.findStandardThreeStarWeapon("black_tassel");
        assertNotNull(blackTassel);
        assertEquals("Чёрная кисть", blackTassel.getNameRu());
        assertEquals("Black Tassel", blackTassel.getNameEn());
    }

    @Test
    public void merge_blackTasselYoAndYeNormalization_deduplicatesWithGetGachaLog() throws Exception {
        InMemoryPullStore store = new InMemoryPullStore();
        long ts = millisAt();
        PullEntity existing = new PullEntity(GameType.GENSHIN.getCode(), "2026-05-10", "3★", "Черная кисть", BannerType.EVENT.getDbKey(), false, "NONE", ts);
        existing.id = 1;
        existing.recordId = "1700000000000000010";
        store.rows.add(existing);
        store.nextId = 2;

        String json = "{"
                + "\"wish-counter-character-event\":{\"pulls\":["
                + "{\"type\":\"weapon\",\"code\":\"301\",\"id\":\"black_tassel\",\"time\":\"2026-05-10 15:30:45\",\"pity\":1}"
                + "]}}";

        UigfSrgfParser parser = new UigfSrgfParser(null, (g, slug) -> null);
        UigfSrgfParser.ParseResult parsed = parser.parse(json, GameType.GENSHIN);
        assertEquals(0, parsed.getUnrecognizedCount());
        assertEquals("Чёрная кисть", parsed.getPulls().get(0).getItemName());

        WishMergeEngine engine = new WishMergeEngine(store, (g, name) -> false, null);
        WishMergeEngine.ImportResult result = engine.commit(GameType.GENSHIN, parsed.getPulls(), false);

        assertEquals(0, result.getAddedCount());
        assertEquals(1, result.getDuplicateCount());
        assertEquals(1, store.getAllPullsForGame(GameType.GENSHIN.getCode()).size());
    }

    @Test
    public void parse_multiAccountRules() throws Exception {
        UigfSrgfParser parser = new UigfSrgfParser(null, defaultCatalog());

        String bothMainAndPrefixed = "{"
                + "\"wish-counter-character-event\":{\"pulls\":["
                + "{\"type\":\"character\",\"code\":\"301\",\"id\":\"furina\",\"time\":\"2026-05-01 12:00:00\",\"pity\":1}"
                + "]},"
                + "\"alt-wish-counter-character-event\":{\"pulls\":["
                + "{\"type\":\"character\",\"code\":\"301\",\"id\":\"diluc\",\"time\":\"2026-05-02 12:00:00\",\"pity\":1}"
                + "]}}";
        UigfSrgfParser.ParseResult mainResult = parser.parse(bothMainAndPrefixed, GameType.GENSHIN);
        assertEquals(1, mainResult.getPulls().size());
        assertEquals("Furina", mainResult.getPulls().get(0).getItemName());

        String singlePrefixOnly = "{"
                + "\"alt-wish-counter-beginners\":{\"pulls\":["
                + "{\"type\":\"character\",\"code\":\"100\",\"id\":\"diluc\",\"time\":\"2026-05-02 12:00:00\",\"pity\":1}"
                + "]}}";
        UigfSrgfParser.ParseResult singleResult = parser.parse(singlePrefixOnly, GameType.GENSHIN);
        assertEquals(1, singleResult.getPulls().size());
        assertEquals(BannerType.BEGINNER, singleResult.getPulls().get(0).getBannerType());

        String multiplePrefixesOnly = "{"
                + "\"acc1-wish-counter-character-event\":{\"pulls\":["
                + "{\"type\":\"character\",\"code\":\"301\",\"id\":\"furina\",\"time\":\"2026-05-01 12:00:00\",\"pity\":1}"
                + "]},"
                + "\"acc2-wish-counter-character-event\":{\"pulls\":["
                + "{\"type\":\"character\",\"code\":\"301\",\"id\":\"diluc\",\"time\":\"2026-05-02 12:00:00\",\"pity\":1}"
                + "]}}";
        try {
            parser.parse(multiplePrefixesOnly, GameType.GENSHIN);
            fail("Expected ParseException for multiple account prefixes");
        } catch (UigfSrgfParser.ParseException e) {
            assertNotNull(e.getMessage());
            assertTrue(e.getMessage().toLowerCase().contains("multiple accounts")
                    || e.getMessage().toLowerCase().contains("несколько аккаунтов"));
        }
    }

    @Test
    public void parse_unknownSuffix_fallsBackToFirstPullCode() throws Exception {
        String json = "{"
                + "\"wish-counter-custom-event\":{\"pulls\":["
                + "{\"type\":\"character\",\"code\":\"500\",\"id\":\"diluc\",\"time\":\"2026-05-01 12:00:00\",\"pity\":1}"
                + "]}}";

        UigfSrgfParser parser = new UigfSrgfParser(null, defaultCatalog());
        UigfSrgfParser.ParseResult result = parser.parse(json, GameType.GENSHIN);

        assertEquals(1, result.getPulls().size());
        assertEquals(BannerType.CHRONICLE, result.getPulls().get(0).getBannerType());
    }
}
