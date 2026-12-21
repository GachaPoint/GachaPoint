package ru.menshovanton.gachapoint.data.exchange;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.network.GachaLogApiClient;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;

public class UigfSrgfParser {

    private static final DateTimeFormatter HOYO_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US);

    public static class ParseException extends Exception {
        public ParseException(@NonNull String message) {
            super(message);
        }

        public ParseException(@NonNull String message, @Nullable Throwable cause) {
            super(message, cause);
        }
    }

    public static class ParseResult {
        private final GameType gameType;
        private final String uid;
        private final List<WishMergeEngine.ImportedPull> pulls;
        private final int unrecognizedCount;

        public ParseResult(@NonNull GameType gameType,
                           @Nullable String uid,
                           @NonNull List<WishMergeEngine.ImportedPull> pulls,
                           @NonNull String formatName) {
            this(gameType, uid, pulls, formatName, 0);
        }

        public ParseResult(@NonNull GameType gameType,
                           @Nullable String uid,
                           @NonNull List<WishMergeEngine.ImportedPull> pulls,
                           @NonNull String formatName,
                           int unrecognizedCount) {
            this.gameType = gameType;
            this.uid = uid;
            this.pulls = pulls;
            this.unrecognizedCount = unrecognizedCount;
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

        public int getUnrecognizedCount() {
            return unrecognizedCount;
        }
    }

    @Nullable
    private final Context context;
    @Nullable
    private final PaimonMoeLocalDataParser paimonMoeParser;

    public UigfSrgfParser(@Nullable Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.paimonMoeParser = null;
    }

    public UigfSrgfParser(@Nullable Context context, @NonNull CatalogRepository catalogRepository) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.paimonMoeParser = new PaimonMoeLocalDataParser(this.context, catalogRepository);
    }

    public UigfSrgfParser(@Nullable Context context, @NonNull PaimonMoeLocalDataParser.ItemLookup itemLookup) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.paimonMoeParser = new PaimonMoeLocalDataParser(this.context, itemLookup);
    }

    @NonNull
    public ParseResult parse(@Nullable String jsonContent, @Nullable GameType preferredGameType) throws ParseException {
        if (jsonContent == null || jsonContent.trim().isEmpty()) {
            throw new ParseException(getMessage(R.string.import_file_error_invalid_json, "Invalid JSON file."));
        }

        JSONObject root;
        try {
            root = new JSONObject(jsonContent);
        } catch (JSONException e) {
            throw new ParseException(getMessage(R.string.import_file_error_invalid_json, "Invalid JSON file."), e);
        }

        JSONObject info = root.optJSONObject("info");
        if (isUigfV4(root, info)) {
            return parseUigfV4(root, preferredGameType);
        }

        if (info != null && !optNonNullString(info, "uigf_version", "").trim().isEmpty()) {
            return parseUigfLegacy(root, info);
        }

        if (info != null && !optNonNullString(info, "srgf_version", "").trim().isEmpty()) {
            return parseSrgf(root, info);
        }

        if (PaimonMoeLocalDataParser.isPaimonMoeJson(jsonContent)) {
            PaimonMoeLocalDataParser parser = paimonMoeParser != null
                    ? paimonMoeParser
                    : new PaimonMoeLocalDataParser(context, (g, slug) -> null);
            return parser.parse(jsonContent);
        }

        throw new ParseException(getMessage(R.string.import_file_error_unsupported_format, "Unsupported file format. Expected UIGF or SRGF JSON."));
    }

    private boolean isUigfV4(@NonNull JSONObject root, @Nullable JSONObject info) {
        if (info != null && optNonNullString(info, "version", "").trim().toLowerCase(Locale.ROOT).startsWith("v4")) {
            return true;
        }
        return root.has("hk4e") || root.has("hkrpg") || root.has("nap");
    }

    @NonNull
    private ParseResult parseUigfLegacy(@NonNull JSONObject root, @NonNull JSONObject info) throws ParseException {
        String uid = normalizeUid(optNonNullString(info, "uid", ""));
        String version = optNonNullString(info, "uigf_version", "v3.0").trim();
        JSONArray list = root.optJSONArray("list");
        if (list == null || list.length() == 0) {
            throw new ParseException(getMessage(R.string.import_file_error_empty_list, "The file contains no pull records."));
        }
        List<WishMergeEngine.ImportedPull> pulls = parsePullArray(GameType.GENSHIN, uid, list, true);
        if (pulls.isEmpty()) {
            throw new ParseException(getMessage(R.string.import_file_error_empty_list, "The file contains no pull records."));
        }
        return new ParseResult(GameType.GENSHIN, uid, pulls, "UIGF " + version);
    }

    @NonNull
    private ParseResult parseSrgf(@NonNull JSONObject root, @NonNull JSONObject info) throws ParseException {
        String uid = normalizeUid(optNonNullString(info, "uid", ""));
        String version = optNonNullString(info, "srgf_version", "v1.0").trim();
        JSONArray list = root.optJSONArray("list");
        if (list == null || list.length() == 0) {
            throw new ParseException(getMessage(R.string.import_file_error_empty_list, "The file contains no pull records."));
        }
        List<WishMergeEngine.ImportedPull> pulls = parsePullArray(GameType.HSR, uid, list, false);
        if (pulls.isEmpty()) {
            throw new ParseException(getMessage(R.string.import_file_error_empty_list, "The file contains no pull records."));
        }
        return new ParseResult(GameType.HSR, uid, pulls, "SRGF " + version);
    }

    @NonNull
    private ParseResult parseUigfV4(@NonNull JSONObject root, @Nullable GameType preferredGameType) throws ParseException {
        List<GameType> candidates = new ArrayList<>();
        if ((preferredGameType == GameType.GENSHIN || preferredGameType == GameType.HSR || preferredGameType == GameType.ZZZ)) {
            candidates.add(preferredGameType);
        }
        for (GameType gt : Arrays.asList(GameType.GENSHIN, GameType.HSR, GameType.ZZZ)) {
            if (!candidates.contains(gt)) {
                candidates.add(gt);
            }
        }

        for (GameType gameType : candidates) {
            String key = getV4GameKey(gameType);
            JSONArray accounts = root.optJSONArray(key);
            if (accounts == null || accounts.length() == 0) {
                continue;
            }
            for (int i = 0; i < accounts.length(); i++) {
                JSONObject accountObj = accounts.optJSONObject(i);
                if (accountObj == null) {
                    continue;
                }
                JSONArray list = accountObj.optJSONArray("list");
                if (list == null || list.length() == 0) {
                    continue;
                }
                String uid = normalizeUid(optNonNullString(accountObj, "uid", ""));
                List<WishMergeEngine.ImportedPull> pulls = parsePullArray(gameType, uid, list, true);
                if (!pulls.isEmpty()) {
                    return new ParseResult(gameType, uid, pulls, "UIGF v4.0");
                }
            }
        }

        throw new ParseException(getMessage(R.string.import_file_error_empty_list, "The file contains no pull records."));
    }

    @NonNull
    private List<WishMergeEngine.ImportedPull> parsePullArray(@NonNull GameType gameType,
                                                            @Nullable String defaultUid,
                                                            @NonNull JSONArray list,
                                                            boolean preferUigfGachaType) {
        List<WishMergeEngine.ImportedPull> result = new ArrayList<>(list.length());
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.optJSONObject(i);
            if (item == null) {
                continue;
            }
            String recordId = normalizeEmpty(optNonNullString(item, "id", ""));
            String uid = normalizeUid(optNonNullString(item, "uid", ""));
            if (uid == null) {
                uid = defaultUid;
            }
            String itemId = normalizeEmpty(optNonNullString(item, "item_id", ""));
            String itemName = optNonNullString(item, "name", "");
            String rankType = optNonNullString(item, "rank_type", "");
            String timeStr = optNonNullString(item, "time", "");

            String gachaCode = null;
            if (preferUigfGachaType) {
                gachaCode = normalizeEmpty(optNonNullString(item, "uigf_gacha_type", ""));
            }
            if (gachaCode == null) {
                gachaCode = normalizeEmpty(optNonNullString(item, "gacha_type", ""));
            }

            BannerType bannerType = mapBannerType(gameType, gachaCode);
            RareType rarity = GachaLogApiClient.mapRankType(gameType, rankType);
            long timestamp = parseTimestampMillis(timeStr);

            result.add(new WishMergeEngine.ImportedPull(
                    gameType,
                    bannerType,
                    recordId,
                    uid,
                    itemId,
                    itemName,
                    rarity,
                    timestamp
            ));
        }
        return result;
    }

    @NonNull
    public static BannerType mapBannerType(@NonNull GameType gameType, @Nullable String gachaCode) {
        if (gachaCode == null) {
            return BannerType.EVENT;
        }
        String code = gachaCode.trim();
        switch (gameType) {
            case GENSHIN:
                switch (code) {
                    case "302":
                        return BannerType.WEAPON;
                    case "200":
                        return BannerType.STANDARD;
                    case "100":
                        return BannerType.BEGINNER;
                    case "500":
                        return BannerType.CHRONICLE;
                    case "301":
                    case "400":
                    default:
                        return BannerType.EVENT;
                }
            case HSR:
                switch (code) {
                    case "12":
                        return BannerType.WEAPON;
                    case "1":
                        return BannerType.STANDARD;
                    case "2":
                        return BannerType.BEGINNER;
                    case "21":
                    case "22":
                        return BannerType.CHRONICLE;
                    case "11":
                    default:
                        return BannerType.EVENT;
                }
            case ZZZ:
                switch (code) {
                    case "3":
                        return BannerType.WEAPON;
                    case "1":
                        return BannerType.STANDARD;
                    case "5":
                        return BannerType.BANGBOO;
                    case "2":
                    default:
                        return BannerType.EVENT;
                }
            default:
                return BannerType.EVENT;
        }
    }

    @NonNull
    private static String getV4GameKey(@NonNull GameType gameType) {
        switch (gameType) {
            case HSR:
                return "hkrpg";
            case ZZZ:
                return "nap";
            case GENSHIN:
            default:
                return "hk4e";
        }
    }

    private static long parseTimestampMillis(@Nullable String timeStr) {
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
        try {
            return LocalDate.parse(trimmed).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (Exception ignored) {
        }
        return System.currentTimeMillis();
    }

    @NonNull
    private static String optNonNullString(@NonNull JSONObject obj, @NonNull String key, @NonNull String fallback) {
        if (obj.isNull(key)) {
            return fallback;
        }
        return obj.optString(key, fallback);
    }

    @Nullable
    private static String normalizeUid(@Nullable String raw) {
        String clean = normalizeEmpty(raw);
        if (clean == null || "0".equals(clean)) {
            return null;
        }
        return clean;
    }

    @Nullable
    private static String normalizeEmpty(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @NonNull
    private String getMessage(int resId, @NonNull String fallback) {
        if (context != null) {
            try {
                return context.getString(resId);
            } catch (Exception ignored) {
            }
        }
        return fallback;
    }
}
