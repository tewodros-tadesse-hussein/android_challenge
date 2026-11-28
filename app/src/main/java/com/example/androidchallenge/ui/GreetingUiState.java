package com.example.androidchallenge.ui;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.androidchallenge.data.GreetingError;

import java.util.Objects;

public final class GreetingUiState {

    private static final GreetingUiState IDLE = new GreetingUiState(false, null, null);
    private static final GreetingUiState LOADING = new GreetingUiState(true, null, null);

    private final boolean loading;
    @Nullable
    private final String greeting;
    @Nullable
    private final GreetingError error;

    private GreetingUiState(boolean loading, @Nullable String greeting, @Nullable GreetingError error) {
        this.loading = loading;
        this.greeting = greeting;
        this.error = error;
    }

    @NonNull
    public static GreetingUiState idle() {
        return IDLE;
    }

    @NonNull
    public static GreetingUiState loading() {
        return LOADING;
    }

    @NonNull
    public static GreetingUiState success(@NonNull String greeting) {
        return new GreetingUiState(false, greeting, null);
    }

    @NonNull
    public static GreetingUiState failure(@NonNull GreetingError error) {
        return new GreetingUiState(false, null, error);
    }

    public boolean isLoading() {
        return loading;
    }

    @Nullable
    public String getGreeting() {
        return greeting;
    }

    @Nullable
    public GreetingError getError() {
        return error;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GreetingUiState)) return false;
        GreetingUiState that = (GreetingUiState) o;
        return loading == that.loading
                && Objects.equals(greeting, that.greeting)
                && error == that.error;
    }

    @Override
    public int hashCode() {
        return Objects.hash(loading, greeting, error);
    }

    @NonNull
    @Override
    public String toString() {
        return "GreetingUiState{loading=" + loading + ", greeting=" + greeting + ", error=" + error + '}';
    }
}
