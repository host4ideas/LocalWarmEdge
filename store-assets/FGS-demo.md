# Foreground service demo video

`LocalWarmEdge-FGS-demo.mp4` — 1080 × 2400, 24.7 s, MP4.

## Chapters

| Time | Segment |
| --- | --- |
| 0:00–0:02 | **dataSync** — local document indexing title |
| 0:02–0:14 | Settings → Local documents → **Reindex now**, then the **Indexing local documents** notification with progress |
| 0:14–0:16 | **specialUse** — warm model in RAM title |
| 0:16–0:24 | Notification **Warm · Quick Assistant** with the **Unload RAM** action |
| 0:24 | End card |

## Play Console form

### FOREGROUND_SERVICE_DATA_SYNC

Select **Procesamiento local**.

The video shows `DocumentIndexWorker` processing a folder the user granted through Android's SAF
picker and writing the FTS5 index on the device. If the form allows multiple selections and you also
want to cover downloads, select **Procesamiento de red**; user-initiated `.litertlm` downloads use
the same foreground notification pattern.

### FOREGROUND_SERVICE_SPECIAL_USE

Select **Otro** and use:

```text
LocalWarmEdge mantiene en RAM un modelo de lenguaje local elegido por el usuario para que el chat y
los widgets se abran sin arranque en frío. El servicio se inicia solo con una acción del usuario,
muestra una notificación persistente con la acción Unload RAM, no ejecuta inferencia mientras está
inactivo y se detiene según el TTL configurado. No accede a la red ni envía datos.
```

## Upload

- **YouTube:** upload as **Unlisted**, title it `LocalWarmEdge — foreground service demo`, and paste
  the link into Play Console.
- **Google Drive:** share with **Anyone with the link can view** and paste that link.

The demo folder contains generated sample notes only. No personal documents, tokens, accounts or
device identifiers are shown. The “Serial console enabled” card in the notification shade is an
emulator warning, not part of LocalWarmEdge.
