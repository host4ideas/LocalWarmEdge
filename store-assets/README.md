# Store listing assets

This folder contains ready-to-upload Google Play assets generated from the same visual system as the
website. They contain no user data, model weights or personal information.

| File | Play Console slot | Size |
| --- | --- | --- |
| `app-icon-512.png` | App icon | 512 × 512 px, 32-bit PNG, no transparency |
| `feature-graphic-1024x500.png` | Feature graphic | 1024 × 500 px PNG |
| `store-listing.md` | Title, short description and full description for `en-US`, `es-ES`, `fr-FR`, `de-DE` | — |
| `release-notes-3.6.2.md` | Play Store "What's new" XML-tag blocks for 3.6.2 in four languages | 423-475 chars each |
| `screenshots/` | Six phone screenshots for the store listing | 1080 × 1920 px each |
| `LocalWarmEdge-FGS-demo.mp4` | Foreground-service demo video for Play Console | 1080 × 2400, 24.7 s |
| `icon.html` | Editable source for the icon | — |
| `feature-graphic.html` | Editable source for the feature graphic | — |

## Re-generate

With Chrome installed:

```bash
chrome --headless --hide-scrollbars --force-device-scale-factor=1 \
  --window-size=512,512 --screenshot=app-icon-512.png \
  "file://$PWD/icon.html"

chrome --headless --hide-scrollbars --force-device-scale-factor=1 \
  --window-size=1024,500 --screenshot=feature-graphic-1024x500.png \
  "file://$PWD/feature-graphic.html"
```

## Screenshots

Six phone screenshots are ready in [`screenshots/`](screenshots/): warm chat, a real on-device answer,
preloaded chats, models, warm behavior and privacy. They are 1080 × 1920 (9:16), 24-bit PNG,
captured from the release build with a Gemma 3 1B model. See
[`screenshots/README.md`](screenshots/README.md) for the suggested order and regeneration notes.

Do not include personal documents, notifications, account names, device IDs or API tokens if you
recapture them.
