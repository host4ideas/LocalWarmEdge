# Google Play phone screenshots

Six ready-to-upload phone screenshots, captured from the signed release build on an Android emulator
with a **Gemma 3 1B IT** `.litertlm` model imported through the app.

| File | Suggested order | Screen |
| --- | ---: | --- |
| `01-chat-warm.png` | 1 | Quick Assistant with the model **Warm in RAM** and the “Cold start, cancelled.” hero |
| `02-chat-answer.png` | 2 | A real on-device answer with the **Warm** status |
| `03-preloaded-chats.png` | 3 | Preloaded chat profiles pinned to the widget deck |
| `04-models.png` | 4 | One-tap model library with Qwen installed and DeepSeek ready to download |
| `05-warm-behavior.png` | 5 | Keep-alive window, TTL choices and notification permission |
| `06-privacy.png` | 6 | Privacy details and the optional encrypted Hugging Face token |

## Technical details

- **1080 × 1920** pixels, 9:16
- 24-bit PNG, no alpha
- No personal data, documents, tokens, account names or device identifiers
- Play Console accepts 2–8 phone screenshots; upload these six in the order above

## Regenerate

If the UI changes, recapture on an arm64 device or emulator with a compatible `.litertlm` model:

1. Download a catalog model or import a `.litertlm` file in **Models**.
2. Open **Chat → Quick Assistant**, warm the chat and ask a short question.
3. Capture each screen with `adb shell screencap -p /sdcard/shot.png` and `adb pull`.
4. Keep the 1080 × 1920 canvas and remove the alpha channel before uploading.

Do not replace these with AI-generated mockups: Play screenshots must show the real app.
