package com.example.androidchallenge.data;

import androidx.annotation.NonNull;

import io.grpc.Status;

public enum GreetingError {
    UNAVAILABLE,
    TIMEOUT,
    SERVER;

    @NonNull
    static GreetingError from(@NonNull Status status) {
        switch (status.getCode()) {
            case UNAVAILABLE:
                return UNAVAILABLE;
            case DEADLINE_EXCEEDED:
                return TIMEOUT;
            default:
                return SERVER;
        }
    }
}
