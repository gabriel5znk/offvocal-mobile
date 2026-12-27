# System Patterns: OffVocal Mobile

## Arquitectura general
Arquitectura por capas en Kotlin (single-module inicial `app/`, organizado en paquetes claros para facilitar modularización futura si crece):

```text
app/src/main/java/com/znk/offvocal/
├── data/
│   ├── db/            # Room: queues, queue_items, playlists, playlist_items, playback_prefs
│   ├── library/       # MediaStoreRepository (canciones, carpetas, álbumes, artistas)
│   └── models/        # ModelManager (descarga HTTPS, verificación SHA-256, caché en filesDir)
├── audio/
│   ├── decode/        # PcmDecoder (MediaExtractor + MediaCodec -> PCM Float32 estéreo 44.1 kHz)
│   ├── dsp/           # MixedRadixFFT, StreamingSTFT/ISTFT, Resampler, StereoFallbackSeparator, PitchShifter
│   ├── ai/            # SeparatorEngine (interfaz), SpleeterEngine (ONNX Runtime), Benchmark/RTF
│   ├── pipeline/      # SemiRealtimeAudioPipeline, StemRingBuffer (RAM), StemMixer (soft-clip -0.2 dBFS)
│   ├── output/        # AudioTrackOutput (PCM Float/16-bit, baja latencia)
│   └── service/       # PlaybackService (MediaSessionService / ForegroundService + notificación)
├── domain/
│   ├── model/         # Track, FolderGroup, QueueState, Playlist, AppLanguage, SeparationState, FallbackReason, SleepTimerState
│   └── queue/         # QueueManager (múltiples colas, Fisher-Yates shuffle, repeat, persistencia)
├── i18n/
│   └── LocaleHelper.kt # Resolución SYSTEM (es* -> es, resto -> en) y applyLanguage()
└── ui/
    ├── theme/         # Tema Material 3 sobrio OLED (sin AI slop)
    ├── LocalizedLabels.kt # Extensiones @Composable para labels de enums y diagnósticos
    ├── components/    # MiniPlayerBar, TrackRow, FastScrollbar, FolderSelectorDialog, TrackInfoDialog
    └── screens/       # LibraryScreen, PlaylistsScreen, QueueScreen, PlayerScreen, SettingsScreen
```

## Decisiones técnicas clave

### 1. Procesamiento en tiempo semi-real sin caché en disco
- A diferencia de una extensión web en streaming puro, el archivo local permite **decodificación adelantada (*read-ahead*)**.
- Un hilo/coroutine productor decodifica MP3 -> PCM Float32 `44100 Hz` estéreo usando `MediaExtractor` + `MediaCodec`.
- El motor de separación consume bloques del decodificador, ejecuta STFT continuo + inferencia ONNX (o fallback estéreo) y escribe los stems (`instrumental` y `vocals`) en un **ring buffer acotado en RAM** (`StemRingBuffer`).
- **Cero archivos temporales de audio en disco.** Al avanzar el cursor de reproducción, la memoria del ring buffer se sobrescribe de forma circular.
- Al hacer *seek*: se cancela el trabajo de llenado actual, se limpia el `StemRingBuffer`, se reposiciona `MediaExtractor` al keyframe/frame más cercano, se reinicia el estado de solapamiento STFT y se precarga la ventana de *lookahead* del preset antes de reanudar `AudioTrack`.

### 2. Reutilización conceptual del núcleo de `offvocal`
Se porta la lógica probada de [offvocal](../offvocal/memory-bank/systemPatterns.md):
- `MODEL_SAMPLE_RATE = 44100`.
- `MixedRadixFFT` para tamaños `2^a * 3^b * 5^c` (`2048`, `4096`, `5120`, `6144`).
- `StreamingSTFTAnalyzer` + `StreamingISTFTSynthesizer` con ventana Hann periódica y COLA overlap-add sin reflect-padding entre bloques.
- `SpleeterSeparatorEngine` (`spleeter_2stems` FP16):
  - `accompaniment.fp16.onnx` (SHA-256: `d14cea55793cc531a5875f5f4da08207d1c5ab9292e8e0099a104eecb014fcc0`)
  - `vocals.fp16.onnx` (SHA-256: `24cef84aedcd1fe87c0b743ef3370ad34dc1fabf6c9014d6128a75a538c7b668`)
  - Tensor de entrada 4D `[2, 1, 512, 1024]`, ring buffer complejo de 512 frames pre-inicializado, lectura directa de `FloatBuffer`, `nFft = 4096`, `hopLength = 1024`, `dimF = 1024`, `dimT = 512`, `primaryStem = instrumental`, máscara Wiener (`beta = 1.25`) con crossfade de 2 frames, preservación de sub-graves (`65–95 Hz`) y extensión >11 kHz de platillos estéreo.
- `StereoFallbackSeparator`: Mid/Side con VAD espectral armónico con histéresis y protección percusiva (120–420 Hz y 5–12 kHz).
- `StemMixer`: mezcla `instrumental`/`vocals` en pasos exactos de `5%` (`0%`–`100%`), modos `Instrumental`, `Vocal Focus` y `Full Mix`, con soft-limiter en `-0.2 dBFS`.
- `StereoPitchShifter`: `-12` a `+12` semitonos sin alterar tempo (bypass directo en `0 st`).
- **Umbrales anti-lag:** silencio `-60 dBFS` por `1.5 s`, `SAFE_DUTY_CYCLE_RTF = 0.65`, `MAX_VIABLE_RTF = 0.92`, degradación escalonada por presets antes de caer a fallback estéreo.
- **Presets adaptados a móvil (read-ahead local):**
  - `short_delay` (`1000 ms` buffer en RAM, `hop = 32`, `lookahead = 6`)
  - `balanced` (`1800 ms` buffer en RAM, `hop = 64`, `lookahead = 8`, por defecto)
  - `light_cpu` (`3000 ms` buffer en RAM, `hop = 112`, `lookahead = 10`)
  - `long_buffer` (`4500 ms` buffer en RAM, `hop = 192`, `lookahead = 12`, ideal para dispositivos justos en CPU)

### 3. Bypass eficiente en modo `Full Mix`
- Cuando el modo es `Full Mix` y `pitch == 0`, se puede saltar la inferencia ONNX por completo y enviar el PCM decodificado directo al `AudioTrack` para ahorrar batería y CPU.

### 4. Persistencia de colas y playlists (Room)
- **Múltiples colas independientes:** tabla `queues` (`id`, `name`, `currentItemId`, `positionMs`, `shuffleEnabled`, `repeatMode`, `createdAt`, `updatedAt`, `isActive`) y `queue_items` (`id`, `queueId`, `mediaStoreId`, `uri`, `sortOrder`, `shuffleOrder`).
- **Shuffle real por cola:** al activar shuffle se genera una permutación Fisher-Yates en `shuffleOrder` dejando la pista actual primero; permite navegar Anterior/Siguiente respetando el orden barajado sin repetir canciones hasta agotar la cola.
- **Playlists locales:** tabla `playlists` y `playlist_items` (`playlistId`, `mediaStoreId`, `uri`, `sortOrder`).
- La sincronización con `MediaStore` maneja graciosamente archivos eliminados o movidos (marcándolos o saltándolos sin cerrar la app).

### 5. Diagnóstico observable
- El reproductor expone el estado real del motor de audio: backend activo (`ONNX CPU/XNNPACK`, `ONNX NNAPI`, `Fallback estéreo`, `Bypass Full Mix`), preset de buffer, RTF medido en vivo, nivel de llenado del ring buffer y estado del modelo descargado.

### 6. Internacionalización (inglés / español)
- `res/values/strings.xml` contiene inglés (respaldo por defecto para cualquier idioma distinto del español) y `res/values-es/strings.xml` contiene español.
- `AppLanguage` (`SYSTEM`, `ENGLISH`, `SPANISH`) se persiste en DataStore. `LocaleHelper.resolveEffectiveLanguageTag` selecciona `es` para `es*` y `en` para inglés u otros idiomas.
- `MainActivity` aplica el contexto localizado vía `CompositionLocalProvider` para cambio instantáneo sin reiniciar reproducción ni perder scroll. `PlaybackService`, `MediaStoreRepository`, `ModelManager`, `PcmDecoder` y `PlaybackController` también usan el contexto localizado.
- En GitHub Pages, `docs/app.js` detecta `navigator.languages`, permite cambiar con `EN`/`ES` en la cabecera y persiste la elección en `localStorage`.

### 7. Distribución de APK en GitHub Pages sin caché obsoleta
- `.github/workflows/pages.yml` hace `checkout` de `main` incluso en eventos `release: published`, descarga el APK exacto del release (sin `|| true`), verifica cabecera `PK` (`504b`) y tamaño `> 1 MB`, y genera `_site/apk-meta.json` (`tag`, `size`, `assetName`).
- `docs/app.js` compara `./apk-meta.json` y el `Content-Length` de `./app-release.apk` contra `releases/latest`; si difieren, enlaza directamente al binario del último release en GitHub.
