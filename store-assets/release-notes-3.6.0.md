# LocalWarmEdge 3.6.0 - Play Store release notes

Copy the matching block into **Play Console > Testing/Production > Create new release > Release
notes** for each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "3.6.0"`, `versionCode = 17`.

---

## Play Store XML blocks (required order)

```xml
<en-US>
LocalWarmEdge 3.6.0
- Code-mode harness: /code models know Termux (project folder, packages, detached web servers, Android limits) and suggest optional Shizuku (shizuku.rikka.app) for ADB-level commands like installing APKs.
- Quick-start chips: three small bash scripts, a static site, a Python todo list and a tiny web server.
- Clearer Termux setup: Allow restricted settings, permission steps, a copyable allow-external-apps fix note and friendlier Error Code 2 hints.
</en-US>
<de-DE>
LocalWarmEdge 3.6.0
- Code-Modus-Harness: /code-Modelle kennen Termux (Projektordner, Pakete, Hintergrund-Webserver, Android-Grenzen) und empfehlen Shizuku (shizuku.rikka.app) für ADB-Befehle wie APK-Installationen.
- Schnellstart-Chips: drei kleine Bash-Skripte, eine statische Website, eine Python-To-do-Liste und ein Mini-Webserver.
- Klareres Termux-Setup: eingeschränkte Einstellungen, Berechtigungsschritte, kopierbarer allow-external-apps-Hinweis und bessere Fehlercode-2-Hinweise.
</de-DE>
<es-ES>
LocalWarmEdge 3.6.0
- Arnés del modo código: los modelos de /code conocen Termux (carpeta, paquetes, servidores web, límites de Android) y sugieren Shizuku opcional (shizuku.rikka.app) para comandos ADB como instalar APK.
- Chips de inicio rápido: tres scripts bash, una web estática, una lista de tareas en Python y un mini servidor web.
- Termux más fácil: permitir ajustes restringidos, pasos de permiso, nota copiable para allow-external-apps y avisos útiles del error 2.
</es-ES>
<fr-FR>
LocalWarmEdge 3.6.0
- Harnais du mode code : les modèles /code connaissent Termux (dossier, paquets, serveurs web, limites Android) et suggèrent Shizuku en option (shizuku.rikka.app) pour les commandes ADB comme installer un APK.
- Puces de démarrage rapide : trois scripts bash, un site statique, une liste de tâches Python et un mini serveur web.
- Termux simplifié : autoriser les paramètres restreints, étapes de permission, note copiable allow-external-apps et aide pour l'erreur 2.
</fr-FR>
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 472 | 500 |
| `de-DE` | 488 | 500 |
| `es-ES` | 475 | 500 |
| `fr-FR` | 487 | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.
