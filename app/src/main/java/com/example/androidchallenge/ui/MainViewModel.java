package com.example.androidchallenge.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.SavedStateHandleSupport;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.viewmodel.CreationExtras;

import com.example.androidchallenge.ChallengeApplication;
import com.example.androidchallenge.data.GreeterRepository;
import com.example.androidchallenge.data.GreetingError;

public class MainViewModel extends ViewModel {

    static final String KEY_GREETING = "greeting";

    public static final ViewModelProvider.Factory FACTORY = new ViewModelProvider.Factory() {
        @NonNull
        @Override
        @SuppressWarnings("unchecked")
        public <T extends ViewModel> T create(@NonNull Class<T> modelClass, @NonNull CreationExtras extras) {
            ChallengeApplication app = (ChallengeApplication)
                    extras.get(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY);
            return (T) new MainViewModel(
                    app.getGreeterRepository(),
                    SavedStateHandleSupport.createSavedStateHandle(extras));
        }
    };

    private final GreeterRepository repository;
    private final SavedStateHandle savedState;
    private final MutableLiveData<GreetingUiState> uiState;
    @Nullable
    private GreeterRepository.Cancellable inFlight;

    public MainViewModel(@NonNull GreeterRepository repository, @NonNull SavedStateHandle savedState) {
        this.repository = repository;
        this.savedState = savedState;
        String restored = savedState.get(KEY_GREETING);
        uiState = new MutableLiveData<>(
                restored != null ? GreetingUiState.success(restored) : GreetingUiState.idle());
    }

    @NonNull
    public LiveData<GreetingUiState> getUiState() {
        return uiState;
    }

    public void sayHello(@Nullable String rawName) {
        if (current().isLoading()) {
            return;
        }
        String name = rawName == null ? "" : rawName.trim();
        uiState.setValue(GreetingUiState.loading());

        GreeterRepository.Cancellable call = repository.sayHello(name, new GreeterRepository.Callback() {
            @Override
            public void onSuccess(@NonNull String greeting) {
                inFlight = null;
                savedState.set(KEY_GREETING, greeting);
                uiState.setValue(GreetingUiState.success(greeting));
            }

            @Override
            public void onError(@NonNull GreetingError error) {
                inFlight = null;
                uiState.setValue(GreetingUiState.failure(error));
            }
        });
        if (current().isLoading()) {
            inFlight = call;
        }
    }

    @Override
    protected void onCleared() {
        if (inFlight != null) {
            inFlight.cancel();
            inFlight = null;
        }
    }

    @NonNull
    private GreetingUiState current() {
        GreetingUiState state = uiState.getValue();
        return state != null ? state : GreetingUiState.idle();
    }
}
