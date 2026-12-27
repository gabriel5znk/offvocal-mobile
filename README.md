# OffVocal Mobile

Reproductor de música local para **Android (API 26+ / Android 8.0+)** construido con **Kotlin, Gradle y Jetpack Compose (Material 3)**, inspirado en el flujo de trabajo de **Musicolet** e integrado con **separación vocal en tiempo semi-real 100% local**.

Todo el procesamiento de audio ocurre en el dispositivo mediante un buffer circular en memoria RAM, sin subir audio a servidores externos y sin guardar copias instrumentales en disco.

---

## Características principales

### Reproductor local estilo Musicolet
- **Carpetas seleccionadas desde el sistema (`OpenDocumentTree`)**: eliges uno o más directorios raíz ordenados y la biblioteca incluye automáticamente todas sus subcarpetas con audio (sin mezclar notas de voz ni sonidos del sistema).
- **Biblioteca completa y fluida**: pestañas de **Canciones**, **Carpetas**, **Álbumes** (cuadrícula visual de 3 columnas) y **Artistas**, con ordenación configurable, `FastScrollbar` arrastrable con indicador de letra/posición y búsqueda con historial persistente.
- **Múltiples colas independientes (Room)**: crea, renombra, elimina y alterna entre distintas colas conservando la pista actual, la posición, el estado de repetición y el modo aleatorio de cada una.
- **Modo aleatorio real (Fisher-Yates)**: refleja el orden barajado real en la pantalla de Cola, permite reordenar pistas, saltar a la canción actual, buscar dentro de la cola y guardar la cola actual como playlist.
- **Listas de reproducción locales**: playlists persistentes (crear, renombrar, reordenar, eliminar) junto con listas inteligentes (*Todas las canciones* y *Agregadas recientemente*).
- **Reproducción en segundo plano**: `ForegroundService` con `MediaSessionCompat`, controles en notificación, gestión de `AudioFocus`, pausa al desconectar auriculares y temporizador de apagado (por minutos o al finalizar la pista actual).
- **Información detallada de pista**: inspección de metadatos y formato de audio (códec, frecuencia de muestreo, bitrate y canales vía `MediaExtractor`).

### Separación vocal en tiempo semi-real (100% local)
- **Sin caché de stems en disco**: el decodificador (`MediaExtractor` + `MediaCodec`) realiza lectura adelantada hacia un `StemRingBuffer` acotado en RAM (hasta 8 s / ~5.6 MB). El único almacenamiento persistente es el modelo ONNX (`~38 MB`).
- **Motor neuronal `Spleeter 2-stems FP16`**: descargado bajo demanda desde `huggingface.co` con verificación obligatoria de integridad **SHA-256**, ejecutado localmente sobre `onnxruntime-android` con STFT/iSTFT continuo (COLA overlap-add), máscara Wiener suave (`beta = 1.25`), crossfade entre inferencias, preservación de sub-graves (`65–95 Hz`) y extensión >11 kHz de platillos estéreo.
- **Auto-calibración RTF y fallback estéreo**: un *warm-up* mide el tiempo real de inferencia del dispositivo, selecciona automáticamente el preset de buffer sostenible (`1.0 s`, `1.8 s`, `3.0 s`, `4.5 s`) y, si el hardware no sostiene tiempo real, cambia automáticamente a un separador **estéreo Mid/Side con VAD espectral armónico**.
- **Controles de karaoke en vivo**:
  - Modos **Original** (con *bypass* directo sin inferencia para ahorrar batería), **Instrumental** y **Solo voz**.
  - Atenuación configurable de `0%` a `100%` en pasos exactos de `5%`.
  - Transposición de tono de `-12` a `+12` semitonos sin alterar la velocidad.
  - Panel de diagnóstico técnico (motor activo, preset, llenado del buffer RAM, RTF medido y underruns).

---

## Arquitectura del proyecto

```text
app/src/main/java/com/znk/offvocal/
├── audio/
│   ├── ai/          # SpleeterSeparatorEngine (ONNX Runtime [2, 1, 512, 1024])
│   ├── decode/      # PcmDecoder (MediaExtractor + MediaCodec -> Float32 estéreo)
│   ├── dsp/         # MixedRadixFFT, StreamingSTFT/ISTFT, Resampler, StereoFallbackSeparator, StereoPitchShifter
│   ├── output/      # AudioTrackOutput (PCM_FLOAT con fallback automático a PCM_16BIT)
│   ├── pipeline/    # PlaybackController, StemRingBuffer (RAM) y StemMixer (soft-limiter -0.2 dBFS)
│   └── service/     # PlaybackService (ForegroundService + MediaSessionCompat + AudioFocus)
├── data/
│   ├── db/          # Room (queues, queue_items, playlists, playlist_items)
│   ├── library/     # MediaStoreRepository, FolderUriResolver, PlaylistRepository, TrackAudioInfo
│   ├── models/      # ModelCatalog y ModelManager (descarga HTTPS + verificación SHA-256)
│   └── prefs/       # PreferencesRepository (DataStore)
├── domain/
│   ├── model/       # Contratos de dominio y estados de reproducción
│   └── queue/       # QueueManager y ShufflePlanner (Fisher-Yates)
└── ui/
    ├── theme/       # Tema oscuro OLED Material 3
    ├── components/  # TrackRow, FastScrollbar, MiniPlayerBar, TrackInfoDialog, FolderSelectorDialog
    └── screens/     # LibraryScreen, QueueScreen, PlaylistsScreen, PlayerScreen, SettingsScreen
```

---

## Requisitos previos

- **JDK 17+** (verificado con JDK 21 en Linux).
- **Android SDK** con `compileSdk = 35` (`platforms/android-35` y `build-tools/35.x`).
- Archivo `local.properties` en la raíz apuntando al SDK (no se versiona):

```properties
sdk.dir=/ruta/a/tu/Android/Sdk
```

---

## Compilación y pruebas

1. Ejecutar pruebas unitarias JVM (lógica de colas/shuffle, DSP FFT/STFT/ring-buffer/mixer y resolución recursiva de carpetas):

```bash
./gradlew testDebugUnitTest
```

2. Compilar el APK de depuración:

```bash
./gradlew assembleDebug
```

El APK generado queda en `app/build/outputs/apk/debug/app-debug.apk`.

---

## Stack tecnológico

- **Lenguaje**: Kotlin 2.0
- **UI**: Jetpack Compose + Material 3 + Coil
- **Persistencia**: Room (KSP) + DataStore Preferences
- **Inferencia IA**: `onnxruntime-android` (Spleeter 2-stems FP16)
- **Audio**: `MediaExtractor`, `MediaCodec`, `AudioTrack`, `MediaSessionCompat`
- **Build**: Gradle 8.10.2 (Kotlin DSL + Version Catalog)

---

## Licencia y autoría

Proyecto desarrollado por **gabriel5znk** (`offvocal-mobile`), inspirado en el proyecto hermano [offvocal](https://github.com/gabriel5znk/offvocal).
Los modelos preentrenados descargados bajo demanda pertenecen a sus respectivos autores y licencias originales (Spleeter / sherpa-onnx).
