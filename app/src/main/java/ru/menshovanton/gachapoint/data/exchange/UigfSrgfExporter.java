package ru.menshovanton.gachapoint.data.exchange;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.stream.JsonWriter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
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
                               @Nullable Context context) throws IOException {
        return exportToJson(gameType, pulls, resolveLang(context), BuildConfig.VERSION_NAME);
    }

    @NonNull
    public String exportToJson(@NonNull GameType gameType,
                               @NonNull List<Pull> pulls,
                               @NonNull String lang,
                               @NonNull String appVersion) throws IOException {
        StringWriter writer = new StringWriter();
        exportToWriter(gameType, pulls, lang, appVersion, writer);
        return writer.toString();
    }

    public void exportToStream(@NonNull GameType gameType,
                               @NonNull List<Pull> pulls,
                               @Nullable Context context,
                               @NonNull OutputStream outputStream) throws IOException {
        exportToStream(gameType, pulls, resolveLang(context), BuildConfig.VERSION_NAME, outputStream);
    }

    public void exportToStream(@NonNull GameType gameType,
                               @NonNull List<Pull> pulls,
                               @NonNull String lang,
                               @NonNull String appVersion,
                               @NonNull OutputStream outputStream) throws IOException {
        Writer writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
        exportToWriter(gameType, pulls, lang, appVersion, writer);
        writer.flush();
    }

    public void exportToWriter(@NonNull GameType gameType,
                               @NonNull List<Pull> pulls,
                               @NonNull String lang,
                               @NonNull String appVersion,
                               @NonNull Writer writer) throws IOException {
        if (!isExportSupported(gameType)) {
            throw new IllegalArgumentException("Unsupported game for UIGF/SRGF export: " + gameType);
        }

        String uid = resolveUid(pulls);
        long exportTimestamp = System.currentTimeMillis() / 1000L;

        JsonWriter jsonWriter = new JsonWriter(writer);
        jsonWriter.setIndent("  ");
        jsonWriter.beginObject();

        jsonWriter.name("info");
        jsonWriter.beginObject();
        jsonWriter.name("export_timestamp").value(exportTimestamp);
        jsonWriter.name("export_app").value(EXPORT_APP_NAME);
        jsonWriter.name("export_app_version").value(appVersion);

        if (gameType == GameType.ZZZ) {
            jsonWriter.name("version").value("v4.0");
            jsonWriter.endObject();

            jsonWriter.name("nap");
            jsonWriter.beginArray();
            jsonWriter.beginObject();
            jsonWriter.name("uid").value(uid);
            jsonWriter.name("lang").value(lang);
            jsonWriter.name("list");
            writePullListArray(jsonWriter, gameType, pulls);
            jsonWriter.endObject();
            jsonWriter.endArray();
        } else if (gameType == GameType.HSR) {
            jsonWriter.name("uid").value(uid);
            jsonWriter.name("lang").value(lang);
            jsonWriter.name("srgf_version").value("v1.0");
            jsonWriter.endObject();

            jsonWriter.name("list");
            writePullListArray(jsonWriter, gameType, pulls);
        } else {
            jsonWriter.name("uid").value(uid);
            jsonWriter.name("lang").value(lang);
            jsonWriter.name("uigf_version").value("v3.0");
            jsonWriter.endObject();

            jsonWriter.name("list");
            writePullListArray(jsonWriter, gameType, pulls);
        }

        jsonWriter.endObject();
        jsonWriter.flush();
    }

    private void writePullListArray(@NonNull JsonWriter jsonWriter,
                                    @NonNull GameType gameType,
                                    @NonNull List<Pull> pulls) throws IOException {
        jsonWriter.beginArray();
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

            jsonWriter.beginObject();
            jsonWriter.name("id").value(recordId);
            jsonWriter.name("gacha_type").value(gachaCode);
            if (gameType == GameType.GENSHIN) {
                jsonWriter.name("uigf_gacha_type").value(gachaCode);
            }
            if (pull.getItemId() != null && !pull.getItemId().trim().isEmpty()) {
                jsonWriter.name("item_id").value(pull.getItemId().trim());
            }
            jsonWriter.name("name").value(pull.getDropType() != null ? pull.getDropType() : "");
            jsonWriter.name("rank_type").value(rankType);
            jsonWriter.name("time").value(formattedTime);
            jsonWriter.endObject();
        }
        jsonWriter.endArray();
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
