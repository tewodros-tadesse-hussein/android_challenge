package com.example.androidchallenge.ui;

import static org.junit.Assert.assertEquals;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModelStore;

import com.example.androidchallenge.data.GreeterRepository;
import com.example.androidchallenge.data.GreetingError;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainViewModelTest {

    @Rule
    public final InstantTaskExecutorRule instantExecutor = new InstantTaskExecutorRule();

    private FakeGreeterRepository repository;
    private SavedStateHandle savedState;
    private MainViewModel viewModel;
    private final List<GreetingUiState> emitted = new ArrayList<>();

    @Before
    public void setUp() {
        repository = new FakeGreeterRepository();
        savedState = new SavedStateHandle();
        viewModel = new MainViewModel(repository, savedState);
        viewModel.getUiState().observeForever(emitted::add);
    }

    @Test
    public void startsIdle() {
        assertEquals(List.of(GreetingUiState.idle()), emitted);
    }

    @Test
    public void showsLoadingThenGreeting() {
        viewModel.sayHello("Ada");
        repository.succeed("Hello, Ada!");

        assertEquals(List.of(
                GreetingUiState.idle(),
                GreetingUiState.loading(),
                GreetingUiState.success("Hello, Ada!")), emitted);
    }

    @Test
    public void trimsNameBeforeSending() {
        viewModel.sayHello("  Ada  ");

        assertEquals(List.of("Ada"), repository.requestedNames);
    }

    @Test
    public void sendsEmptyNameWhenBlankOrNull() {
        viewModel.sayHello("   ");
        repository.succeed("Hello, World!");
        viewModel.sayHello(null);

        assertEquals(List.of("", ""), repository.requestedNames);
    }

    @Test
    public void showsErrorFromRepository() {
        viewModel.sayHello("Ada");
        repository.fail(GreetingError.UNAVAILABLE);

        assertEquals(GreetingUiState.failure(GreetingError.UNAVAILABLE), viewModel.getUiState().getValue());
    }

    @Test
    public void retryAfterErrorCanSucceed() {
        viewModel.sayHello("Ada");
        repository.fail(GreetingError.TIMEOUT);
        viewModel.sayHello("Ada");
        repository.succeed("Hello, Ada!");

        assertEquals(GreetingUiState.success("Hello, Ada!"), viewModel.getUiState().getValue());
        assertEquals(List.of("Ada", "Ada"), repository.requestedNames);
    }

    @Test
    public void ignoresRequestsWhileOneIsInFlight() {
        viewModel.sayHello("Ada");
        viewModel.sayHello("Grace");

        assertEquals(List.of("Ada"), repository.requestedNames);
    }

    @Test
    public void cancelsInFlightCallWhenCleared() {
        ViewModelStore store = new ViewModelStore();
        store.put("vm", viewModel);
        viewModel.sayHello("Ada");

        store.clear();

        assertEquals(1, repository.cancelCount);
    }

    @Test
    public void doesNotCancelCompletedCallWhenCleared() {
        ViewModelStore store = new ViewModelStore();
        store.put("vm", viewModel);
        viewModel.sayHello("Ada");
        repository.succeed("Hello, Ada!");

        store.clear();

        assertEquals(0, repository.cancelCount);
    }

    @Test
    public void handlesRepositoryThatCompletesSynchronously() {
        GreeterRepository synchronous = new GreeterRepository() {
            @NonNull
            @Override
            public Cancellable sayHello(@NonNull String name, @NonNull Callback callback) {
                callback.onSuccess("Hello, " + name + "!");
                return () -> { };
            }
        };
        MainViewModel vm = new MainViewModel(synchronous, new SavedStateHandle());

        vm.sayHello("Ada");
        vm.sayHello("Grace");

        assertEquals(GreetingUiState.success("Hello, Grace!"), vm.getUiState().getValue());
    }

    @Test
    public void restoresLastGreetingAfterProcessDeath() {
        viewModel.sayHello("Ada");
        repository.succeed("Hello, Ada!");

        MainViewModel restored = new MainViewModel(new FakeGreeterRepository(),
                new SavedStateHandle(Collections.singletonMap(
                        MainViewModel.KEY_GREETING, savedState.get(MainViewModel.KEY_GREETING))));

        assertEquals(GreetingUiState.success("Hello, Ada!"), restored.getUiState().getValue());
    }
}
