package com.example.androidchallenge.ui;

import static androidx.test.espresso.Espresso.onView;
import static org.hamcrest.Matchers.not;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.typeText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import android.os.SystemClock;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.ViewAssertion;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.androidchallenge.ChallengeApplication;
import com.example.androidchallenge.R;
import com.example.androidchallenge.data.GrpcGreeterRepository;
import com.example.androidchallenge.grpc.GreeterGrpc;
import com.example.androidchallenge.grpc.HelloReply;
import com.example.androidchallenge.grpc.HelloRequest;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.IOException;

import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;

@RunWith(AndroidJUnit4.class)
public class MainActivityTest {

    private Server server;
    private ManagedChannel channel;

    @After
    public void tearDown() {
        if (channel != null) channel.shutdownNow();
        if (server != null) server.shutdownNow();
    }

    @Test
    public void showsGreetingForTypedName() throws IOException {
        startServer(new EchoGreeter());

        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.name_input)).perform(typeText("Ada"), closeSoftKeyboard());
            onView(withId(R.id.say_hello_button)).perform(click());

            waitFor(withId(R.id.greeting_text), matches(withText("Hello, Ada!")));
            onView(withId(R.id.error_text)).check(matches(not(isDisplayed())));
            onView(withId(R.id.say_hello_button)).check(matches(isEnabled()));
        }
    }

    @Test
    public void showsErrorAndRetryWhenServerIsUnavailable() throws IOException {
        startServer(new GreeterGrpc.GreeterImplBase() {
            @Override
            public void sayHello(HelloRequest request, StreamObserver<HelloReply> observer) {
                observer.onError(Status.UNAVAILABLE.asRuntimeException());
            }
        });

        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.say_hello_button)).perform(click());

            waitFor(withId(R.id.error_text), matches(withText(R.string.error_unavailable)));
            onView(withId(R.id.say_hello_button)).check(matches(withText(R.string.action_retry)));
            onView(withId(R.id.greeting_text)).check(matches(not(isDisplayed())));
        }
    }

    @Test
    public void keepsGreetingAcrossRotation() throws IOException {
        startServer(new EchoGreeter());

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.say_hello_button)).perform(click());
            waitFor(withId(R.id.greeting_text), matches(withText("Hello, World!")));

            scenario.recreate();

            onView(withId(R.id.greeting_text)).check(matches(withText("Hello, World!")));
        }
    }

    private void startServer(GreeterGrpc.GreeterImplBase service) throws IOException {
        String name = InProcessServerBuilder.generateName();
        server = InProcessServerBuilder.forName(name).directExecutor().addService(service).build().start();
        channel = InProcessChannelBuilder.forName(name).directExecutor().build();
        ChallengeApplication app = ApplicationProvider.getApplicationContext();
        app.setGreeterRepository(new GrpcGreeterRepository(
                channel, ContextCompat.getMainExecutor(app), 5_000));
    }

    private static void waitFor(Matcher<View> view, ViewAssertion assertion) {
        long deadline = SystemClock.uptimeMillis() + 5_000;
        while (true) {
            try {
                onView(view).check(assertion);
                return;
            } catch (AssertionError | NoMatchingViewException e) {
                if (SystemClock.uptimeMillis() > deadline) throw e;
                SystemClock.sleep(50);
            }
        }
    }

    private static final class EchoGreeter extends GreeterGrpc.GreeterImplBase {
        @Override
        public void sayHello(HelloRequest request, StreamObserver<HelloReply> observer) {
            String name = request.getName().isEmpty() ? "World" : request.getName();
            observer.onNext(HelloReply.newBuilder().setMessage("Hello, " + name + "!").build());
            observer.onCompleted();
        }
    }
}
