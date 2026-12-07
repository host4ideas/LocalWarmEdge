# LocalWarmEdge 3.0 - Play Store release notes

Copy one block into **Play Console → Testing/Production → Create new release → Release notes** for
each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "3.0.0"`, `versionCode = 4`.

---

## English (United States) - `en-US`

```text
LocalWarmEdge 3.0
• Tools tab: subagents, model handoffs, skills, MCP, remote AI and LAN preview.
• /parallel runs two local tasks; /handoff runs a second model like MobileActions-270M.
• Install skills from HTTPS registries and connect HTTP/SSE MCP servers.
• Share a site on your Wi-Fi; run prompts on OpenAI-compatible servers.
• New chat transcript widget with Reply and Open.
• Dark-theme text fixed. Network features are opt-in; tokens stay encrypted.
```

---

## Spanish (Spain) - `es-ES`

```text
LocalWarmEdge 3.0
• Pestaña Herramientas: subagentes, handoff, skills, MCP, IA remota y vista previa LAN.
• /parallel ejecuta dos tareas locales; /handoff usa otro modelo como MobileActions-270M.
• Instala skills desde registros HTTPS y conecta servidores MCP HTTP/SSE.
• Comparte una web en tu Wi-Fi y ejecuta prompts en servidores compatibles con OpenAI.
• Nuevo widget de transcripción con Reply y Open.
• Texto del tema oscuro corregido. La red es opcional; los tokens siguen cifrados.
```

---

## French (France) - `fr-FR`

```text
LocalWarmEdge 3.0
• Onglet Outils : sous-agents, handoff, skills, MCP, IA distante et aperçu LAN.
• /parallel : deux tâches locales ; /handoff : un second modèle (MobileActions-270M).
• Installez des skills HTTPS et connectez des serveurs MCP HTTP/SSE.
• Partagez un site sur votre Wi-Fi et exécutez des prompts sur des serveurs compatibles OpenAI.
• Nouveau widget de transcription avec Reply et Open.
• Texte du thème sombre corrigé. Le réseau est facultatif ; les jetons restent chiffrés.
```

---

## German (Germany) - `de-DE`

```text
LocalWarmEdge 3.0
• Werkzeuge-Tab: Subagenten, Modell-Handoff, Skills, MCP, Remote-KI und LAN-Vorschau.
• /parallel startet zwei lokale Aufgaben; /handoff nutzt ein zweites Modell wie MobileActions-270M.
• Skills aus HTTPS-Registern installieren und MCP-Server per HTTP/SSE verbinden.
• Website im WLAN teilen und Prompts auf OpenAI-kompatiblen Servern ausführen.
• Neues Chat-Transkript-Widget mit Reply und Open.
• Dunkelmodus-Text korrigiert. Netzwerk ist optional; Tokens bleiben verschlüsselt.
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 457 | 500 |
| `es-ES` | 489 | 500 |
| `fr-FR` | 491 | 500 |
| `de-DE` | 498 | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.

## Notes

- These notes summarize the 3.0 feature set and the dark-theme fix.
- The app does not bundle models. Catalog entries download pinned `.litertlm` files from Hugging
  Face on demand; gated models require the user's own token and license acceptance.
- Remote AI, MCP, skills and the LAN server are user-initiated. No developer-operated proxy or
  analytics is involved.
- The app interface is currently English; the release notes are localized for the store listing.
