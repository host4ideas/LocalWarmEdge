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

- Store `upload-keystore.jks` **outside** the repository and back it up in Azure Key Vault (see
  below) or another secret store.
- Never commit the `.jks`, its password, or `keystore.properties`.

### Recommended: Azure Key Vault

The release upload key is stored in Azure Key Vault (`localwarmedge-signing-kv` in resource group
`localwarmedge-signing-rg`, region `westeurope`, RBAC authorization):

| Secret | Content |
| --- | --- |
| `localwarmedge-upload-keystore` | Base64-encoded upload keystore (JKS) |
| `localwarmedge-upload-password` | Keystore and key password |
| `localwarmedge-upload-alias` | `localwarmedge-upload` |

Grant the build identity **Key Vault Secrets User** (or **Key Vault Secrets Officer** if it must
also rotate secrets) on the vault. Put only the non-secret vault pointer in the ignored
`keystore.properties`:

```properties
azureKeyVault=localwarmedge-signing-kv
```

Then build with the wrapper script after `az login` (or set `AZURE_TENANT_ID`,
`AZURE_CLIENT_ID` and `AZURE_CLIENT_SECRET` for a service principal):

```powershell
.\scripts\build-release-azure.ps1 :app:bundleRelease
```

`scripts/build-release-azure.ps1` reads the secrets with `az keyvault secret show`, decodes the
keystore into `%USERPROFILE%\.localwarmedge\azure\localwarmedge-upload.jks`, and passes the
credentials to Gradle only through the environment variables below. No password is stored in
`keystore.properties` or the repository.

### Legacy local fallback / CI environment variables

The Gradle build reads `keystore.properties` (ignored) or these environment variables:

| Environment variable | Value |
| --- | --- |
| `LWE_KEYSTORE_PATH` | Absolute path to the upload keystore |
| `LWE_KEYSTORE_PASSWORD` | Keystore password |
| `LWE_KEY_ALIAS` | `localwarmedge-upload` |
| `LWE_KEY_PASSWORD` | Key password |

The `keystore.properties.example` file documents both the Azure Key Vault pointer and the local
fallback keys (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). If none are present,
`bundleRelease` still builds but is **unsigned** — expected for local experimentation, not for
upload.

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

If signing is missing, the file may be `app-release-unsigned.aab` or unsigned. Recheck Azure
Key Vault access (`az login`, vault secrets, `scripts/build-release-azure.ps1`) or the legacy
`keystore.properties` signing values.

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
- [ ] One-tap catalog download from the model library (open model, no token)
- [ ] Import a `.litertlm` model from local storage
- [ ] Enable **Settings → Chat memory**, then verify a new chat recalls a fact from another chat
- [ ] Gallery card reports installed/not installed and never crashes on Android 11+
- [ ] Index a SAF folder and confirm the bundled SQLite FTS5 path returns cited snippets
- [ ] CPU profile works; GPU profile works on a supported device
- [ ] Pre-warm, TTL unload, notification **Unload RAM**
- [ ] 4×1 widget: status, Search Docs, Ask, Warm/Unload; Ask opens Quick Assistant after Search Docs
- [ ] 4×2 deck: pinned chats open the app; one stable Warm/Unload toggle
- [ ] Former 4×4 chat widget is gone from the picker and existing placements
- [ ] Warm settings: warm on entry, unload on chat close, warm on input
- [ ] Reasoning is collapsed by default in chat and QuickOverlay and expands to 48 dp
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

Localized title, short description and full description for English, Spanish, French and German live
in [`../store-assets/store-listing.md`](../store-assets/store-listing.md). Paste the matching block
for each Play Console language.

- **App name:** 30 characters max, e.g. `LocalWarmEdge: Warm Local AI`.
- **Short description** (80 chars), e.g.:
  `Warm on-device AI, widget shortcuts and private document search. No cloud.`
- **Full description:** describe local inference, preloaded chats, widgets, local RAG, optional model
  downloads, no telemetry, and the fact that users must supply their own `.litertlm` model.
  Do not claim a model is included.
- **Phone screenshots:** 2–8 screenshots, 16:9 or 9:16, at least 320 px on the short side.
  Six ready-to-upload screenshots are in
  [`../store-assets/screenshots`](../store-assets/screenshots). If you recapture, include the chat
  hero, a real answer, preloaded chats, models, settings/TTL and the privacy screen.
- **Tablet screenshots:** optional but recommended if you claim tablet support.
- **Category:** Tools (or Productivity).
- **Tags:** on-device AI, local AI, privacy, productivity, LLM.
- **Contact email:** a monitored support address.
- **Website:** `https://host4ideas.github.io/LocalWarmEdge/`.
- **Privacy policy:** `https://host4ideas.github.io/LocalWarmEdge/privacy.html`.
- **Support / feedback:** `https://github.com/host4ideas/LocalWarmEdge/issues`.

#### Full description

Use the copy-paste blocks in
[`../store-assets/store-listing.md`](../store-assets/store-listing.md). The English block is the
canonical source; the `es-ES`, `fr-FR` and `de-DE` blocks are already localized and character-checked.
Keep the "models are not bundled" requirement in every language.

#### Release notes

Use the localized 3.6.4 "What's new" XML-tag blocks in
[`../store-assets/release-notes-3.6.4.md`](../store-assets/release-notes-3.6.4.md) in this order:
`<en-US>`, `<de-DE>`, `<es-ES>`, `<fr-FR>`. Each block is under Play's 500-character limit
(484-497 characters); paste the matching language when creating the release.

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

- **Does your app collect or share any required user data types?** The developer does not collect
  anything. All inference, prompts, chats, documents and embeddings remain on-device by default.
- Optional features are user-initiated and send data only to destinations **the user configures**:
  - Remote AI sends the prompt and active system prompt to the user's OpenAI-compatible endpoint.
  - The coding terminal plans commands with the selected on-device model by default; if the user
    enables remote AI and no local model is selected, the task and command output go to that
    endpoint. Commands themselves execute locally in the user-selected Termux project. Shizuku is
    only detected (package visibility query) and opened/linked on request; LocalWarmEdge never
    installs, starts or drives Shizuku automatically.
  - MCP sends tool arguments/results to the user's MCP server.
  - Skill install fetches the registry/skill URL supplied by the user.
  - The LAN preview server serves a user-selected folder, read-only, to the local network while the
    user keeps it running.
- The developer operates no proxy, account system, analytics, crash reporter or advertising ID.
- The optional Hugging Face token is sent only to Hugging Face, only when the user starts a gated
  download; remote-AI and MCP tokens are sent only to their matching endpoint.
- Security practices: data is stored in app-private storage; Android backup is disabled.
- Data deletion: users can clear app data or uninstall; there is no developer-held account data.

Re-check the Play data-safety questionnaire against the exact remote/MCP wording at upload time. If
the form treats user-configured third-party transfers as "sharing", declare **App functionality** for
user content and explain that the developer does not receive it and the endpoint is chosen by the
user.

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
"location", "media playback", or another unrelated type.

The 3.0 LAN preview server runs **in-app only** while the Tools screen is open; it does not add a
foreground service or a new FGS type. Stop sharing closes the socket immediately.

### Other permissions

- `POST_NOTIFICATIONS`: keep-alive notification and Unload action.
- `RECEIVE_BOOT_COMPLETED`: optional pre-warm toggle; no background inference while the toggle is off.
- `WAKE_LOCK`: lets WorkManager finish local indexing.
- `INTERNET`: optional model downloads, skill installs, MCP, remote AI and the user-started LAN
  preview server.
- `CAMERA`: only to toggle the flashlight after a confirmed Device actions request; no camera
  preview or photo access.
- `com.termux.permission.RUN_COMMAND`: only when the coding terminal is enabled and the user grants
  it; lets the app ask Termux to run an approved command.
- No `MANAGE_EXTERNAL_STORAGE`, no contacts/location/microphone recording, no advertising ID.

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
