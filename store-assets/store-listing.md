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
Warm on-device AI, one-tap models, widgets and private search.
```

### Full description

```text
LocalWarmEdge keeps a local AI model warm in RAM, so your next question opens without the usual cold start. Download a recommended model in one tap or import your own .litertlm file, then chat privately on your phone — even offline.

WHY IT FEELS DIFFERENT
• Warm in RAM — keep a conversation ready for 5 minutes, 15 minutes, an hour, while charging, or until you unload the model.
• Instant entry — the 4×1 Quick AI Bar and 4×2 Preloaded Chat Deck widgets open a streaming chat in a translucent bottom sheet.
• Preloaded chat profiles — save a system prompt, model, CPU/GPU backend, thinking budget, vision setting and optional document folder.
• One-tap model library — install pinned LiteRT-LM builds from the same sources as Google AI Edge Gallery; open models need no account.
• Shared chat memory — optionally start a new chat with a compact, on-device transcript of your other conversations.
• Local document search — grant a folder with Android's folder picker; text is chunked into an on-device SQLite FTS5 index and cited in answers.
• Vision and voice — attach an image to a compatible multimodal model, or dictate with your installed Android speech recognizer.

PRIVATE BY CONSTRUCTION
• Inference, chat history, document text and the search index stay on your device.
• No account, no analytics, no ads and no crash reporter.
• Model downloads are optional and user-initiated. A Hugging Face token for gated models is encrypted with the Android Keystore.
• Android backup is disabled for app data.

WHAT YOU NEED
• A 64-bit Android 8.0 or newer phone (arm64-v8a).
• A compatible .litertlm model: download one from the in-app library (about 0.6–4.9 GB) or import your own. Models are not bundled or redistributed.
• Enough RAM for your model. Start small on 6–8 GB phones.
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
IA local en RAM, modelos en un toque, widgets y búsqueda privada.
```

### Full description

```text
LocalWarmEdge mantiene un modelo de IA local cargado en RAM para que tu próxima pregunta se abra sin el arranque en frío habitual. Descarga un modelo recomendado con un toque o importa tu propio archivo .litertlm y conversa en privado en tu teléfono, incluso sin conexión.

POR QUÉ SE SIENTE DIFERENTE
• Listo en RAM: mantén una conversación preparada durante 5 minutos, 15 minutos, una hora, mientras se carga o hasta que liberes la RAM.
• Acceso inmediato: los widgets Quick AI Bar (4×1) y Preloaded Chat Deck (4×2) abren un chat en streaming en un panel inferior translúcido.
• Conversaciones precargadas: guarda un prompt de sistema, modelo, motor CPU/GPU, límite de razonamiento, opción de visión y carpeta de documentos opcional.
• Biblioteca de modelos: instala con un toque compilaciones LiteRT-LM fijadas, de las mismas fuentes que Google AI Edge Gallery; los modelos abiertos no requieren cuenta.
• Memoria compartida: opcionalmente, un chat nuevo empieza con un extracto compacto en el dispositivo de tus otras conversaciones.
• Búsqueda local en documentos: concede una carpeta con el selector de carpetas de Android; el texto se divide en fragmentos y se indexa con SQLite FTS5 en el dispositivo, y se cita en las respuestas.
• Visión y voz: adjunta una imagen a un modelo multimodal compatible o dicta con el reconocedor de voz de Android instalado.

PRIVACIDAD DESDE EL DISEÑO
• La inferencia, el historial de chat, el texto de los documentos y el índice de búsqueda se quedan en tu dispositivo.
• Sin cuenta, sin analítica, sin anuncios y sin monitor de fallos.
• Las descargas de modelos son opcionales y las inicia el usuario. El token de Hugging Face para modelos restringidos se cifra con el Android Keystore.
• La copia de seguridad de Android está desactivada para los datos de la app.

LO QUE NECESITAS
• Un teléfono Android 8.0 o superior de 64 bits (arm64-v8a).
• Un modelo .litertlm compatible: descárgalo desde la biblioteca de la app (unos 0,6–4,9 GB) o importa el tuyo. Los modelos no están incluidos ni se redistribuyen.
• Suficiente RAM para tu modelo. Empieza con modelos pequeños en teléfonos de 6–8 GB.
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
IA locale en RAM, modèles en un geste, widgets et recherche privée.
```

### Full description

```text
LocalWarmEdge garde un modèle d'IA local chargé en RAM pour que votre prochaine question s'ouvre sans le démarrage à froid habituel. Téléchargez un modèle recommandé en un geste ou importez votre propre fichier .litertlm, puis discutez en privé sur votre téléphone, même hors ligne.

POURQUOI C'EST DIFFÉRENT
• Prêt en RAM : gardez une conversation disponible pendant 5 minutes, 15 minutes, une heure, pendant la charge ou jusqu'à ce que vous libériez la RAM.
• Accès immédiat : les widgets Quick AI Bar (4×1) et Preloaded Chat Deck (4×2) ouvrent un chat en streaming dans un panneau inférieur translucide.
• Chats préchargés : enregistrez un prompt système, un modèle, un moteur CPU/GPU, un budget de raisonnement, une option vision et un dossier de documents facultatif.
• Bibliothèque de modèles : installez en un geste des builds LiteRT-LM épinglés, issus des mêmes sources que Google AI Edge Gallery ; les modèles ouverts ne demandent aucun compte.
• Mémoire partagée : un nouveau chat peut démarrer avec un extrait compact, sur l'appareil, de vos autres conversations.
• Recherche locale dans les documents : accordez un dossier via le sélecteur de dossiers d'Android ; le texte est découpé en fragments et indexé avec SQLite FTS5 sur l'appareil, puis cité dans les réponses.
• Vision et voix : joignez une image à un modèle multimodal compatible ou dictez avec le reconnaisseur vocal Android installé.

PRIVÉ PAR CONSTRUCTION
• L'inférence, l'historique des chats, le texte des documents et l'index de recherche restent sur votre appareil.
• Aucun compte, aucun outil d'analyse, aucune publicité et aucun outil de rapport de crash.
• Les téléchargements de modèles sont facultatifs et lancés par l'utilisateur. Le jeton Hugging Face pour les modèles restreints est chiffré avec Android Keystore.
• La sauvegarde Android est désactivée pour les données de l'application.

CE QU'IL VOUS FAUT
• Un téléphone Android 8.0 ou plus récent, 64 bits (arm64-v8a).
• Un modèle .litertlm compatible : téléchargez-le depuis la bibliothèque de l'app (environ 0,6 à 4,9 Go) ou importez le vôtre. Les modèles ne sont ni inclus ni redistribués.
• Assez de RAM pour votre modèle. Commencez par de petits modèles sur les téléphones de 6 à 8 Go.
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
Lokale KI im RAM, Modelle per Tipp, Widgets und private Suche.
```

### Full description

```text
LocalWarmEdge hält ein lokales KI-Modell im RAM warm, damit Ihre nächste Frage ohne den üblichen Kaltstart sofort beantwortet wird. Laden Sie ein empfohlenes Modell mit einem Tipp herunter oder importieren Sie Ihre eigene .litertlm-Datei und chatten Sie privat auf Ihrem Smartphone – auch offline.

WARUM ES SICH ANDERS ANFÜHLT
• Warm im RAM: Halten Sie eine Unterhaltung aktiv – 5 Minuten, 15 Minuten, eine Stunde, während des Ladens oder bis Sie den Speicher freigeben.
• Sofortiger Zugriff: Die Widgets Quick AI Bar (4×1) und Preloaded Chat Deck (4×2) öffnen einen Streaming-Chat in einem halbtransparenten Panel am unteren Bildschirmrand.
• Vorgeladene Chats: Speichern Sie System-Prompt, Modell, CPU/GPU-Backend, Denkbudget, Vision-Option und optionalen Dokumentordner.
• Modellbibliothek: Installieren Sie mit einem Tipp feste LiteRT-LM-Builds aus denselben Quellen wie Google AI Edge Gallery; offene Modelle brauchen kein Konto.
• Geteiltes Chat-Gedächtnis: Ein neuer Chat kann optional mit einem kompakten lokalen Auszug Ihrer anderen Unterhaltungen starten.
• Lokale Dokumentsuche: Geben Sie einen Ordner über die Android-Ordnerauswahl frei; der Text wird in Abschnitte zerlegt und in einem SQLite-FTS5-Index auf dem Gerät gespeichert und in Antworten zitiert.
• Vision und Sprache: Fügen Sie einem kompatiblen multimodalen Modell ein Bild hinzu oder diktieren Sie mit der installierten Android-Spracherkennung.

PRIVAT VON GRUND AUF
• Inferenz, Chatverlauf, Dokumenttext und Suchindex bleiben auf Ihrem Gerät.
• Kein Konto, kein Tracking, keine Werbung und kein Crash-Reporter.
• Modell-Downloads sind optional und werden vom Nutzer gestartet. Ein Hugging-Face-Token für geschützte Modelle wird mit dem Android Keystore verschlüsselt.
• Android-Backup ist für App-Daten deaktiviert.

WAS SIE BRAUCHEN
• Ein 64-Bit-Smartphone mit Android 8.0 oder neuer (arm64-v8a).
• Ein kompatibles .litertlm-Modell: Laden Sie es aus der App-Bibliothek (ca. 0,6–4,9 GB) herunter oder importieren Sie Ihr eigenes. Modelle sind nicht enthalten und werden nicht weitergegeben.
• Genügend RAM für Ihr Modell. Beginnen Sie bei Smartphones mit 6–8 GB mit kleinen Modellen.
• Die Benutzeroberfläche der App ist derzeit auf Englisch.

LocalWarmEdge ist Open Source unter Apache-2.0. KI kann Fehler machen: Prüfen Sie wichtige Antworten und nutzen Sie den Feedback-Link in der App, um schädliche oder falsche Ausgaben zu melden. Die App ersetzt keine professionelle medizinische, rechtliche oder finanzielle Beratung.
```

---

## Character counts

| Locale | Title | Short description | Full description |
| --- | ---: | ---: | ---: |
| `en-US` | 28 / 30 | 62 / 80 | 2,065 / 4,000 |
| `es-ES` | 23 / 30 | 65 / 80 | 2,469 / 4,000 |
| `fr-FR` | 25 / 30 | 67 / 80 | 2,579 / 4,000 |
| `de-DE` | 24 / 30 | 62 / 80 | 2,502 / 4,000 |

Counts are characters, including spaces and punctuation. Recheck in Play Console if you edit the
copy.

## Notes

- “No cloud” refers to inference, chat storage and document search. Optional model downloads contact
  Hugging Face only when the user starts them.
- No model weights are bundled. Users can download a pinned model from the in-app library or import
  a compatible `.litertlm` file.
- The Spanish copy uses peninsular Spanish and “tú”; it is also understandable in Latin America.
- Keep feature names and limits in sync with the app if the UI changes.
