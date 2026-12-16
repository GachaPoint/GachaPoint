package ru.menshovanton.gachapoint.data.network;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.repository.WishMergeEngine;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;

public class GachaLogApiClient {

    private static final int PAGE_SIZE = 20;
    private static final long REQUEST_DELAY_MS = 400L;
    private static final long RATE_LIMIT_RETRY_DELAY_MS = 1500L;
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 15000;

    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s<>\"'`]+", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter HOYO_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US);
    private static final Gson GSON = new Gson();

    public enum ErrorCode {
        INVALID_URL,
        MISSING_AUTHKEY,
        UNSUPPORTED_GAME,
        AUTHKEY_EXPIRED,
        RATE_LIMITED,
        NETWORK_ERROR,
        API_ERROR,
        CANCELLED
    }

    public static class ApiException extends Exception {
        private final ErrorCode errorCode;

        public ApiException(@NonNull ErrorCode errorCode, @NonNull String message) {
            super(message);
            this.errorCode = errorCode;
        }

        public ApiException(@NonNull ErrorCode errorCode, @NonNull String message, @Nullable Throwable cause) {
            super(message, cause);
            this.errorCode = errorCode;
        }

        @NonNull
        public ErrorCode getErrorCode() {
            return errorCode;
        }
    }

    public interface ProgressListener {
        void onProgress(@NonNull BannerType bannerType, int page, int totalFetched);
    }

    public interface HttpFetcher {
        String get(@NonNull String url) throws IOException;
    }

    public static class BannerQuerySpec {
        private final String gachaTypeCode;
        private final BannerType bannerType;
        private final String endpointName;
        private final boolean includeRealGachaType;
        private final boolean optional;

        public BannerQuerySpec(@NonNull String gachaTypeCode,
                               @NonNull BannerType bannerType,
                               @NonNull String endpointName,
                               boolean includeRealGachaType,
                               boolean optional) {
            this.gachaTypeCode = gachaTypeCode;
            this.bannerType = bannerType;
            this.endpointName = endpointName;
            this.includeRealGachaType = includeRealGachaType;
            this.optional = optional;
        }

        @NonNull
        public String getGachaTypeCode() {
            return gachaTypeCode;
        }

        @NonNull
        public BannerType getBannerType() {
            return bannerType;
        }

        @NonNull
        public String getEndpointName() {
            return endpointName;
        }

        public boolean isIncludeRealGachaType() {
            return includeRealGachaType;
        }

        public boolean isOptional() {
            return optional;
        }
    }

    public static class ParsedGachaUrl {
        private final GameType gameType;
        private String scheme;
        private String authority;
        private String basePathDir;
        private Map<String, String> queryParams;

        ParsedGachaUrl(@NonNull GameType gameType,
                       @NonNull String scheme,
                       @NonNull String authority,
                       @NonNull String basePathDir,
                       @NonNull Map<String, String> queryParams) {
            this.gameType = gameType;
            this.scheme = scheme;
            this.authority = authority;
            this.basePathDir = basePathDir;
            this.queryParams = queryParams;
        }

        @NonNull
        public GameType getGameType() {
            return gameType;
        }

        @NonNull
        public String buildPageUrl(@NonNull BannerQuerySpec spec, int page, @NonNull String endId) {
            Map<String, String> params = new LinkedHashMap<>(queryParams);
            params.put("gacha_type", spec.getGachaTypeCode());
            if (spec.isIncludeRealGachaType()) {
                params.put("real_gacha_type", spec.getGachaTypeCode());
            }
            params.put("page", String.valueOf(page));
            params.put("size", String.valueOf(PAGE_SIZE));
            params.put("end_id", endId);

            StringBuilder query = new StringBuilder();
            for (Map.Entry<String, String> entry : params.entrySet()) {
                if (query.length() > 0) {
                    query.append('&');
                }
                query.append(entry.getKey()).append('=').append(entry.getValue());
            }
            return scheme + "://" + authority + basePathDir + spec.getEndpointName() + "?" + query;
        }

        public void clear() {
            if (queryParams != null) {
                queryParams.clear();
                queryParams = Collections.emptyMap();
            }
            scheme = "";
            authority = "";
            basePathDir = "";
        }
    }

    public static class FetchResult {
        private final GameType gameType;
        private final String uid;
        private final List<WishMergeEngine.ImportedPull> pulls;

        public FetchResult(@NonNull GameType gameType,
                           @Nullable String uid,
                           @NonNull List<WishMergeEngine.ImportedPull> pulls) {
            this.gameType = gameType;
            this.uid = uid;
            this.pulls = pulls;
        }

        @NonNull
        public GameType getGameType() {
            return gameType;
        }

        @Nullable
        public String getUid() {
            return uid;
        }

        @NonNull
        public List<WishMergeEngine.ImportedPull> getPulls() {
            return pulls;
        }
    }

    @Nullable
    private final Context context;
    private final HttpFetcher httpFetcher;

    public GachaLogApiClient(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.httpFetcher = GachaLogApiClient::executeHttpGet;
    }

    public GachaLogApiClient(@Nullable Context context, @NonNull HttpFetcher httpFetcher) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.httpFetcher = httpFetcher;
    }

    @NonNull
    public String resolveApiLang() {
        String lang;
        if (context != null) {
            try {
                lang = context.getResources().getConfiguration().getLocales().get(0).getLanguage();
            } catch (Exception ignored) {
                lang = Locale.getDefault().getLanguage();
            }
        } else {
            lang = Locale.getDefault().getLanguage();
        }
        return "ru".equalsIgnoreCase(lang) ? "ru-ru" : "en-us";
    }

    @Nullable
    public static String extractUrl(@Nullable String rawInput) {
        if (rawInput == null) {
            return null;
        }
        Matcher matcher = URL_PATTERN.matcher(rawInput);
        if (!matcher.find()) {
            return null;
        }
        String candidate = matcher.group();
        while (!candidate.isEmpty()) {
            char last = candidate.charAt(candidate.length() - 1);
            if (last == ')' || last == ']' || last == ',' || last == '.' || last == ';' || last == '"' || last == '\'') {
                candidate = candidate.substring(0, candidate.length() - 1);
            } else {
                break;
            }
        }
        return candidate.isEmpty() ? null : candidate;
    }

    @NonNull
    public ParsedGachaUrl parseAndValidateUrl(@Nullable String rawInput) throws ApiException {
        return parseAndValidateUrl(rawInput, resolveApiLang());
    }

    @NonNull
    public ParsedGachaUrl parseAndValidateUrl(@Nullable String rawInput, @NonNull String targetLang) throws ApiException {
        String extracted = extractUrl(rawInput);
        if (extracted == null) {
            throw new ApiException(ErrorCode.INVALID_URL, getMessage(R.string.import_error_invalid_url, "Invalid URL. Make sure it is copied completely."));
        }

        URI uri;
        try {
            uri = URI.create(extracted);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.INVALID_URL, getMessage(R.string.import_error_invalid_url, "Invalid URL. Make sure it is copied completely."), e);
        }

        String scheme = uri.getScheme();
        String authority = uri.getRawAuthority();
        String path = uri.getRawPath();
        if (scheme == null || authority == null || authority.isEmpty() || path == null) {
            throw new ApiException(ErrorCode.INVALID_URL, getMessage(R.string.import_error_invalid_url, "Invalid URL. Make sure it is copied completely."));
        }

        Map<String, String> queryParams = parseRawQuery(uri.getRawQuery());
        String authKey = queryParams.get("authkey");
        if (authKey == null || authKey.trim().isEmpty()) {
            throw new ApiException(ErrorCode.MISSING_AUTHKEY, getMessage(R.string.import_error_missing_authkey, "Link does not contain an authkey parameter."));
        }

        GameType gameType = detectGameType(authority, path, queryParams.get("game_biz"));
        if (gameType == null) {
            throw new ApiException(ErrorCode.UNSUPPORTED_GAME, getMessage(R.string.import_error_unsupported_game, "Unsupported game. Only Genshin Impact, Honkai: Star Rail, and Zenless Zone Zero are supported."));
        }

        queryParams.put("lang", targetLang);

        String basePathDir = extractBasePathDir(path);
        return new ParsedGachaUrl(gameType, scheme.toLowerCase(Locale.ROOT), authority, basePathDir, queryParams);
    }

    @Nullable
    public static GameType detectGameType(@Nullable String authority, @Nullable String path, @Nullable String gameBiz) {
        String combined = (authority != null ? authority : "") + "|"
                + (path != null ? path : "") + "|"
                + (gameBiz != null ? gameBiz : "");
        String lower = combined.toLowerCase(Locale.ROOT);
        if (lower.contains("hk4e")) {
            return GameType.GENSHIN;
        }
        if (lower.contains("hkrpg")) {
            return GameType.HSR;
        }
        if (lower.contains("nap")) {
            return GameType.ZZZ;
        }
        return null;
    }

    @NonNull
    public static List<BannerQuerySpec> getBannerSpecs(@NonNull GameType gameType) {
        switch (gameType) {
            case GENSHIN:
                return Arrays.asList(
                        new BannerQuerySpec("301", BannerType.EVENT, "getGachaLog", false, false),
                        new BannerQuerySpec("400", BannerType.EVENT, "getGachaLog", false, false),
                        new BannerQuerySpec("302", BannerType.WEAPON, "getGachaLog", false, false),
                        new BannerQuerySpec("200", BannerType.STANDARD, "getGachaLog", false, false),
                        new BannerQuerySpec("100", BannerType.BEGINNER, "getGachaLog", false, false),
                        new BannerQuerySpec("500", BannerType.CHRONICLE, "getGachaLog", false, false)
                );
            case HSR:
                return Arrays.asList(
                        new BannerQuerySpec("11", BannerType.EVENT, "getGachaLog", false, false),
                        new BannerQuerySpec("12", BannerType.WEAPON, "getGachaLog", false, false),
                        new BannerQuerySpec("1", BannerType.STANDARD, "getGachaLog", false, false),
                        new BannerQuerySpec("2", BannerType.BEGINNER, "getGachaLog", false, false),
                        new BannerQuerySpec("21", BannerType.CHRONICLE, "getLdGachaLog", false, true),
                        new BannerQuerySpec("22", BannerType.CHRONICLE, "getLdGachaLog", false, true)
                );
            case ZZZ:
                return Arrays.asList(
                        new BannerQuerySpec("2", BannerType.EVENT, "getGachaLog", true, false),
                        new BannerQuerySpec("3", BannerType.WEAPON, "getGachaLog", true, false),
                        new BannerQuerySpec("1", BannerType.STANDARD, "getGachaLog", true, false),
                        new BannerQuerySpec("5", BannerType.BANGBOO, "getGachaLog", true, false)
                );
            default:
                return Collections.emptyList();
        }
    }

    @NonNull
    public static RareType mapRankType(@NonNull GameType gameType, @Nullable String rankType) {
        String clean = rankType != null ? rankType.trim() : "";
        if (gameType == GameType.ZZZ) {
            switch (clean) {
                case "4":
                    return RareType.LEGENDARY;
                case "3":
                    return RareType.EPIC;
                case "2":
                default:
                    return RareType.COMMON;
            }
        }
        switch (clean) {
            case "5":
                return RareType.LEGENDARY;
            case "4":
                return RareType.EPIC;
            case "3":
            default:
                return RareType.COMMON;
        }
    }

    @NonNull
    public FetchResult fetchHistory(@Nullable String rawInput,
                                    @NonNull AtomicBoolean cancelled,
                                    @Nullable ProgressListener progressListener) throws ApiException {
        ParsedGachaUrl parsedUrl = parseAndValidateUrl(rawInput);
        try {
            GameType gameType = parsedUrl.getGameType();
            List<BannerQuerySpec> specs = getBannerSpecs(gameType);
            List<WishMergeEngine.ImportedPull> allPulls = new ArrayList<>();
            String detectedUid = null;
            boolean hasMadeRequest = false;

            for (BannerQuerySpec spec : specs) {
                checkCancelled(cancelled);
                int page = 1;
                String endId = "0";

                while (true) {
                    checkCancelled(cancelled);
                    if (hasMadeRequest) {
                        sleepInterruptible(REQUEST_DELAY_MS, cancelled);
                    }
                    hasMadeRequest = true;

                    if (progressListener != null) {
                        progressListener.onProgress(spec.getBannerType(), page, allPulls.size());
                    }

                    String requestUrl = parsedUrl.buildPageUrl(spec, page, endId);
                    JsonObject root = requestWithRateLimitRetry(requestUrl, cancelled);

                    int retcode = root.has("retcode") && !root.get("retcode").isJsonNull()
                            ? root.get("retcode").getAsInt()
                            : -1;

                    if (retcode != 0) {
                        if (retcode == -101) {
                            throw new ApiException(ErrorCode.AUTHKEY_EXPIRED, getMessage(R.string.import_error_authkey_expired, "Link has expired. Re-open pull history in the game and copy a new link."));
                        }
                        if (retcode == -100) {
                            throw new ApiException(ErrorCode.INVALID_URL, getMessage(R.string.import_error_invalid_url, "Invalid URL. Make sure it is copied completely."));
                        }
                        if (retcode == -110) {
                            throw new ApiException(ErrorCode.RATE_LIMITED, getMessage(R.string.import_error_rate_limited, "Too many requests. Please wait a moment and try again."));
                        }
                        if (spec.isOptional()) {
                            break;
                        }
                        String apiMsg = root.has("message") && !root.get("message").isJsonNull()
                                ? root.get("message").getAsString()
                                : ("retcode=" + retcode);
                        throw new ApiException(ErrorCode.API_ERROR, getMessage(R.string.import_error_api_generic, "Server error: " + apiMsg, apiMsg));
                    }

                    JsonObject dataObj = root.has("data") && root.get("data").isJsonObject()
                            ? root.getAsJsonObject("data")
                            : null;
                    if (dataObj == null || !dataObj.has("list") || !dataObj.get("list").isJsonArray()) {
                        break;
                    }

                    JsonArray list = dataObj.getAsJsonArray("list");
                    if (list.size() == 0) {
                        break;
                    }

                    String lastId = endId;
                    for (JsonElement elem : list) {
                        if (!elem.isJsonObject()) {
                            continue;
                        }
                        JsonObject item = elem.getAsJsonObject();
                        String recordId = optString(item, "id");
                        String uid = optString(item, "uid");
                        if (detectedUid == null && uid != null && !uid.isEmpty()) {
                            detectedUid = uid;
                        }
                        String itemId = optString(item, "item_id");
                        String itemName = optString(item, "name");
                        String rankType = optString(item, "rank_type");
                        String timeStr = optString(item, "time");

                        long timestamp = parseTimestampMillis(timeStr);
                        RareType rarity = mapRankType(gameType, rankType);

                        allPulls.add(new WishMergeEngine.ImportedPull(
                                gameType,
                                spec.getBannerType(),
                                recordId,
                                uid,
                                itemId,
                                itemName != null ? itemName : "",
                                rarity,
                                timestamp
                        ));

                        if (recordId != null && !recordId.isEmpty()) {
                            lastId = recordId;
                        }
                    }

                    if (progressListener != null) {
                        progressListener.onProgress(spec.getBannerType(), page, allPulls.size());
                    }

                    if (list.size() < PAGE_SIZE || lastId.equals(endId)) {
                        break;
                    }
                    endId = lastId;
                    page++;
                }
            }

            return new FetchResult(gameType, detectedUid, allPulls);
        } finally {
            parsedUrl.clear();
        }
    }

    @NonNull
    private JsonObject requestWithRateLimitRetry(@NonNull String url, @NonNull AtomicBoolean cancelled) throws ApiException {
        JsonObject root = executeAndParseJson(url);
        int retcode = root.has("retcode") && !root.get("retcode").isJsonNull()
                ? root.get("retcode").getAsInt()
                : -1;
        if (retcode == -110) {
            sleepInterruptible(RATE_LIMIT_RETRY_DELAY_MS, cancelled);
            root = executeAndParseJson(url);
        }
        return root;
    }

    @NonNull
    private JsonObject executeAndParseJson(@NonNull String url) throws ApiException {
        try {
            String body = httpFetcher.get(url);
            JsonObject obj = GSON.fromJson(body, JsonObject.class);
            if (obj == null) {
                throw new ApiException(ErrorCode.NETWORK_ERROR, getMessage(R.string.import_error_network, "Network error while loading pull history."));
            }
            return obj;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(ErrorCode.NETWORK_ERROR, getMessage(R.string.import_error_network, "Network error while loading pull history."), e);
        }
    }

    private static void checkCancelled(@NonNull AtomicBoolean cancelled) throws ApiException {
        if (cancelled.get() || Thread.currentThread().isInterrupted()) {
            throw new ApiException(ErrorCode.CANCELLED, "Cancelled", new CancellationException());
        }
    }

    private static void sleepInterruptible(long millis, @NonNull AtomicBoolean cancelled) throws ApiException {
        checkCancelled(cancelled);
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(ErrorCode.CANCELLED, "Cancelled", e);
        }
        checkCancelled(cancelled);
    }

    @NonNull
    private static String executeHttpGet(@NonNull String urlString) throws IOException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("Accept", "application/json");

            int code = conn.getResponseCode();
            InputStream stream = code >= 200 && code < 400 ? conn.getInputStream() : conn.getErrorStream();
            if (stream == null) {
                throw new IOException("HTTP " + code);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                return sb.toString();
            }
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    @NonNull
    private static Map<String, String> parseRawQuery(@Nullable String rawQuery) {
        Map<String, String> params = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return params;
        }
        String[] pairs = rawQuery.split("&");
        for (String pair : pairs) {
            if (pair.isEmpty()) {
                continue;
            }
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String key = pair.substring(0, idx);
                String val = pair.substring(idx + 1);
                params.put(key, val);
            }
        }
        return params;
    }

    @NonNull
    private static String extractBasePathDir(@NonNull String path) {
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash >= 0) {
            return path.substring(0, lastSlash + 1);
        }
        return "/";
    }

    @Nullable
    private static String optString(@NonNull JsonObject obj, @NonNull String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return null;
        }
        return obj.get(key).getAsString();
    }

    static long parseTimestampMillis(@Nullable String timeStr) {
        if (timeStr == null || timeStr.trim().isEmpty()) {
            return System.currentTimeMillis();
        }
        String trimmed = timeStr.trim();
        try {
            LocalDateTime ldt = LocalDateTime.parse(trimmed, HOYO_TIME_FORMATTER);
            return ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (Exception ignored) {
        }
        try {
            return Instant.parse(trimmed).toEpochMilli();
        } catch (Exception ignored) {
        }
        return System.currentTimeMillis();
    }

    @NonNull
    private String getMessage(int resId, @NonNull String fallback, Object... args) {
        if (context != null) {
            try {
                return args.length > 0 ? context.getString(resId, args) : context.getString(resId);
            } catch (Exception ignored) {
            }
        }
        return fallback;
    }
}
