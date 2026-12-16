package ru.menshovanton.gachapoint.ui.fragment.statistics.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;

public final class BannerFilter {

    private final BannerType bannerType;

    private BannerFilter(BannerType bannerType) {
        this.bannerType = bannerType;
    }

    public static BannerFilter all() {
        return new BannerFilter(null);
    }

    public static BannerFilter of(BannerType bannerType) {
        return new BannerFilter(bannerType);
    }

    public boolean isAll() {
        return bannerType == null;
    }

    public BannerType getBannerType() {
        return bannerType;
    }

    public String getDbKey() {
        return bannerType != null ? bannerType.getDbKey() : null;
    }

    public static List<BannerFilter> availableFilters(GameType gameType, Map<String, Integer> bannerCounts) {
        List<BannerFilter> filters = new ArrayList<>();
        filters.add(all());
        if (gameType == null || bannerCounts == null) {
            return Collections.unmodifiableList(filters);
        }
        for (BannerInfo banner : gameType.getBanners()) {
            Integer count = bannerCounts.get(banner.getDbKey());
            if (count != null && count > 0) {
                filters.add(of(banner.getType()));
            }
        }
        return Collections.unmodifiableList(filters);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BannerFilter)) return false;
        BannerFilter that = (BannerFilter) o;
        return bannerType == that.bannerType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(bannerType);
    }
}
