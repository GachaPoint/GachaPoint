package ru.menshovanton.gachapoint.data.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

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
}
