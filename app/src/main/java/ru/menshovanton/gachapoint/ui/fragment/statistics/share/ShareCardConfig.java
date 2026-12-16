package ru.menshovanton.gachapoint.ui.fragment.statistics.share;

import ru.menshovanton.gachapoint.ui.fragment.statistics.model.BannerFilter;

public final class ShareCardConfig {

    public enum ShareCardMode {
        PULLS,
        ECONOMY
    }

    private final ShareCardMode mode;
    private final BannerFilter bannerFilter;
    private final boolean showCurrency;

    public ShareCardConfig(ShareCardMode mode, BannerFilter bannerFilter, boolean showCurrency) {
        this.mode = mode != null ? mode : ShareCardMode.PULLS;
        this.bannerFilter = bannerFilter != null ? bannerFilter : BannerFilter.all();
        this.showCurrency = showCurrency;
    }

    public ShareCardMode getMode() { return mode; }
    public BannerFilter getBannerFilter() { return bannerFilter; }
    public boolean isShowCurrency() { return showCurrency; }
}
