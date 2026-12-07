# LocalWarmEdge 3.3.1 - Play Store release notes

Copy one block into **Play Console → Testing/Production → Create new release → Release notes** for
each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "3.3.1"`, `versionCode = 8`.

---

## English (United States) - `en-US`

```text
LocalWarmEdge 3.3.1
• Fixed model download notifications on Android 13+: LocalWarmEdge now asks for notification permission when you start a download.
• Download progress and “Model ready” appear in the notification shade after permission is granted.
• Includes 3.3: /code coding agent, Ask/Auto terminal modes, Termux project support and blocked dangerous commands.
```

---

## Spanish (Spain) - `es-ES`

```text
LocalWarmEdge 3.3.1
• Corregidas las notificaciones de descarga en Android 13+: LocalWarmEdge ahora pide permiso de notificaciones al iniciar una descarga.
• El progreso y «Modelo listo» aparecen en la barra de notificaciones tras conceder el permiso.
• Incluye 3.3: agente /code, modos de terminal Ask/Auto, proyectos Termux y bloqueo de comandos peligrosos.
```

---

## French (France) - `fr-FR`

```text
LocalWarmEdge 3.3.1
• Notifications de téléchargement corrigées sur Android 13+ : LocalWarmEdge demande désormais l'autorisation de notifications au lancement d'un téléchargement.
• La progression et « Modèle prêt » apparaissent dans les notifications après autorisation.
• Inclut 3.3 : agent /code, modes Ask/Auto, projets Termux et blocage des commandes dangereuses.
```

---

## German (Germany) - `de-DE`

```text
LocalWarmEdge 3.3.1
• Download-Benachrichtigungen unter Android 13+ korrigiert: LocalWarmEdge fragt beim Start eines Downloads jetzt nach der Benachrichtigungsberechtigung.
• Fortschritt und „Modell bereit“ erscheinen nach der Freigabe in den Benachrichtigungen.
• Enthält 3.3: /code-Agent, Ask/Auto-Modi, Termux-Projekte und blockierte gefährliche Befehle.
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 366 | 500 |
| `es-ES` | 359 | 500 |
| `fr-FR` | 368 | 500 |
| `de-DE` | 357 | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.

## Notes

- 3.3.1 is a notification hotfix on top of 3.3.0. It requests Android 13+ notification permission
  when a model download starts, so the foreground download and "Model ready" notifications appear.
- If the user denies permission, the download still runs and the app explains that notifications
  are disabled.
