package com.example.androidchallenge.data;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class GreeterServiceConfig {

    private GreeterServiceConfig() {
    }

    @NonNull
    public static Map<String, Object> retryOnUnavailable() {
        Map<String, Object> retryPolicy = new HashMap<>();
        retryPolicy.put("maxAttempts", 3.0);
        retryPolicy.put("initialBackoff", "0.3s");
        retryPolicy.put("maxBackoff", "1s");
        retryPolicy.put("backoffMultiplier", 2.0);
        retryPolicy.put("retryableStatusCodes", Collections.singletonList("UNAVAILABLE"));

        Map<String, Object> methodConfig = new HashMap<>();
        methodConfig.put("name", Collections.singletonList(
                Collections.singletonMap("service", "challenge.Greeter")));
        methodConfig.put("retryPolicy", retryPolicy);

        return Collections.singletonMap("methodConfig", Collections.singletonList(methodConfig));
    }
}
