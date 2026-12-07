# LocalWarmEdge 3.2 - Play Store release notes

Copy one block into **Play Console → Testing/Production → Create new release → Release notes** for
each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "3.2.0"`, `versionCode = 6`.

---

## English (United States) - `en-US`

```text
LocalWarmEdge 3.2
• New Device actions skill: control the phone with one confirmation-gated request.
• Open apps, URLs or settings, share text, use the flashlight, draft contacts, emails and calendar events, or show a map location.
• Works with a general on-device model; MobileActions-270M is optional.
• Camera permission is requested only for the flashlight.
• Every action is validated and requires confirmation.
```

---

## Spanish (Spain) - `es-ES`

```text
LocalWarmEdge 3.2
• Nueva skill de acciones del dispositivo: controla el teléfono con una petición y confirmación.
• Abre apps, URL o ajustes, comparte texto, usa la linterna, redacta contactos, correos y eventos, o muestra un lugar en el mapa.
• Funciona con un modelo local general; MobileActions-270M es opcional.
• El permiso de cámara solo se pide para la linterna.
• Cada acción se valida y requiere confirmación.
```

---

## French (France) - `fr-FR`

```text
LocalWarmEdge 3.2
• Nouvelle skill d'actions : contrôlez le téléphone avec une demande et une confirmation.
• Ouvrez apps, URL ou réglages, partagez du texte, utilisez la lampe, rédigez contacts, e-mails et événements, ou affichez un lieu sur la carte.
• Fonctionne avec un modèle local général ; MobileActions-270M est facultatif.
• L'autorisation caméra sert uniquement à la lampe.
• Chaque action est validée et demande confirmation.
```

---

## German (Germany) - `de-DE`

```text
LocalWarmEdge 3.2
• Neue Geräteaktionen-Skill: das Smartphone mit einer bestätigten Anfrage steuern.
• Apps, URLs oder Einstellungen öffnen, Text teilen, Taschenlampe nutzen, Kontakte, E-Mails und Termine entwerfen oder einen Ort auf der Karte zeigen.
• Funktioniert mit einem allgemeinen lokalen Modell; MobileActions-270M ist optional.
• Die Kamera-Berechtigung wird nur für die Taschenlampe angefragt.
• Jede Aktion wird geprüft und muss bestätigt werden.
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 416 | 500 |
| `es-ES` | 419 | 500 |
| `fr-FR` | 436 | 500 |
| `de-DE` | 458 | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.

## Notes

- 3.2 adds the bundled Device actions skill. It is prompt-driven and works with a general local
  model, so the gated MobileActions-270M weights are no longer required for basic device actions.
- Every action is allow-listed, validated and confirmation-gated. The app never exposes raw shell,
  root, accessibility or silent system APIs to the model.
- Contact, email and calendar actions open the matching Android app with a draft.
