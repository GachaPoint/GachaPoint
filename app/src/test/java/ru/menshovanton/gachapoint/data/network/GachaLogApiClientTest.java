package ru.menshovanton.gachapoint.data.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

import androidx.annotation.NonNull;

import org.junit.Test;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.ArrayList;
import java.util.List;

import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;

public class GachaLogApiClientTest {

    @Test
    public void parseAndValidateUrl_extractsFromTextDetectsGamesAndReplacesLang() throws Exception {
        GachaLogApiClient client = new GachaLogApiClient(null, url -> "{}");

        String rawGenshin = "  Here is my link: https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey=abc%2B123%3D&lang=ja-jp&game_biz=hk4e_global thanks! ";
        GachaLogApiClient.ParsedGachaUrl parsedGenshin = client.parseAndValidateUrl(rawGenshin, "ru-ru");
        assertEquals(GameType.GENSHIN, parsedGenshin.getGameType());
        String builtGenshin = parsedGenshin.buildPageUrl(GachaLogApiClient.getBannerSpecs(GameType.GENSHIN).get(0), 1, "0");
        assertTrue(builtGenshin.contains("lang=ru-ru"));
        assertTrue(builtGenshin.contains("authkey=abc%2B123%3D"));
        assertTrue(builtGenshin.contains("gacha_type=301"));

        String rawBase64Url = "https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey_ver=1&sign_type=2&authkey=abc%2Bdef%2Fghi%3D%3D&lang=en&game_biz=hk4e_global#/log";
        GachaLogApiClient.ParsedGachaUrl parsedBase64 = client.parseAndValidateUrl(rawBase64Url, "ru-ru");
        String builtBase64 = parsedBase64.buildPageUrl(GachaLogApiClient.getBannerSpecs(GameType.GENSHIN).get(0), 1, "0");
        assertTrue(builtBase64.contains("authkey=abc%2Bdef%2Fghi%3D%3D"));
        assertTrue(builtBase64.contains("authkey_ver=1"));
        assertTrue(builtBase64.contains("sign_type=2"));
        assertTrue(builtBase64.contains("game_biz=hk4e_global"));
        assertTrue(builtBase64.contains("lang=ru-ru"));

        String rawHsrCn = "https://public-operation-hkrpg.mihoyo.com/common/gacha_record/api/getGachaLog?authkey=hsrKey&lang=zh-cn&game_biz=hkrpg_cn";
        GachaLogApiClient.ParsedGachaUrl parsedHsr = client.parseAndValidateUrl(rawHsrCn, "en-us");
        assertEquals(GameType.HSR, parsedHsr.getGameType());
        String builtHsrCollab = parsedHsr.buildPageUrl(GachaLogApiClient.getBannerSpecs(GameType.HSR).get(4), 1, "0");
        assertTrue(builtHsrCollab.contains("/common/gacha_record/api/getLdGachaLog?"));
        assertTrue(builtHsrCollab.contains("lang=en-us"));

        String rawZzz = "https://public-operation-nap-sg.hoyoverse.com/common/gacha_record/api/getGachaLog?authkey=zzzKey&game_biz=nap_global";
        GachaLogApiClient.ParsedGachaUrl parsedZzz = client.parseAndValidateUrl(rawZzz, "ru-ru");
        assertEquals(GameType.ZZZ, parsedZzz.getGameType());
        String builtZzz = parsedZzz.buildPageUrl(GachaLogApiClient.getBannerSpecs(GameType.ZZZ).get(0), 1, "0");
        assertTrue(builtZzz.contains("gacha_type=2"));
        assertTrue(builtZzz.contains("real_gacha_type=2"));
    }

    @Test
    public void parseAndValidateUrl_rejectsMissingAuthkeyAndUnsupportedGame() {
        GachaLogApiClient client = new GachaLogApiClient(null, url -> "{}");

        try {
            client.parseAndValidateUrl("https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?lang=en-us", "en-us");
            fail("Expected MISSING_AUTHKEY");
        } catch (GachaLogApiClient.ApiException e) {
            assertEquals(GachaLogApiClient.ErrorCode.MISSING_AUTHKEY, e.getErrorCode());
        }

        try {
            client.parseAndValidateUrl("https://example.com/gacha?authkey=123", "en-us");
            fail("Expected UNSUPPORTED_GAME");
        } catch (GachaLogApiClient.ApiException e) {
            assertEquals(GachaLogApiClient.ErrorCode.UNSUPPORTED_GAME, e.getErrorCode());
        }
    }

    @Test
    public void mapRankType_handlesZzzShiftedRarity() {
        assertEquals(RareType.LEGENDARY, GachaLogApiClient.mapRankType(GameType.ZZZ, "4"));
        assertEquals(RareType.EPIC, GachaLogApiClient.mapRankType(GameType.ZZZ, "3"));
        assertEquals(RareType.COMMON, GachaLogApiClient.mapRankType(GameType.ZZZ, "2"));

        assertEquals(RareType.LEGENDARY, GachaLogApiClient.mapRankType(GameType.GENSHIN, "5"));
        assertEquals(RareType.EPIC, GachaLogApiClient.mapRankType(GameType.GENSHIN, "4"));
        assertEquals(RareType.COMMON, GachaLogApiClient.mapRankType(GameType.GENSHIN, "3"));
    }

    @Test
    public void fetchHistory_skipsOptionalHsrCollabErrorAndParsesZzzPulls() throws Exception {
        GachaLogApiClient client = new GachaLogApiClient(null, url -> {
            if (url.contains("gacha_type=2&real_gacha_type=2")) {
                return "{\"retcode\":0,\"data\":{\"list\":[{\"id\":\"9001\",\"uid\":\"13000001\",\"item_id\":\"1091\",\"name\":\"Ellen\",\"rank_type\":\"4\",\"time\":\"2026-05-01 12:00:00\"}]}}";
            }
            return "{\"retcode\":0,\"data\":{\"list\":[]}}";
        });

        GachaLogApiClient.FetchResult result = client.fetchHistory(
                "https://public-operation-nap-sg.hoyoverse.com/common/gacha_record/api/getGachaLog?authkey=zzz123&game_biz=nap_global",
                new AtomicBoolean(false),
                null
        );

        assertEquals(GameType.ZZZ, result.getGameType());
        assertEquals("13000001", result.getUid());
        assertEquals(1, result.getPulls().size());
        assertEquals(RareType.LEGENDARY, result.getPulls().get(0).getRarity());
        assertEquals(BannerType.EVENT, result.getPulls().get(0).getBannerType());
        assertEquals("Ellen", result.getPulls().get(0).getItemName());
    }

    @Test
    public void parseAndValidateUrl_rejectsLookalikeAndInsecureUrls() {
        GachaLogApiClient client = new GachaLogApiClient(null, url -> "{}");
        String[] maliciousUrls = new String[]{
                "http://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey=123",
                "https://evil.com/hk4e/getGachaLog?authkey=123",
                "https://evil.com/gacha_info/api/getGachaLog?authkey=123&game_biz=hk4e_global",
                "https://public-operation-hk4e-sg.hoyoverse.com.evil.com/gacha_info/api/getGachaLog?authkey=123",
                "https://hoyoverse.com@evil.com/gacha_info/api/getGachaLog?authkey=123&game_biz=hk4e_global",
                "https://public-operation-hk4e-sg.hoyoverse.com:8443/gacha_info/api/getGachaLog?authkey=123",
                "https://public-operation-hk4e-sg.hoyoverse.com/login?authkey=123&game_biz=hk4e_global",
                "https://public-operation-hk4e-sg.hoyoverse.com/../getGachaLog?authkey=123"
        };

        for (String url : maliciousUrls) {
            try {
                client.parseAndValidateUrl(url, "en-us");
                fail("Expected INVALID_URL for: " + url);
            } catch (GachaLogApiClient.ApiException e) {
                assertEquals("Unexpected error for " + url, GachaLogApiClient.ErrorCode.INVALID_URL, e.getErrorCode());
            }
        }
    }

    @Test
    public void fetchHistory_mapsApiNetworkAndMalformedResponseErrorsAccurately() {
        String validUrl = "https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey=abc&game_biz=hk4e_global";

        assertFetchError(validUrl, url -> "{\"retcode\":-101}", GachaLogApiClient.ErrorCode.AUTHKEY_EXPIRED);
        assertFetchError(validUrl, url -> "{\"retcode\":-100}", GachaLogApiClient.ErrorCode.INVALID_URL);
        assertFetchError(validUrl, url -> "{}", GachaLogApiClient.ErrorCode.API_ERROR);
        assertFetchError(validUrl, url -> "<html>502 Bad Gateway</html>", GachaLogApiClient.ErrorCode.API_ERROR);
        assertFetchError(validUrl, url -> {
            throw new IOException("timeout");
        }, GachaLogApiClient.ErrorCode.NETWORK_ERROR);
    }

    @Test
    public void fetchHistory_handlesMalformedItemFieldTypesSafely() throws Exception {
        String validUrl = "https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey=abc&game_biz=hk4e_global";
        GachaLogApiClient client = new GachaLogApiClient(null, url -> {
            if (url.contains("gacha_type=301")) {
                return "{\"retcode\":0,\"data\":{\"list\":[{\"id\":{},\"uid\":[],\"name\":{},\"rank_type\":\"5\",\"time\":\"2026-05-01 12:00:00\"}]}}";
            }
            return "{\"retcode\":0,\"data\":{\"list\":[]}}";
        });

        GachaLogApiClient.FetchResult result = client.fetchHistory(validUrl, new AtomicBoolean(false), null);
        assertEquals(1, result.getPulls().size());
        assertEquals("", result.getPulls().get(0).getItemName());
    }

    private void assertFetchError(String rawUrl, GachaLogApiClient.HttpFetcher fetcher, GachaLogApiClient.ErrorCode expected) {
        GachaLogApiClient client = new GachaLogApiClient(null, fetcher);
        try {
            client.fetchHistory(rawUrl, new AtomicBoolean(false), null);
            fail("Expected " + expected);
        } catch (GachaLogApiClient.ApiException e) {
            assertEquals(expected, e.getErrorCode());
        }
    }

    @Test
    public void parseAndValidateUrl_supportsZzzV3AndShortScriptUrl() throws Exception {
        GachaLogApiClient client = new GachaLogApiClient(null, url -> "{}");

        String fullZzzV3 = "https://public-operation-common-sg.hoyoverse.com/common/gacha_record/api/getGachaLogV3"
                + "?authkey_ver=1&sign_type=2&auth_appid=webview_gacha&win_mode=fullscreen"
                + "&gacha_id=658a4de1f8a8d6c8204c0989e107e621c1ac0b17&timestamp=1796164775"
                + "&init_log_gacha_type=2001&init_log_gacha_base_type=2&ui_layout="
                + "&button_mode=default&plat_type=pc&is_gacha=1&no_joypad_close=1"
                + "&authkey=abc%2B123%2Fdef%2b456%3d&lang=ru&region=prod_gf_eu&game_biz=nap_global"
                + "&sup_customize=1221,1241,1101,1071,1181,1021&aup_customize=1421,1441"
                + "&keyboard_type=1&font_type=1&page=1&size=5&gacha_type=2001&real_gacha_type=2"
                + "&begin_id=1796220000001622271";

        GachaLogApiClient.ParsedGachaUrl parsedFull = client.parseAndValidateUrl(fullZzzV3, "ru-ru");
        assertEquals(GameType.ZZZ, parsedFull.getGameType());
        String builtFull = parsedFull.buildPageUrl(GachaLogApiClient.getBannerSpecs(GameType.ZZZ).get(0), 1, "0");
        assertTrue(builtFull.startsWith("https://public-operation-common-sg.hoyoverse.com/common/gacha_record/api/getGachaLogV3?"));
        assertFalse(builtFull.contains("begin_id="));
        assertTrue(builtFull.contains("end_id=0"));
        assertTrue(builtFull.contains("authkey=abc%2B123%2Fdef%2b456%3d"));
        assertTrue(builtFull.contains("gacha_type=2"));
        assertTrue(builtFull.contains("real_gacha_type=2"));
        assertTrue(builtFull.contains("lang=ru-ru"));

        String shortZzzV3 = "https://public-operation-common-sg.hoyoverse.com/common/gacha_record/api/getGachaLogV3"
                + "?authkey_ver=1&sign_type=2&authkey=zzz%2BKey%3d&lang=ru&game_biz=nap_global";

        GachaLogApiClient.ParsedGachaUrl parsedShort = client.parseAndValidateUrl(shortZzzV3, "ru-ru");
        assertEquals(GameType.ZZZ, parsedShort.getGameType());
        String builtShort = parsedShort.buildPageUrl(GachaLogApiClient.getBannerSpecs(GameType.ZZZ).get(0), 1, "0");
        assertTrue(builtShort.startsWith("https://public-operation-common-sg.hoyoverse.com/common/gacha_record/api/getGachaLogV3?"));
        assertTrue(builtShort.contains("page=1"));
        assertTrue(builtShort.contains("size=20"));
        assertTrue(builtShort.contains("end_id=0"));
        assertTrue(builtShort.contains("authkey=zzz%2BKey%3d"));
    }

    @Test
    public void fetchHistory_paginatesZzzV3WithoutBeginIdAndIgnoresUnknownFields() throws Exception {
        List<String> requestedUrls = new ArrayList<>();
        GachaLogApiClient client = getClient(requestedUrls);

        String rawUrl = "https://public-operation-common-sg.hoyoverse.com/common/gacha_record/api/getGachaLogV3"
                + "?authkey=abc%2B123%2Fdef%2b456%3d&lang=ru&game_biz=nap_global&begin_id=1796220000001622271";
        GachaLogApiClient.FetchResult result = client.fetchHistory(rawUrl, new AtomicBoolean(false), null);

        assertEquals(21, result.getPulls().size());
        assertEquals(RareType.LEGENDARY, result.getPulls().get(0).getRarity());
        assertEquals(RareType.EPIC, result.getPulls().get(20).getRarity());

        boolean sawPage2 = false;
        for (String req : requestedUrls) {
            assertTrue(req.startsWith("https://public-operation-common-sg.hoyoverse.com/common/gacha_record/api/getGachaLogV3?"));
            assertFalse(req.contains("begin_id="));
            assertTrue(req.contains("authkey=abc%2B123%2Fdef%2b456%3d"));
            if (req.contains("page=2") && req.contains("end_id=9020")) {
                sawPage2 = true;
            }
        }
        assertTrue(sawPage2);
    }

    @NonNull
    private static GachaLogApiClient getClient(List<String> requestedUrls) {
        StringBuilder page1Items = createPage1Items();

        return new GachaLogApiClient(null, url -> {
            requestedUrls.add(url);
            if (url.contains("gacha_type=2&real_gacha_type=2") && url.contains("end_id=0")) {
                return "{\"retcode\":0,\"data\":{\"list\":[" + page1Items + "],\"extra_meta\":1}}";
            }
            if (url.contains("gacha_type=2&real_gacha_type=2") && url.contains("end_id=9020")) {
                return "{\"retcode\":0,\"data\":{\"list\":[{\"id\":\"9021\",\"uid\":\"13000001\",\"item_id\":\"1011\",\"name\":\"Anby\",\"rank_type\":\"3\",\"time\":\"2026-12-16 11:59:00\"}]}}";
            }
            return "{\"retcode\":0,\"data\":{\"list\":[]}}";
        });
    }

    @NonNull
    private static StringBuilder createPage1Items() {
        StringBuilder page1Items = new StringBuilder();
        for (int i = 1; i <= 20; i++) {
            if (i > 1) {
                page1Items.append(',');
            }
            String sec = (i < 10 ? "0" : "") + i;
            page1Items.append("{\"id\":\"90").append(sec)
                    .append("\",\"uid\":\"13000001\",\"item_id\":\"1091\",\"name\":\"Ellen\",\"rank_type\":\"4\",\"time\":\"2026-12-16 12:00:")
                    .append(sec)
                    .append("\",\"extra_v3_field\":\"ignored\"}");
        }
        return page1Items;
    }

    @Test
    public void fetchHistory_skipsOptionalHsrCollabNonZeroRetcode() throws Exception {
        GachaLogApiClient client = new GachaLogApiClient(null, url -> {
            if (url.contains("/getLdGachaLog?")) {
                return "{\"retcode\":-1,\"message\":\"collab unavailable\"}";
            }
            if (url.contains("gacha_type=11")) {
                return "{\"retcode\":0,\"data\":{\"list\":[{\"id\":\"8001\",\"uid\":\"70000002\",\"item_id\":\"1003\",\"name\":\"Himeko\",\"rank_type\":\"5\",\"time\":\"2026-12-16 15:00:00\"}]}}";
            }
            return "{\"retcode\":0,\"data\":{\"list\":[]}}";
        });

        GachaLogApiClient.FetchResult result = client.fetchHistory(
                "https://public-operation-hkrpg-sg.hoyoverse.com/common/gacha_record/api/getGachaLog?authkey=hsrKey&game_biz=hkrpg_global",
                new AtomicBoolean(false),
                null
        );

        assertEquals(GameType.HSR, result.getGameType());
        assertEquals(1, result.getPulls().size());
        assertEquals("Himeko", result.getPulls().get(0).getItemName());
    }

    @Test
    public void fetchHistory_stopsOnStuckEndIdAndReportsRateLimit() throws Exception {
        int[] banner301Requests = {0};
        StringBuilder repeated = new StringBuilder();
        for (int i = 0; i < 20; i++) {
            if (i > 0) {
                repeated.append(',');
            }
            repeated.append("{\"id\":\"5001\",\"uid\":\"70000001\",\"item_id\":\"10000042\",\"name\":\"Keqing\",\"rank_type\":\"5\",\"time\":\"2026-12-16 12:00:00\"}");
        }

        GachaLogApiClient client = new GachaLogApiClient(null, url -> {
            if (url.contains("gacha_type=301")) {
                banner301Requests[0]++;
                return "{\"retcode\":0,\"data\":{\"list\":[" + repeated + "]}}";
            }
            return "{\"retcode\":0,\"data\":{\"list\":[]}}";
        });

        String validUrl = "https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey=abc&game_biz=hk4e_global";
        client.fetchHistory(validUrl, new AtomicBoolean(false), null);
        assertEquals(2, banner301Requests[0]);

        assertFetchError(validUrl, url -> "{\"retcode\":-110}", GachaLogApiClient.ErrorCode.RATE_LIMITED);
    }

    @Test
    public void fetchHistory_paginatesZzzV3WithFiveItemsPerPageUntilEmptyList() throws Exception {
        List<String> banner2Urls = new ArrayList<>();
        GachaLogApiClient client = new GachaLogApiClient(null, url -> {
            if (!url.contains("gacha_type=2&real_gacha_type=2")) {
                return "{\"retcode\":0,\"message\":\"OK\",\"data\":{\"page\":\"1\",\"size\":\"5\",\"list\":[],\"region\":\"prod_gf_eu\",\"region_time_zone\":0,\"list_v2\":[]}}";
            }
            banner2Urls.add(url);
            if (url.contains("page=1&") && url.endsWith("end_id=0")) {
                return "{\"retcode\":0,\"message\":\"OK\",\"data\":{\"page\":\"1\",\"size\":\"5\",\"list\":["
                        + buildItemsJson(10010, 5, "2", "4")
                        + "],\"region\":\"prod_gf_eu\",\"region_time_zone\":0,\"list_v2\":[]}}";
            }
            if (url.contains("page=2&") && url.endsWith("end_id=10006")) {
                return "{\"retcode\":0,\"message\":\"OK\",\"data\":{\"page\":\"2\",\"size\":\"5\",\"list\":["
                        + buildItemsJson(10005, 5, "2", "3")
                        + "],\"region\":\"prod_gf_eu\",\"region_time_zone\":0,\"list_v2\":[]}}";
            }
            if (url.contains("page=3&") && url.endsWith("end_id=10001")) {
                return "{\"retcode\":0,\"message\":\"OK\",\"data\":{\"page\":\"3\",\"size\":\"5\",\"list\":["
                        + "{\"uid\":\"13000001\",\"gacha_id\":\"0\",\"gacha_type\":\"2\",\"item_id\":\"12013\",\"count\":\"1\",\"time\":\"2026-07-19 10:53:34\",\"name\":\"Identity\",\"lang\":\"ru-ru\",\"item_type\":\"W-Engine\",\"rank_type\":\"2\",\"id\":\"10000\"}"
                        + "],\"region\":\"prod_gf_eu\",\"region_time_zone\":0,\"list_v2\":[]}}";
            }
            return "{\"retcode\":0,\"message\":\"OK\",\"data\":{\"page\":\"4\",\"size\":\"5\",\"list\":[],\"region\":\"prod_gf_eu\",\"region_time_zone\":0,\"list_v2\":[]}}";
        });

        String rawUrl = "https://public-operation-common-sg.hoyoverse.com/common/gacha_record/api/getGachaLogV3"
                + "?authkey=zzz%2BKey%3d&lang=ru&game_biz=nap_global&page=1&size=5&gacha_type=2001&real_gacha_type=2&end_id=";
        GachaLogApiClient.FetchResult result = client.fetchHistory(rawUrl, new AtomicBoolean(false), null);

        assertEquals(GameType.ZZZ, result.getGameType());
        assertEquals("13000001", result.getUid());
        assertEquals(11, result.getPulls().size());
        assertEquals(RareType.LEGENDARY, result.getPulls().get(0).getRarity());
        assertEquals(RareType.EPIC, result.getPulls().get(5).getRarity());
        assertEquals(RareType.COMMON, result.getPulls().get(10).getRarity());
        assertEquals("Identity", result.getPulls().get(10).getItemName());

        assertEquals(4, banner2Urls.size());
        assertTrue(banner2Urls.get(0).contains("page=1&") && banner2Urls.get(0).endsWith("end_id=0"));
        assertTrue(banner2Urls.get(1).contains("page=2&") && banner2Urls.get(1).endsWith("end_id=10006"));
        assertTrue(banner2Urls.get(2).contains("page=3&") && banner2Urls.get(2).endsWith("end_id=10001"));
        assertTrue(banner2Urls.get(3).contains("page=4&") && banner2Urls.get(3).endsWith("end_id=10000"));
        for (String req : banner2Urls) {
            assertTrue(req.contains("/common/gacha_record/api/getGachaLogV3?"));
            assertTrue(req.contains("size=20&"));
            assertFalse(req.contains("begin_id="));
        }
    }

    @Test
    public void fetchHistory_stopsAndDeduplicatesWhenZzzV3RepeatsPage() throws Exception {
        int[] banner2Requests = {0};
        String repeatedPage = buildItemsJson(20005, 5, "2", "3");
        GachaLogApiClient client = new GachaLogApiClient(null, url -> {
            if (!url.contains("gacha_type=2&real_gacha_type=2")) {
                return "{\"retcode\":0,\"data\":{\"list\":[]}}";
            }
            banner2Requests[0]++;
            if (banner2Requests[0] > 3) {
                fail("Expected loop to stop on repeated V3 page");
            }
            return "{\"retcode\":0,\"data\":{\"page\":\"1\",\"size\":\"5\",\"list\":[" + repeatedPage + "]}}";
        });

        String rawUrl = "https://public-operation-common-sg.hoyoverse.com/common/gacha_record/api/getGachaLogV3"
                + "?authkey=zzzKey&lang=ru&game_biz=nap_global&page=1&size=5&gacha_type=2001&real_gacha_type=2&end_id=";
        GachaLogApiClient.FetchResult result = client.fetchHistory(rawUrl, new AtomicBoolean(false), null);

        assertEquals(2, banner2Requests[0]);
        assertEquals(5, result.getPulls().size());
    }

    @Test
    public void fetchHistory_deduplicatesOverlappingEndIdOnZzzV3AndStopsOnEmptyList() throws Exception {
        List<String> banner2Urls = new ArrayList<>();
        GachaLogApiClient client = new GachaLogApiClient(null, url -> {
            if (!url.contains("gacha_type=2&real_gacha_type=2")) {
                return "{\"retcode\":0,\"data\":{\"list\":[]}}";
            }
            banner2Urls.add(url);
            if (url.endsWith("end_id=0")) {
                return "{\"retcode\":0,\"data\":{\"page\":\"1\",\"size\":\"5\",\"list\":["
                        + buildItemsJson(30005, 5, "2", "3") + "]}}";
            }
            if (url.endsWith("end_id=30001")) {
                return "{\"retcode\":0,\"data\":{\"page\":\"2\",\"size\":\"5\",\"list\":["
                        + buildItemsJson(30001, 3, "2", "2") + "]}}";
            }
            return "{\"retcode\":0,\"data\":{\"page\":\"3\",\"size\":\"5\",\"list\":[]}}";
        });

        String rawUrl = "https://public-operation-common-sg.hoyoverse.com/common/gacha_record/api/getGachaLogV3"
                + "?authkey=zzzKey&lang=ru&game_biz=nap_global&page=1&size=5&gacha_type=2001&real_gacha_type=2&end_id=";
        GachaLogApiClient.FetchResult result = client.fetchHistory(rawUrl, new AtomicBoolean(false), null);

        assertEquals(3, banner2Urls.size());
        assertEquals(7, result.getPulls().size());
        assertEquals("Item-30005", result.getPulls().get(0).getItemName());
        assertEquals("Item-30001", result.getPulls().get(4).getItemName());
        assertEquals("Item-30000", result.getPulls().get(5).getItemName());
        assertEquals("Item-29999", result.getPulls().get(6).getItemName());
        assertTrue(banner2Urls.get(2).contains("page=3&") && banner2Urls.get(2).endsWith("end_id=29999"));
    }

    @Test
    public void fetchHistory_stopsRegularGetGachaLogOnShortPage() throws Exception {
        int[] banner301Requests = {0};
        GachaLogApiClient client = new GachaLogApiClient(null, url -> {
            if (url.contains("gacha_type=301")) {
                banner301Requests[0]++;
                return "{\"retcode\":0,\"data\":{\"list\":[" + buildItemsJson(40005, 5, "301", "5") + "]}}";
            }
            return "{\"retcode\":0,\"data\":{\"list\":[]}}";
        });

        String validUrl = "https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey=abc&game_biz=hk4e_global";
        GachaLogApiClient.FetchResult result = client.fetchHistory(validUrl, new AtomicBoolean(false), null);

        assertEquals(1, banner301Requests[0]);
        assertEquals(5, result.getPulls().size());
    }

    @Test
    public void parseAndValidateUrl_convertsWebViewUrlsForAllSupportedGamesAndDropsUiParams() throws Exception {
        GachaLogApiClient client = new GachaLogApiClient(null, url -> "{}");

        String genshinWebView = "https://gs.hoyoverse.com/genshin/event/e20190909gacha-v3/index.html"
                + "?win_mode=fullscreen&authkey_ver=1&sign_type=2&auth_appid=webview_gacha"
                + "&init_type=301&gacha_id=abc&timestamp=1700000000&lang=en&device_type=ps5"
                + "&game_version=OSRELPS55.0.0&plat_type=ps5&region=os_euro&game_biz=hk4e_global"
                + "&authkey=gen%2Bkey%2Fval%3D%3D&ui_layout=1&button_mode=default#/log";
        GachaLogApiClient.ParsedGachaUrl parsedGenshin = client.parseAndValidateUrl(genshinWebView, "ru-ru");
        assertEquals(GameType.GENSHIN, parsedGenshin.getGameType());
        String builtGenshin = parsedGenshin.buildPageUrl(GachaLogApiClient.getBannerSpecs(GameType.GENSHIN).get(0), 1, "0");
        assertTrue(builtGenshin.startsWith("https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?"));
        assertTrue(builtGenshin.contains("authkey=gen%2Bkey%2Fval%3D%3D"));
        assertFalse(builtGenshin.contains("%252B"));
        assertFalse(builtGenshin.contains("%252F"));
        assertFalse(builtGenshin.contains("%253D"));
        assertTrue(builtGenshin.contains("authkey_ver=1"));
        assertTrue(builtGenshin.contains("sign_type=2"));
        assertTrue(builtGenshin.contains("game_biz=hk4e_global"));
        assertTrue(builtGenshin.contains("region=os_euro"));
        assertTrue(builtGenshin.contains("lang=ru-ru"));
        assertFalse(builtGenshin.contains("win_mode="));
        assertFalse(builtGenshin.contains("ui_layout="));
        assertFalse(builtGenshin.contains("button_mode="));

        String hsrWebView = "https://gs.hoyoverse.com/hkrpg/event/e20211215gacha-v2/index.html"
                + "?authkey_ver=1&sign_type=2&game_biz=hkrpg_global&region=prod_official_eur"
                + "&authkey=hsr%2Bkey%2F1%3D#/log";
        GachaLogApiClient.ParsedGachaUrl parsedHsr = client.parseAndValidateUrl(hsrWebView, "en-us");
        assertEquals(GameType.HSR, parsedHsr.getGameType());
        String builtHsr = parsedHsr.buildPageUrl(GachaLogApiClient.getBannerSpecs(GameType.HSR).get(0), 1, "0");
        assertTrue(builtHsr.startsWith("https://public-operation-hkrpg-sg.hoyoverse.com/common/gacha_record/api/getGachaLog?"));
        assertTrue(builtHsr.contains("authkey=hsr%2Bkey%2F1%3D"));
        assertTrue(builtHsr.contains("game_biz=hkrpg_global"));
        assertTrue(builtHsr.contains("lang=en-us"));

        String zzzWebView = "https://gs.hoyoverse.com/nap/event/e20240704gacha/index.html"
                + "?authkey_ver=1&sign_type=2&game_biz=nap_global&region=prod_gf_eu"
                + "&authkey=zzz%2Bkey%2F2%3D&no_joypad_close=1&keyboard_type=1#/log";
        GachaLogApiClient.ParsedGachaUrl parsedZzz = client.parseAndValidateUrl(zzzWebView, "ru-ru");
        assertEquals(GameType.ZZZ, parsedZzz.getGameType());
        String builtZzz = parsedZzz.buildPageUrl(GachaLogApiClient.getBannerSpecs(GameType.ZZZ).get(0), 1, "0");
        assertTrue(builtZzz.startsWith("https://public-operation-nap-sg.hoyoverse.com/common/gacha_record/api/getGachaLog?"));
        assertTrue(builtZzz.contains("authkey=zzz%2Bkey%2F2%3D"));
        assertTrue(builtZzz.contains("gacha_type=2"));
        assertTrue(builtZzz.contains("real_gacha_type=2"));
        assertFalse(builtZzz.contains("no_joypad_close="));
        assertFalse(builtZzz.contains("keyboard_type="));
    }

    @Test
    public void parseAndValidateUrl_preservesUnencodedAuthkeyAndHandlesFragmentQueryQuotesAndFallback() throws Exception {
        GachaLogApiClient client = new GachaLogApiClient(null, url -> "{}");

        String wrappedFragmentUrl = " \n \"https://webstatic-sea.hoyoverse.com/common/gacha/index.html#/log"
                + "?authkey_ver=1&sign_type=2&authkey=raw+key/with==&lang=en\" \r\n ";
        GachaLogApiClient.ParsedGachaUrl parsed = client.parseAndValidateUrl(wrappedFragmentUrl, "ru-ru", GameType.ZZZ);
        assertEquals(GameType.ZZZ, parsed.getGameType());
        String built = parsed.buildPageUrl(GachaLogApiClient.getBannerSpecs(GameType.ZZZ).get(0), 1, "0");
        assertTrue(built.startsWith("https://public-operation-nap-sg.hoyoverse.com/common/gacha_record/api/getGachaLog?"));
        assertTrue(built.contains("authkey=raw+key/with=="));
        assertFalse(built.contains("%25"));
        assertTrue(built.contains("lang=ru-ru"));
    }

    @Test
    public void parseAndValidateUrl_rejectsUntrustedWebViewHostAndMissingAuthkey() {
        GachaLogApiClient client = new GachaLogApiClient(null, url -> "{}");

        try {
            client.parseAndValidateUrl("https://example.com/index.html?authkey=123#/log", "en-us");
            fail("Expected INVALID_URL");
        } catch (GachaLogApiClient.ApiException e) {
            assertEquals(GachaLogApiClient.ErrorCode.INVALID_URL, e.getErrorCode());
        }

        try {
            client.parseAndValidateUrl("https://gs.hoyoverse.com/genshin/event/e20190909gacha-v3/index.html?game_biz=hk4e_global#/log", "en-us");
            fail("Expected MISSING_AUTHKEY");
        } catch (GachaLogApiClient.ApiException e) {
            assertEquals(GachaLogApiClient.ErrorCode.MISSING_AUTHKEY, e.getErrorCode());
        }
    }

    @NonNull
    private static String buildItemsJson(long startIdDescending,
                                         int count,
                                         @NonNull String gachaType,
                                         @NonNull String rankType) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                sb.append(',');
            }
            long id = startIdDescending - i;
            String sec = (i < 10 ? "0" : "") + i;
            sb.append("{\"uid\":\"13000001\",\"gacha_id\":\"0\",\"gacha_type\":\"")
                    .append(gachaType)
                    .append("\",\"item_id\":\"1441\",\"count\":\"1\",\"time\":\"2026-12-11 17:38:")
                    .append(sec)
                    .append("\",\"name\":\"Item-")
                    .append(id)
                    .append("\",\"lang\":\"ru-ru\",\"item_type\":\"Agents\",\"rank_type\":\"")
                    .append(rankType)
                    .append("\",\"id\":\"")
                    .append(id)
                    .append("\"}");
        }
        return sb.toString();
    }

    @Test
    public void fetchHistory_retcodeMinus110_retriesOnceAndRespectsRateLimit() throws Exception {
        String validUrl = "https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey=abc&game_biz=hk4e_global";
        int[] attempts = {0};
        GachaLogApiClient retrySuccessClient = new GachaLogApiClient(null, url -> {
            if (url.contains("gacha_type=301")) {
                attempts[0]++;
                if (attempts[0] == 1) {
                    return "{\"retcode\":-110,\"message\":\"visit too frequently\"}";
                }
                return "{\"retcode\":0,\"data\":{\"list\":[{\"id\":\"101\",\"uid\":\"700001\",\"name\":\"Furina\",\"rank_type\":\"5\",\"time\":\"2026-05-01 12:00:00\"}]}}";
            }
            return "{\"retcode\":0,\"data\":{\"list\":[]}}";
        });

        GachaLogApiClient.FetchResult res = retrySuccessClient.fetchHistory(validUrl, new AtomicBoolean(false), null);
        assertEquals(1, res.getPulls().size());
        assertEquals(2, attempts[0]);

        assertFetchError(validUrl, url -> "{\"retcode\":-110}", GachaLogApiClient.ErrorCode.RATE_LIMITED);
    }

    @Test
    public void fetchHistory_http429And500_mapToExpectedErrorCodes() {
        String validUrl = "https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey=abc&game_biz=hk4e_global";
        assertFetchError(validUrl, url -> {
            throw new GachaLogApiClient.HttpStatusException(429);
        }, GachaLogApiClient.ErrorCode.RATE_LIMITED);
        assertFetchError(validUrl, url -> {
            throw new GachaLogApiClient.HttpStatusException(500);
        }, GachaLogApiClient.ErrorCode.API_ERROR);
    }

    @Test
    public void fetchHistory_paginationInterruptedByMinus101OrNetworkError_throwsError() {
        String validUrl = "https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey=abc&game_biz=hk4e_global";

        assertFetchError(validUrl, url -> {
            if (url.contains("page=1")) {
                return "{\"retcode\":0,\"data\":{\"list\":[" + buildItemsJson(9000L, 20, "301", "3") + "]}}";
            }
            return "{\"retcode\":-101}";
        }, GachaLogApiClient.ErrorCode.AUTHKEY_EXPIRED);

        assertFetchError(validUrl, url -> {
            if (url.contains("page=1")) {
                return "{\"retcode\":0,\"data\":{\"list\":[" + buildItemsJson(9000L, 20, "301", "3") + "]}}";
            }
            throw new IOException("connection reset");
        }, GachaLogApiClient.ErrorCode.NETWORK_ERROR);
    }

    @Test
    public void fetchHistory_cancelledDuringFetch_throwsCancelled() {
        String validUrl = "https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey=abc&game_biz=hk4e_global";
        AtomicBoolean cancelled = new AtomicBoolean(false);
        GachaLogApiClient client = new GachaLogApiClient(null, url -> {
            cancelled.set(true);
            return "{\"retcode\":0,\"data\":{\"list\":[" + buildItemsJson(9000L, 20, "301", "3") + "]}}";
        });

        try {
            client.fetchHistory(validUrl, cancelled, null);
            fail("Expected CANCELLED");
        } catch (GachaLogApiClient.ApiException e) {
            assertEquals(GachaLogApiClient.ErrorCode.CANCELLED, e.getErrorCode());
        }
    }
}
