package ru.menshovanton.gachapoint.data.exchange;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

    private static final class InfoMeta {
        @Nullable
        String uid;
        @NonNull
        String uigfVersion = "";
        @NonNull
        String srgfVersion = "";
        @NonNull
        String version = "";
    }

    private static final class RawPull {
        @Nullable
        String recordId;
        @Nullable
        String uid;
        @Nullable
        String itemId;
        @NonNull
        String itemName = "";
        @NonNull
        String rankType = "";
        @NonNull
        String time = "";
        @Nullable
        String uigfGachaType;
        @Nullable
        String gachaType;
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
        return parse(new StringReader(jsonContent), preferredGameType);
    }

    @NonNull
    public ParseResult parse(@NonNull InputStream inputStream, @Nullable GameType preferredGameType) throws ParseException {
        Reader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        return parse(reader, preferredGameType);
    }

    @NonNull
    public ParseResult parse(@NonNull Reader reader, @Nullable GameType preferredGameType) throws ParseException {
        InfoMeta info = null;
        List<RawPull> rawListPulls = null;
        boolean hasV4Keys = false;
        Map<GameType, ParseResult> v4Results = new EnumMap<>(GameType.class);
        JsonObject paimonRoot = null;

        try {
            JsonReader jsonReader = new JsonReader(reader);
            if (jsonReader.peek() != JsonToken.BEGIN_OBJECT) {
                throw new ParseException(getMessage(R.string.import_file_error_invalid_json, "Invalid JSON file."));
            }
            jsonReader.beginObject();
            while (jsonReader.hasNext()) {
                String key = jsonReader.nextName();
                if ("info".equals(key)) {
                    if (jsonReader.peek() == JsonToken.BEGIN_OBJECT) {
                        info = readInfoMeta(jsonReader);
                    } else {
                        jsonReader.skipValue();
                    }
                } else if ("list".equals(key)) {
                    if (jsonReader.peek() == JsonToken.BEGIN_ARRAY) {
                        rawListPulls = readRawPullArray(jsonReader);
                    } else {
                        jsonReader.skipValue();
                    }
                } else if ("hk4e".equals(key) || "hkrpg".equals(key) || "nap".equals(key)) {
                    hasV4Keys = true;
                    GameType v4Game = v4KeyToGameType(key);
                    boolean alreadyHavePreferred = preferredGameType != null && v4Results.containsKey(preferredGameType);
                    if (jsonReader.peek() == JsonToken.BEGIN_ARRAY && !alreadyHavePreferred && !v4Results.containsKey(v4Game)) {
                        ParseResult res = readV4GameAccounts(jsonReader, v4Game);
                        if (res != null) {
                            v4Results.put(v4Game, res);
                        }
                    } else {
                        jsonReader.skipValue();
                    }
                } else if (isPaimonMoeCandidateKey(key)) {
                    if (paimonRoot == null) {
                        paimonRoot = new JsonObject();
                    }
                    paimonRoot.add(key, JsonParser.parseReader(jsonReader));
                } else {
                    jsonReader.skipValue();
                }
            }
            jsonReader.endObject();
            if (jsonReader.peek() != JsonToken.END_DOCUMENT) {
                throw new ParseException(getMessage(R.string.import_file_error_invalid_json, "Invalid JSON file."));
            }
        } catch (ParseException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new ParseException(getMessage(R.string.import_file_error_invalid_json, "Invalid JSON file."), e);
        }

        if (isUigfV4(hasV4Keys, info)) {
            List<GameType> candidates = buildV4Candidates(preferredGameType);
            for (GameType gameType : candidates) {
                ParseResult res = v4Results.get(gameType);
                if (res != null) {
                    return res;
                }
            }
            throw new ParseException(getMessage(R.string.import_file_error_empty_list, "The file contains no pull records."));
        }

        if (info != null && !info.uigfVersion.isEmpty()) {
            if (rawListPulls == null || rawListPulls.isEmpty()) {
                throw new ParseException(getMessage(R.string.import_file_error_empty_list, "The file contains no pull records."));
            }
            List<WishMergeEngine.ImportedPull> pulls = convertRawPulls(GameType.GENSHIN, info.uid, rawListPulls, true);
            return new ParseResult(GameType.GENSHIN, info.uid, pulls, "UIGF " + info.uigfVersion);
        }

        if (info != null && !info.srgfVersion.isEmpty()) {
            if (rawListPulls == null || rawListPulls.isEmpty()) {
                throw new ParseException(getMessage(R.string.import_file_error_empty_list, "The file contains no pull records."));
            }
            List<WishMergeEngine.ImportedPull> pulls = convertRawPulls(GameType.HSR, info.uid, rawListPulls, false);
            return new ParseResult(GameType.HSR, info.uid, pulls, "SRGF " + info.srgfVersion);
        }

        if (paimonRoot != null && PaimonMoeLocalDataParser.isPaimonMoeObject(paimonRoot)) {
            PaimonMoeLocalDataParser parser = paimonMoeParser != null
                    ? paimonMoeParser
                    : new PaimonMoeLocalDataParser(context, (g, slug) -> null);
            return parser.parse(paimonRoot);
        }

        throw new ParseException(getMessage(R.string.import_file_error_unsupported_format, "Unsupported file format. Expected UIGF or SRGF JSON."));
    }

    private static boolean isPaimonMoeCandidateKey(@NonNull String key) {
        return key.startsWith("wish-counter-")
                || key.contains("-wish-counter-")
                || "server".equals(key)
                || "ar".equals(key)
                || "wl".equals(key);
    }

    private static boolean isUigfV4(boolean hasV4Keys, @Nullable InfoMeta info) {
        if (hasV4Keys) {
            return true;
        }
        return info != null && info.version.toLowerCase(Locale.ROOT).startsWith("v4");
    }

    @NonNull
    private static List<GameType> buildV4Candidates(@Nullable GameType preferredGameType) {
        List<GameType> candidates = new ArrayList<>(3);
        if (preferredGameType == GameType.GENSHIN || preferredGameType == GameType.HSR || preferredGameType == GameType.ZZZ) {
            candidates.add(preferredGameType);
        }
        for (GameType gt : Arrays.asList(GameType.GENSHIN, GameType.HSR, GameType.ZZZ)) {
            if (!candidates.contains(gt)) {
                candidates.add(gt);
            }
        }
        return candidates;
    }

    @NonNull
    private static GameType v4KeyToGameType(@NonNull String key) {
        switch (key) {
            case "hkrpg":
                return GameType.HSR;
            case "nap":
                return GameType.ZZZ;
            case "hk4e":
            default:
                return GameType.GENSHIN;
        }
    }

    @NonNull
    private InfoMeta readInfoMeta(@NonNull JsonReader reader) throws IOException {
        InfoMeta meta = new InfoMeta();
        reader.beginObject();
        while (reader.hasNext()) {
            String key = reader.nextName();
            switch (key) {
                case "uid":
                    meta.uid = normalizeUid(readNullableString(reader));
                    break;
                case "uigf_version":
                    String uigfVer = readNullableString(reader);
                    meta.uigfVersion = uigfVer != null ? uigfVer.trim() : "";
                    break;
                case "srgf_version":
                    String srgfVer = readNullableString(reader);
                    meta.srgfVersion = srgfVer != null ? srgfVer.trim() : "";
                    break;
                case "version":
                    String ver = readNullableString(reader);
                    meta.version = ver != null ? ver.trim() : "";
                    break;
                default:
                    reader.skipValue();
                    break;
            }
        }
        reader.endObject();
        return meta;
    }

    @Nullable
    private ParseResult readV4GameAccounts(@NonNull JsonReader reader, @NonNull GameType gameType) throws IOException {
        ParseResult found = null;
        reader.beginArray();
        while (reader.hasNext()) {
            if (found != null || reader.peek() != JsonToken.BEGIN_OBJECT) {
                reader.skipValue();
                continue;
            }
            String accountUid = null;
            List<RawPull> rawPulls = null;
            reader.beginObject();
            while (reader.hasNext()) {
                String key = reader.nextName();
                if ("uid".equals(key)) {
                    accountUid = normalizeUid(readNullableString(reader));
                } else if ("list".equals(key)) {
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        rawPulls = readRawPullArray(reader);
                    } else {
                        reader.skipValue();
                    }
                } else {
                    reader.skipValue();
                }
            }
            reader.endObject();

            if (rawPulls != null && !rawPulls.isEmpty()) {
                List<WishMergeEngine.ImportedPull> pulls = convertRawPulls(gameType, accountUid, rawPulls, true);
                if (!pulls.isEmpty()) {
                    found = new ParseResult(gameType, accountUid, pulls, "UIGF v4.0");
                }
            }
        }
        reader.endArray();
        return found;
    }

    @NonNull
    private List<RawPull> readRawPullArray(@NonNull JsonReader reader) throws IOException {
        List<RawPull> list = new ArrayList<>();
        reader.beginArray();
        while (reader.hasNext()) {
            if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                reader.skipValue();
                continue;
            }
            RawPull raw = new RawPull();
            reader.beginObject();
            while (reader.hasNext()) {
                String key = reader.nextName();
                switch (key) {
                    case "id":
                        raw.recordId = normalizeEmpty(readNullableString(reader));
                        break;
                    case "uid":
                        raw.uid = normalizeUid(readNullableString(reader));
                        break;
                    case "item_id":
                        raw.itemId = normalizeEmpty(readNullableString(reader));
                        break;
                    case "name":
                        String name = readNullableString(reader);
                        if (name != null) {
                            raw.itemName = name;
                        }
                        break;
                    case "rank_type":
                        String rank = readNullableString(reader);
                        if (rank != null) {
                            raw.rankType = rank;
                        }
                        break;
                    case "time":
                        String time = readNullableString(reader);
                        if (time != null) {
                            raw.time = time;
                        }
                        break;
                    case "uigf_gacha_type":
                        raw.uigfGachaType = normalizeEmpty(readNullableString(reader));
                        break;
                    case "gacha_type":
                        raw.gachaType = normalizeEmpty(readNullableString(reader));
                        break;
                    default:
                        reader.skipValue();
                        break;
                }
            }
            reader.endObject();
            list.add(raw);
        }
        reader.endArray();
        return list;
    }

    @NonNull
    private List<WishMergeEngine.ImportedPull> convertRawPulls(@NonNull GameType gameType,
                                                               @Nullable String defaultUid,
                                                               @NonNull List<RawPull> rawPulls,
                                                               boolean preferUigfGachaType) {
        List<WishMergeEngine.ImportedPull> result = new ArrayList<>(rawPulls.size());
        for (RawPull raw : rawPulls) {
            String uid = raw.uid != null ? raw.uid : defaultUid;
            String gachaCode = preferUigfGachaType ? raw.uigfGachaType : null;
            if (gachaCode == null) {
                gachaCode = raw.gachaType;
            }
            BannerType bannerType = mapBannerType(gameType, gachaCode);
            RareType rarity = GachaLogApiClient.mapRankType(gameType, raw.rankType);
            long timestamp = parseTimestampMillis(raw.time);
            result.add(new WishMergeEngine.ImportedPull(
                    gameType,
                    bannerType,
                    raw.recordId,
                    uid,
                    raw.itemId,
                    raw.itemName,
                    rarity,
                    timestamp
            ));
        }
        return result;
    }

    @Nullable
    private static String readNullableString(@NonNull JsonReader reader) throws IOException {
        JsonToken token = reader.peek();
        switch (token) {
            case NULL:
                reader.nextNull();
                return null;
            case STRING:
            case NUMBER:
                return reader.nextString();
            case BOOLEAN:
                return Boolean.toString(reader.nextBoolean());
            default:
                reader.skipValue();
                return null;
        }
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
