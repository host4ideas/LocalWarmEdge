# Store listing assets

This folder contains ready-to-upload Google Play assets generated from the same visual system as the
website. They contain no user data, model weights or personal information.

| File | Play Console slot | Size |
| --- | --- | --- |
| `app-icon-512.png` | App icon | 512 × 512 px, 32-bit PNG, no transparency |
| `feature-graphic-1024x500.png` | Feature graphic | 1024 × 500 px PNG |
| `store-listing.md` | Title, short description and full description for `en-US`, `es-ES`, `fr-FR`, `de-DE` | — |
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

## Still needed for store submission

Store listing copy is ready in [`store-listing.md`](store-listing.md) for English, Spanish, French and
German. Take **2–8 phone screenshots** (16:9 or 9:16, short side ≥ 320 px) on an arm64 device or
emulator after importing a model:

1. Chat empty state with the “Cold start, cancelled” hero
2. A streamed answer with a local-document source chip
3. Preloaded chat editor
4. Models / import screen
5. Warm behavior & TTL settings
6. Notification with **Unload RAM**
7. 4×1 Quick AI Bar widget on the home screen
8. 4×2 Preloaded Chat Deck widget

Do not include personal documents, notifications, account names, device IDs or API tokens in the
screenshots.
