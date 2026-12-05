# Security Policy

## Supported versions

LocalWarmEdge is a local-first Android application. Security fixes are applied to the latest
release and the `main` branch.

## Reporting a vulnerability

Please do **not** open a public issue for security problems. Use GitHub's private vulnerability
reporting (Security → Report a vulnerability) on
`https://github.com/host4ideas/LocalWarmEdge`, or contact the maintainers through the repository
security advisory flow.

Include:

- affected version/commit,
- Android version and device ABI,
- steps to reproduce,
- impact assessment,
- whether user documents, chat history or tokens could be exposed.

We aim to acknowledge reports within 7 days and to publish a coordinated fix before disclosure.

## Secrets policy

- No API keys, Hugging Face tokens, keystore passwords or personal paths belong in this repository.
- The optional Hugging Face token is entered at runtime and stored only through
  `EncryptedSharedPreferences` backed by the Android Keystore.
- Signing keys are never committed. CI release signing must use repository secrets.
- Model binaries (`.litertlm`, `.task`, `.bin`, `.gguf`, etc.) are never committed or bundled.

## Data handling

LocalWarmEdge performs inference, retrieval-augmented generation, indexing, chat history and widget
state entirely on-device. There is no analytics, crash telemetry, advertising SDK or account system.
The only network request is an optional `.litertlm` download explicitly started by the user. See
[PRIVACY.md](PRIVACY.md).
