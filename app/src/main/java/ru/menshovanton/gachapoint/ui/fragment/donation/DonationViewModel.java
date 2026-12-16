package ru.menshovanton.gachapoint.ui.fragment.donation;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.data.network.DataSyncConfig;
import ru.menshovanton.gachapoint.data.network.JsonDataLoader;
import ru.menshovanton.gachapoint.data.network.NetworkExecutor;
import ru.menshovanton.gachapoint.data.repository.SupportersRepository;
import ru.menshovanton.gachapoint.domain.models.SupportersData;
import ru.menshovanton.gachapoint.ui.event.SingleLiveEvent;

public class DonationViewModel extends AndroidViewModel {

    private final SupportersRepository supportersRepository;
    private final SingleLiveEvent<Void> navigateBackEvent = new SingleLiveEvent<>();
    private final MutableLiveData<SupportersData> supportersData = new MutableLiveData<>();
    private final JsonDataLoader.OnDataUpdatedListener dataUpdatedListener;

    public DonationViewModel(@NonNull Application application) {
        super(application);
        SupportersRepository repo = null;
        if (application instanceof App && ((App) application).getAppContainer() != null) {
            repo = ((App) application).getAppContainer().getSupportersRepository();
        }
        this.supportersRepository = repo != null ? repo : SupportersRepository.getInstance(application);
        this.dataUpdatedListener = cacheFileName -> {
            if (DataSyncConfig.CACHE_SUPPORTERS.equals(cacheFileName)) {
                NetworkExecutor.execute(() -> {
                    supportersRepository.reload(false);
                    supportersData.postValue(supportersRepository.getSupportersData());
                });
            }
        };
        JsonDataLoader.addDataUpdatedListener(dataUpdatedListener);
        loadSupporters();
    }

    public LiveData<Void> getNavigateBackEvent() {
        return navigateBackEvent;
    }

    public LiveData<SupportersData> getSupportersData() {
        return supportersData;
    }

    public void onBackClicked() {
        navigateBackEvent.call();
    }

    public void loadSupporters() {
        NetworkExecutor.execute(() -> supportersData.postValue(supportersRepository.getOrLoadSupportersData(false)));
    }

    @Override
    protected void onCleared() {
        JsonDataLoader.removeDataUpdatedListener(dataUpdatedListener);
    }
}
