package ru.menshovanton.gachapoint.ui.fragment.statistics.model;

import java.util.Collections;
import java.util.List;

import ru.menshovanton.gachapoint.data.db.entities.SubscriptionEntity;
import ru.menshovanton.gachapoint.domain.enums.GameType;

public final class EconomyStatisticsData {

    private final GameType gameType;
    private final int totalSubsPurchased;
    private final int totalSubDays;
    private final int totalSubClaimedCurrency;
    private final int totalSubMissedCurrency;
    private final int totalSubWaitingCurrency;
    private final float subAttendanceRate;
    private final List<SubscriptionEntity> subscriptionHistory;

    private final int targetPulls;
    private final int totalProgressPulls;
    private final int manualPulls;
    private final int subsPulls;
    private final int dailiesPulls;
    private final int completedDailiesCount;
    private final int dailiesCurrencyEarned;
    private final long totalTrackedCurrency;

    public EconomyStatisticsData(
            GameType gameType,
            int totalSubsPurchased,
            int totalSubDays,
            int totalSubClaimedCurrency,
            int totalSubMissedCurrency,
            int totalSubWaitingCurrency,
            float subAttendanceRate,
            List<SubscriptionEntity> subscriptionHistory,
            int targetPulls,
            int totalProgressPulls,
            int manualPulls,
            int subsPulls,
            int dailiesPulls,
            int completedDailiesCount,
            int dailiesCurrencyEarned,
            long pullsCurrencySpent
    ) {
        this.gameType = gameType;
        this.totalSubsPurchased = totalSubsPurchased;
        this.totalSubDays = totalSubDays;
        this.totalSubClaimedCurrency = totalSubClaimedCurrency;
        this.totalSubMissedCurrency = totalSubMissedCurrency;
        this.totalSubWaitingCurrency = totalSubWaitingCurrency;
        this.subAttendanceRate = subAttendanceRate;
        this.subscriptionHistory = subscriptionHistory != null ? Collections.unmodifiableList(subscriptionHistory) : Collections.emptyList();
        this.targetPulls = targetPulls;
        this.totalProgressPulls = totalProgressPulls;
        this.manualPulls = manualPulls;
        this.subsPulls = subsPulls;
        this.dailiesPulls = dailiesPulls;
        this.completedDailiesCount = completedDailiesCount;
        this.dailiesCurrencyEarned = dailiesCurrencyEarned;
        int pullCost = gameType != null ? gameType.getPullCost() : 160;
        this.totalTrackedCurrency = pullsCurrencySpent + ((long) totalProgressPulls * pullCost);
    }

    public GameType getGameType() { return gameType; }
    public int getTotalSubsPurchased() { return totalSubsPurchased; }
    public int getTotalSubDays() { return totalSubDays; }
    public int getTotalSubClaimedCurrency() { return totalSubClaimedCurrency; }
    public int getTotalSubMissedCurrency() { return totalSubMissedCurrency; }
    public int getTotalSubWaitingCurrency() { return totalSubWaitingCurrency; }
    public float getSubAttendanceRate() { return subAttendanceRate; }
    public List<SubscriptionEntity> getSubscriptionHistory() { return subscriptionHistory; }
    public int getTargetPulls() { return targetPulls; }
    public int getTotalProgressPulls() { return totalProgressPulls; }
    public int getManualPulls() { return manualPulls; }
    public int getSubsPulls() { return subsPulls; }
    public int getDailiesPulls() { return dailiesPulls; }
    public int getCompletedDailiesCount() { return completedDailiesCount; }
    public int getDailiesCurrencyEarned() { return dailiesCurrencyEarned; }
    public long getTotalTrackedCurrency() { return totalTrackedCurrency; }
}
