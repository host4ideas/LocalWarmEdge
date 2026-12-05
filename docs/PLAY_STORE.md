# Publishing LocalWarmEdge to Google Play

A practical, end-to-end checklist for the existing Play Console developer account. Play policies and
Console labels change; treat the wording below as a map, then follow the exact prompts in the Console
on upload day.

---

## 0. Before you touch Play Console

- [ ] Decide the permanent application id. This repository uses
      `ai.host4ideas.localwarmedge`. **An application id can never be changed after the first
      Play upload.** Do not upload a test package you might rename later.
- [ ] Bump `versionCode` for every upload and set a human `versionName` in
      `app/build.gradle.kts`.
- [ ] Replace the placeholder repository/site URLs if you deploy under another account.
- [ ] Enable **Settings → Pages → Source: GitHub Actions** once, then run the pages workflow and
      verify `https://host4ideas.github.io/LocalWarmEdge/privacy.html` loads. If Actions deployment
      is blocked by the organization, use **Deploy from a branch → `main` / `docs`** instead.
- [ ] Make sure the repository is public and the README/license are present. Play reviewers may look
      for a privacy policy URL but they do not require the source to be public.
- [ ] Confirm you own the rights to distribute **all code and assets**. Model weights are not shipped
      and remain under their own licenses.

---

## 1. Create the upload key (once)

Do this on a trusted machine, not in the repo.

```bash
keytool -genkeypair -v \
  -keystore upload-keystore.jks \
  -alias localwarmedge-upload \
  -keyalg RSA -keysize 4096 -validity 10000
```

- Store `upload-keystore.jks` **outside** the repository and back it up in a password manager or
  hardware-backed secret store.
- Never commit the `.jks`, its password, or `keystore.properties`.
- The `keystore.properties.example` file documents the expected keys. Copy it locally:

```properties
storeFile=/absolute/path/outside/repo/upload-keystore.jks
storePassword=…
keyAlias=localwarmedge-upload
keyPassword=…
```

The Gradle build reads `keystore.properties` or these CI environment variables:

| Environment variable | Value |
| --- | --- |
| `LWE_KEYSTORE_PATH` | Absolute path to the upload keystore |
| `LWE_KEYSTORE_PASSWORD` | Keystore password |
| `LWE_KEY_ALIAS` | `localwarmedge-upload` |
| `LWE_KEY_PASSWORD` | Key password |

If none are present, `bundleRelease` still builds but is **unsigned** — expected for local
experimentation, not for upload.

### Enroll in Play App Signing

On first upload, Play Console enrolls you in **Play App Signing**:
- your key is the **upload key**,
- Google holds and manages the **app signing key**,
- future uploads must use the same upload key; if it is lost, request an upload-key reset in
  Play Console.

Keep the upload key and its password backed up. Do not generate a new key for every release.

---

## 2. Build and inspect the release bundle

```bash
./gradlew clean
./gradlew testDebugUnitTest
./gradlew :app:bundleRelease
```

The signed AAB is at:

```text
app/build/outputs/bundle/release/app-release.aab
```

If signing is missing, the file may be `app-release-unsigned.aab` or unsigned. Recheck
`keystore.properties`.

Release builds pin NDK `27.1.12297006` and set `ndk.debugSymbolLevel = "FULL"`, so AGP embeds
native symbols under `BUNDLE-METADATA/com.android.tools.build.debugsymbols/` in the AAB. This
clears Play's "native code without debug symbols" warning. The upstream LiteRT-LM and AndroidX
libraries are already stripped by their vendors, so the embedded files contain symbol tables but
no DWARF line information.

Inspect the bundle before upload:

```bash
# 1) No model weights or secrets
unzip -l app/build/outputs/bundle/release/app-release.aab | grep -Ei '\.(litertlm|task|bin|gguf|jks|keystore)$'
# Expect: no output

# 2) The native runtime is packaged
unzip -l app/build/outputs/bundle/release/app-release.aab | grep 'liblitertlm_jni.so'

# 3) Manifest sanity (requires bundletool)
bundletool dump manifest --bundle app/build/outputs/bundle/release/app-release.aab > /tmp/manifest.xml

# 4) Optional: generate an APK set and install on a physical arm64 device
bundletool build-apks --bundle app/build/outputs/bundle/release/app-release.aab \
  --output /tmp/localwarmedge.apks --mode=universal
```

Then test the **release** build, not only debug:

- [ ] Fresh install; no crash on launch
- [ ] Import a `.litertlm` model from local storage
- [ ] Index a SAF folder and confirm the bundled SQLite FTS5 path returns cited snippets
- [ ] CPU profile works; GPU profile works on a supported device
- [ ] Pre-warm, TTL unload, notification **Unload RAM**
- [ ] 4×1 widget: status, Search Docs, Ask, Warm/Unload
- [ ] 4×2 widget: all pinned chats launch the overlay
- [ ] Local folder indexing + RAG answer with a source name
- [ ] Optional Hugging Face download (public file and gated file with token)
- [ ] Rotation, process death, and return from home screen
- [ ] Android 13+ notification permission prompt (only appears when you warm)
- [ ] No model file appears in the AAB
- [ ] Play pre-launch report on at least one arm64 device

`largeHeap` and native model loading are intentional; make sure the app does not get killed on
6 GB devices with the model sizes you advertise.

---

## 3. Create the Play Console app

1. Play Console → **All apps → Create app**.
2. App name: **LocalWarmEdge** (or a unique variant if taken).
3. Default language: English (United States).
4. App or game: **App**.
5. Free or paid: **Free** (the code is Apache-2.0; do not introduce hidden purchases).
6. Accept the developer program policies and US export declarations.
7. Set the package name only through the first AAB upload — do not create a placeholder package.

### Store listing

Ready-to-upload artwork lives in [`../store-assets`](../store-assets):

- `app-icon-512.png` — 512×512, 32-bit PNG, no alpha.
- `feature-graphic-1024x500.png` — 1024×500 PNG/JPEG, no transparency.

- **App name:** 30 characters max, e.g. `LocalWarmEdge: Warm Local AI`.
- **Short description** (80 chars), e.g.:
  `Warm on-device AI, widget shortcuts and private document search. No cloud.`
- **Full description:** describe local inference, preloaded chats, widgets, local RAG, optional model
  downloads, no telemetry, and the fact that users must supply their own `.litertlm` model.
  Do not claim a model is included.
- **Phone screenshots:** 2–8 screenshots, 16:9 or 9:16, at least 320 px on the short side.
  Capture the chat hero, the chat with local-doc citations, the preloaded chat editor, the model
  importer, settings/TTL, and the widget (or overlay).
- **Tablet screenshots:** optional but recommended if you claim tablet support.
- **Category:** Tools (or Productivity).
- **Tags:** on-device AI, local AI, privacy, productivity, LLM.
- **Contact email:** a monitored support address.
- **Website:** `https://host4ideas.github.io/LocalWarmEdge/`.
- **Privacy policy:** `https://host4ideas.github.io/LocalWarmEdge/privacy.html`.
- **Support / feedback:** `https://github.com/host4ideas/LocalWarmEdge/issues`.

#### Suggested full description

```text
LocalWarmEdge is a private, warm-cache AI runner for Android. Bring your own .litertlm model and
skip the cold start: a foreground service keeps the engine in RAM, prefills your system prompt into
the KV cache, and a home-screen widget opens a streaming chat in a translucent bottom sheet.

WHY IT FEELS DIFFERENT
• Warm in RAM — keep a conversation hot for 5 min, 15 min, an hour, while charging, or until you
  tap Unload RAM.
• Zero-latency entry — 4×1 Quick AI Bar and 4×2 Preloaded Chat Deck widgets.
• Preloaded chat profiles — system prompt, model, GPU/CPU backend, thinking budget, vision toggle
  and optional document folder.
• Local document search — grant a folder with Android's SAF picker; text is chunked into a bundled
  SQLite FTS5 index and cited in answers.
• Vision Q&A — attach an image to a compatible multimodal model.
• Voice dictation — use your installed Android speech recognizer from the overlay.

PRIVATE BY CONSTRUCTION
• Inference, chat history, document text and the RAG index stay on your phone.
• No account, no analytics SDK, no ads, no crash reporter.
• Model downloads are optional and user-initiated; gated Hugging Face tokens are encrypted with the
  Android Keystore.
• Android backup is disabled for app data.

REQUIREMENTS
• A 64-bit Android 8.0+ device (arm64-v8a).
• A compatible .litertlm model that you import yourself. Models are not included or redistributed.
• Enough RAM for the model size. Start small on 6–8 GB phones.

LocalWarmEdge is Apache-2.0 open source. AI output can be wrong; verify important answers and use
the in-app feedback link to report harmful or broken output.
```

#### Release notes template

```text
LocalWarmEdge 1.0.0
• Warm-cache LiteRT-LM sessions with configurable TTL and Unload RAM.
• Glance Quick AI Bar + Preloaded Chat Deck widgets.
• Local SAF document RAG with bundled SQLite FTS5.
• Optional encrypted Hugging Face token for gated model downloads.
• No telemetry, no accounts, backup disabled.
```

---

## 4. App content declarations (the parts reviewers care about)

### Privacy policy

Provide the deployed HTTPS URL. It must be publicly accessible without login. The included
`docs/privacy.html` matches the app behavior:

- local inference/RAG/history,
- no developer-operated server,
- optional Hugging Face download,
- EncryptedSharedPreferences token,
- backup disabled,
- permissions explained.

### Ads

**No ads.** There is no ad SDK, advertising ID, or tracking.

### App access

All functionality is reachable without a login. If a reviewer cannot download a multi-GB model, add
review notes explaining that the app is a local model runner and that a compatible `.litertlm` file is
required. Do not ship a model just to pass review; use the notes and a link to the model guide.

### Content rating

Complete the IARC questionnaire truthfully:

- It is a utility/tool.
- No violence, sexual content, gambling, drugs, or purchases.
- Users can type arbitrary prompts and the local model can generate arbitrary text, but the app
  does not share or publish it.
- No social features, no user-to-user communication, no ads.
- Expect an appropriate Teen/12+ style rating depending on the questionnaire; do not target children.

### Target audience

Select **13+** (not “designed for children”). Do not opt into the Families program. Local LLM output
is not moderated by a server and is not suitable for young children.

### Data safety

For the current code:

- **Does your app collect or share any required user data types?** No.
- Inference, prompts, chats, documents and embeddings remain on-device.
- The optional Hugging Face token is sent only to Hugging Face, only when the user starts a download;
  it is not sent to the developer and is not used for analytics.
- The app has no account, advertising ID, crash reporter, or analytics SDK.
- Security practices: data is stored in app-private storage; Android backup is disabled.
- Data deletion: users can clear app data or uninstall; there is no developer-held account data.

If you later add any server, analytics or crash SDK, update Data safety **before** rollout.

### Government / financial / health / news apps

Answer **No** to all specialized program declarations unless you materially change the app.

### AI-generated content declaration

Google Play has an AI-generated content policy. Declare that the app generates content locally using
a user-supplied model:

- The developer does not operate a generative AI service.
- Outputs are not shared publicly by the app.
- In-app **Settings → Feedback** opens a reporting channel; the app shows a “verify AI answers”
  disclaimer.
- Do not market the app as a source of professional medical, legal, or financial advice.

Review the current policy text before submission; requirements have been evolving.

### Foreground service declaration

This app uses two foreground service types. Prepare a short justification in the Console:

| Type | Where | Why it is user-visible and necessary |
| --- | --- | --- |
| `dataSync` | WorkManager `DocumentIndexWorker`, model download worker | Indexes only user-granted SAF folders and downloads only user-requested model files; progress is shown in a foreground notification. |
| `specialUse` | `AiWarmService` | Keeps a user-selected on-device model hot in RAM for instant widget/notification chat. It is user-initiated, performs no background inference while idle, exposes an immediate **Unload RAM** action, and honors a TTL. |

Manifest already includes the `android:foregroundServiceType` attributes and the
`PROPERTY_SPECIAL_USE_FGS_SUBTYPE` explanation. In Play Console → **App content → Foreground service
permissions**, declare both and reference the same rationale. Do not claim the service is for
“location”, “media playback”, or another unrelated type.

### Other permissions

- `POST_NOTIFICATIONS`: keep-alive notification and Unload action.
- `RECEIVE_BOOT_COMPLETED`: optional pre-warm toggle; no background inference while the toggle is off.
- `WAKE_LOCK`: lets WorkManager finish local indexing.
- `INTERNET`: optional model download only.
- No `MANAGE_EXTERNAL_STORAGE`, no contacts/location/camera/microphone recording, no advertising ID.

### Advertising ID

**No.** Do not add the `AD_ID` permission.

---

## 5. Upload and test

1. **Internal testing → Create new release**.
2. Upload the signed `.aab` (`app-release.aab`).
3. Add release notes, save, review errors/warnings, roll out to Internal testing.
4. Add your own Google account and 1–2 test devices to the internal tester list.
5. Open the opt-in link, install from Play, and repeat the release checklist on an **arm64** phone.
6. Use **Pre-launch report** (Robo test) to catch startup crashes. Note: robots cannot provide a
   model file; verify the no-model state does not crash.
7. Promote to **Closed testing** (alpha) once internal is clean.

### New personal developer account gate

If this is a newer **personal** developer account, Play may require a closed test with a minimum
number of testers for a continuous period (historically 12 testers for 14 days) before production
access. Google changes these thresholds; check the exact requirement displayed in your Play Console
and plan the schedule accordingly. Organization accounts are generally exempt from that specific
gate but still require the declarations above.

Use the closed track to collect:

- install/launch success on 4–8 GB arm64 devices,
- CPU vs GPU model behavior,
- widget launcher edge cases,
- notification permission denial behavior,
- SAF folder permission persistence after reboot,
- memory pressure during 15-minute/always-warm sessions.

---

## 6. Production rollout

1. **Production → Create new release**, upload the same tested AAB.
2. Confirm Play App Signing is active and the upload key matches.
3. Add release notes.
4. Start with a **staged rollout** (10–20%), not 100%.
5. Monitor for 24–72 hours:
   - **Android vitals:** ANRs, crashes, excessive wakeups, background ANRs.
   - **User reviews:** model incompatibility, out-of-memory, widget issues.
   - **Pre-launch report warnings** and any new device-specific crashes.
6. Halt the rollout if crash-free sessions drop materially, then fix and upload a higher
   `versionCode` (never reuse a version code).
7. Increase rollout 20% → 50% → 100% once stable.

### Post-launch

- Keep the upload key and Play App Signing recovery path safe.
- Increment `versionCode` for every AAB; use semantic `versionName`.
- Re-check target SDK requirements yearly (Play enforces a recent target API level each August).
- If you add network features, update Data safety and the privacy policy first.
- Keep `PRIVACY.md` and `docs/privacy.html` in sync.
- Do not add analytics just to “see usage”; the zero-telemetry claim is a feature and a store promise.
- Publish the GitHub release/source tag alongside each Play version for transparency.

---

## 7. Policy risk checklist

- [ ] `specialUse` foreground service justification is accurate and matches the manifest.
- [ ] App does not download executable code; only model **data** supplied/selected by the user.
- [ ] No model weights, keystores or tokens in the AAB or git.
- [ ] AI output disclaimer + feedback link present.
- [ ] Privacy policy URL works without login.
- [ ] Data safety answers match actual network/SDK behavior.
- [ ] Target SDK meets the current Play requirement (this repo targets 36).
- [ ] App is 64-bit only because LiteRT-LM native libs are 64-bit; Play supports this. Test on arm64.
- [ ] Model licenses are respected; the app does not redistribute weights.
- [ ] No misleading “ChatGPT”, “Gemini”, or Google affiliation claims. Name the models only as
      compatible third-party files.

When in doubt, read the current policy text linked from the Console; this guide is a checklist, not a
legal opinion.
