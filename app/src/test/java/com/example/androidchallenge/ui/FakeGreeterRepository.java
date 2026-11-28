package com.example.androidchallenge.ui;

import androidx.annotation.NonNull;

import com.example.androidchallenge.data.GreeterRepository;
import com.example.androidchallenge.data.GreetingError;

import java.util.ArrayList;
import java.util.List;

final class FakeGreeterRepository implements GreeterRepository {

    final List<String> requestedNames = new ArrayList<>();
    int cancelCount;
    private Callback pending;

    @NonNull
    @Override
    public Cancellable sayHello(@NonNull String name, @NonNull Callback callback) {
        requestedNames.add(name);
        pending = callback;
        return () -> cancelCount++;
    }

    void succeed(String greeting) {
        takePending().onSuccess(greeting);
    }

    void fail(GreetingError error) {
        takePending().onError(error);
    }

    private Callback takePending() {
        Callback callback = pending;
        pending = null;
        if (callback == null) {
            throw new IllegalStateException("no call in flight");
        }
        return callback;
    }
}
