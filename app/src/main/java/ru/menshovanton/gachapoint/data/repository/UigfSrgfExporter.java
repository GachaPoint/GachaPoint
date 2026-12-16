package ru.menshovanton.gachapoint.data.repository;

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
import java.util.List;
import java.util.Locale;

import ru.menshovanton.gachapoint.BuildConfig;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.Pull;

public class UigfSrgfExporter {

    private static final String DEFAULT_UID = "000000000";
    private static final String EXPORT_APP_NAME = "GachaPoint";
    private static final long MIN_EPOCH_MILLIS_THRESHOLD = 1_000_000_000_000L;
    private static final DateTimeFormatter HOYO_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US);

    public static boolean isExportSupported(@Nullable GameType gameType) {
        return gameType == GameType.GENSHIN || gameType == GameType.HSR || gameType == GameType.ZZZ;
    }

    @NonNull
    public static String resolveLang(@Nullable Context context) {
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

    @NonNull
    public String exportToJson(@NonNull GameType gameType,
                               @NonNull List<Pull> pulls,
                               @Nullable Context context) throws JSONException {
        return exportToJson(gameType, pulls, resolveLang(context), BuildConfig.VERSION_NAME);
    }

    @NonNull
    public String exportToJson(@NonNull GameType gameType,
                               @NonNull List<Pull> pulls,
                               @NonNull String lang,
                               @NonNull String appVersion) throws JSONException {
        if (!isExportSupported(gameType)) {
            throw new IllegalArgumentException("Unsupported game for UIGF/SRGF export: " + gameType);
        }

        String uid = resolveUid(pulls);
        long exportTimestamp = System.currentTimeMillis() / 1000L;
        JSONArray listArray = buildPullListArray(gameType, pulls);

        JSONObject root = new JSONObject();
        JSONObject info = new JSONObject();
        info.put("export_timestamp", exportTimestamp);
        info.put("export_app", EXPORT_APP_NAME);
        info.put("export_app_version", appVersion);

        if (gameType == GameType.ZZZ) {
            info.put("version", "v4.0");
            root.put("info", info);

            JSONObject napAccount = new JSONObject();
            napAccount.put("uid", uid);
            napAccount.put("lang", lang);
            napAccount.put("list", listArray);

            JSONArray napArray = new JSONArray();
            napArray.put(napAccount);
            root.put("nap", napArray);
        } else if (gameType == GameType.HSR) {
            info.put("uid", uid);
            info.put("lang", lang);
            info.put("srgf_version", "v1.0");
            root.put("info", info);
            root.put("list", listArray);
        } else {
            info.put("uid", uid);
            info.put("lang", lang);
            info.put("uigf_version", "v3.0");
            root.put("info", info);
            root.put("list", listArray);
        }

        return root.toString(2);
    }

    @NonNull
    private JSONArray buildPullListArray(@NonNull GameType gameType, @NonNull List<Pull> pulls) throws JSONException {
        JSONArray array = new JSONArray();
        for (int i = 0; i < pulls.size(); i++) {
            Pull pull = pulls.get(i);
            long timestampMillis = resolvePullTimestampMillis(pull);
            String recordId = pull.getRecordId();
            if (recordId == null || recordId.trim().isEmpty()) {
                recordId = String.valueOf(timestampMillis * 1000L + i);
            }

            String gachaCode = mapBannerToGachaCode(gameType, pull.getBannerType());
            String rankType = mapRarityToRankType(gameType, RareType.from(pull.getDropRare(), gameType));
            String formattedTime = formatTimestamp(timestampMillis);

            JSONObject obj = new JSONObject();
            obj.put("id", recordId);
            obj.put("gacha_type", gachaCode);
            if (gameType == GameType.GENSHIN) {
                obj.put("uigf_gacha_type", gachaCode);
            }
            if (pull.getItemId() != null && !pull.getItemId().trim().isEmpty()) {
                obj.put("item_id", pull.getItemId().trim());
            }
            obj.put("name", pull.getDropType() != null ? pull.getDropType() : "");
            obj.put("rank_type", rankType);
            obj.put("time", formattedTime);
            array.put(obj);
        }
        return array;
    }

    @NonNull
    private static String resolveUid(@NonNull List<Pull> pulls) {
        for (Pull pull : pulls) {
            String uid = pull.getUid();
            if (uid != null && !uid.trim().isEmpty() && !"0".equals(uid.trim())) {
                return uid.trim();
            }
        }
        return DEFAULT_UID;
    }

    private static long resolvePullTimestampMillis(@NonNull Pull pull) {
        if (pull.getRecordId() != null && !pull.getRecordId().trim().isEmpty() && pull.getOrderIndex() >= MIN_EPOCH_MILLIS_THRESHOLD) {
            return pull.getOrderIndex();
        }
        String rawDate = pull.getDateTime();
        if (rawDate != null && !rawDate.trim().isEmpty()) {
            try {
                LocalDate date = LocalDate.parse(rawDate.trim());
                return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            } catch (Exception ignored) {
            }
        }
        if (pull.getOrderIndex() >= MIN_EPOCH_MILLIS_THRESHOLD) {
            return pull.getOrderIndex();
        }
        return System.currentTimeMillis();
    }

    @NonNull
    private static String formatTimestamp(long timestampMillis) {
        LocalDateTime ldt = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault()).toLocalDateTime();
        return ldt.format(HOYO_TIME_FORMATTER);
    }

    @NonNull
    private static String mapRarityToRankType(@NonNull GameType gameType, @NonNull RareType rarity) {
        if (gameType == GameType.ZZZ) {
            switch (rarity) {
                case LEGENDARY:
                    return "4";
                case EPIC:
                    return "3";
                case COMMON:
                default:
                    return "2";
            }
        }
        switch (rarity) {
            case LEGENDARY:
                return "5";
            case EPIC:
                return "4";
            case COMMON:
            default:
                return "3";
        }
    }

    @NonNull
    private static String mapBannerToGachaCode(@NonNull GameType gameType, @Nullable String bannerKey) {
        if (bannerKey == null) {
            return defaultBannerCode(gameType);
        }
        if (BannerType.WEAPON.getDbKey().equals(bannerKey)) {
            if (gameType == GameType.GENSHIN) return "302";
            if (gameType == GameType.HSR) return "12";
            if (gameType == GameType.ZZZ) return "3";
        } else if (BannerType.STANDARD.getDbKey().equals(bannerKey)) {
            if (gameType == GameType.GENSHIN) return "200";
            if (gameType == GameType.HSR) return "1";
            if (gameType == GameType.ZZZ) return "1";
        } else if (BannerType.BEGINNER.getDbKey().equals(bannerKey)) {
            if (gameType == GameType.GENSHIN) return "100";
            if (gameType == GameType.HSR) return "2";
        } else if (BannerType.CHRONICLE.getDbKey().equals(bannerKey)) {
            if (gameType == GameType.GENSHIN) return "500";
            if (gameType == GameType.HSR) return "21";
        } else if (BannerType.BANGBOO.getDbKey().equals(bannerKey)) {
            if (gameType == GameType.ZZZ) return "5";
        }
        return defaultBannerCode(gameType);
    }

    @NonNull
    private static String defaultBannerCode(@NonNull GameType gameType) {
        switch (gameType) {
            case HSR:
                return "11";
            case ZZZ:
                return "2";
            case GENSHIN:
            default:
                return "301";
        }
    }
}
