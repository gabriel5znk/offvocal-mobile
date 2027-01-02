# OffVocal Mobile

Reproductor de música offline **open source**, liviano y 100 % gratuito para **Android (API 26+ / Android 8.0+)** construido con **Kotlin, Gradle y Jetpack Compose (Material 3)**. Pensado para funcionar tanto como reproductor diario sin distracciones (inspirado en el flujo de trabajo de **Musicolet**) como estudio de **separación vocal IA en tiempo semi-real 100 % local**.

- **Web oficial y descarga directa:** [gabriel5znk.github.io/offvocal-mobile](https://gabriel5znk.github.io/offvocal-mobile/)
- **Releases firmados:** [GitHub Releases](https://github.com/gabriel5znk/offvocal-mobile/releases)
- **Sin anuncios, sin telemetría, sin cuentas, sin modo pago y sin relleno social ni pestañas de "Descubrir".**

---

## Características principales

### Reproductor local diario (estilo Musicolet, 100 % desbloqueado)
- **Modo normal por defecto**: al instalar por primera vez reproduce en modo **Original** (paso directo sin procesamiento IA ni consumo extra de batería) y recuerda tu última selección si cambias a karaoke.
- **Carpetas nativas con subcarpetas (`OpenDocumentTree`)**: eliges tus directorios de música ordenados y se indexan automáticamente todas sus subcarpetas con audio, dejando fuera notas de voz y sonidos del sistema.
- **Multicolas automáticas independientes (Room)**: reproducir otra carpeta, álbum, artista, lista o búsqueda abre o reutiliza su propia cola guardando pista, posición exacta en milisegundos, repetición y orden aleatorio Fisher-Yates (hasta 20 colas).
- **Gestión fluida de colas y listas**: arrastre táctil (`drag-and-drop`) en colas y playlists, selección múltiple por pulsación larga en Canciones, Carpetas, Álbumes, Artistas y Colas, opción *Poner como siguiente*, eliminación de duplicados y diálogo unificado de listas (agregar/quitar con estado de pertenencia y creación en el sitio).
- **Portadas exactas y multiartista inteligente**: carga de carátulas por archivo (evitando colisiones de `album_id` en MediaStore), visor de portada en pantalla completa con descarga a `Pictures/OffVocal` y separación inteligente de múltiples artistas sin dividir nombres de bandas.
- **Migración desde Musicolet y respaldos abiertos**:
  - Importación directa de respaldos `.zip` de Musicolet (listas `.mpl` cifradas, recuentos de `DB_SONGS_LOG` e historial mensual `PCs_M_YYYY.m` y anual `PCs_Y_YYYY`).
  - Importación/exportación de listas `.m3u` / `.m3u8` e importación de `.mpl` sueltos.
  - Respaldo y restauración completa de OffVocal en formato **JSON abierto** (listas, favoritas, recuentos, historial y ajustes).
- **Estadísticas locales y recaps compartibles**: historial en SQLite con umbral anti-saltos de 30 segundos, filtros (7 días, Por mes, Por año, Todo), vista previa y exportación/compartición de imágenes PNG (`1080x1520`) con las portadas de tu top 5 de canciones, además de exportación de datos en **JSON** y **CSV**.
- **Widget personalizable y controles del sistema**: pantalla nativa de configuración del widget sobre tu fondo de pantalla real (tema Claro, Oscuro, Sistema o Adaptativo por portada, transparencia `0%–100%`, forma cápsula/redondeada y toggles de portada, karaoke y favoritas), más botón configurable de modo karaoke en la notificación y pantalla de bloqueo.
- **Utilidades de reproducción**: letras locales `.lrc` sincronizadas e ID3v2 incrustadas, bucle A–B, crossfade (`0–6 s`), nivelación suave de volumen, temporizador de apagado (minutos, fin de pista o número de canciones) e información técnica de archivo vía `MediaExtractor`.

### Separación vocal en tiempo semi-real (100 % local en RAM)
- **Sin caché de stems en disco**: decodificación (`MediaExtractor` + `MediaCodec`) con lectura adelantada hacia un `StemRingBuffer` acotado en RAM (hasta 8 s / ~5.6 MB). El único archivo persistente es el modelo ONNX opcional (`~38 MB`).
- **Motor neuronal `Spleeter 2-stems FP16`**: descargado bajo demanda desde `huggingface.co` con verificación obligatoria **SHA-256**, ejecutado localmente sobre `onnxruntime-android` con STFT/iSTFT continuo, máscara Wiener suave (`beta = 1.25`), crossfade entre inferencias, preservación de subgraves (`65–95 Hz`) y extensión >11 kHz de platillos estéreo.
- **Auto-calibración RTF y respaldo estéreo**: mide el rendimiento en el dispositivo y selecciona el margen de búfer adecuado; si la CPU no sostiene IA en tiempo real, cambia automáticamente a separación estéreo Mid/Side.
- **Controles de karaoke en vivo**: modos **Original**, **Instrumental** y **Solo voz** (reducción `0%–100%`), transposición de tono (`-12` a `+12` semitonos) y velocidad independiente (`0.5x–2.0x`).

---

## Arquitectura del proyecto

```text
app/src/main/java/com/znk/offvocal/
├── audio/
│   ├── ai/          # SpleeterSeparatorEngine (ONNX Runtime [2, 1, 512, 1024])
│   ├── decode/      # PcmDecoder (MediaExtractor + MediaCodec -> Float32 estéreo)
│   ├── dsp/         # MixedRadixFFT, StreamingSTFT/ISTFT, Resampler, StereoFallbackSeparator, StereoPitchShifter
│   ├── output/      # AudioTrackOutput (PCM_FLOAT con fallback automático a PCM_16BIT)
│   ├── pipeline/    # PlaybackController, StemRingBuffer (RAM) y StemMixer
│   └── service/     # PlaybackService (ForegroundService + MediaSessionCompat + AudioFocus + acciones de widget/notificación)
├── data/
│   ├── db/          # Room v3 (queues, queue_items, playlists, playlist_items, favorite_tracks, track_stats, play_history)
│   ├── library/     # MediaStoreRepository, TrackArtworkLoader, BackupAndPlaylistIo, MusicoletBackupImporter, ListeningStatsEngine, RecapImageRenderer, LyricsLoader
│   ├── models/      # ModelCatalog y ModelManager (descarga HTTPS + verificación SHA-256)
│   └── prefs/       # PreferencesRepository (DataStore)
├── domain/
│   ├── model/       # Contratos de dominio y estados de reproducción
│   └── queue/       # QueueManager y ShufflePlanner (Fisher-Yates)
├── i18n/            # LocaleHelper (inglés por defecto + español)
└── ui/
    ├── theme/       # Tema oscuro OLED Material 3
    ├── components/  # TrackRow, FastScrollbar, MiniPlayerBar, PlaylistMembershipDialog, QueuePickerDialog, TrackInfoDialog
    ├── screens/     # LibraryScreen, QueueScreen, PlaylistsScreen, PlayerScreen, StatsScreen, SettingsScreen
    └── widget/      # OffVocalWidgetProvider y WidgetConfigActivity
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

1. Ejecutar pruebas unitarias JVM:

```bash
./gradlew testDebugUnitTest
```

2. Compilar el APK de depuración (`com.znk.offvocal.debug`, instalable junto a la release):

```bash
./gradlew assembleDebug
```

3. Compilar el APK de producción firmado (requiere `keystore.properties` o variables `OFFVOCAL_KEYSTORE_*`; ver [keystore.properties.example](keystore.properties.example)):

```bash
./gradlew assembleRelease
```

El APK release optimizado con `abiFilters` (`arm64-v8a`, `armeabi-v7a`) y R8 pesa `~33 MB` y queda en `app/build/outputs/apk/release/app-release.apk`.

---

## Stack tecnológico

- **Lenguaje**: Kotlin 2.0
- **UI**: Jetpack Compose + Material 3 + Coil
- **Persistencia**: Room v3 (KSP) + DataStore Preferences
- **Inferencia IA**: `onnxruntime-android` (Spleeter 2-stems FP16)
- **Audio**: `MediaExtractor`, `MediaCodec`, `AudioTrack`, `MediaSessionCompat`
- **Build**: Gradle 8.10.2 (Kotlin DSL + Version Catalog)

---

## Licencia y autoría

Proyecto desarrollado por **gabriel5znk** (`offvocal-mobile`), inspirado en el proyecto hermano [offvocal](https://github.com/gabriel5znk/offvocal).
Los modelos preentrenados descargados bajo demanda pertenecen a sus respectivos autores y licencias originales (Spleeter / sherpa-onnx).
