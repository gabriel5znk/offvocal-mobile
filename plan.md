# Plan de Implementación: OffVocal Mobile

Reproductor de música local para Android (Kotlin + Gradle + Jetpack Compose + Material 3) con funcionalidades estilo **Musicolet** y **separación vocal en tiempo semi-real 100% local** sin almacenar stems en disco.

---

## Fase 0: Verificación de SDK y esqueleto del proyecto
- Inspeccionar `/home/zinko/Android/Sdk` (platforms, build-tools, platform-tools).
- Crear estructura base Kotlin + Gradle (Kotlin DSL):
  - `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, Gradle Wrapper.
  - `app/build.gradle.kts` con `minSdk = 26`, `compileSdk`/`targetSdk` acordes al SDK instalado, Jetpack Compose, Material 3, Room (KSP), DataStore, Coroutines, Coil y `onnxruntime-android`.
  - `AndroidManifest.xml` con permisos (`READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE` <= 32, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `INTERNET`, `WAKE_LOCK`).
- Crear tema Material 3 sobrio alineado con [SKILL.md](.agents/skills/evitar-ai-slop-web/SKILL.md).
- **Verificación:** `./gradlew assembleDebug` exitoso.

## Fase 1: Biblioteca local (`MediaStore`) y persistencia (`Room`)
- `MediaStoreRepository`:
  - Escanear audio local (MP3, M4A, FLAC, OGG, WAV) filtrando duraciones mínimas configurables.
  - Agrupar por **Canciones**, **Carpetas** (ruta padre), **Álbumes** y **Artistas**.
  - Búsqueda rápida por título, artista, álbum o carpeta.
  - Manejo de cambio de permisos y archivos eliminados/movidos.
- Base de datos Room:
  - `queues` (`id`, `name`, `currentItemId`, `positionMs`, `shuffleEnabled`, `repeatMode`, `isActive`, `updatedAt`).
  - `queue_items` (`id`, `queueId`, `mediaStoreId`, `uri`, `title`, `artist`, `album`, `durationMs`, `sortOrder`, `shuffleOrder`).
  - `playlists` (`id`, `name`, `createdAt`, `updatedAt`).
  - `playlist_items` (`id`, `playlistId`, `mediaStoreId`, `uri`, `sortOrder`).
- `QueueManager`:
  - Crear, renombrar, duplicar, vaciar, eliminar y cambiar entre **múltiples colas independientes**.
  - Guardar y restaurar pista actual y posición (`positionMs`) por cada cola.
  - **Modo aleatorio real (Fisher-Yates)** dentro de la cola activa (pista actual primero, sin repetir hasta completar ciclo).
  - Modos de repetición: `OFF`, `QUEUE`, `ONE`.
  - Acciones rápidas: Reproducir ahora, Reproducir siguiente, Añadir al final de la cola actual o de otra cola.
- **Verificación:** pruebas unitarias de `QueueManager` (múltiples colas, shuffle sin repeticiones, repeat, reorder).

## Fase 2: Reproducción base en segundo plano
- `PcmDecoder`:
  - Wrapper sobre `MediaExtractor` + `MediaCodec` que entrega PCM estéreo Float32 (con `seekTo` preciso y cancelación cooperativa por Coroutines).
- `AudioTrackOutput`:
  - Salida de audio con manejo de pausa, resume, flush al hacer seek y monitoreo de underruns.
- `PlaybackService`:
  - `ForegroundService` (`mediaPlayback`) + integración `MediaSession` para controles en notificación, pantalla de bloqueo y auriculares/Bluetooth.
  - Gestión de `AudioFocus` y evento `ACTION_AUDIO_BECOMING_NOISY` (pausa al desconectar audífonos).
  - Persistencia periódica de `positionMs` en la cola activa.
- **Verificación:** reproducir MP3 locales con pantalla apagada, buscar posición, cambiar pista y alternar colas sin cortes ni fugas.

## Fase 3: Interfaz estilo Musicolet (Jetpack Compose + Material 3)
Reglas obligatorias de UI: sin AI slop (sin tarjetas anidadas, sin pill-badge soup, sin degradados morados/rosas, sin micro-texto `< 12.sp`, sin iconos cliché ni emojis).
- **Pantalla principal con pestañas útiles:**
  - `Canciones` (lista compacta con título, artista, duración, menú contextual y acceso a ordenar).
  - `Carpetas` (navegación directa por carpetas del teléfono, igual que en Musicolet).
  - `Álbumes` y `Artistas`.
  - `Playlists` (crear, renombrar, eliminar, añadir/quitar/reordenar canciones y enviar a cola).
  - Barra de búsqueda integrada.
- **Mini-player persistente:** carátula, título, artista, botón Play/Pause, Siguiente y acceso rápido a la cola o al reproductor completo.
- **Pantalla de Cola:**
  - Selector superior para cambiar entre las múltiples colas o crear/renombrar/eliminar una cola.
  - Lista de pistas de la cola activa con indicador de pista en reproducción, reordenamiento, quitar elemento, botón de shuffle y vaciar cola.
- **Pantalla de Reproductor:**
  - Carátula, título, artista, álbum, barra de progreso con seek.
  - Controles de transporte: Anterior, Play/Pause, Siguiente, Shuffle (por cola) y Repeat.
  - Sección dedicada y limpia de **controles Karaoke / Separación vocal** (detallados en Fase 6).
- **Pantalla de Ajustes y Modelo IA:**
  - Estado y descarga/eliminación de `Spleeter 2-stems FP16`.
  - Preset de latencia/buffer por defecto.
  - Filtro de duración mínima de archivos / carpetas ocultas.
  - Acceso al panel de diagnóstico en vivo.
- **Verificación:** navegación fluida, permisos en Android 13/14+ y revisión visual contra `evitar-ai-slop-web`.

## Fase 4: Pipeline DSP semi-real en RAM (sin caché en disco)
Portado desde [offvocal](../offvocal/src/core/dsp):
- `StreamingStereoResampler`: remuestreo cúbico streaming hacia/desde `44100 Hz`.
- `MixedRadixFFT`: soporte para `2^a * 3^b * 5^c` (`2048`, `4096`, `5120`, `6144`).
- `StreamingSTFTAnalyzer` + `StreamingISTFTSynthesizer`: ventana Hann periódica y COLA overlap-add continuo (sin artefactos de borde).
- `StemRingBuffer`: buffer circular acotado en RAM para pares `(instrumental, vocals)` con sincronización segura entre productor (decode/IA) y consumidor (`AudioTrack`). Cero escritura a disco.
- `StereoFallbackSeparator`: Mid/Side con VAD espectral armónico con histéresis y protección percusiva (120–420 Hz y 5–12 kHz).
- `StemMixer`:
  - Modos: `Instrumental`, `Vocal Focus`, `Full Mix`.
  - Atenuación vocal `0%`–`100%` en pasos exactos de `5%`.
  - Soft-limiter en `-0.2 dBFS`.
- `StereoPitchShifter`: `-12` a `+12` semitonos sin alterar velocidad (bypass en `0 st`).
- Bypass directo de IA/STFT cuando `mode == Full Mix` y `pitch == 0` para ahorrar batería.
- Detección de silencio (`-60 dBFS` tras `1.5 s`).
- **Verificación:** pruebas unitarias en JVM (FFT, STFT/iSTFT round-trip, resampler, mixer, fallback, ring buffer y reset tras seek).

## Fase 5: Motor IA local (`Spleeter 2-stems FP16`)
- `ModelManager`:
  - Descarga HTTPS bajo demanda con allow-list (`huggingface.co`).
  - Descarga de los 2 archivos del modelo:
    - `accompaniment.fp16.onnx` (`d14cea55793cc531a5875f5f4da08207d1c5ab9292e8e0099a104eecb014fcc0`)
    - `vocals.fp16.onnx` (`24cef84aedcd1fe87c0b743ef3370ad34dc1fabf6c9014d6128a75a538c7b668`)
  - Validación obligatoria de tamaño mínimo y hash SHA-256 antes de mover el archivo temporal a la ruta final en `filesDir/models/`.
  - Progreso de descarga en tiempo real y opción para borrar el modelo.
- `SpleeterSeparatorEngine`:
  - Inferencia sobre `onnxruntime-android` (CPU/XNNPACK por defecto; NNAPI opcional experimental).
  - `nFft = 4096`, `hopLength = 1024`, `dimF = 1024`, `dimT = 512`.
  - Máscara Wiener, preservación de fase y sub-graves (`< 85 Hz`).
- Warm-up de arranque y medición real de RTF:
  - `SAFE_DUTY_CYCLE_RTF = 0.65`, `MAX_VIABLE_RTF = 0.92`.
  - Presets de *lookahead* en RAM: `short_delay` (~450 ms), `balanced` (~1.0 s), `light_cpu` (~2.0 s), `long_buffer` (~3.5–4.0 s).
  - Degradación escalonada automática por presets y, si no es sostenible, fallback automático al separador estéreo Mid/Side.
- **Verificación:** compilación, prueba de validación SHA-256 y prueba en dispositivo real midiendo RTF, uso de RAM y temperatura.

## Fase 6: Controles de karaoke, diagnóstico y pulido
- Integración completa de controles en `PlayerScreen` (y hoja desplegable rápida):
  - Selector de modo (`Full Mix`, `Instrumental`, `Vocal Focus`).
  - Slider de atenuación vocal (`0%`–`100%`, paso `5%`).
  - Control de tono (`-12` a `+12` semitonos, botón de reset a `0`).
  - Selector de preset de latencia/buffer.
  - Estado y descarga rápida del modelo IA si aún no está instalado.
- Panel de diagnóstico técnico: backend activo, RTF real, ocupación del buffer en RAM, uso de almacenamiento del modelo y motivos de fallback.
- Revisión final de UX, accesibilidad, rendimiento y documentación en `memory-bank/` y changelog.

---

## Mejoras opcionales posteriores (fuera del MVP)
- Migración de DSP (`FFT`, `STFT/iSTFT`, `StemRingBuffer`) a C++ vía NDK/JNI + Oboe si el profiling en móvil lo justifica.
- Soporte para letras locales `.lrc`.
- Modelo opcional `MDX-Net Compact` para dispositivos de gama alta.
- Exportación opcional de pista instrumental a `Music/OffVocal/` para abrirla desde Musicolet.
