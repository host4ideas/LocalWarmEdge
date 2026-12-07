# Model creation: adapting existing models to `.litertlm`

Status: analysis and proposed design (2026-12-07)

## 1. Executive summary

`.litertlm` is not a normal model file that can be produced by renaming a checkpoint. It is a
container for the **LiteRT-LM runtime**, normally built after a PyTorch/Hugging Face model has been
exported to LiteRT, quantized, and packaged with its tokenizer and metadata.

The realistic split is:

- **Android app:** consume `.litertlm` files. Download, import, validate, inspect, select, run and
  share them. Do not attempt PyTorch conversion on the phone.
- **Desktop tool:** create `.litertlm` files. A small cross-platform app that orchestrates the
  official Python toolchain, validates the bundle and tests it before export.

Trying to run the full conversion on Android is not recommended. The official converter is a
Linux-oriented Python/PyTorch/JAX/LiteRT stack, needs several GB of dependencies and often 16-64 GB
of RAM for realistic models. Termux/proot can run parts of it for tiny models, but it is not a
shippable user flow.

## 2. What a `.litertlm` file contains

A `.litertlm` is a container, not a single graph. The header starts with `LITERTLM`, a format
version, and a FlatBuffer describing the sections. Current sections include:

| Section | Purpose |
| --- | --- |
| `TFLiteModel` | Prefill/decode graph, embedder, vision/audio encoder or auxiliary graph |
| `TFLiteWeights` | Optional external weights |
| `SP_Tokenizer` | SentencePiece tokenizer |
| `HF_Tokenizer_Zlib` | Compressed Hugging Face tokenizer JSON |
| `LlmMetadata` | Chat template, start/stop tokens, sequence limits, model type |
| `ExecutorMetadata` | State/executor metadata, required by hybrid architectures |
| `EmbeddingMetadata`, `Text2SpeechMetadata`, `Speech2TextMetadata`, `Text2ImageMetadata` | Other model families |

The LiteRT-LM builder can also unpack and repack containers without touching the model graph:

```bash
litert-lm-builder unpack --input model.litertlm --output ./unpacked
litert-lm-peek --litertlm_file model.litertlm
```

This means "edit an existing `.litertlm`" (tokenizer, template, metadata, sections) is a much
lighter operation than "create one from a PyTorch checkpoint".

## 3. The real conversion pipeline

For a text LLM or VLM, the official path is roughly:

1. **Classify the source model.** Open `config.json` and check `model_type`, layer types, MoE/MLA
   fields and size. Supported dense families currently include Gemma 3/3n/4, Llama, Mistral, Qwen
   2/2.5/3 and SmolLM3. Hybrids need state-aware export and executor metadata. MoE/MLA architectures
   are currently high-risk or unsupported.
2. **Prepare the checkpoint.** Load a Hugging Face repo or a local safetensors directory. For a
   LoRA/fine-tune, merge the adapter into the base weights first. GGUF and ONNX are not direct
   inputs; convert them to a PyTorch/Hugging Face checkpoint first.
3. **Create a pinned Python environment.** Python 3.11 is recommended. The converter stack includes
   `litert-torch`, `litert-lm-builder`, `litert-lm`, `transformers`, `torch` and
   `ai-edge-quantizer`; versions must be pinned together.
4. **Export and quantize.** `litert-torch export_hf` loads the checkpoint, traces it with
   `torch.export`, lowers it to LiteRT, adds prefill/decode/KV-cache signatures, applies the chosen
   quantization recipe (int8 by default, int4 options for smaller files) and packs the tokenizer and
   chat template.
5. **Inspect the bundle.** Check the template, tokenizer, start/stop tokens, section list and
   executor metadata with `litert-lm-peek`. A bundle can load and still fail on the first message if
   the template or tokenizer is wrong.
6. **Test.** Run `litert-lm run` on the desktop, then load the same file in LocalWarmEdge on the
   phone. Compare answers with the source model, not just a one-line smoke test.
7. **Record provenance.** Save source repo/revision, license, conversion command, tool versions,
   quantization recipe, SHA-256, output size and a RAM estimate.

Official references:

- [Convert PyTorch GenAI models](https://ai.google.dev/edge/litert/conversion/pytorch/genai)
- [LiteRT-LM File Builder](https://developers.google.com/edge/litert-lm/file_builder)
- [LiteRT-LM schema](https://github.com/google-ai-edge/LiteRT-LM/blob/main/schema/core/litertlm_header_schema.fbs)
- [litert-torch](https://github.com/google-ai-edge/litert-torch)
- [hf-to-litertlm (community one-command converter)](https://github.com/john-rocky/hf-to-litertlm)

## 4. Can this run on Android?

**Full conversion: no, not as a normal app feature.**

| Constraint | Android reality |
| --- | --- |
| Official OS support | `litert-torch` is Linux-primary; macOS is experimental. Android is not a supported conversion host. |
| Python stack | Needs Python 3.11, PyTorch, JAX, LiteRT converter, TensorFlow-adjacent packages and the quantizer. Android/Termux does not provide supported wheels for this stack. |
| RAM | Minimum around 8 GB for small models; real 1-2B conversions have peaked at 22-64 GB depending on model and toolchain. Phones have 8-16 GB total, shared with Android, with no desktop-style swap. |
| Disk | Dependencies alone are roughly 2-3 GB, before weights, temporary TFLite artifacts and the output bundle. |
| CPU/thermal | Conversion is CPU-heavy for minutes to hours. A phone would throttle, drain battery and hold a foreground service for a long time. |
| NPU | NPU AOT compilation requires vendor SDKs/toolchains that are desktop-class. |
| Play distribution | Shipping a 2-3 GB Python/PyTorch toolchain inside the app is incompatible with a small Android app and Play size/asset expectations. |

**What Android can do safely:**

- Import a `.litertlm` from SAF.
- Verify the magic/version/header and basic section presence.
- Show size, hash, source/license and a manifest produced by the desktop tool.
- Run a load/generation smoke test with the existing LiteRT-LM engine.
- Download already-converted bundles from Hugging Face or a private registry.
- Repack/edit a container only for advanced users, and only if a lightweight pure-Python builder is
  available for the device architecture. This is not the same as converting a checkpoint.

**Verdict:** keep conversion on a computer. Android should be the runtime and the import target.

## 5. Desktop app proposal

### 5.1 Product shape

A small desktop wizard called, for example, **LocalWarmEdge Model Forge**:

1. **Source**
   - Hugging Face repo ID + revision, or a local safetensors folder.
   - Optional HF token stored in the OS keychain.
   - Detect license/gated status and model size before downloading.
2. **Preflight**
   - Read `config.json`; classify architecture and supported/unsupported status.
   - Estimate disk and RAM; warn if the machine is below the target.
   - Check chat template and tokenizer availability.
3. **Options**
   - Quantization: int8 default, int4/other recipes in advanced mode.
   - Cache length and prefill ladder.
   - Output name/directory.
   - Text-only vs VLM/audio target (only text chat is used by LocalWarmEdge today).
4. **Convert**
   - Create/reuse a pinned environment with `uv`.
   - Stream logs and progress; allow cancel.
   - Show elapsed time, peak RAM and output size if available.
5. **Inspect**
   - Run `litert-lm-peek`; display sections, template, stop tokens, executor metadata and warnings.
   - Run 3-5 test prompts with `litert-lm run`.
6. **Export**
   - Write `model.litertlm`, `localwarmedge-model.json`, `convert.log` and `README.txt`.
   - Manifest includes source, revision, license, tool versions, hash, size, quantization and RAM
     estimate.
   - Optional **Send to phone**: `adb push`, a one-time LAN download link/QR, or open the folder.
7. **History**
   - Past conversions, hashes, logs and output locations.

### 5.2 Recommended stack

There are two sensible choices:

**A. Tauri 2 shell + Python conversion core (recommended for a distributable app)**

- Tauri gives small native installers for Windows/macOS/Linux and a modern UI.
- The Python core is a separate CLI/daemon that uses `uv` and the pinned toolchain.
- The UI calls the core and renders JSON progress events; the same core works headless in CI.
- Windows: run the core in **WSL2 Ubuntu** (or a Linux container). macOS/Linux: native `uv`
  environment, with a Docker fallback.
- Pros: small shell, good UX, clear separation, testable core.
- Cons: Rust + web UI + Python is three ecosystems.

**B. Python-only app (Flet or PySide6) for the fastest MVP**

- The UI and the conversion code are one Python process; no IPC.
- Flet gives a Flutter-based cross-platform UI; PySide6 is more native but heavier.
- Pros: fastest to build and debug; direct access to the official Python APIs.
- Cons: packaging PyTorch/LiteRT dependencies into an installer is large; Windows still needs
  WSL2/Docker because the converter is Linux-primary.

**C. Compose Multiplatform Desktop**

- Reuses Kotlin and the LocalWarmEdge visual language, but still needs a Python sidecar and a JVM
  runtime. It is a good choice only if sharing UI code with Android matters more than installer size.

Recommendation: **build the Python core first as a CLI**, then wrap it in **Tauri 2** for the
desktop UI. Keep the UI replaceable. If the priority is a quick internal tool, ship the same core
with **Flet** and add the Tauri shell later.

### 5.3 Why not bundle the whole toolchain?

A bundled PyTorch/LiteRT environment is roughly 1.5-3 GB and is platform-specific. The first-run
bootstrap is better:

- Install `uv` (or use a bundled `uv` binary).
- Create a per-user environment under the app data directory.
- Install a pinned lockfile with hashes.
- Cache model downloads and conversion workspaces.
- Offer an optional offline bundle for air-gapped machines.

### 5.4 Platform matrix

| Platform | Conversion backend | Notes |
| --- | --- | --- |
| Linux x86-64 | Native `uv` environment | Primary supported path |
| Linux arm64 | Native `uv` environment | Test per model; memory limits |
| macOS arm64 | Native `uv` environment | Experimental upstream; community converter has working recipes |
| Windows 10/11 | WSL2 Ubuntu or Docker | `litert-torch` is Linux-first; the app should detect/install WSL guidance |
| Android | None | Consumer only |

## 6. LocalWarmEdge integration

### 6.1 Import

The app already imports `.litertlm` via SAF. Add:

- Magic/version check (`LITERTLM`) before copying, or during the first bytes of the copy.
- Optional SHA-256 verification against the desktop manifest.
- Manifest display: source, license, quantization, size, RAM estimate, tool versions.
- Reject files that are only renamed checkpoints or have no model section.

### 6.2 Model manifest

Proposed sidecar file next to the model:

```json
{
  "format": "localwarmedge-model/1",
  "name": "My fine-tuned model",
  "source": {
    "repo": "org/model",
    "revision": "commit",
    "license": "Apache-2.0"
  },
  "file": {
    "name": "model.litertlm",
    "sha256": "...",
    "sizeBytes": 123456789
  },
  "runtime": {
    "minRamGb": 6,
    "quantization": "dynamic_wi8_afp32",
    "maxCacheLength": 4096
  },
  "toolchain": {
    "litertTorch": "...",
    "litertLmBuilder": "...",
    "transformers": "...",
    "torch": "..."
  }
}
```

The Android app can keep importing a bare `.litertlm` for compatibility, but the manifest improves
selection, warnings and support.

### 6.3 Transfer

Options, in order of simplicity:

1. **USB/SAF:** export to a folder, copy to the phone, import.
2. **ADB:** the desktop app runs `adb push` into `Download/LocalWarmEdge` if adb is available.
3. **LAN/QR:** a one-time local HTTP download with a random token and QR code; no cloud upload.
4. **Cloud drive:** user-managed; not built into the app.

### 6.4 Never do on the phone

- Do not download and execute arbitrary Python conversion scripts from a model repo.
- Do not run `pip install` inside the Android app.
- Do not accept a file based only on its extension.
- Do not upload model weights to a conversion service without explicit user consent and a clear
  privacy statement.

## 7. Security and licensing

- Store HF tokens in the OS keychain, never in logs, command lines or the manifest.
- Preserve the source model license and model-card URL; warn on gated models.
- Record the exact revision and hash; a model repo can change underneath a tag.
- Do not redistribute converted weights unless the license allows it.
- Treat downloaded model code/config as untrusted; the converter should run in a pinned environment,
  not with arbitrary repo scripts.
- Validate the output container and run it before offering "send to phone".

## 8. Effort estimate

| Phase | Scope | Rough effort |
| --- | --- | --- |
| 0 | Python CLI: HF/local source, preflight, `export_hf`, peek, smoke test, manifest | 2-4 days |
| 1 | Desktop wizard: source, options, progress, logs, output | 3-6 days |
| 2 | Platform setup: `uv` bootstrap, WSL2/Docker detection, installers | 3-5 days |
| 3 | LocalWarmEdge import: header validation, manifest, metadata UI | 2-3 days |
| 4 | Packaging/CI: Windows/macOS/Linux builds, signing, test matrix | 3-5 days |
| 5 | Quality gates: prompt set, source-vs-converted comparison, device smoke test | 2-4 days |

A usable internal MVP is realistic in about **1-2 weeks**; a polished cross-platform release with
Windows/WSL support, signing and device testing is closer to **3-4 weeks**.

## 9. Recommendation

1. **Do not add on-device PyTorch conversion to LocalWarmEdge.**
2. Build a **desktop Model Forge** with a Python core and a small Tauri UI.
3. Start with the official `litert-torch export_hf` + `litert-lm-builder` + `litert-lm-peek` pipeline
   and a pinned `uv` environment.
4. Support **HF repos and local safetensors** first; add merged LoRA and VLM/audio later.
5. Make the Android side an excellent **import/validate/run** target, with a manifest and optional
   LAN/ADB transfer.
6. Treat unsupported architectures as a first-class preflight result instead of a failed conversion.

## 10. Open decisions

- Desktop UI: Tauri 2 vs. Flet vs. Compose Multiplatform Desktop.
- Windows backend: WSL2 vs. Docker Desktop.
- Whether to ship a prebuilt offline toolchain or bootstrap `uv` on first run.
- Whether to support container-only repacking on Android for advanced users.
- Whether to add a one-time LAN/QR transfer flow to LocalWarmEdge.
