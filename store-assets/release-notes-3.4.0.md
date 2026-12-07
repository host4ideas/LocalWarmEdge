# LocalWarmEdge 3.4 - Play Store release notes

Copy one block into **Play Console → Testing/Production → Create new release → Release notes** for
each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "3.4.0"`, `versionCode = 9`.

---

## English (United States) - `en-US`

```text
LocalWarmEdge 3.4
• New chat widget: pick a preloaded chat (Quick Assistant by default), see recent messages and open a direct chat overlay.
• Preloaded Chat Deck: tap any pinned chat to open it in the app, with Warm and Unload controls.
• Android 13+ download notifications now ask for permission and show progress.
• Includes /code, Ask/Auto Termux modes and Device actions.
```

---

## Spanish (Spain) - `es-ES`

```text
LocalWarmEdge 3.4
• Nuevo widget de chat: elige una conversación precargada (Quick Assistant por defecto), ve los mensajes recientes y abre el chat directo.
• Preloaded Chat Deck: toca cualquier chat fijado para abrirlo en la app, con botones Warm y Unload.
• Las notificaciones de descarga en Android 13+ piden permiso y muestran el progreso.
• Incluye /code, modos Ask/Auto en Termux y acciones del dispositivo.
```

---

## French (France) - `fr-FR`

```text
LocalWarmEdge 3.4
• Nouveau widget de chat : choisissez un chat préchargé (Quick Assistant par défaut), voyez les messages récents et ouvrez le chat direct.
• Preloaded Chat Deck : touchez un chat épinglé pour l'ouvrir dans l'app, avec les boutons Warm et Unload.
• Les notifications de téléchargement Android 13+ demandent l'autorisation et affichent la progression.
• Inclut /code, les modes Ask/Auto Termux et les actions de l'appareil.
```

---

## German (Germany) - `de-DE`

```text
LocalWarmEdge 3.4
• Neues Chat-Widget: vorbereiteten Chat wählen (standardmäßig Quick Assistant), letzte Nachrichten sehen und den direkten Chat öffnen.
• Preloaded Chat Deck: angetippten Chat in der App öffnen, mit Warm- und Unload-Schaltflächen.
• Download-Benachrichtigungen unter Android 13+ fragen nach der Berechtigung und zeigen den Fortschritt.
• Enthält /code, Ask/Auto-Termux-Modi und Geräteaktionen.
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 376 | 500 |
| `es-ES` | 413 | 500 |
| `fr-FR` | 439 | 500 |
| `de-DE` | 410 | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.

## Notes

- 3.4 redesigns the chat widgets. Android widgets cannot contain editable text fields, so the chat
  widget's **Chat** action opens the existing translucent, keyboard-focused overlay instead of the
  full app.
- The deck widget now opens the full app with the chosen preloaded chat selected and adds Warm and
  Unload controls.
- 3.4 includes the 3.3.1 download notification permission fix.
