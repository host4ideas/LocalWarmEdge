# LocalWarmEdge 3.3 - Play Store release notes

Copy one block into **Play Console → Testing/Production → Create new release → Release notes** for
each language. Play allows up to **500 characters** per language.

The prepared build is `versionName = "3.3.0"`, `versionCode = 7`.

---

## English (United States) - `en-US`

```text
LocalWarmEdge 3.3
• New /code coding agent: read, write, build and test code on your phone with Termux.
• Terminal modes: Off, Ask (one approval per task) or Auto (run commands without prompts).
• Choose a Termux project; the agent can use git, Python, Node, gcc and other installed tools.
• DeepSeek/OpenAI-compatible endpoints power multi-step coding and receive command output.
• Dangerous root and partition commands are blocked; Stop cancels work.
```

---

## Spanish (Spain) - `es-ES`

```text
LocalWarmEdge 3.3
• Nuevo agente de código /code: lee, escribe, compila y prueba código en tu teléfono con Termux.
• Modos: Off, Ask (una aprobación por tarea) o Auto (ejecuta comandos sin preguntar).
• Elige un proyecto de Termux; el agente puede usar git, Python, Node, gcc y otras herramientas.
• Los endpoints compatibles con DeepSeek/OpenAI permiten codificar en varios pasos y reciben la salida.
• Se bloquean comandos peligrosos de root y particiones; Stop cancela el trabajo.
```

---

## French (France) - `fr-FR`

```text
LocalWarmEdge 3.3
• Nouvel agent de code /code : lire, écrire, compiler et tester du code sur le téléphone avec Termux.
• Modes : Off, Ask (une approbation par tâche) ou Auto (exécution sans demande).
• Choisissez un projet Termux ; l'agent peut utiliser git, Python, Node, gcc et d'autres outils.
• Les endpoints compatibles DeepSeek/OpenAI permettent le codage multi-étapes et reçoivent la sortie.
• Les commandes root et partition dangereuses sont bloquées ; Stop annule le travail.
```

---

## German (Germany) - `de-DE`

```text
LocalWarmEdge 3.3
• Neuer /code-Coding-Agent: Code mit Termux auf dem Smartphone lesen, schreiben, bauen und testen.
• Modi: Off, Ask (eine Freigabe pro Aufgabe) oder Auto (Befehle ohne Nachfrage).
• Termux-Projekt wählen; der Agent nutzt git, Python, Node, gcc und weitere installierte Tools.
• DeepSeek-/OpenAI-kompatible Endpunkte ermöglichen mehrstufiges Codieren und erhalten die Ausgabe.
• Gefährliche Root- und Partitionsbefehle sind blockiert; Stop bricht die Arbeit ab.
```

---

## Character counts

| Locale | Characters | Limit |
| --- | ---: | ---: |
| `en-US` | 452 | 500 |
| `es-ES` | 483 | 500 |
| `fr-FR` | 485 | 500 |
| `de-DE` | 478 | 500 |

Counts are characters, including spaces and punctuation. Recheck in Play Console after any edit.

## Notes

- 3.3 adds the optional Termux coding terminal and `/code` agent loop. It requires Termux, the
  Termux `RUN_COMMAND` permission, and an OpenAI-compatible remote endpoint.
- Ask mode requests one approval per coding task; Auto mode runs commands in the selected project
  folder without per-command prompts. Root, partition and destructive system commands are blocked.
- The app does not bundle Termux or a model.
