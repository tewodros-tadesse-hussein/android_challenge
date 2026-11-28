package com.example.androidchallenge.ui;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;

import com.example.androidchallenge.R;
import com.example.androidchallenge.data.GreetingError;
import com.example.androidchallenge.databinding.ActivityMainBinding;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private MainViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applyWindowInsets();

        viewModel = new ViewModelProvider(this, MainViewModel.FACTORY).get(MainViewModel.class);

        binding.sayHelloButton.setOnClickListener(v -> submit());
        binding.nameInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submit();
                return true;
            }
            return false;
        });

        viewModel.getUiState().observe(this, this::render);
    }

    private void submit() {
        CharSequence text = binding.nameInput.getText();
        new WindowInsetsControllerCompat(getWindow(), binding.nameInput)
                .hide(WindowInsetsCompat.Type.ime());
        binding.nameInput.clearFocus();
        viewModel.sayHello(text == null ? "" : text.toString());
    }

    private void render(@NonNull GreetingUiState state) {
        binding.progress.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
        binding.sayHelloButton.setEnabled(!state.isLoading());

        String greeting = state.getGreeting();
        binding.greetingText.setVisibility(greeting != null ? View.VISIBLE : View.GONE);
        binding.greetingText.setText(greeting);

        GreetingError error = state.getError();
        binding.errorText.setVisibility(error != null ? View.VISIBLE : View.GONE);
        if (error != null) {
            binding.errorText.setText(errorMessage(error));
        } else {
            binding.errorText.setText(null);
        }
        binding.sayHelloButton.setText(error != null ? R.string.action_retry : R.string.action_say_hello);
    }

    @StringRes
    private static int errorMessage(@NonNull GreetingError error) {
        switch (error) {
            case UNAVAILABLE:
                return R.string.error_unavailable;
            case TIMEOUT:
                return R.string.error_timeout;
            default:
                return R.string.error_server;
        }
    }

    private void applyWindowInsets() {
        View root = binding.getRoot();
        int start = root.getPaddingStart();
        int top = root.getPaddingTop();
        int end = root.getPaddingEnd();
        int bottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime());
            v.setPaddingRelative(start + insets.left, top + insets.top, end + insets.right, bottom + insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
