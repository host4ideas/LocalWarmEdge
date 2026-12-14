# LocalWarmEdge — Google Play store listing

Copy each block into **Play Console → Store presence → Main store listing**. Play limits:
title **30** characters, short description **80**, full description **4,000**.

Locales: `en-US`, `es-ES`, `fr-FR`, `de-DE`.

> Keep the “models are not bundled” requirement in every translation. It is important for reviewers
> and for users who expect a ready-to-run chatbot.

---

## English (United States) — `en-US`

### Title

```text
LocalWarmEdge: Warm Local AI
```

### Short description

```text
Warm on-device AI, subagents, skills, MCP, widgets and private search.
```

### Full description

```text
LocalWarmEdge keeps a local AI model warm in RAM, so your next question opens without the usual cold start. Download a recommended model in one tap or import your own .litertlm file, then chat privately on your phone — even offline.

NEW IN 3.5
• Two widgets — the 4×1 Quick AI Bar (Search Docs, Ask, Warm/Unload) and the 4×2 Preloaded Chat Deck with one stable Warm/Unload toggle. The old 4×4 transcript widget was retired.
• Warm controls — choose warm on entry, unload on chat close, and warm when you start typing.
• Collapsible reasoning — hidden by default in chat and the widget overlay, with a full-size Show/Hide control.
• /code still runs the Termux coding agent with Ask/Auto modes.
• Tools tab — one place for subagents, local model handoffs, skills, MCP servers, remote AI and a LAN preview server.
• Parallel subagents — /parallel runs two independent local model tasks and returns both answers; low-RAM devices run them sequentially.
• Model handoffs — /handoff executes a second installed model, including MobileActions-270M for confirmed device actions (open app, URL, settings or share text).
• Automatic orchestration — opt-in switches let the model start subagents or run the secondary model without /parallel or /handoff; device actions still need confirmation.
• Skills and MCP — install Markdown skills from any HTTPS registry, or connect HTTP/SSE MCP servers and call their tools with /mcp.
• Remote AI proxy — optionally send prompts to your own OpenAI-compatible endpoint. The app only acts as a client to the server you configure.
• LAN preview — serve a generated site from your phone to other devices on the same Wi-Fi, read-only and only while you keep it running.
• Chat history — the former 4×4 home-screen transcript widget is gone; chats stay in the app and the translucent overlay.

WHY IT FEELS DIFFERENT
• Warm in RAM — keep a conversation ready for 5 minutes, 15 minutes, an hour, while charging, or until you unload the model.
• Instant entry — the 4×1 Quick AI Bar and 4×2 Preloaded Chat Deck widgets open a streaming chat in a translucent bottom sheet.
• Preloaded chat profiles — save a system prompt, model, CPU/GPU backend, thinking budget, vision setting and optional document folder.
• One-tap model library — install pinned LiteRT-LM builds from the same sources as Google AI Edge Gallery; open models need no account.
• Shared chat memory — optionally start a new chat with a compact, on-device transcript of your other conversations.
• Local document search — grant a folder with Android's folder picker; text is chunked into an on-device SQLite FTS5 index and cited in answers.
• Vision and voice — attach an image to a compatible multimodal model, or dictate with your installed Android speech recognizer.

PRIVATE BY CONSTRUCTION
• Inference, chat history, document text and the search index stay on your device unless you explicitly enable remote AI, MCP, skills or LAN preview.
• Remote AI, MCP, skills and LAN sharing are off by default and user-started. Prompts go only to endpoints you configure; there is no developer-operated proxy, analytics or ads.
• Tokens for Hugging Face, remote AI and MCP are encrypted with the Android Keystore.
• Android backup is disabled for app data.

WHAT YOU NEED
• A 64-bit Android 8.0 or newer phone (arm64-v8a).
• A compatible .litertlm model: download one from the in-app library (about 0.6–4.9 GB) or import your own. Models are not bundled or redistributed.
• Enough RAM for your model. Start small on 6–8 GB phones; two subagents need a 6 GB+ device.
• Optional network features require your own endpoints and, for gated models, your own Hugging Face token and license acceptance.
• The app interface is currently in English.

LocalWarmEdge is Apache-2.0 open source. AI output can be wrong: verify important answers and use the in-app feedback link to report harmful or broken output. It is not a substitute for professional medical, legal or financial advice.
```

---

## Spanish (Spain) — `es-ES`

### Title

```text
LocalWarmEdge: IA local
```

### Short description

```text
IA local en RAM, subagentes, skills, MCP, widgets y búsqueda privada.
```

### Full description

```text
LocalWarmEdge mantiene un modelo de IA local cargado en RAM para que tu próxima pregunta se abra sin el arranque en frío habitual. Descarga un modelo recomendado con un toque o importa tu propio archivo .litertlm y conversa en privado en tu teléfono, incluso sin conexión.

NOVEDADES DE LA 3.4
• Widgets de chat: elige una conversación precargada en el widget o abre una desde el deck, que incluye Warm y Unload. /code sigue disponible con modos Ask/Auto.
• Subagentes en paralelo: /parallel ejecuta dos tareas locales independientes y devuelve ambas respuestas; en equipos con poca RAM se ejecutan en secuencia.
• Handoff: /handoff ejecuta un segundo modelo instalado, incluido MobileActions-270M para acciones confirmadas (abrir app, URL, ajustes o compartir texto).
• Orquestación automática: interruptores opcionales permiten que el modelo inicie subagentes o use el modelo secundario sin /parallel ni /handoff; las acciones del dispositivo siguen necesitando confirmación.
• Skills y MCP: instala skills Markdown desde cualquier registro HTTPS o conecta servidores MCP HTTP/SSE y llama a sus herramientas con /mcp.
• IA remota: envía prompts a tu propio endpoint compatible con OpenAI; la app solo actúa como cliente del servidor que configures.
• Vista previa LAN: sirve una web generada desde tu teléfono a otros dispositivos de la misma Wi-Fi, en solo lectura y mientras la mantengas activa.
• Widget de transcripción: conversación redimensionable con Reply (panel con teclado) y Open.

POR QUÉ SE SIENTE DIFERENTE
• Listo en RAM: mantén una conversación preparada durante 5 minutos, 15 minutos, una hora, mientras se carga o hasta que liberes la RAM.
• Acceso inmediato: los widgets Quick AI Bar (4×1) y Preloaded Chat Deck (4×2) abren un chat en streaming en un panel inferior translúcido.
• Conversaciones precargadas: guarda un prompt de sistema, modelo, motor CPU/GPU, límite de razonamiento, opción de visión y carpeta de documentos opcional.
• Biblioteca de modelos: instala con un toque compilaciones LiteRT-LM fijadas, de las mismas fuentes que Google AI Edge Gallery; los modelos abiertos no requieren cuenta.
• Memoria compartida: opcionalmente, un chat nuevo empieza con un extracto compacto en el dispositivo de tus otras conversaciones.
• Búsqueda local en documentos: concede una carpeta con el selector de carpetas de Android; el texto se divide en fragmentos y se indexa con SQLite FTS5 en el dispositivo, y se cita en las respuestas.
• Visión y voz: adjunta una imagen a un modelo multimodal compatible o dicta con el reconocedor de voz de Android instalado.

PRIVACIDAD DESDE EL DISEÑO
• La inferencia, el historial de chat, el texto de los documentos y el índice de búsqueda se quedan en tu dispositivo salvo que actives IA remota, MCP, skills o la vista previa LAN.
• Esas funciones están desactivadas por defecto y las inicia el usuario. Los prompts solo van a los endpoints que configures; no hay proxy del desarrollador, analítica ni anuncios.
• Los tokens de Hugging Face, IA remota y MCP se cifran con Android Keystore.
• La copia de seguridad de Android está desactivada para los datos de la app.

LO QUE NECESITAS
• Un teléfono Android 8.0 o superior de 64 bits (arm64-v8a).
• Un modelo .litertlm compatible: descárgalo desde la biblioteca de la app (unos 0,6–4,9 GB) o importa el tuyo. Los modelos no están incluidos ni se redistribuyen.
• Suficiente RAM para tu modelo. Empieza con modelos pequeños en teléfonos de 6–8 GB; dos subagentes necesitan 6 GB o más.
• Las funciones de red opcionales requieren tus propios endpoints y, para modelos restringidos, tu token de Hugging Face y la aceptación de la licencia.
• La interfaz de la app está actualmente en inglés.

LocalWarmEdge es código abierto con licencia Apache-2.0. La IA puede equivocarse: verifica las respuestas importantes y usa el enlace para enviar comentarios de la app e informar de respuestas dañinas o incorrectas. No sustituye el consejo médico, legal o financiero profesional.
```

---

## French (France) — `fr-FR`

### Title

```text
LocalWarmEdge : IA locale
```

### Short description

```text
IA locale en RAM, sous-agents, skills, MCP, widgets et recherche privée.
```

### Full description

```text
LocalWarmEdge garde un modèle d'IA local chargé en RAM pour que votre prochaine question s'ouvre sans le démarrage à froid habituel. Téléchargez un modèle recommandé en un geste ou importez votre propre fichier .litertlm, puis discutez en privé sur votre téléphone, même hors ligne.

NOUVEAUTÉS DE LA 3.4
• Widgets : choisissez un chat dans le widget ou ouvrez-le du deck, avec Warm/Unload. /code reste en mode Ask/Auto.
• Sous-agents parallèles : /parallel lance deux tâches locales indépendantes et renvoie les deux réponses ; sur un appareil à faible RAM, elles s'exécutent en séquence.
• Handoff : /handoff exécute un second modèle installé, dont MobileActions-270M pour des actions confirmées (ouvrir une app, une URL, les réglages ou partager du texte).
• Orchestration automatique : le modèle peut lancer des sous-agents ou le second modèle sans commande ; les actions demandent confirmation.
• Skills et MCP : installez des skills Markdown depuis tout registre HTTPS ou connectez des serveurs MCP HTTP/SSE et appelez leurs outils avec /mcp.
• IA distante : envoyez vos prompts à votre propre endpoint compatible OpenAI ; l'app agit uniquement comme client du serveur configuré.
• Aperçu LAN : servez un site depuis votre téléphone vers d'autres appareils du même Wi-Fi, en lecture seule et tant qu'il est actif.
• Widget de transcription : conversation redimensionnable avec Reply (panneau clavier) et Open.

POURQUOI C'EST DIFFÉRENT
• Prêt en RAM : gardez une conversation disponible pendant 5 minutes, 15 minutes, une heure, pendant la charge ou jusqu'à ce que vous libériez la RAM.
• Accès immédiat : les widgets Quick AI Bar (4×1) et Preloaded Chat Deck (4×2) ouvrent un chat en streaming dans un panneau inférieur translucide.
• Chats préchargés : enregistrez un prompt système, un modèle, un moteur CPU/GPU, un budget de raisonnement, une option vision et un dossier de documents facultatif.
• Bibliothèque de modèles : installez en un geste des builds LiteRT-LM épinglés, issus des mêmes sources que Google AI Edge Gallery ; les modèles ouverts ne demandent aucun compte.
• Mémoire partagée : un nouveau chat peut démarrer avec un extrait compact, sur l'appareil, de vos autres conversations.
• Recherche locale dans les documents : accordez un dossier via le sélecteur de dossiers d'Android ; le texte est découpé en fragments et indexé avec SQLite FTS5 sur l'appareil, puis cité dans les réponses.
• Vision et voix : joignez une image à un modèle multimodal compatible ou dictez avec le reconnaisseur vocal Android installé.

PRIVÉ PAR CONSTRUCTION
• L'inférence, l'historique des chats, le texte des documents et l'index de recherche restent sur votre appareil, sauf si vous activez l'IA distante, MCP, les skills ou l'aperçu LAN.
• Ces fonctions sont désactivées par défaut et lancées par l'utilisateur. Les prompts ne vont qu'aux endpoints configurés ; aucun proxy développeur, aucune analyse, aucune publicité.
• Les jetons Hugging Face, IA distante et MCP sont chiffrés avec Android Keystore.
• La sauvegarde Android est désactivée pour les données de l'application.

CE QU'IL VOUS FAUT
• Un téléphone Android 8.0 ou plus récent, 64 bits (arm64-v8a).
• Un modèle .litertlm compatible : téléchargez-le depuis la bibliothèque de l'app (environ 0,6 à 4,9 Go) ou importez le vôtre. Les modèles ne sont ni inclus ni redistribués.
• Assez de RAM pour votre modèle. Commencez par de petits modèles sur les téléphones de 6 à 8 Go ; deux sous-agents demandent 6 Go ou plus.
• Les fonctions réseau facultatives nécessitent vos propres endpoints et, pour les modèles restreints, votre jeton Hugging Face et l'acceptation de la licence.
• L'interface de l'application est actuellement en anglais.

LocalWarmEdge est un logiciel libre sous licence Apache-2.0. L'IA peut se tromper : vérifiez les réponses importantes et utilisez le lien de signalement intégré pour signaler un contenu dangereux ou incorrect. Elle ne remplace pas un avis médical, juridique ou financier professionnel.
```

---

## German (Germany) — `de-DE`

### Title

```text
LocalWarmEdge: Lokale KI
```

### Short description

```text
Lokale KI im RAM, Subagenten, Skills, MCP, Widgets und private Suche.
```

### Full description

```text
LocalWarmEdge hält ein lokales KI-Modell im RAM warm, damit Ihre nächste Frage ohne den üblichen Kaltstart sofort beantwortet wird. Laden Sie ein empfohlenes Modell mit einem Tipp herunter oder importieren Sie Ihre eigene .litertlm-Datei und chatten Sie privat auf Ihrem Smartphone – auch offline.

NEU IN 3.4
• Chat-Widgets: Chat im Widget wählen oder im Deck öffnen; das Deck bietet Warm und Unload. /code bleibt mit Ask/Auto verfügbar.
• Parallele Subagenten: /parallel startet zwei unabhängige lokale Aufgaben und liefert beide Antworten; bei wenig RAM laufen sie nacheinander.
• Modell-Handoff: /handoff führt ein zweites installiertes Modell aus, darunter MobileActions-270M für bestätigte Geräteaktionen (App, URL, Einstellungen öffnen oder Text teilen).
• Automatische Orchestrierung: Optionale Schalter lassen das Modell Subagenten starten oder das Zweitmodell ohne /parallel oder /handoff ausführen; Geräteaktionen brauchen weiterhin Bestätigung.
• Skills und MCP: Markdown-Skills aus jedem HTTPS-Register installieren oder MCP-Server per HTTP/SSE verbinden und ihre Tools mit /mcp aufrufen.
• Remote-KI: Prompts optional an einen eigenen OpenAI-kompatiblen Endpoint senden; die App ist nur Client des konfigurierten Servers.
• LAN-Vorschau: eine erzeugte Website im selben WLAN bereitstellen, schreibgeschützt und nur solange sie läuft.
• Chat-Transkript-Widget: größenveränderbare Unterhaltung mit Reply (Overlay mit Tastatur) und Open.

WARUM ES SICH ANDERS ANFÜHLT
• Warm im RAM: Halten Sie eine Unterhaltung aktiv – 5 Minuten, 15 Minuten, eine Stunde, während des Ladens oder bis Sie den Speicher freigeben.
• Sofortiger Zugriff: Die Widgets Quick AI Bar (4×1) und Preloaded Chat Deck (4×2) öffnen einen Streaming-Chat in einem halbtransparenten Panel am unteren Bildschirmrand.
• Vorgeladene Chats: Speichern Sie System-Prompt, Modell, CPU/GPU-Backend, Denkbudget, Vision-Option und optionalen Dokumentordner.
• Modellbibliothek: Installieren Sie mit einem Tipp feste LiteRT-LM-Builds aus denselben Quellen wie Google AI Edge Gallery; offene Modelle brauchen kein Konto.
• Geteiltes Chat-Gedächtnis: Ein neuer Chat kann optional mit einem kompakten lokalen Auszug Ihrer anderen Unterhaltungen starten.
• Lokale Dokumentsuche: Geben Sie einen Ordner über die Android-Ordnerauswahl frei; der Text wird in Abschnitte zerlegt und in einem SQLite-FTS5-Index auf dem Gerät gespeichert und in Antworten zitiert.
• Vision und Sprache: Fügen Sie einem kompatiblen multimodalen Modell ein Bild hinzu oder diktieren Sie mit der installierten Android-Spracherkennung.

PRIVAT VON GRUND AUF
• Inferenz, Chatverlauf, Dokumenttext und Suchindex bleiben auf Ihrem Gerät, außer Sie aktivieren Remote-KI, MCP, Skills oder die LAN-Vorschau.
• Diese Funktionen sind standardmäßig aus und werden vom Nutzer gestartet. Prompts gehen nur an die von Ihnen konfigurierten Endpoints; kein Entwickler-Proxy, kein Tracking, keine Werbung.
• Tokens für Hugging Face, Remote-KI und MCP werden mit Android Keystore verschlüsselt.
• Android-Backup ist für App-Daten deaktiviert.

WAS SIE BRAUCHEN
• Ein 64-Bit-Smartphone mit Android 8.0 oder neuer (arm64-v8a).
• Ein kompatibles .litertlm-Modell: Laden Sie es aus der App-Bibliothek (ca. 0,6–4,9 GB) herunter oder importieren Sie Ihr eigenes. Modelle sind nicht enthalten und werden nicht weitergegeben.
• Genügend RAM für Ihr Modell. Beginnen Sie bei Smartphones mit 6–8 GB mit kleinen Modellen; zwei Subagenten brauchen 6 GB oder mehr.
• Optionale Netzwerkfunktionen benötigen eigene Endpoints und für geschützte Modelle Ihren Hugging-Face-Token sowie die Annahme der Lizenz.
• Die Benutzeroberfläche der App ist derzeit auf Englisch.

LocalWarmEdge ist Open Source unter Apache-2.0. KI kann Fehler machen: Prüfen Sie wichtige Antworten und nutzen Sie den Feedback-Link in der App, um schädliche oder falsche Ausgaben zu melden. Die App ersetzt keine professionelle medizinische, rechtliche oder finanzielle Beratung.
```

---

## Character counts

| Locale | Title | Short description | Full description |
| --- | ---: | ---: | ---: |
| `en-US` | 28 / 30 | 70 / 80 | 3,494 / 4,000 |
| `es-ES` | 23 / 30 | 69 / 80 | 3,946 / 4,000 |
| `fr-FR` | 25 / 30 | 72 / 80 | 3,997 / 4,000 |
| `de-DE` | 24 / 30 | 69 / 80 | 3,930 / 4,000 |

Counts are characters, including spaces and punctuation. Recheck in Play Console if you edit the
copy.

## Notes

- “No cloud” refers to inference, chat storage and document search. Optional model downloads contact
  Hugging Face only when the user starts them.
- No model weights are bundled. Users can download a pinned model from the in-app library or import
  a compatible `.litertlm` file.
- The Spanish copy uses peninsular Spanish and “tú”; it is also understandable in Latin America.
- Keep feature names and limits in sync with the app if the UI changes.
