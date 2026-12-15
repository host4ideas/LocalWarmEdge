# LocalWarmEdge 3.6.3 - Play Store release notes

Copy the matching block into **Play Console > Testing/Production > Create new release > Release
notes** for each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "3.6.3"`, `versionCode = 20`.

---

## Play Store XML blocks (required order)

```xml
<en-US>
LocalWarmEdge 3.6.3
- Direct Shizuku integration: authorize LocalWarmEdge in Shizuku, then /code can run ADB-level commands without Termux rish.
- New Shizuku status, Grant Shizuku access and Test Shizuku buttons, plus fixed rish setup (read-only rish_shizuku.dex, PKG, MANAGER_APPLICATION_ID, battery optimization).
- Includes 3.6.2/3.6.1: code-mode harness, quick-start chips, Termux setup guide, Apache-2.0 license and Android 15+ edge-to-edge fix.
</en-US>
<de-DE>
LocalWarmEdge 3.6.3
- Direkte Shizuku-Integration: LocalWarmEdge in Shizuku autorisieren, dann kann /code ADB-Befehle ohne Termux-rish ausführen.
- Neuer Shizuku-Status, „Shizuku-Zugriff gewähren“ und „Shizuku testen“ sowie korrigierte rish-Einrichtung (schreibgeschützte rish_shizuku.dex, PKG, MANAGER_APPLICATION_ID, Akkuoptimierung).
- Enthält 3.6.2/3.6.1: Code-Modus-Harness, Schnellstart-Chips, Termux-Anleitung, Apache-2.0-Lizenz und Edge-to-Edge-Fix für Android 15+.
</de-DE>
<es-ES>
LocalWarmEdge 3.6.3
- Integración directa con Shizuku: autoriza LocalWarmEdge en Shizuku y /code podrá ejecutar comandos ADB sin rish de Termux.
- Estado de Shizuku, botones Conceder acceso a Shizuku y Probar Shizuku, y config de rish corregida (rish_shizuku.dex de solo lectura, PKG, MANAGER_APPLICATION_ID, optimización de batería).
- Incluye 3.6.2/3.6.1: arnés del modo código, chips de inicio rápido, guía de Termux, licencia Apache-2.0 y corrección edge-to-edge para Android 15+.
</es-ES>
<fr-FR>
LocalWarmEdge 3.6.3
- Intégration directe de Shizuku : autorisez LocalWarmEdge dans Shizuku, puis /code peut exécuter des commandes ADB sans rish Termux.
- État Shizuku, boutons Autoriser l'accès à Shizuku et Tester Shizuku, et config rish corrigée (rish_shizuku.dex en lecture seule, PKG, MANAGER_APPLICATION_ID, optimisation de batterie).
- Inclut 3.6.2/3.6.1 : harnais du mode code, puces de démarrage rapide, guide Termux, licence Apache-2.0 et correction edge-to-edge pour Android 15+.
</fr-FR>
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 451 | 500 |
| `de-DE` | 473 | 500 |
| `es-ES` | 484 | 500 |
| `fr-FR` | 490 | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.
