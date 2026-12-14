# LocalWarmEdge 3.6.2 - Play Store release notes

Copy the matching block into **Play Console > Testing/Production > Create new release > Release
notes** for each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "3.6.2"`, `versionCode = 19`.

---

## Play Store XML blocks (required order)

```xml
<en-US>
LocalWarmEdge 3.6.2
- Shizuku support now includes a copyable rish setup command for Termux and a Test rish button with clear diagnostics (uid=2000 check).
- Updated Shizuku steps: export rish and rish_shizuku.dex from Shizuku, replace PKG with com.termux, set permissions and authorize Termux.
- Includes 3.6.1: Apache-2.0 license, Android 15+ edge-to-edge fix, code-mode harness, quick-start chips and Termux setup guide.
</en-US>
<de-DE>
LocalWarmEdge 3.6.2
- Shizuku-Unterstützung mit kopierbarem rish-Einrichtungsbefehl für Termux und Test-rish-Schaltfläche mit klaren Diagnosen (uid=2000).
- Aktualisierte Shizuku-Schritte: rish und rish_shizuku.dex exportieren, PKG durch com.termux ersetzen, Rechte setzen und Termux autorisieren.
- Enthält 3.6.1: Apache-2.0-Lizenz, Edge-to-Edge-Fix für Android 15+, Code-Modus-Harness, Schnellstart-Chips und Termux-Anleitung.
</de-DE>
<es-ES>
LocalWarmEdge 3.6.2
- Shizuku ahora incluye un comando copiable de configuración de rish para Termux y un botón Probar rish con diagnósticos claros (comprobación uid=2000).
- Pasos actualizados: exportar rish y rish_shizuku.dex desde Shizuku, sustituir PKG por com.termux, ajustar permisos y autorizar Termux.
- Incluye 3.6.1: licencia Apache-2.0, corrección edge-to-edge para Android 15+, arnés del modo código, chips de inicio rápido y guía de Termux.
</es-ES>
<fr-FR>
LocalWarmEdge 3.6.2
- Shizuku inclut désormais une commande copiable de configuration de rish pour Termux et un bouton Tester rish avec des diagnostics clairs (vérification uid=2000).
- Étapes mises à jour : exporter rish et rish_shizuku.dex depuis Shizuku, remplacer PKG par com.termux, régler les permissions et autoriser Termux.
- Inclut 3.6.1 : licence Apache-2.0, correction edge-to-edge pour Android 15+, harnais du mode code, puces de démarrage rapide et guide Termux.
</fr-FR>
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 423 | 500 |
| `de-DE` | 428 | 500 |
| `es-ES` | 453 | 500 |
| `fr-FR` | 475 | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.
