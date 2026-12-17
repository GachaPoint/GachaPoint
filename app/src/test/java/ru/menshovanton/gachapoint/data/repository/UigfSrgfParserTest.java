package ru.menshovanton.gachapoint.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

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
        assertNotNull(parsedZzz.getPulls().get(0).getRecordId());
        assertTrue(parsedZzz.getPulls().get(0).getRecordId().matches("\\d+"));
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
}
