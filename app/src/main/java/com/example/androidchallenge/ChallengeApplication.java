package com.example.androidchallenge;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;

import com.example.androidchallenge.data.GreeterRepository;
import com.example.androidchallenge.data.GreeterServiceConfig;
import com.example.androidchallenge.data.GrpcGreeterRepository;

import io.grpc.ManagedChannel;
import io.grpc.android.AndroidChannelBuilder;
import io.grpc.okhttp.OkHttpChannelBuilder;

public class ChallengeApplication extends Application {

    private static final long RPC_DEADLINE_MILLIS = 5_000;

    private GreeterRepository greeterRepository;

    @NonNull
    public synchronized GreeterRepository getGreeterRepository() {
        if (greeterRepository == null) {
            ManagedChannel channel = AndroidChannelBuilder
                    .usingBuilder(OkHttpChannelBuilder
                            .forAddress(BuildConfig.GREETER_HOST, BuildConfig.GREETER_PORT)
                            .usePlaintext()
                            .defaultServiceConfig(GreeterServiceConfig.retryOnUnavailable())
                            .enableRetry())
                    .context(this)
                    .build();
            greeterRepository = new GrpcGreeterRepository(
                    channel, ContextCompat.getMainExecutor(this), RPC_DEADLINE_MILLIS);
        }
        return greeterRepository;
    }

    @VisibleForTesting
    public synchronized void setGreeterRepository(@NonNull GreeterRepository repository) {
        greeterRepository = repository;
    }
}
