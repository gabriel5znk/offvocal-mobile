# Active Context: OffVocal Mobile

## Estado actual
- **Compilado con correcciones de bugs UI y funciones estilo Musicolet #5 (0 warnings, pruebas unitarias en verde).**
- Correcciones y mejoras aplicadas:
  1. **Menús de `...` y `⋮` dentro de carpetas/álbumes/artistas:** se eliminaron los `return` tempranos en `LibraryScreen` reemplazándolos por un `when` estructurado para que todos los diálogos (`actionTrack`, `actionGroup`, `infoTrack`, `showSortDialog`, `queuePickerTracks`, `playlistPickerTracks`) permanezcan siempre montados.
  2. **Botón `(i)` de información en `PlayerScreen`:** ahora abre `TrackInfoDialog` con metadatos completos de la pista (título, artista, álbum, duración, carpeta, tamaño, códec/frecuencia/bitrate/canales leídos vía `MediaExtractor` en `TrackAudioInfo.kt` y estado del motor IA).
  3. **Duración sin truncamiento en `TrackRow`:** `artist` usa `Modifier.weight(1f)` y la duración queda fija a la derecha.
  4. **Utilidades estilo Musicolet añadidas:** ordenación de biblioteca (`TrackSortOrder`), buscador inferior `"Buscar en esta lista..."` dentro de carpetas/álbumes/artistas, botón `...` en `PlayerScreen` (Ir a la cola, Agregar a cola/playlist, Información, Temporizador de apagado por minutos o al finalizar pista actual).
- Servidor HTTP local activo en `http://192.168.3.28:8000/app-debug.apk`.

## Decisiones activas
- **Java para Gradle:** usar siempre `JAVA_HOME=/opt/jdk-21.0.7+6` en este entorno Linux (evita `SIGSEGV` de OpenJDK 17 Debian).
- **Enfoque de audio:** tiempo semi-real con `MediaExtractor` + `MediaCodec` + `StemRingBuffer` en RAM (hasta 8 s / ~5.6 MB, cero stems en disco).
- **Aislamiento de recomposición:** nunca recolectar `viewModel.playbackState` en el nivel raíz de `MainActivity`; usar `currentTrackId` / `currentItemId` con `distinctUntilChanged()`.

## Próximos pasos inmediatos
1. Reinstalar la APK actualizada desde `http://192.168.3.28:8000/app-debug.apk` y validar la fluidez del scroll, el `FastScrollbar`, la preservación de posición al abrir/cerrar el reproductor y la nueva pantalla de Cola estilo Musicolet.
2. Evaluar mejoras futuras opcionales (drag-and-drop directo en cola, letras `.lrc` o versión release firmada).
