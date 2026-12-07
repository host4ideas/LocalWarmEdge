# LocalWarmEdge 3.1 - Play Store release notes

Copy one block into **Play Console → Testing/Production → Create new release → Release notes** for
each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "3.1.0"`, `versionCode = 5`.

---

## English (United States) - `en-US`

```text
LocalWarmEdge 3.1
• Automatic orchestration: opt-in settings let the model start subagents or use your secondary model without slash commands.
• Choose automatic subagents and automatic model handoff separately in Tools.
• Device actions still require confirmation; invalid device-action output is rejected cleanly.
• Manual /parallel and /handoff remain available.
• Smaller and faster secondary runs with per-task output caps.
```

---

## Spanish (Spain) - `es-ES`

```text
LocalWarmEdge 3.1
• Orquestación automática: opciones permiten que el modelo inicie subagentes o use tu modelo secundario sin comandos.
• Activa por separado subagentes automáticos y handoff automático en Herramientas.
• Las acciones del dispositivo siguen requiriendo confirmación; las respuestas inválidas se rechazan.
• /parallel y /handoff manuales siguen disponibles.
• Ejecuciones secundarias más rápidas con límites de salida.
```

---

## French (France) - `fr-FR`

```text
LocalWarmEdge 3.1
• Orchestration automatique : des options permettent au modèle de lancer des sous-agents ou votre modèle secondaire sans commandes.
• Activez séparément les sous-agents automatiques et le handoff automatique dans Outils.
• Les actions sur l'appareil demandent toujours confirmation ; les sorties invalides sont rejetées.
• /parallel et /handoff manuels restent disponibles.
• Exécutions secondaires plus rapides avec des limites de sortie.
```

---

## German (Germany) - `de-DE`

```text
LocalWarmEdge 3.1
• Automatische Orchestrierung: Optionen lassen das Modell Subagenten oder Ihr Zweitmodell ohne Befehle starten.
• Automatische Subagenten und automatischer Modell-Handoff sind getrennt in Werkzeuge aktivierbar.
• Geräteaktionen brauchen weiterhin Bestätigung; ungültige Ausgaben werden sauber abgelehnt.
• Manuelles /parallel und /handoff bleiben verfügbar.
• Schnellere Zweitläufe durch Ausgabegrenzen.
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | TBD | 500 |
| `es-ES` | TBD | 500 |
| `fr-FR` | TBD | 500 |
| `de-DE` | TBD | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.

## Notes

- 3.1 adds model-directed orchestration with separate opt-in settings for automatic subagents and
  automatic model handoff.
- The model chooses from the enabled local tools. It cannot perform a device action without the
  existing confirmation dialog.
- Automatic orchestration runs only on-device; remote AI mode remains a direct prompt path.
- The app does not bundle models. A secondary model such as MobileActions-270M can be downloaded
  from the catalog; gated models need the user's token and license acceptance.
