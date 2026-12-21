package ru.menshovanton.gachapoint.ui.fragment.donation;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import ru.menshovanton.gachapoint.ui.event.SingleLiveEvent;

public class DonationViewModel extends AndroidViewModel {

    private final SingleLiveEvent<Void> navigateBackEvent = new SingleLiveEvent<>();

    public DonationViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<Void> getNavigateBackEvent() {
        return navigateBackEvent;
    }

    public void onBackClicked() {
        navigateBackEvent.call();
    }
}
