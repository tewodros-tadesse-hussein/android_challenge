# Android Challenge

Fork this repo and work on your own github.

## Tech used
- **Language / UI:** Java 17, XML layouts, Material 3, AppCompat, ConstraintLayout
- **Networking:** gRPC (lite, OkHttp transport) with Protocol Buffers, compiled by the protobuf Gradle plugin
- **Jetpack:** Lifecycle ViewModel and LiveData
- **Build:** Gradle 8.14.5, Android Gradle Plugin 8.12.3, Kotlin plugin 2.2.0
- **SDK:** compileSdk 36, targetSdk 35, minSdk 33
- **Test:** JUnit 4, AndroidX Test, gRPC in-process transport
- **Server (provided):** Java gRPC server in `server/`

## Task
The app should call the `Greeter.SayHello` gRPC service (`app/src/main/proto/hello.proto`) and show the
greeting it returns on screen.

## Expectations
- Use MVVM and modern Android best practices.
- Handle the cases a real user would hit.
- Write the tests you think are necessary.

## Run
1. Use JDK 17-21 for Gradle (Gradle 8.14.5 does not support JDK 25+).
2. Start the server: `./gradlew :server:run` (plaintext, port 50051).
3. Run the `app` on an emulator. It reaches the host at `10.0.2.2:50051`.

## Solution

### Demo
[Watch the 28-second demo video (docs/demo.mp4)](docs/demo.mp4): server unavailable error, retry succeeds as
soon as the server is up, typed name, personal greeting, and rotation keeping the state.

### Architecture (MVVM)
```
ui/MainActivity  ──observes──▶  ui/MainViewModel  ──▶  data/GreeterRepository (interface)
   renders GreetingUiState        LiveData<GreetingUiState>        ▲
                                  SavedStateHandle                 │
                                                        data/GrpcGreeterRepository
                                                        (GreeterFutureStub over a ManagedChannel)
```
- **`GreeterRepository`** hides gRPC from the UI. Results come back as a greeting or a `GreetingError`
  (`UNAVAILABLE`, `TIMEOUT`, `SERVER`), so the ViewModel never sees `Status` codes or exceptions.
- **`GrpcGreeterRepository`** uses the async future stub with a 5s deadline per call and delivers callbacks on
  the main executor. Each call returns a `Cancellable` handle.
- **`MainViewModel`** holds one immutable `GreetingUiState` (loading / greeting / error) and exposes it as `LiveData`.
- **`ChallengeApplication`** is a small manual DI container. It owns the single long-lived `ManagedChannel`,
  built with `AndroidChannelBuilder` so gRPC reacts to network changes. Host and port come from `BuildConfig`.

### Real-user cases handled
| Case | Behaviour |
|---|---|
| Server down / no network | "Can't reach the server…" message, button becomes **Try again** |
| Server comes back, user retries immediately | Reconnect backoff is reset on every user call, so the retry succeeds instead of failing fast |
| Brief connection blip | gRPC retry policy (service config) retries `UNAVAILABLE` up to 3 attempts within the deadline; `SayHello` is idempotent |
| Slow / hung server | 5s deadline → timeout message |
| Unexpected server error or empty reply | Generic server error message |
| Empty or whitespace-only name | Trimmed; the server greets "World" (field is marked optional) |
| Double taps / keyboard Send while loading | Ignored; button disabled while a call is in flight |
| Rotation / config change | State lives in the ViewModel, so no duplicate request |
| Process death | Last greeting restored from `SavedStateHandle` |
| Screen closed mid-request | In-flight RPC cancelled in `onCleared()`, no late callbacks |
| Long input | 50-char limit with counter |
| Android 15 edge-to-edge (targetSdk 35) | Insets applied for system bars, cutouts and IME; content scrolls in landscape |
| Accessibility | Greeting and error are live regions, so TalkBack announces them |

### Other changes
- Replaced app-wide `usesCleartextTraffic="true"` with a network security config that allows plaintext only to
  `10.0.2.2` / `localhost`.
- Aligned gRPC versions: `protoc-gen-grpc-java` and `grpc-inprocess` were 1.81.0 / 1.84.0 against a 1.82.2 runtime.

### Tests
- `./gradlew :app:testDebugUnitTest` (JVM)
  - `MainViewModelTest`: state transitions, trimming, errors and retry, ignoring duplicate requests,
    cancel on clear, a repository that completes synchronously, and restore after process death.
  - `GrpcGreeterRepositoryTest`: runs against an in-process gRPC server for success, name propagation,
    `UNAVAILABLE`, deadline → timeout, other statuses, empty reply, cancellation, and the retry policy
    (transient `UNAVAILABLE` retried, gives up after 3 attempts, non-retryable status not retried).
- `./gradlew :app:connectedDebugAndroidTest` (emulator)
  - `MainActivityTest`: Espresso through the real stack against an in-process server for success, the
    unavailable/retry UI, and a greeting surviving activity recreation.
