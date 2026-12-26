package ru.menshovanton.gachapoint.data.network;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.io.FilterInputStream;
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
import java.util.HashSet;
import java.util.Set;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.exchange.WishMergeEngine;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;

public class GachaLogApiClient {

    private static final int PAGE_SIZE = 20;
    private static final int MAX_PAGES_PER_BANNER = 1000;
    private static final long REQUEST_DELAY_MS = 400L;
    private static final long RATE_LIMIT_RETRY_DELAY_MS = 1500L;
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 15000;
    private static final int MAX_RESPONSE_BYTES = 4 * 1024 * 1024;
    private static final int HTTP_TOO_MANY_REQUESTS = 429;

    private static final Pattern URL_PATTERN = Pattern.compile("https?://[\\x21-\\x7E&&[^<>\"'`]]+", Pattern.CASE_INSENSITIVE);
    private static final Set<String> WEBVIEW_API_PARAMS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "authkey_ver",
            "sign_type",
            "auth_appid",
            "game_biz",
            "lang",
            "authkey",
            "region",
            "gacha_type",
            "real_gacha_type",
            "init_type",
            "page",
            "size",
            "end_id",
            "timestamp",
            "device_type",
            "plat_type",
            "os_system",
            "game_version"
    )));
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

    static class HttpStatusException extends IOException {
        private final int statusCode;

        HttpStatusException(int statusCode) {
            super("HTTP " + statusCode);
            this.statusCode = statusCode;
        }

        int getStatusCode() {
            return statusCode;
        }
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
        private String sourceEndpoint;
        private Map<String, String> queryParams;

        ParsedGachaUrl(@NonNull GameType gameType,
                       @NonNull String scheme,
                       @NonNull String authority,
                       @NonNull String basePathDir,
                       @NonNull String sourceEndpoint,
                       @NonNull Map<String, String> queryParams) {
            this.gameType = gameType;
            this.scheme = scheme;
            this.authority = authority;
            this.basePathDir = basePathDir;
            this.sourceEndpoint = sourceEndpoint;
            this.queryParams = queryParams;
        }

        @NonNull
        public GameType getGameType() {
            return gameType;
        }

        @NonNull
        public String buildPageUrl(@NonNull BannerQuerySpec spec, int page, @NonNull String endId) {
            Map<String, String> params = new LinkedHashMap<>(queryParams);
            params.remove("begin_id");
            params.put("gacha_type", spec.getGachaTypeCode());
            if (spec.isIncludeRealGachaType()) {
                params.put("real_gacha_type", spec.getGachaTypeCode());
            }
            params.put("page", String.valueOf(page));
            params.put("size", String.valueOf(PAGE_SIZE));
            params.put("end_id", endId);

            String endpoint = usesV3Endpoint(spec)
                    ? sourceEndpoint
                    : spec.getEndpointName();

            StringBuilder query = new StringBuilder();
            for (Map.Entry<String, String> entry : params.entrySet()) {
                if (query.length() > 0) {
                    query.append('&');
                }
                query.append(entry.getKey()).append('=').append(entry.getValue());
            }
            return scheme + "://" + authority + basePathDir + endpoint + "?" + query;
        }

        public void clear() {
            if (queryParams != null) {
                queryParams.clear();
                queryParams = Collections.emptyMap();
            }
            scheme = "";
            authority = "";
            basePathDir = "";
            sourceEndpoint = "";
        }

        boolean usesV3Endpoint(@NonNull BannerQuerySpec spec) {
            return "getGachaLogV3".equals(sourceEndpoint)
                    && "getGachaLog".equals(spec.getEndpointName());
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
        String cleaned = stripOuterWhitespaceAndQuotes(rawInput);
        if (cleaned.isEmpty()) {
            return null;
        }
        Matcher matcher = URL_PATTERN.matcher(cleaned);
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
    private static String stripOuterWhitespaceAndQuotes(@NonNull String rawInput) {
        String value = rawInput.trim();
        while (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            boolean matchingQuote = (first == '"' && last == '"')
                    || (first == '\'' && last == '\'')
                    || (first == '`' && last == '`');
            if (!matchingQuote) {
                break;
            }
            value = value.substring(1, value.length() - 1).trim();
        }
        return value;
    }

    @NonNull
    public ParsedGachaUrl parseAndValidateUrl(@Nullable String rawInput) throws ApiException {
        return parseAndValidateUrl(rawInput, resolveApiLang(), null);
    }

    @NonNull
    public ParsedGachaUrl parseAndValidateUrl(@Nullable String rawInput, @NonNull String targetLang) throws ApiException {
        return parseAndValidateUrl(rawInput, targetLang, null);
    }

    @NonNull
    public ParsedGachaUrl parseAndValidateUrl(@Nullable String rawInput,
                                              @NonNull String targetLang,
                                              @Nullable GameType fallbackGameType) throws ApiException {
        String extracted = extractUrl(rawInput);
        if (extracted == null) {
            throw new ApiException(ErrorCode.INVALID_URL, getMessage(R.string.import_error_invalid_url, "Invalid URL. Make sure it is copied completely."));
        }

        URI uri = parseHttpsUri(extracted);
        String normalizedHost = uri.getHost().toLowerCase(Locale.ROOT);
        String path = uri.getRawPath();

        if (isWebViewUrl(path, uri.getRawFragment())) {
            return parseWebViewUrl(uri, normalizedHost, path, targetLang, fallbackGameType);
        }

        Map<String, String> queryParams = parseRawQuery(uri.getRawQuery());
        String authKey = queryParams.get("authkey");
        if (authKey == null || authKey.trim().isEmpty()) {
            throw new ApiException(ErrorCode.MISSING_AUTHKEY, getMessage(R.string.import_error_missing_authkey, "Link does not contain an authkey parameter."));
        }

        GameType gameType = detectGameType(normalizedHost, path, queryParams.get("game_biz"));
        if (gameType == null) {
            throw new ApiException(ErrorCode.UNSUPPORTED_GAME, getMessage(R.string.import_error_unsupported_game, "Unsupported game. Only Genshin Impact, Honkai: Star Rail, and Zenless Zone Zero are supported."));
        }

        if (isDisallowedHost(normalizedHost) || !isAllowedPath(path)) {
            throw new ApiException(ErrorCode.INVALID_URL, getMessage(R.string.import_error_invalid_url, "Invalid URL. Make sure it is copied completely."));
        }

        queryParams.put("lang", targetLang);

        String basePathDir = extractBasePathDir(path);
        String sourceEndpoint = path.substring(path.lastIndexOf('/') + 1);
        return new ParsedGachaUrl(gameType, "https", normalizedHost, basePathDir, sourceEndpoint, queryParams);
    }

    @NonNull
    private URI parseHttpsUri(@NonNull String url) throws ApiException {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.INVALID_URL, getMessage(R.string.import_error_invalid_url, "Invalid URL. Make sure it is copied completely."), e);
        }

        String scheme = uri.getScheme();
        String host = uri.getHost();
        String path = uri.getRawPath();
        if (!"https".equalsIgnoreCase(scheme)
                || uri.getRawUserInfo() != null
                || uri.getPort() != -1
                || host == null || host.isEmpty()
                || path == null) {
            throw new ApiException(ErrorCode.INVALID_URL, getMessage(R.string.import_error_invalid_url, "Invalid URL. Make sure it is copied completely."));
        }
        return uri;
    }

    @NonNull
    private ParsedGachaUrl parseWebViewUrl(@NonNull URI uri,
                                           @NonNull String normalizedHost,
                                           @NonNull String path,
                                           @NonNull String targetLang,
                                           @Nullable GameType fallbackGameType) throws ApiException {
        if (isDisallowedHost(normalizedHost) || path.contains("..") || path.contains("//")) {
            throw new ApiException(ErrorCode.INVALID_URL, getMessage(R.string.import_error_invalid_url, "Invalid URL. Make sure it is copied completely."));
        }

        Map<String, String> rawParams = extractWebViewQueryParams(uri);
        String authKey = rawParams.get("authkey");
        if (authKey == null || authKey.trim().isEmpty()) {
            throw new ApiException(ErrorCode.MISSING_AUTHKEY, getMessage(R.string.import_error_missing_authkey, "Link does not contain an authkey parameter."));
        }

        String gameBiz = rawParams.get("game_biz");
        GameType gameType = detectGameType(normalizedHost, path, gameBiz);
        if (gameType == null) {
            gameType = fallbackGameType;
        }
        if (gameType == null) {
            throw new ApiException(ErrorCode.UNSUPPORTED_GAME, getMessage(R.string.import_error_unsupported_game, "Unsupported game. Only Genshin Impact, Honkai: Star Rail, and Zenless Zone Zero are supported."));
        }

        String apiEndpointUrl = resolveApiEndpointUrl(gameType, gameBiz, normalizedHost);
        if (apiEndpointUrl == null) {
            throw new ApiException(ErrorCode.UNSUPPORTED_GAME, getMessage(R.string.import_error_unsupported_game, "Unsupported game. Only Genshin Impact, Honkai: Star Rail, and Zenless Zone Zero are supported."));
        }

        URI apiUri = parseHttpsUri(apiEndpointUrl);
        String apiHost = apiUri.getHost().toLowerCase(Locale.ROOT);
        String apiPath = apiUri.getRawPath();
        if (isDisallowedHost(apiHost) || !isAllowedPath(apiPath)) {
            throw new ApiException(ErrorCode.INVALID_URL, getMessage(R.string.import_error_invalid_url, "Invalid URL. Make sure it is copied completely."));
        }

        Map<String, String> filteredParams = filterApiQueryParams(rawParams);
        filteredParams.put("lang", targetLang);

        String basePathDir = extractBasePathDir(apiPath);
        String sourceEndpoint = apiPath.substring(apiPath.lastIndexOf('/') + 1);
        return new ParsedGachaUrl(gameType, "https", apiHost, basePathDir, sourceEndpoint, filteredParams);
    }

    private static boolean isWebViewUrl(@NonNull String path, @Nullable String rawFragment) {
        if (isAllowedPath(path)) {
            return false;
        }
        if (path.toLowerCase(Locale.ROOT).contains("index.html")) {
            return true;
        }
        return rawFragment != null && rawFragment.toLowerCase(Locale.ROOT).startsWith("/log");
    }

    @NonNull
    private static Map<String, String> extractWebViewQueryParams(@NonNull URI uri) {
        Map<String, String> params = new LinkedHashMap<>(parseRawQuery(uri.getRawQuery()));
        String rawFragment = uri.getRawFragment();
        if (rawFragment != null) {
            int queryIdx = rawFragment.indexOf('?');
            if (queryIdx >= 0 && queryIdx + 1 < rawFragment.length()) {
                params.putAll(parseRawQuery(rawFragment.substring(queryIdx + 1)));
            }
        }
        return params;
    }

    @NonNull
    private static Map<String, String> filterApiQueryParams(@NonNull Map<String, String> rawParams) {
        Map<String, String> filtered = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : rawParams.entrySet()) {
            if (WEBVIEW_API_PARAMS.contains(entry.getKey())) {
                filtered.put(entry.getKey(), entry.getValue());
            }
        }
        return filtered;
    }

    @Nullable
    private static String resolveApiEndpointUrl(@NonNull GameType gameType,
                                                @Nullable String gameBiz,
                                                @NonNull String sourceHost) {
        boolean isCn = (gameBiz != null && gameBiz.toLowerCase(Locale.ROOT).endsWith("_cn"))
                || sourceHost.endsWith(".mihoyo.com");
        switch (gameType) {
            case GENSHIN:
                return isCn
                        ? "https://public-operation-hk4e.mihoyo.com/gacha_info/api/getGachaLog"
                        : "https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog";
            case HSR:
                return isCn
                        ? "https://public-operation-hkrpg.mihoyo.com/common/gacha_record/api/getGachaLog"
                        : "https://public-operation-hkrpg-sg.hoyoverse.com/common/gacha_record/api/getGachaLog";
            case ZZZ:
                return isCn
                        ? "https://public-operation-nap.mihoyo.com/common/gacha_record/api/getGachaLog"
                        : "https://public-operation-nap-sg.hoyoverse.com/common/gacha_record/api/getGachaLog";
            default:
                return null;
        }
    }

    private static boolean isDisallowedHost(@NonNull String host) {
        if (host.endsWith(".")) {
            return true;
        }
        String suffix;
        if (host.endsWith(".hoyoverse.com")) {
            suffix = ".hoyoverse.com";
        } else if (host.endsWith(".mihoyo.com")) {
            suffix = ".mihoyo.com";
        } else {
            return true;
        }
        return host.length() <= suffix.length();
    }

    private static boolean isAllowedPath(@NonNull String path) {
        if (path.contains("..") || path.contains("//")) {
            return false;
        }
        return path.endsWith("/getGachaLog")
                || path.endsWith("/getGachaLogV3")
                || path.endsWith("/getLdGachaLog");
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
                boolean isV3 = parsedUrl.usesV3Endpoint(spec);
                int page = 1;
                String endId = "0";
                Set<String> seenIds = new HashSet<>();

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

                    Integer retcodeObj = optInt(root);
                    if (retcodeObj == null) {
                        throw new ApiException(ErrorCode.API_ERROR, getMessage(R.string.import_error_api_generic, "Server error: invalid response", "invalid response"));
                    }
                    int retcode = retcodeObj;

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
                        String apiMsg = optString(root, "message");
                        if (apiMsg == null || apiMsg.trim().isEmpty()) {
                            apiMsg = "retcode=" + retcode;
                        }
                        throw new ApiException(ErrorCode.API_ERROR, getMessage(R.string.import_error_api_generic, "Server error: " + apiMsg, apiMsg));
                    }

                    JsonObject dataObj = root.has("data") && root.get("data").isJsonObject()
                            ? root.getAsJsonObject("data")
                            : null;
                    if (dataObj == null || !dataObj.has("list") || !dataObj.get("list").isJsonArray()) {
                        break;
                    }

                    JsonArray list = dataObj.getAsJsonArray("list");
                    if (list.isEmpty()) {
                        break;
                    }

                    String lastId = endId;
                    int addedInPage = 0;
                    for (JsonElement elem : list) {
                        if (!elem.isJsonObject()) {
                            continue;
                        }
                        JsonObject item = elem.getAsJsonObject();
                        String recordId = optString(item, "id");
                        if (recordId != null && !recordId.isEmpty()) {
                            lastId = recordId;
                            if (!seenIds.add(recordId)) {
                                continue;
                            }
                        }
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
                        addedInPage++;
                    }

                    if (progressListener != null) {
                        progressListener.onProgress(spec.getBannerType(), page, allPulls.size());
                    }

                    boolean stopByPageSize = !isV3 && list.size() < PAGE_SIZE;
                    if (stopByPageSize || addedInPage == 0 || lastId.equals(endId) || page >= MAX_PAGES_PER_BANNER) {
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
        Integer retcode = optInt(root);
        if (retcode != null && retcode == -110) {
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
                throw new ApiException(ErrorCode.API_ERROR, getMessage(R.string.import_error_api_generic, "Server error: empty response", "empty response"));
            }
            return obj;
        } catch (ApiException e) {
            throw e;
        } catch (HttpStatusException e) {
            if (e.getStatusCode() == HTTP_TOO_MANY_REQUESTS) {
                throw new ApiException(ErrorCode.RATE_LIMITED, getMessage(R.string.import_error_rate_limited, "Too many requests. Please wait a moment and try again."), e);
            }
            String statusMsg = "HTTP " + e.getStatusCode();
            throw new ApiException(ErrorCode.API_ERROR, getMessage(R.string.import_error_api_generic, "Server error: " + statusMsg, statusMsg), e);
        } catch (JsonParseException | IllegalStateException | ClassCastException e) {
            throw new ApiException(ErrorCode.API_ERROR, getMessage(R.string.import_error_api_generic, "Server error: invalid response", "invalid response"), e);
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
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("Accept", "application/json");

            int code = conn.getResponseCode();
            if (code >= 300 && code < 400) {
                throw new HttpStatusException(code);
            }
            if (code == HTTP_TOO_MANY_REQUESTS) {
                throw new HttpStatusException(code);
            }
            InputStream stream = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            if (stream == null) {
                throw new HttpStatusException(code);
            }
            String body = readStreamWithLimit(stream);
            if (code < 200 || code >= 300) {
                String trimmed = body.trim();
                if (!trimmed.startsWith("{")) {
                    throw new HttpStatusException(code);
                }
            }
            return body;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    @NonNull
    private static String readStreamWithLimit(@NonNull InputStream stream) throws IOException {
        InputStream limitedStream = new FilterInputStream(stream) {
            private int totalBytes = 0;

            @Override
            public int read() throws IOException {
                int b = super.read();
                if (b != -1) {
                    totalBytes++;
                    if (totalBytes > MAX_RESPONSE_BYTES) {
                        throw new IOException("Response exceeds maximum allowed size");
                    }
                }
                return b;
            }

            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                int read = super.read(b, off, len);
                if (read > 0) {
                    totalBytes += read;
                    if (totalBytes > MAX_RESPONSE_BYTES) {
                        throw new IOException("Response exceeds maximum allowed size");
                    }
                }
                return read;
            }
        };
        try (InputStreamReader reader = new InputStreamReader(limitedStream, StandardCharsets.UTF_8)) {
            StringBuilder sb = new StringBuilder();
            char[] buffer = new char[4096];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                sb.append(buffer, 0, read);
            }
            return sb.toString();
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
        if (!obj.has(key)) {
            return null;
        }
        JsonElement elem = obj.get(key);
        if (elem == null || elem.isJsonNull() || !elem.isJsonPrimitive()) {
            return null;
        }
        return elem.getAsString();
    }

    @Nullable
    private static Integer optInt(@NonNull JsonObject obj) {
        if (!obj.has("retcode")) {
            return null;
        }
        JsonElement elem = obj.get("retcode");
        if (elem == null || elem.isJsonNull() || !elem.isJsonPrimitive()) {
            return null;
        }
        try {
            return elem.getAsInt();
        } catch (NumberFormatException | ClassCastException | UnsupportedOperationException e) {
            return null;
        }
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
