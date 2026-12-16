package ru.menshovanton.gachapoint.ui.fragment.statistics.model;

import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;

public final class FiveStarDropItem {

    public enum PityTier {
        EARLY,
        NORMAL,
        LATE
    }

    private final String name;
    private final CatalogItem catalogItem;
    private final int pity;
    private final PityStatus pityStatus;
    private final String bannerType;
    private final String dateTime;
    private final PityTier pityTier;

    public FiveStarDropItem(
            String name,
            CatalogItem catalogItem,
            int pity,
            PityStatus pityStatus,
            String bannerType,
            String dateTime,
            PityTier pityTier
    ) {
        this.name = name;
        this.catalogItem = catalogItem;
        this.pity = pity;
        this.pityStatus = pityStatus != null ? pityStatus : PityStatus.NONE;
        this.bannerType = bannerType;
        this.dateTime = dateTime;
        this.pityTier = pityTier != null ? pityTier : PityTier.NORMAL;
    }

    public static PityTier resolvePityTier(int pity, int softPity) {
        int effectiveSoft = Math.max(1, softPity);
        if (pity <= Math.floor(effectiveSoft * 0.55)) {
            return PityTier.EARLY;
        }
        if (pity >= effectiveSoft) {
            return PityTier.LATE;
        }
        return PityTier.NORMAL;
    }

    public String getName() { return name; }
    public CatalogItem getCatalogItem() { return catalogItem; }
    public int getPity() { return pity; }
    public PityStatus getPityStatus() { return pityStatus; }
    public String getBannerType() { return bannerType; }
    public String getDateTime() { return dateTime; }
    public PityTier getPityTier() { return pityTier; }
}
