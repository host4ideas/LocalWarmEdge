# LocalWarmEdge 2.0 - Play Store release notes

Copy one block into **Play Console → Testing/Production → Create new release → Release notes** for
each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "2.0.0"`, `versionCode = 3`.

---

## English (United States) - `en-US`

```text
LocalWarmEdge 2.0
• Warm-cache LiteRT-LM chat with configurable TTL and Unload RAM.
• One-tap model library with pinned Gemma, Qwen and DeepSeek builds.
• 4x1 Quick AI Bar and 4x2 Preloaded Chat Deck widgets.
• Preloaded chat profiles with prompt, CPU/GPU backend and document folder.
• Local document search with on-device SQLite FTS5 citations.
• Optional shared chat context and encrypted Hugging Face token.
• Private: on-device inference, no telemetry, no account, backup disabled.
```

---

## Spanish (Spain) - `es-ES`

```text
LocalWarmEdge 2.0
• Chat LiteRT-LM con caché en RAM, TTL ajustable y liberación de RAM.
• Biblioteca de modelos en un toque (Gemma, Qwen, DeepSeek).
• Widgets Quick AI Bar (4x1) y Preloaded Chat Deck (4x2).
• Chats precargados con prompt, motor CPU/GPU y carpeta de documentos.
• Búsqueda local con citas SQLite FTS5 en el dispositivo.
• Contexto compartido opcional y token cifrado de Hugging Face.
• Privacidad: inferencia local, sin telemetría, sin cuenta y sin copia de seguridad.
```

---

## French (France) - `fr-FR`

```text
LocalWarmEdge 2.0
• Chat LiteRT-LM avec cache en RAM, TTL configurable et libération de RAM.
• Bibliothèque de modèles en un geste (Gemma, Qwen, DeepSeek).
• Widgets Quick AI Bar (4x1) et Preloaded Chat Deck (4x2).
• Chats préchargés : prompt, moteur CPU/GPU, dossier de documents.
• Recherche locale avec citations SQLite FTS5 sur l'appareil.
• Contexte partagé facultatif et jeton Hugging Face chiffré.
• Confidentialité : inférence locale, sans télémétrie, sans compte ni sauvegarde.
```

---

## German (Germany) - `de-DE`

```text
LocalWarmEdge 2.0
• LiteRT-LM-Chat mit RAM-Cache, konfigurierbarer TTL und „RAM freigeben".
• Modellbibliothek per Tipp (Gemma, Qwen, DeepSeek).
• Widgets Quick AI Bar (4x1) und Preloaded Chat Deck (4x2).
• Vorgeladene Chats mit Prompt, CPU/GPU-Backend und Dokumentordner.
• Lokale Dokumentsuche mit SQLite-FTS5-Zitaten auf dem Gerät.
• Optionaler geteilter Chat-Kontext und verschlüsselter HF-Token.
• Datenschutz: Inferenz auf dem Gerät, kein Tracking, kein Konto, Backup deaktiviert.
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 486 | 500 |
| `es-ES` | 484 | 500 |
| `fr-FR` | 486 | 500 |
| `de-DE` | 486 | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.

## Notes

- These notes summarize the 2.0 feature set, including the one-tap model library, the local
  indexing fix and the foreground-service behavior.
- The app does not bundle models. Catalog entries download pinned `.litertlm` files from Hugging
  Face on demand; open models need no account.
- The app interface is currently English; the release notes are localized for the store listing.
