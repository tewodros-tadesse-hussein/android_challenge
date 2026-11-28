package com.example.androidchallenge.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;

import com.example.androidchallenge.grpc.GreeterGrpc;
import com.example.androidchallenge.grpc.HelloReply;
import com.example.androidchallenge.grpc.HelloRequest;
import com.google.common.util.concurrent.MoreExecutors;

import org.junit.Rule;
import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import io.grpc.testing.GrpcCleanupRule;

public class GrpcGreeterRepositoryTest {

    private static final long DEADLINE_MILLIS = 2_000;

    @Rule
    public final GrpcCleanupRule grpcCleanup = new GrpcCleanupRule();

    @Test
    public void sendsNameAndReturnsGreeting() throws Exception {
        AtomicReference<String> receivedName = new AtomicReference<>();
        GreeterRepository repository = repositoryFor(new GreeterGrpc.GreeterImplBase() {
            @Override
            public void sayHello(HelloRequest request, StreamObserver<HelloReply> observer) {
                receivedName.set(request.getName());
                observer.onNext(HelloReply.newBuilder().setMessage("Hello, " + request.getName() + "!").build());
                observer.onCompleted();
            }
        }, DEADLINE_MILLIS);

        Outcome outcome = call(repository, "Ada");

        assertEquals("Ada", receivedName.get());
        assertEquals("Hello, Ada!", outcome.greeting);
        assertNull(outcome.error);
    }

    @Test
    public void unavailableServerMapsToUnavailable() throws Exception {
        GreeterRepository repository = repositoryFailingWith(Status.UNAVAILABLE);

        assertEquals(GreetingError.UNAVAILABLE, call(repository, "Ada").error);
    }

    @Test
    public void unexpectedStatusMapsToServerError() throws Exception {
        GreeterRepository repository = repositoryFailingWith(Status.INTERNAL);

        assertEquals(GreetingError.SERVER, call(repository, "Ada").error);
    }

    @Test
    public void emptyReplyMapsToServerError() throws Exception {
        GreeterRepository repository = repositoryFor(new GreeterGrpc.GreeterImplBase() {
            @Override
            public void sayHello(HelloRequest request, StreamObserver<HelloReply> observer) {
                observer.onNext(HelloReply.getDefaultInstance());
                observer.onCompleted();
            }
        }, DEADLINE_MILLIS);

        assertEquals(GreetingError.SERVER, call(repository, "Ada").error);
    }

    @Test
    public void slowServerMapsToTimeout() throws Exception {
        GreeterRepository repository = repositoryFor(new GreeterGrpc.GreeterImplBase() {
            @Override
            public void sayHello(HelloRequest request, StreamObserver<HelloReply> observer) {
            }
        }, 100);

        assertEquals(GreetingError.TIMEOUT, call(repository, "Ada").error);
    }

    @Test
    public void cancelledCallNeverReportsBack() throws Exception {
        CountDownLatch serverCancelled = new CountDownLatch(1);
        GreeterRepository repository = repositoryFor(new GreeterGrpc.GreeterImplBase() {
            @Override
            public void sayHello(HelloRequest request, StreamObserver<HelloReply> observer) {
                io.grpc.Context.current().addListener(ctx -> serverCancelled.countDown(),
                        MoreExecutors.directExecutor());
            }
        }, DEADLINE_MILLIS);

        CountDownLatch reported = new CountDownLatch(1);
        GreeterRepository.Cancellable call = repository.sayHello("Ada", new GreeterRepository.Callback() {
            @Override
            public void onSuccess(@NonNull String greeting) {
                reported.countDown();
            }

            @Override
            public void onError(@NonNull GreetingError error) {
                reported.countDown();
            }
        });
        call.cancel();

        assertTrue(serverCancelled.await(DEADLINE_MILLIS, TimeUnit.MILLISECONDS));
        assertFalse(reported.await(300, TimeUnit.MILLISECONDS));
    }

    @Test
    public void transientUnavailableIsRetriedWithServiceConfig() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        GreeterRepository repository = retryingRepositoryFor(new GreeterGrpc.GreeterImplBase() {
            @Override
            public void sayHello(HelloRequest request, StreamObserver<HelloReply> observer) {
                if (attempts.incrementAndGet() == 1) {
                    observer.onError(Status.UNAVAILABLE.asRuntimeException());
                    return;
                }
                observer.onNext(HelloReply.newBuilder().setMessage("Hello, Ada!").build());
                observer.onCompleted();
            }
        });

        assertEquals("Hello, Ada!", call(repository, "Ada").greeting);
        assertEquals(2, attempts.get());
    }

    @Test
    public void persistentUnavailableGivesUpAfterMaxAttempts() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        GreeterRepository repository = retryingRepositoryFor(new GreeterGrpc.GreeterImplBase() {
            @Override
            public void sayHello(HelloRequest request, StreamObserver<HelloReply> observer) {
                attempts.incrementAndGet();
                observer.onError(Status.UNAVAILABLE.asRuntimeException());
            }
        });

        assertEquals(GreetingError.UNAVAILABLE, call(repository, "Ada").error);
        assertEquals(3, attempts.get());
    }

    @Test
    public void nonRetryableStatusIsNotRetried() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        GreeterRepository repository = retryingRepositoryFor(new GreeterGrpc.GreeterImplBase() {
            @Override
            public void sayHello(HelloRequest request, StreamObserver<HelloReply> observer) {
                attempts.incrementAndGet();
                observer.onError(Status.INTERNAL.asRuntimeException());
            }
        });

        assertEquals(GreetingError.SERVER, call(repository, "Ada").error);
        assertEquals(1, attempts.get());
    }

    private GreeterRepository retryingRepositoryFor(GreeterGrpc.GreeterImplBase service) throws Exception {
        String serverName = InProcessServerBuilder.generateName();
        grpcCleanup.register(InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(service)
                .build()
                .start());
        ManagedChannel channel = grpcCleanup.register(InProcessChannelBuilder.forName(serverName)
                .directExecutor()
                .defaultServiceConfig(GreeterServiceConfig.retryOnUnavailable())
                .enableRetry()
                .build());
        return new GrpcGreeterRepository(channel, MoreExecutors.directExecutor(), DEADLINE_MILLIS * 2);
    }

    private GreeterRepository repositoryFailingWith(Status status) throws Exception {
        return repositoryFor(new GreeterGrpc.GreeterImplBase() {
            @Override
            public void sayHello(HelloRequest request, StreamObserver<HelloReply> observer) {
                observer.onError(status.asRuntimeException());
            }
        }, DEADLINE_MILLIS);
    }

    private GreeterRepository repositoryFor(GreeterGrpc.GreeterImplBase service, long deadlineMillis)
            throws Exception {
        String serverName = InProcessServerBuilder.generateName();
        grpcCleanup.register(InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(service)
                .build()
                .start());
        ManagedChannel channel = grpcCleanup.register(
                InProcessChannelBuilder.forName(serverName).directExecutor().build());
        return new GrpcGreeterRepository(channel, MoreExecutors.directExecutor(), deadlineMillis);
    }

    private static Outcome call(GreeterRepository repository, String name) throws InterruptedException {
        Outcome outcome = new Outcome();
        CountDownLatch done = new CountDownLatch(1);
        repository.sayHello(name, new GreeterRepository.Callback() {
            @Override
            public void onSuccess(@NonNull String greeting) {
                outcome.greeting = greeting;
                done.countDown();
            }

            @Override
            public void onError(@NonNull GreetingError error) {
                outcome.error = error;
                done.countDown();
            }
        });
        assertTrue("call did not complete", done.await(5, TimeUnit.SECONDS));
        return outcome;
    }

    private static final class Outcome {
        volatile String greeting;
        volatile GreetingError error;
    }
}
