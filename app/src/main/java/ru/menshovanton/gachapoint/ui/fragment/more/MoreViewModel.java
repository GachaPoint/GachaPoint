package ru.menshovanton.gachapoint.ui.fragment.more;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.data.network.DataSyncConfig;
import ru.menshovanton.gachapoint.data.network.JsonDataLoader;
import ru.menshovanton.gachapoint.data.network.NetworkExecutor;
import ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository;
import ru.menshovanton.gachapoint.data.repository.PromocodeRepository;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.ui.event.SingleLiveEvent;

public class MoreViewModel extends AndroidViewModel {

    private final PromocodeRepository promocodeRepository;
    private final BannerScheduleRepository bannerScheduleRepository;

    private final MutableLiveData<Integer> unviewedPromocodesCount = new MutableLiveData<>(0);
    private final MutableLiveData<Integer> unviewedBannersCount = new MutableLiveData<>(0);

    private final JsonDataLoader.OnDataUpdatedListener dataUpdatedListener = cacheFileName -> {
        if (DataSyncConfig.CACHE_PROMOCODES.equals(cacheFileName)) {
            refreshPromocodesBadge();
        } else if (DataSyncConfig.CACHE_BANNERS.equals(cacheFileName)) {
            refreshBannersBadge(true);
        }
    };

    private final SingleLiveEvent<Void> navigateToHelpEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<Void> navigateToInfoEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<Void> navigateToSettingsEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<Void> navigateToFeedbackEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<Void> navigateToPiggyBankEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<Void> navigateToStatisticsEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<Void> navigateToPromocodesEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<Void> navigateToBannersEvent = new SingleLiveEvent<>();
    private final SingleLiveEvent<Void> navigateToDonationEvent = new SingleLiveEvent<>();

    public MoreViewModel(@NonNull Application application) {
        super(application);
        AppContainer container = application instanceof App ? ((App) application).getAppContainer() : null;
        this.promocodeRepository = container != null ? container.getPromocodeRepository() : PromocodeRepository.getInstance(application);
        this.bannerScheduleRepository = container != null ? container.getBannerScheduleRepository() : BannerScheduleRepository.getInstance(application);
        JsonDataLoader.addDataUpdatedListener(dataUpdatedListener);
    }

    @Override
    protected void onCleared() {
        JsonDataLoader.removeDataUpdatedListener(dataUpdatedListener);
        super.onCleared();
    }

    public LiveData<Integer> getUnviewedPromocodesCount() {
        return unviewedPromocodesCount;
    }

    public LiveData<Integer> getUnviewedBannersCount() {
        return unviewedBannersCount;
    }

    public void refreshBadges() {
        refreshPromocodesBadge();
        refreshBannersBadge(false);
    }

    private void refreshPromocodesBadge() {
        NetworkExecutor.execute(() -> unviewedPromocodesCount.postValue(promocodeRepository.getUnviewedPromoCodesCount()));
    }

    private void refreshBannersBadge(boolean reloadFromCache) {
        NetworkExecutor.execute(() -> {
            if (reloadFromCache) {
                bannerScheduleRepository.reload(false);
            }
            unviewedBannersCount.postValue(bannerScheduleRepository.getUnviewedBannersCount());
        });
    }

    public LiveData<Void> getNavigateToPromocodesEvent() {
        return navigateToPromocodesEvent;
    }

    public void onPromocodesButtonClicked() {
        navigateToPromocodesEvent.call();
    }

    public LiveData<Void> getNavigateToBannersEvent() {
        return navigateToBannersEvent;
    }

    public void onBannersButtonClicked() {
        navigateToBannersEvent.call();
    }

    public LiveData<Void> getNavigateToDonationEvent() {
        return navigateToDonationEvent;
    }

    public void onDonationButtonClicked() {
        navigateToDonationEvent.call();
    }

    public LiveData<Void> getNavigateToHelpEvent() {
        return navigateToHelpEvent;
    }

    public LiveData<Void> getNavigateToInfoEvent() {
        return navigateToInfoEvent;
    }

    public LiveData<Void> getNavigateToSettingsEvent() {
        return navigateToSettingsEvent;
    }

    public LiveData<Void> getNavigateToFeedbackEvent() {
        return navigateToFeedbackEvent;
    }

    public LiveData<Void> getNavigateToPiggyBankEvent() {
        return navigateToPiggyBankEvent;
    }

    public LiveData<Void> getNavigateToStatisticsEvent() {
        return navigateToStatisticsEvent;
    }

    public void onHelpButtonClicked() {
        navigateToHelpEvent.call();
    }

    public void onInfoButtonClicked() {
        navigateToInfoEvent.call();
    }

    public void onSettingsButtonClicked() {
        navigateToSettingsEvent.call();
    }

    public void onFeedbackButtonClicked() {
        navigateToFeedbackEvent.call();
    }

    public void onSavingsButtonClicked() {
        navigateToPiggyBankEvent.call();
    }

    public void onStatisticsButtonClicked() {
        navigateToStatisticsEvent.call();
    }
}
