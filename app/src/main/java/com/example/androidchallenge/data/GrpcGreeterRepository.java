package com.example.androidchallenge.data;

import androidx.annotation.NonNull;

import com.example.androidchallenge.grpc.GreeterGrpc;
import com.example.androidchallenge.grpc.HelloReply;
import com.example.androidchallenge.grpc.HelloRequest;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.CancellationException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import io.grpc.ManagedChannel;
import io.grpc.Status;

public final class GrpcGreeterRepository implements GreeterRepository {

    private final ManagedChannel channel;
    private final GreeterGrpc.GreeterFutureStub stub;
    private final Executor callbackExecutor;
    private final long deadlineMillis;

    public GrpcGreeterRepository(@NonNull ManagedChannel channel,
                                 @NonNull Executor callbackExecutor,
                                 long deadlineMillis) {
        this.channel = channel;
        this.stub = GreeterGrpc.newFutureStub(channel);
        this.callbackExecutor = callbackExecutor;
        this.deadlineMillis = deadlineMillis;
    }

    @NonNull
    @Override
    public Cancellable sayHello(@NonNull String name, @NonNull Callback callback) {
        // A user-initiated call should not fail fast just because the channel is still in reconnect backoff.
        channel.resetConnectBackoff();
        HelloRequest request = HelloRequest.newBuilder().setName(name).build();
        ListenableFuture<HelloReply> future = stub
                .withDeadlineAfter(deadlineMillis, TimeUnit.MILLISECONDS)
                .sayHello(request);

        Futures.addCallback(future, new FutureCallback<HelloReply>() {
            @Override
            public void onSuccess(HelloReply reply) {
                if (reply.getMessage().isEmpty()) {
                    callback.onError(GreetingError.SERVER);
                } else {
                    callback.onSuccess(reply.getMessage());
                }
            }

            @Override
            public void onFailure(@NonNull Throwable t) {
                if (t instanceof CancellationException) {
                    return;
                }
                callback.onError(GreetingError.from(Status.fromThrowable(t)));
            }
        }, callbackExecutor);

        return () -> future.cancel(true);
    }
}
