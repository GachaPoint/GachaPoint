package ru.menshovanton.gachapoint.ui.fragment.statistics.model;

import java.util.Collections;
import java.util.List;

import ru.menshovanton.gachapoint.domain.enums.GameType;

public final class StatisticsScreenState {

    public enum UiState {
        LOADING,
        CONTENT,
        EMPTY
    }

    private final UiState uiState;
    private final GameType gameType;
    private final BannerFilter selectedBannerFilter;
    private final List<BannerFilter> availableFilters;
    private final PullsStatisticsData pullsData;
    private final EconomyStatisticsData economyData;

    public StatisticsScreenState(
            UiState uiState,
            GameType gameType,
            BannerFilter selectedBannerFilter,
            List<BannerFilter> availableFilters,
            PullsStatisticsData pullsData,
            EconomyStatisticsData economyData
    ) {
        this.uiState = uiState != null ? uiState : UiState.LOADING;
        this.gameType = gameType != null ? gameType : GameType.GENSHIN;
        this.selectedBannerFilter = selectedBannerFilter != null ? selectedBannerFilter : BannerFilter.all();
        this.availableFilters = availableFilters != null ? Collections.unmodifiableList(availableFilters) : Collections.emptyList();
        this.pullsData = pullsData;
        this.economyData = economyData;
    }

    public UiState getUiState() { return uiState; }
    public GameType getGameType() { return gameType; }
    public BannerFilter getSelectedBannerFilter() { return selectedBannerFilter; }
    public List<BannerFilter> getAvailableFilters() { return availableFilters; }
    public PullsStatisticsData getPullsData() { return pullsData; }
    public EconomyStatisticsData getEconomyData() { return economyData; }
}
