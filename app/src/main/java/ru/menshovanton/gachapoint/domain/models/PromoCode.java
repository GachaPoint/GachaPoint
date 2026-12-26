package ru.menshovanton.gachapoint.domain.models;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

public class PromoCode {
    private final String id;
    private final int gameType;
    private final String code;
    private final String rewardsDescription;
    private final String rewardsDescriptionRu;
    private final String rewardsDescriptionEn;
    private final List<String> rewardTypes;
    private final String status; // STREAM, NEW, PERMANENT, ACTIVE
    @Nullable
    private final String expiresAt;
    @Nullable
    private final String createdAt;
    private final boolean isStream;
    private final boolean isActive;
    private boolean isRedeemed;
    private boolean isExpiredByUser;
    private final transient boolean permanentCached;
    private final transient boolean hasGemsCached;
    @Nullable
    private final transient Instant createdAtInstant;
    @Nullable
    private final transient Instant expiresAtInstant;
    @Nullable
    private final transient LocalDate expiresAtDate;

    public PromoCode(
            @NonNull String id,
            int gameType,
            @NonNull String code,
            @NonNull String rewardsDescription,
            @Nullable String rewardsDescriptionRu,
            @Nullable String rewardsDescriptionEn,
            @Nullable List<String> rewardTypes,
            @NonNull String status,
            @Nullable String expiresAt,
            @Nullable String createdAt,
            boolean isStream,
            boolean isActive,
            boolean isRedeemed,
            boolean isExpiredByUser
    ) {
        this.id = id;
        this.gameType = gameType;
        this.code = code;
        this.rewardsDescription = rewardsDescription;
        this.rewardsDescriptionRu = rewardsDescriptionRu != null ? rewardsDescriptionRu : rewardsDescription;
        this.rewardsDescriptionEn = rewardsDescriptionEn != null ? rewardsDescriptionEn : rewardsDescription;
        this.rewardTypes = rewardTypes != null ? rewardTypes : Collections.emptyList();
        this.status = status;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.isStream = isStream;
        this.isActive = isActive;
        this.isRedeemed = isRedeemed;
        this.isExpiredByUser = isExpiredByUser;
        this.permanentCached = computeIsPermanent(this.code, this.status);
        this.hasGemsCached = computeHasGems(this.rewardTypes, this.rewardsDescription, this.rewardsDescriptionRu, this.rewardsDescriptionEn);
        this.createdAtInstant = parseInstant(this.createdAt);
        this.expiresAtInstant = parseInstant(this.expiresAt);
        this.expiresAtDate = this.expiresAtInstant == null ? parseLocalDate(this.expiresAt) : null;
    }

    @Nullable
    private static Instant parseInstant(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            return Instant.parse(raw.trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    @Nullable
    private static LocalDate parseLocalDate(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim(), DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static boolean computeHasGems(
            @NonNull List<String> rewardTypes,
            @Nullable String rewardsDescription,
            @Nullable String rewardsDescriptionRu,
            @Nullable String rewardsDescriptionEn
    ) {
        if (!rewardTypes.isEmpty()) {
            for (String type : rewardTypes) {
                if (type == null) continue;
                String upper = type.toUpperCase(java.util.Locale.ROOT);
                if (upper.equals("PRIMOGEM")
                        || upper.equals("JADE")
                        || upper.equals("STELLAR_JADE")
                        || upper.equals("POLYCHROME")
                        || upper.equals("CRYSTAL")) {
                    return true;
                }
            }
            return false;
        }

        String lowerEn = rewardsDescriptionEn != null ? rewardsDescriptionEn.toLowerCase(java.util.Locale.ROOT) : "";
        String lowerRu = rewardsDescriptionRu != null ? rewardsDescriptionRu.toLowerCase(java.util.Locale.ROOT) : "";
        String lowerDesc = rewardsDescription != null ? rewardsDescription.toLowerCase(java.util.Locale.ROOT) : "";
        String combined = lowerEn + " " + lowerRu + " " + lowerDesc;

        return combined.contains("primogem")
                || combined.contains("камн")
                || combined.contains("jade")
                || combined.contains("нефрит")
                || combined.contains("polychrome")
                || combined.contains("полихром")
                || combined.contains("crystal")
                || combined.contains("кристалл");
    }

    private static boolean computeIsPermanent(@NonNull String code, @NonNull String status) {
        if ("PERMANENT".equalsIgnoreCase(status)) {
            return true;
        }
        String clean = code.trim().toUpperCase(java.util.Locale.ROOT);
        return clean.equals("GENSHINGIFT")
                || clean.equals("STARRAILGIFT")
                || clean.equals("ZENLESSGIFT")
                || clean.equals("HONKAIGIFT")
                || clean.equals("CREATIONNYMPH")
                || clean.equals("FAREWELL")
                || clean.equals("IFYOUAREREADINGTHIS")
                || clean.equals("OMEGA");
    }

    public PromoCode(
            @NonNull String id,
            int gameType,
            @NonNull String code,
            @NonNull String rewardsDescription,
            @Nullable String rewardsDescriptionRu,
            @Nullable String rewardsDescriptionEn,
            @Nullable List<String> rewardTypes,
            @NonNull String status,
            @Nullable String expiresAt,
            boolean isStream,
            boolean isActive,
            boolean isRedeemed
    ) {
        this(id, gameType, code, rewardsDescription, rewardsDescriptionRu, rewardsDescriptionEn,
                rewardTypes, status, expiresAt, null, isStream, isActive, isRedeemed, false);
    }

    public PromoCode(
            @NonNull String id,
            int gameType,
            @NonNull String code,
            @NonNull String rewardsDescription,
            @Nullable List<String> rewardTypes,
            @NonNull String status,
            @Nullable String expiresAt,
            boolean isStream,
            boolean isActive,
            boolean isRedeemed
    ) {
        this(id, gameType, code, rewardsDescription, rewardsDescription, rewardsDescription,
                rewardTypes, status, expiresAt, null, isStream, isActive, isRedeemed, false);
    }

    @NonNull
    public PromoCode copyWithStatus(boolean isRedeemed, boolean isExpiredByUser) {
        return new PromoCode(
                id,
                gameType,
                code,
                rewardsDescription,
                rewardsDescriptionRu,
                rewardsDescriptionEn,
                rewardTypes,
                status,
                expiresAt,
                createdAt,
                isStream,
                isActive,
                isRedeemed,
                isExpiredByUser
        );
    }

    @NonNull
    public String getId() { return id; }
    public int getGameType() { return gameType; }
    @NonNull
    public String getCode() { return code; }
    @NonNull
    public String getRewardsDescription() { return rewardsDescription; }

    @NonNull
    public String getRewardsDescription(@Nullable Context context) {
        if (context == null) return rewardsDescription;
        try {
            String lang = context.getResources().getConfiguration().getLocales().get(0).getLanguage();
            if ("ru".equalsIgnoreCase(lang) && rewardsDescriptionRu != null && !rewardsDescriptionRu.isEmpty()) {
                return rewardsDescriptionRu;
            } else if (!"ru".equalsIgnoreCase(lang) && rewardsDescriptionEn != null && !rewardsDescriptionEn.isEmpty()) {
                return rewardsDescriptionEn;
            }
        } catch (Exception ignored) {}
        return rewardsDescription;
    }

    public boolean hasGems() {
        return hasGemsCached;
    }
    @NonNull
    public String getStatus() { return status; }
    @Nullable
    public String getExpiresAt() { return expiresAt; }
    @Nullable
    public String getCreatedAt() { return createdAt; }
    public boolean isStream() { return isStream; }

    public boolean isPermanent() {
        return permanentCached;
    }

    public boolean isNew() {
        if (isExpired() || isRedeemed() || isPermanent()) {
            return false;
        }
        if ("NEW".equalsIgnoreCase(status)) {
            return true;
        }
        if (createdAtInstant != null) {
            long days = Duration.between(createdAtInstant, Instant.now()).toDays();
            return days <= 7;
        }
        return false;
    }

    public boolean isExpired() {
        if (isExpiredByUser) {
            return true;
        }
        if (isPermanent()) {
            return false;
        }
        if (!isActive || "EXPIRED".equalsIgnoreCase(status)) {
            return true;
        }

        // Hard invariant: Livestream codes expire within 28 hours of broadcast/creation,
        // regardless of any erroneous future date in expiresAt.
        if (isStream() || "STREAM".equalsIgnoreCase(status)) {
            if (createdAtInstant != null) {
                long hours = Duration.between(createdAtInstant, Instant.now()).toHours();
                if (hours >= 28) {
                    return true;
                }
            }
        }

        if (expiresAtInstant != null) {
            return Instant.now().isAfter(expiresAtInstant);
        }
        if (expiresAtDate != null) {
            return LocalDate.now().isAfter(expiresAtDate);
        }

        return isStream() || "STREAM".equalsIgnoreCase(status);
    }

    public long getRemainingHours() {
        if (expiresAtInstant == null || isExpired()) {
            return -1;
        }
        Duration diff = Duration.between(Instant.now(), expiresAtInstant);
        return diff.isNegative() ? 0 : diff.toHours();
    }

    public boolean isActive() {
        return isActive && !isExpired();
    }

    public boolean isRedeemed() { return isRedeemed; }
    public void setRedeemed(boolean redeemed) { isRedeemed = redeemed; }

    public boolean isExpiredByUser() { return isExpiredByUser; }
    public void setExpiredByUser(boolean expiredByUser) { this.isExpiredByUser = expiredByUser; }
}
