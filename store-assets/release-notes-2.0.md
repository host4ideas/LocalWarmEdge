# LocalWarmEdge 2.0 — Play Store release notes

Copy one block into **Play Console → Testing/Production → Create new release → Release notes** for
each language. Play allows up to **500 characters** per language.

Use `versionName = "2.0.0"` and a `versionCode` higher than every build already uploaded to Play.

---

## English (United States) — `en-US`

```text
LocalWarmEdge 2.0
• Warm-cache LiteRT-LM chat with configurable TTL and Unload RAM.
• 4×1 Quick AI Bar and 4×2 Preloaded Chat Deck widgets.
• Preloaded chat profiles with per-chat prompt, CPU/GPU backend and document folder.
• Local document search with on-device SQLite FTS5 citations.
• Optional encrypted Hugging Face token for gated model downloads.
• Private by design: on-device inference, no telemetry, no account, backup disabled.
```

---

## Spanish (Spain) — `es-ES`

```text
LocalWarmEdge 2.0
• Chat LiteRT-LM con caché en RAM, TTL ajustable y liberación de RAM.
• Widgets Quick AI Bar (4×1) y Preloaded Chat Deck (4×2).
• Conversaciones precargadas con prompt, motor CPU/GPU y carpeta de documentos.
• Búsqueda local en documentos con citas SQLite FTS5 en el dispositivo.
• Token de Hugging Face opcional y cifrado para modelos restringidos.
• Privacidad por diseño: inferencia en el dispositivo, sin telemetría, sin cuenta y sin copia de seguridad.
```

---

## French (France) — `fr-FR`

```text
LocalWarmEdge 2.0
• Chat LiteRT-LM avec cache en RAM, TTL configurable et libération de RAM.
• Widgets Quick AI Bar (4×1) et Preloaded Chat Deck (4×2).
• Chats préchargés avec prompt, moteur CPU/GPU et dossier de documents.
• Recherche locale avec citations SQLite FTS5 sur l'appareil.
• Jeton Hugging Face facultatif et chiffré pour les modèles restreints.
• Confidentialité par conception : inférence sur l'appareil, sans télémétrie, sans compte et sans sauvegarde.
```

---

## German (Germany) — `de-DE`

```text
LocalWarmEdge 2.0
• LiteRT-LM-Chat mit RAM-Cache, konfigurierbarer TTL und „RAM freigeben“.
• Widgets Quick AI Bar (4×1) und Preloaded Chat Deck (4×2).
• Vorgeladene Chats mit eigenem Prompt, CPU/GPU-Backend und Dokumentordner.
• Lokale Dokumentsuche mit SQLite-FTS5-Zitaten auf dem Gerät.
• Optionaler verschlüsselter Hugging-Face-Token für geschützte Modelle.
• Datenschutz by Design: Inferenz auf dem Gerät, kein Tracking, kein Konto, Backup deaktiviert.
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 438 | 500 |
| `es-ES` | 475 | 500 |
| `fr-FR` | 467 | 500 |
| `de-DE` | 457 | 500 |

Counts are characters, including spaces and punctuation. All four blocks are also under 500 UTF-8
bytes. Recheck in Play Console after any edit.

## Notes

- These notes summarize the 2.0 feature set; adjust the bullets if 2.0 adds specific fixes.
- The app does not bundle models. Keep the “bring your own `.litertlm`” requirement in the store
  listing, not necessarily in the short release notes.
- The app interface is currently English; the release notes are localized for the store listing.
