package ru.menshovanton.gachapoint.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import ru.menshovanton.gachapoint.data.exchange.UigfSrgfExporter;
import ru.menshovanton.gachapoint.data.exchange.UigfSrgfParser;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.Pull;

public class UigfSrgfParserTest {

    @Test
    public void parse_uigfV3Genshin_parsesUidBannersAndRarities() throws Exception {
        String json = "{"
                + "\"info\":{\"uid\":\"700123456\",\"uigf_version\":\"v3.0\"},"
                + "\"list\":["
                + "{\"id\":\"1001\",\"uigf_gacha_type\":\"301\",\"gacha_type\":\"400\",\"item_id\":\"10000089\",\"name\":\"Furina\",\"rank_type\":\"5\",\"time\":\"2026-05-01 12:30:00\"},"
                + "{\"id\":\"1002\",\"uigf_gacha_type\":\"302\",\"item_id\":\"15513\",\"name\":\"Splendor of Tranquil Waters\",\"rank_type\":\"5\",\"time\":\"2026-05-01 12:31:00\"},"
                + "{\"id\":\"1003\",\"gacha_type\":\"500\",\"name\":\"Jean\",\"rank_type\":\"4\",\"time\":\"2026-05-02 10:00:00\"}"
                + "]"
                + "}";

        UigfSrgfParser parser = new UigfSrgfParser(null);
        UigfSrgfParser.ParseResult result = parser.parse(json, GameType.GENSHIN);

        assertEquals(GameType.GENSHIN, result.getGameType());
        assertEquals("700123456", result.getUid());
        assertEquals(3, result.getPulls().size());
        assertEquals(BannerType.EVENT, result.getPulls().get(0).getBannerType());
        assertEquals(RareType.LEGENDARY, result.getPulls().get(0).getRarity());
        assertEquals("Furina", result.getPulls().get(0).getItemName());
        assertEquals(BannerType.WEAPON, result.getPulls().get(1).getBannerType());
        assertEquals(BannerType.CHRONICLE, result.getPulls().get(2).getBannerType());
        assertEquals(RareType.EPIC, result.getPulls().get(2).getRarity());
    }

    @Test
    public void parse_srgfV1Hsr_parsesUidAndCollabBanner() throws Exception {
        String json = "{"
                + "\"info\":{\"uid\":\"800987654\",\"srgf_version\":\"v1.0\"},"
                + "\"list\":["
                + "{\"id\":\"2001\",\"gacha_type\":\"11\",\"item_id\":\"1308\",\"name\":\"Acheron\",\"rank_type\":\"5\",\"time\":\"2026-04-10 15:00:00\"},"
                + "{\"id\":\"2002\",\"gacha_type\":\"21\",\"item_id\":\"1401\",\"name\":\"Saber\",\"rank_type\":\"5\",\"time\":\"2026-04-10 15:05:00\"}"
                + "]"
                + "}";

        UigfSrgfParser parser = new UigfSrgfParser(null);
        UigfSrgfParser.ParseResult result = parser.parse(json, GameType.HSR);

        assertEquals(GameType.HSR, result.getGameType());
        assertEquals("800987654", result.getUid());
        assertEquals(2, result.getPulls().size());
        assertEquals(BannerType.EVENT, result.getPulls().get(0).getBannerType());
        assertEquals(BannerType.CHRONICLE, result.getPulls().get(1).getBannerType());
    }

    @Test
    public void parse_uigfV4Zzz_handlesShiftedRarityAndBangbooBanner() throws Exception {
        String json = "{"
                + "\"info\":{\"version\":\"v4.0\"},"
                + "\"nap\":[{\"uid\":\"130011223\",\"list\":["
                + "{\"id\":\"3001\",\"gacha_type\":\"2\",\"item_id\":\"1091\",\"name\":\"Ellen\",\"rank_type\":\"4\",\"time\":\"2026-05-05 18:00:00\"},"
                + "{\"id\":\"3002\",\"gacha_type\":\"5\",\"item_id\":\"5001\",\"name\":\"Sharkboo\",\"rank_type\":\"3\",\"time\":\"2026-05-05 18:01:00\"},"
                + "{\"id\":\"3003\",\"gacha_type\":\"1\",\"item_id\":\"2001\",\"name\":\"W-Engine\",\"rank_type\":\"2\",\"time\":\"2026-05-05 18:02:00\"}"
                + "]}]"
                + "}";

        UigfSrgfParser parser = new UigfSrgfParser(null);
        UigfSrgfParser.ParseResult result = parser.parse(json, GameType.ZZZ);

        assertEquals(GameType.ZZZ, result.getGameType());
        assertEquals("130011223", result.getUid());
        assertEquals(3, result.getPulls().size());
        assertEquals(BannerType.EVENT, result.getPulls().get(0).getBannerType());
        assertEquals(RareType.LEGENDARY, result.getPulls().get(0).getRarity());
        assertEquals(BannerType.BANGBOO, result.getPulls().get(1).getBannerType());
        assertEquals(RareType.EPIC, result.getPulls().get(1).getRarity());
        assertEquals(BannerType.STANDARD, result.getPulls().get(2).getBannerType());
        assertEquals(RareType.COMMON, result.getPulls().get(2).getRarity());
    }

    @Test
    public void parse_invalidOrEmptyFiles_throwsParseException() {
        UigfSrgfParser parser = new UigfSrgfParser(null);

        try {
            parser.parse("not a json", GameType.GENSHIN);
            fail("Expected ParseException for invalid JSON");
        } catch (UigfSrgfParser.ParseException e) {
            assertNotNull(e.getMessage());
        }

        try {
            parser.parse("{\"foo\":\"bar\"}", GameType.GENSHIN);
            fail("Expected ParseException for unsupported format");
        } catch (UigfSrgfParser.ParseException e) {
            assertNotNull(e.getMessage());
        }

        try {
            parser.parse("{\"info\":{\"uid\":\"123\",\"uigf_version\":\"v3.0\"},\"list\":[]}", GameType.GENSHIN);
            fail("Expected ParseException for empty list");
        } catch (UigfSrgfParser.ParseException e) {
            assertNotNull(e.getMessage());
        }
    }

    @Test
    public void exporterAndParser_roundTrip_generatesMonotonicIdsForManualPulls() throws Exception {
        UigfSrgfExporter exporter = new UigfSrgfExporter();
        UigfSrgfParser parser = new UigfSrgfParser(null);

        List<Pull> pulls = Arrays.asList(
                new Pull(1, "S", "Ellen", "2026-05-01", BannerType.EVENT.getDbKey(), true, PityStatus.WIN_50_50, 1777636800000L, null, "130099999", "1091"),
                new Pull(2, "A", "Sharkboo", "2026-05-02", BannerType.BANGBOO.getDbKey(), false, PityStatus.NONE, 1777723200000L, "99001", "130099999", "5001")
        );

        String exportedZzz = exporter.exportToJson(GameType.ZZZ, pulls, "ru-ru", "0.3.4");
        UigfSrgfParser.ParseResult parsedZzz = parser.parse(exportedZzz, GameType.ZZZ);

        assertEquals(GameType.ZZZ, parsedZzz.getGameType());
        assertEquals("130099999", parsedZzz.getUid());
        assertEquals(2, parsedZzz.getPulls().size());
        String firstRecordId = parsedZzz.getPulls().get(0).getRecordId();
        assertNotNull(firstRecordId);
        assertTrue(firstRecordId.matches("\\d+"));
        assertEquals("99001", parsedZzz.getPulls().get(1).getRecordId());
        assertEquals(RareType.LEGENDARY, parsedZzz.getPulls().get(0).getRarity());
        assertEquals(BannerType.BANGBOO, parsedZzz.getPulls().get(1).getBannerType());
    }

    @Test
    public void parse_explicitJsonNullFields_areTreatedAsNullInsteadOfLiteralNull() throws Exception {
        String json = "{"
                + "\"info\":{\"uid\":null,\"uigf_version\":\"v3.0\"},"
                + "\"list\":["
                + "{\"id\":null,\"uid\":null,\"item_id\":null,\"gacha_type\":\"301\",\"name\":\"Diluc\",\"rank_type\":\"5\",\"time\":\"2026-05-01 12:30:00\"}"
                + "]"
                + "}";

        UigfSrgfParser parser = new UigfSrgfParser(null);
        UigfSrgfParser.ParseResult result = parser.parse(json, GameType.GENSHIN);

        assertNull(result.getUid());
        assertEquals(1, result.getPulls().size());
        assertNull(result.getPulls().get(0).getRecordId());
        assertNull(result.getPulls().get(0).getItemId());
        assertNull(result.getPulls().get(0).getUid());
        assertEquals("Diluc", result.getPulls().get(0).getItemName());
    }

    @Test
    public void streamRoundTrip_largeDataset_preservesAllPulls() throws Exception {
        UigfSrgfExporter exporter = new UigfSrgfExporter();
        UigfSrgfParser parser = new UigfSrgfParser(null);

        int count = 1200;
        List<Pull> pulls = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            pulls.add(new Pull(
                    i + 1,
                    i % 10 == 0 ? "4★" : "3★",
                    "Item " + i,
                    "2026-05-01",
                    BannerType.EVENT.getDbKey(),
                    false,
                    PityStatus.NONE,
                    1777636800000L + i * 1000L,
                    String.valueOf(100000 + i),
                    "700555666",
                    String.valueOf(2000 + i)
            ));
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        exporter.exportToStream(GameType.GENSHIN, pulls, "en-us", "0.4.4", out);

        ByteArrayInputStream in = new ByteArrayInputStream(out.toByteArray());
        UigfSrgfParser.ParseResult parsed = parser.parse(in, GameType.GENSHIN);

        assertEquals(GameType.GENSHIN, parsed.getGameType());
        assertEquals("700555666", parsed.getUid());
        assertEquals(count, parsed.getPulls().size());
        assertEquals("100000", parsed.getPulls().get(0).getRecordId());
        assertEquals("Item 0", parsed.getPulls().get(0).getItemName());
        assertEquals("101199", parsed.getPulls().get(count - 1).getRecordId());
        assertEquals("Item " + (count - 1), parsed.getPulls().get(count - 1).getItemName());
    }

    @Test
    public void parseStream_listBeforeInfoAndV4UidAfterList_parsesCorrectly() throws Exception {
        String legacyListFirst = "{"
                + "\"list\":[{\"id\":\"501\",\"gacha_type\":\"302\",\"name\":\"Mistsplitter\",\"rank_type\":\"5\",\"time\":\"2026-05-01 10:00:00\"}],"
                + "\"info\":{\"uid\":\"700111222\",\"uigf_version\":\"v3.0\"}"
                + "}";
        String v4UidAfterList = "{"
                + "\"info\":{\"version\":\"v4.0\"},"
                + "\"hkrpg\":[{\"list\":[{\"id\":\"601\",\"gacha_type\":\"11\",\"name\":\"Firefly\",\"rank_type\":\"5\",\"time\":\"2026-05-02 10:00:00\"}],\"uid\":\"800333444\"}]"
                + "}";

        UigfSrgfParser parser = new UigfSrgfParser(null);

        UigfSrgfParser.ParseResult legacyRes = parser.parse(
                new ByteArrayInputStream(legacyListFirst.getBytes(StandardCharsets.UTF_8)), GameType.GENSHIN);
        assertEquals(GameType.GENSHIN, legacyRes.getGameType());
        assertEquals("700111222", legacyRes.getUid());
        assertEquals(1, legacyRes.getPulls().size());
        assertEquals(BannerType.WEAPON, legacyRes.getPulls().get(0).getBannerType());

        UigfSrgfParser.ParseResult v4Res = parser.parse(
                new ByteArrayInputStream(v4UidAfterList.getBytes(StandardCharsets.UTF_8)), GameType.HSR);
        assertEquals(GameType.HSR, v4Res.getGameType());
        assertEquals("800333444", v4Res.getUid());
        assertEquals(1, v4Res.getPulls().size());
        assertEquals("800333444", v4Res.getPulls().get(0).getUid());
        assertEquals("Firefly", v4Res.getPulls().get(0).getItemName());
    }

    @Test
    public void parseStream_paimonMoeAndInvalidRoot_behaveAsExpected() throws Exception {
        String paimonJson = "{"
                + "\"wish-counter-character-event\":{\"pulls\":[{\"id\":\"furina\",\"time\":\"2026-05-01 12:00:00\",\"type\":\"character\"}]}"
                + "}";
        UigfSrgfParser parser = new UigfSrgfParser(null);
        UigfSrgfParser.ParseResult paimonRes = parser.parse(
                new ByteArrayInputStream(paimonJson.getBytes(StandardCharsets.UTF_8)), GameType.GENSHIN);
        assertEquals(GameType.GENSHIN, paimonRes.getGameType());
        assertEquals(1, paimonRes.getPulls().size());

        try {
            parser.parse(new ByteArrayInputStream("[1,2,3]".getBytes(StandardCharsets.UTF_8)), GameType.GENSHIN);
            fail("Expected ParseException for non-object JSON root");
        } catch (UigfSrgfParser.ParseException e) {
            assertNotNull(e.getMessage());
        }
    }
}
