# LocalWarmEdge 3.6.4 - Play Store release notes

Copy the matching block into **Play Console > Testing/Production > Create new release > Release
notes** for each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "3.6.4"`, `versionCode = 21`.

---

## Play Store XML blocks (required order)

```xml
<en-US>
LocalWarmEdge 3.6.4
- Shizuku rish export fixed: create Download/Shizuku first (the picker cannot select Download itself), then export rish and rish_shizuku.dex there; setup expects Download/Shizuku.
- /code creates scripts with heredocs and runs adb/ADB requests through authorized Shizuku without "adb shell".
- Clearer prompts and a first-turn nudge so the AI executes commands instead of only printing scripts.
- Includes 3.6.3 direct Shizuku integration with Grant/Test controls.
</en-US>
<de-DE>
LocalWarmEdge 3.6.4
- Shizuku-rish-Export korrigiert: zuerst Download/Shizuku anlegen (die Ordnerauswahl erlaubt Download nicht), dann rish und rish_shizuku.dex dorthin exportieren; Setup erwartet Download/Shizuku.
- /code erstellt Skripte per Heredoc und führt ADB-Befehle per autorisiertem Shizuku ohne „adb shell“ aus.
- Klarere Prompts und erster Hinweis: die KI führt Befehle aus statt nur Skripte zu drucken.
- Enthält 3.6.3: direkte Shizuku-Integration mit Gewähren- und Test-Schaltflächen.
</de-DE>
<es-ES>
LocalWarmEdge 3.6.4
- Exportación rish de Shizuku corregida: crea primero Download/Shizuku (el selector no permite Download directo), exporta allí rish y rish_shizuku.dex; la configuración espera Download/Shizuku.
- /code crea scripts con heredoc y ejecuta comandos adb/ADB con Shizuku autorizado sin "adb shell".
- Prompts más claros y aviso inicial para que la IA ejecute comandos en vez de solo imprimir scripts.
- Incluye 3.6.3: integración directa con Shizuku y botones Conceder y Probar.
</es-ES>
<fr-FR>
LocalWarmEdge 3.6.4
- Export rish de Shizuku corrigé : créez d'abord Download/Shizuku (le sélecteur ne peut choisir Download directement), puis exportez-y rish et rish_shizuku.dex ; la config attend ce dossier.
- /code crée des scripts avec heredoc et exécute les commandes adb/ADB via Shizuku autorisé sans « adb shell ».
- Invites plus claires et rappel initial pour que l'IA exécute les commandes au lieu d'imprimer.
- Inclut 3.6.3 : intégration directe de Shizuku et boutons Autoriser/Tester.
</fr-FR>
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 484 | 500 |
| `de-DE` | 497 | 500 |
| `es-ES` | 493 | 500 |
| `fr-FR` | 496 | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.
