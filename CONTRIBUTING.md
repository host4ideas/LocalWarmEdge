# Contributing to LocalWarmEdge

Thanks for helping make on-device AI feel instant.

## Ground rules

1. **No secrets, ever.** Do not commit API keys, Hugging Face tokens, keystore files, passwords,
   personal file paths, device IDs, or real user documents.
2. **No model binaries.** `.litertlm`, `.task`, `.bin`, `.gguf`, `.safetensors` and similar files
   must not enter git history. Load models from app-private storage or SAF.
3. **No telemetry.** No analytics, crash reporting, ad SDKs or hidden network calls.
4. **Main-thread rule.** Never create or initialize a LiteRT-LM `Engine`/`Conversation`, generate,
   cancel or close on the main thread. All of it goes through the single-owner executor in
   `AiWarmService` / `LiteRtEngineManager`.
5. **Safe close.** Any `AutoCloseable` must be guarded against double-close.
6. **Accessibility.** New UI needs content descriptions, 48 dp touch targets and readable contrast.

## Development

```bash
git clone https://github.com/host4ideas/LocalWarmEdge.git
cd LocalWarmEdge
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest   # emulator/device, API 26+
```

Requirements: JDK 17, Android SDK 36, and a 64-bit device/emulator. LiteRT-LM 0.18.x ships native
libraries for `arm64-v8a` and `x86_64`.

## Pull requests

- Keep changes focused and idiomatic Kotlin/Compose.
- Add or update unit tests for pure logic and instrumented E2E tests for user-visible flows.
- Run `./gradlew testDebugUnitTest` and, when possible, `connectedDebugAndroidTest`.
- Update `README.md` when behavior, permissions or supported formats change.
- Preserve Apache-2.0 headers and the host4ideas/LocalWarmEdge attribution notice (see
  [NOTICE](NOTICE)) on new source files.

## Reporting security issues

See [SECURITY.md](SECURITY.md). Do not disclose vulnerabilities in a public issue.
