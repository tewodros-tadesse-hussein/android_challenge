package com.example.androidchallenge.data;

import androidx.annotation.NonNull;

public interface GreeterRepository {

    @NonNull
    Cancellable sayHello(@NonNull String name, @NonNull Callback callback);

    interface Callback {
        void onSuccess(@NonNull String greeting);

        void onError(@NonNull GreetingError error);
    }

    interface Cancellable {
        void cancel();
    }
}
