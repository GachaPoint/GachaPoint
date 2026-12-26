package ru.menshovanton.gachapoint.data.exchange;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.repository.CatalogRepository;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;

public class PaimonMoeLocalDataParser {

    public static final String FORMAT_NAME = "Paimon.moe JSON";
    public static final String PAIMON_RECORD_ID_PREFIX = "paimon:";

    private static final String WISH_COUNTER_PREFIX = "wish-counter-";
    private static final String PREFIXED_WISH_COUNTER_MARKER = "-wish-counter-";
    private static final String SETTING_SUFFIX = "setting";
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US);
    private static final Gson GSON = new Gson();
    private static final Map<String, CatalogItem> STANDARD_THREE_STAR_WEAPONS = createStandardThreeStarWeapons();

    private static Map<String, CatalogItem> createStandardThreeStarWeapons() {
        Map<String, CatalogItem> map = new HashMap<>();
        putThreeStarWeapon(map, "slingshot", "Рогатка", "Slingshot");
        putThreeStarWeapon(map, "debate_club", "Дубина переговоров", "Debate Club");
        putThreeStarWeapon(map, "bloodtainted_greatsword", "Меч драконьей крови", "Bloodtainted Greatsword");
        putThreeStarWeapon(map, "sharpshooters_oath", "Клятва стрелка", "Sharpshooter's Oath");
        putThreeStarWeapon(map, "emerald_orb", "Изумрудный шар", "Emerald Orb");
        putThreeStarWeapon(map, "cool_steel", "Холодное лезвие", "Cool Steel");
        putThreeStarWeapon(map, "harbinger_of_dawn", "Предвестник зари", "Harbinger of Dawn");
        putThreeStarWeapon(map, "magic_guide", "Руководство по магии", "Magic Guide");
        putThreeStarWeapon(map, "ferrous_shadow", "Металлическая тень", "Ferrous Shadow");
        putThreeStarWeapon(map, "raven_bow", "Лук ворона", "Raven Bow");
        putThreeStarWeapon(map, "skyrider_sword", "Меч небесного всадника", "Skyrider Sword");
        putThreeStarWeapon(map, "thrilling_tales_of_dragon_slayers", "Эпос о драконоборцах", "Thrilling Tales of Dragon Slayers");
        putThreeStarWeapon(map, "black_tassel", "Чёрная кисть", "Black Tassel");
        return map;
    }

    private static void putThreeStarWeapon(@NonNull Map<String, CatalogItem> map,
                                           @NonNull String slug,
                                           @NonNull String nameRu,
                                           @NonNull String nameEn) {
        map.put(CatalogRepository.cleanKey(slug), new CatalogItem(nameRu, nameRu, nameEn, "3★", "WEAPON", true, null));
    }

    @Nullable
    public static CatalogItem findStandardThreeStarWeapon(@Nullable String slug) {
        if (slug == null || slug.trim().isEmpty()) {
            return null;
        }
        return STANDARD_THREE_STAR_WEAPONS.get(CatalogRepository.cleanKey(slug));
    }

    public interface ItemLookup {
        @Nullable
        CatalogItem findBySlug(@NonNull GameType gameType, @NonNull String slug);
    }

    private static final class CounterSection {
        @Nullable
        final String prefix;
        @NonNull
        final String suffix;
        @NonNull
        final JsonArray pulls;

        CounterSection(@Nullable String prefix, @NonNull String suffix, @NonNull JsonArray pulls) {
            this.prefix = prefix;
            this.suffix = suffix;
            this.pulls = pulls;
        }
    }

    @Nullable
    private final Context context;
    @NonNull
    private final ItemLookup itemLookup;

    public PaimonMoeLocalDataParser(@Nullable Context context, @NonNull CatalogRepository catalogRepository) {
        this(context, catalogRepository::findItemByNormalizedKey);
    }

    public PaimonMoeLocalDataParser(@Nullable Context context, @NonNull ItemLookup itemLookup) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.itemLookup = itemLookup;
    }

    public static boolean isPaimonMoeJson(@Nullable String jsonContent) {
        if (jsonContent == null || jsonContent.trim().isEmpty()) {
            return false;
        }
        try {
            JsonElement parsed = JsonParser.parseString(jsonContent);
            if (!parsed.isJsonObject()) {
                return false;
            }
            return isPaimonMoeObject(parsed.getAsJsonObject());
        } catch (JsonSyntaxException e) {
            return false;
        }
    }

    public static boolean isPaimonMoeObject(@NonNull JsonObject root) {
        if (!collectCounterSections(root).isEmpty()) {
            return true;
        }
        return hasPaimonMetadataSignature(root);
    }

    @NonNull
    public UigfSrgfParser.ParseResult parse(@Nullable String jsonContent) throws UigfSrgfParser.ParseException {
        if (jsonContent == null || jsonContent.trim().isEmpty()) {
            throw new UigfSrgfParser.ParseException(getMessage(R.string.import_file_error_invalid_json, "Invalid JSON file."));
        }

        JsonObject root;
        try {
            JsonElement parsed = JsonParser.parseString(jsonContent);
            if (!parsed.isJsonObject()) {
                throw new UigfSrgfParser.ParseException(getMessage(R.string.import_file_error_invalid_json, "Invalid JSON file."));
            }
            root = parsed.getAsJsonObject();
        } catch (JsonSyntaxException e) {
            throw new UigfSrgfParser.ParseException(getMessage(R.string.import_file_error_invalid_json, "Invalid JSON file."), e);
        }

        return parse(root);
    }

    @NonNull
    public UigfSrgfParser.ParseResult parse(@NonNull JsonObject root) throws UigfSrgfParser.ParseException {
        List<CounterSection> allSections = collectCounterSections(root);
        if (allSections.isEmpty()) {
            if (hasPaimonMetadataSignature(root)) {
                throw new UigfSrgfParser.ParseException(getMessage(
                        R.string.import_file_error_paimon_no_pulls,
                        "No wish history found in Paimon.moe export file."
                ));
            }
            throw new UigfSrgfParser.ParseException(getMessage(
                    R.string.import_file_error_unsupported_format,
                    "Unsupported file format. Expected UIGF or SRGF JSON."
            ));
        }

        List<CounterSection> selectedSections = selectAccountSections(allSections);
        List<WishMergeEngine.ImportedPull> pulls = new ArrayList<>();
        Map<String, Integer> occurrenceCounts = new HashMap<>();
        int unrecognizedCount = 0;

        for (CounterSection section : selectedSections) {
            BannerType sectionBanner = resolveBannerType(section.suffix, section.pulls);
            for (int i = 0; i < section.pulls.size(); i++) {
                JsonElement elem = section.pulls.get(i);
                if (elem == null || !elem.isJsonObject()) {
                    continue;
                }
                JsonObject obj = elem.getAsJsonObject();
                String slug = optString(obj, "id");
                if (slug == null) {
                    continue;
                }

                String timeStr = optString(obj, "time");
                long timestamp = parseTimestampMillis(timeStr);
                long tsSeconds = timestamp / 1000L;

                String slugKey = CatalogRepository.cleanKey(slug);
                if (slugKey.isEmpty()) {
                    slugKey = slug.toLowerCase(Locale.ROOT);
                }

                CatalogItem catalogItem = itemLookup.findBySlug(GameType.GENSHIN, slug);
                if (catalogItem == null) {
                    catalogItem = STANDARD_THREE_STAR_WEAPONS.get(slugKey);
                }

                String itemName;
                RareType rarity;
                if (catalogItem != null) {
                    itemName = context != null ? catalogItem.getName(context) : catalogItem.getName();
                    rarity = RareType.from(catalogItem.getRarity(), GameType.GENSHIN);
                } else {
                    unrecognizedCount++;
                    itemName = formatSlugTitleCase(slug);
                    rarity = RareType.COMMON;
                }

                String groupKey = sectionBanner.getDbKey() + ":" + tsSeconds + ":" + slugKey;
                Integer existingOccurrence = occurrenceCounts.get(groupKey);
                int occurrence = existingOccurrence != null ? existingOccurrence : 0;
                occurrenceCounts.put(groupKey, occurrence + 1);
                String recordId = PAIMON_RECORD_ID_PREFIX + groupKey + ":" + occurrence;

                pulls.add(new WishMergeEngine.ImportedPull(
                        GameType.GENSHIN,
                        sectionBanner,
                        recordId,
                        null,
                        slug,
                        itemName,
                        rarity,
                        timestamp
                ));
            }
        }

        if (pulls.isEmpty()) {
            throw new UigfSrgfParser.ParseException(getMessage(
                    R.string.import_file_error_paimon_no_pulls,
                    "No wish history found in Paimon.moe export file."
            ));
        }

        return new UigfSrgfParser.ParseResult(GameType.GENSHIN, null, pulls, FORMAT_NAME, unrecognizedCount);
    }

    @NonNull
    private List<CounterSection> selectAccountSections(@NonNull List<CounterSection> allSections) throws UigfSrgfParser.ParseException {
        List<CounterSection> unprefixed = new ArrayList<>();
        Map<String, List<CounterSection>> prefixed = new LinkedHashMap<>();

        for (CounterSection section : allSections) {
            if (section.prefix == null) {
                unprefixed.add(section);
            } else {
                prefixed.computeIfAbsent(section.prefix, k -> new ArrayList<>()).add(section);
            }
        }

        if (!unprefixed.isEmpty()) {
            return unprefixed;
        }

        if (prefixed.size() == 1) {
            return prefixed.values().iterator().next();
        }

        if (prefixed.size() > 1) {
            throw new UigfSrgfParser.ParseException(getMessage(
                    R.string.import_file_error_paimon_multiple_accounts,
                    "Multiple accounts found in Paimon.moe file. Please export a single account."
            ));
        }

        return allSections;
    }

    @NonNull
    private static List<CounterSection> collectCounterSections(@NonNull JsonObject root) {
        List<CounterSection> result = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String key = entry.getKey();
            if (key == null) {
                continue;
            }
            String prefix;
            String suffix;
            if (key.startsWith(WISH_COUNTER_PREFIX)) {
                prefix = null;
                suffix = key.substring(WISH_COUNTER_PREFIX.length());
            } else {
                int markerIdx = key.indexOf(PREFIXED_WISH_COUNTER_MARKER);
                if (markerIdx <= 0) {
                    continue;
                }
                prefix = key.substring(0, markerIdx);
                suffix = key.substring(markerIdx + PREFIXED_WISH_COUNTER_MARKER.length());
            }

            if (suffix.isEmpty() || SETTING_SUFFIX.equals(suffix)) {
                continue;
            }

            JsonObject sectionObj = parseSectionObject(entry.getValue());
            if (sectionObj == null) {
                continue;
            }

            JsonElement pullsElem = sectionObj.get("pulls");
            if (pullsElem != null && pullsElem.isJsonArray()) {
                result.add(new CounterSection(prefix, suffix, pullsElem.getAsJsonArray()));
            }
        }
        return result;
    }

    private static boolean hasPaimonMetadataSignature(@NonNull JsonObject root) {
        if (!root.has("wish-counter-setting")) {
            return false;
        }
        return root.has("server") || root.has("ar") || root.has("wl");
    }

    @Nullable
    private static JsonObject parseSectionObject(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (element.isJsonObject()) {
            return element.getAsJsonObject();
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            String raw = element.getAsString();
            if (raw == null || raw.trim().isEmpty()) {
                return null;
            }
            try {
                JsonElement inner = GSON.fromJson(raw, JsonElement.class);
                if (inner != null && inner.isJsonObject()) {
                    return inner.getAsJsonObject();
                }
            } catch (JsonSyntaxException ignored) {
            }
        }
        return null;
    }

    @NonNull
    private static BannerType resolveBannerType(@NonNull String suffix, @NonNull JsonArray pulls) {
        switch (suffix) {
            case "character-event":
                return BannerType.EVENT;
            case "weapon-event":
                return BannerType.WEAPON;
            case "standard":
                return BannerType.STANDARD;
            case "beginners":
                return BannerType.BEGINNER;
            case "chronicled":
                return BannerType.CHRONICLE;
            default:
                for (int i = 0; i < pulls.size(); i++) {
                    JsonElement elem = pulls.get(i);
                    if (elem != null && elem.isJsonObject()) {
                        String code = optString(elem.getAsJsonObject(), "code");
                        if (code != null) {
                            return UigfSrgfParser.mapBannerType(GameType.GENSHIN, code);
                        }
                    }
                }
                return BannerType.EVENT;
        }
    }

    @NonNull
    public static String formatSlugTitleCase(@NonNull String slug) {
        String normalized = slug.trim().replace('_', ' ').replace('-', ' ');
        if (normalized.isEmpty()) {
            return slug;
        }
        String[] parts = normalized.split("\\s+");
        StringBuilder sb = new StringBuilder(normalized.length());
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            char first = part.charAt(0);
            sb.append(Character.toUpperCase(first));
            if (part.length() > 1) {
                sb.append(part.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.length() > 0 ? sb.toString() : slug;
    }

    private static long parseTimestampMillis(@Nullable String timeStr) {
        if (timeStr == null || timeStr.trim().isEmpty()) {
            return System.currentTimeMillis();
        }
        String trimmed = timeStr.trim();
        try {
            LocalDateTime ldt = LocalDateTime.parse(trimmed, TIME_FORMATTER);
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
    private static String optString(@NonNull JsonObject obj, @NonNull String key) {
        JsonElement elem = obj.get(key);
        if (elem == null || elem.isJsonNull() || !elem.isJsonPrimitive()) {
            return null;
        }
        String val = elem.getAsString();
        if (val == null) {
            return null;
        }
        String trimmed = val.trim();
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
