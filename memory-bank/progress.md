# Progress: OffVocal Mobile

## Completado
- [x] Instalación de skills y rules en `.agents/` (`modern-web-guidance`, `android-cli`, `evitar-ai-slop-web`, `memory-bank.md`, `control-de-versiones-y-changelog.md`).
- [x] Actualización de `evitar-ai-slop-web` para cubrir también interfaces Android (Jetpack Compose, XML/Views, Material 3).
- [x] Análisis técnico del proyecto hermano [offvocal](../offvocal) y estudio de viabilidad Android.
- [x] Creación del Memory Bank inicial y del plan de implementación ([plan.md](../plan.md)).
- [x] **Fase 0:** Proyecto Kotlin + Gradle KTS + Jetpack Compose + Material 3 + Gradle Wrapper `8.10.2` compilado (`assembleDebug`).
- [x] **Fase 1:** `MediaStoreRepository`, Room DB (`queues`, `queue_items`, `playlists`, `playlist_items`), `PreferencesRepository`, `QueueManager` (múltiples colas + Fisher-Yates shuffle) y `PlaylistRepository`.
- [x] **Fase 2:** `PcmDecoder`, `AudioTrackOutput`, `PlaybackController` y `PlaybackService` (`MediaSessionCompat`, notificación y `AudioFocus`).
- [x] **Fase 3:** UI estilo Musicolet (`LibraryScreen`, `QueueScreen`, `PlaylistsScreen`, `PlayerScreen`, `SettingsScreen`, `MiniPlayerBar`) alineada con `evitar-ai-slop-web`.
- [x] **Fase 4:** Pipeline DSP semi-real en RAM (`MixedRadixFFT`, `StreamingSTFTAnalyzer`/`StreamingISTFTSynthesizer`, `StreamingStereoResampler`, `StereoFallbackSeparator`, `StereoPitchShifter`, `StemRingBuffer`, `StemMixer`).
- [x] **Fase 5:** `ModelManager` (descarga HTTPS + SHA-256) y `SpleeterSeparatorEngine` (`onnxruntime-android` + warm-up RTF + degradación automática).
- [x] **Fase 6 (base):** Controles de karaoke, panel de diagnóstico técnico en `PlayerScreen` y pruebas unitarias JVM (`ShufflePlannerTest`, `DspPipelineTest`) pasando.
- [x] **Corrección post-prueba #1:** Solucionada autopausa por `AudioFocusRequest` duplicado en `PlaybackService`, aislado ciclo de vida de `PcmDecoder`, añadido fallback `PCM_16BIT` en `AudioTrackOutput`, implementado selector persistente de carpetas de música, corregido contraste oscuro + `statusBarsPadding` + sliders y limpiadas advertencias de iconos deprecados (0 warnings).
- [x] **Corrección post-prueba #2:** Corregido tensor 4D `[2, 1, 512, 1024]` + `FloatBuffer` + ring buffer pre-inicializado + máscara Wiener completa de `SpleeterSeparatorEngine`, auto-selección de preset RTF y selector nativo de carpetas del sistema (`OpenDocumentTree`) con inclusión recursiva de subcarpetas (`FolderPathMatcherTest` en verde). Confirmado funcionando en dispositivo físico.
- [x] **Pulido UX y rendimiento #3:** Aislamiento de recomposición (`positionMs` solo en `MiniPlayerBar`/`PlayerOverlay`), downsampling en Coil, `FastScrollbar` con burbuja flotante, preservación exacta de scroll y búsqueda con `BackHandler`, orden real aleatorio en Cola y rediseño de `QueueScreen` estilo Musicolet.
- [x] **Pulido visual estilo Musicolet #4:** Paleta OLED `#0A0B0D`, `CompactBottomBar` con indicador superior, `PlayerScreen` con portada grande y `-10s`/`+10s`, cuadrícula de 3 columnas en Álbumes, menú de acciones por carpeta (aleatorio y reproducir, reproducir siguiente, encolar), listas inteligentes en Playlists e historial de búsqueda persistente.
- [x] **Corrección y utilidades Musicolet #5:** Solucionados diálogos bloqueados por `return` temprano en `LibraryScreen`, diálogo real de Información de la canción (`TrackInfoDialog` + `TrackAudioInfo`), duración fija sin corte en `TrackRow`, ordenación de biblioteca (`TrackSortOrder`), buscador dentro de carpetas/álbumes y menú `...` + Temporizador de apagado en `PlayerScreen`.
- [x] **Release `v0.1.0` y GitHub Pages automatizado:** `changelog/v0.1.0.md` cerrado, `app-release.apk` (`83M`) compilado y publicado en GitHub Releases (`v0.1.0`, asset verificado con HTTP 302 en `releases/latest/download/app-release.apk`), `.github/workflows/pages.yml` + `docs/app.js` configurados para descarga directa actualizada automáticamente en cada release y skill `gestion-de-releases` instalada en `.agents/skills/`.
- [x] **Documentación pública:** `README.md`, `.gitignore` y sitio de portafolio en `docs/` (`index.html`, `styles.css`, `app.js`, `DESIGN.md`, `.nojekyll`) publicados en GitHub (`https://gabriel5znk.github.io/offvocal-mobile/`).

- [x] **Firma de release propia:** Keystore PKCS12 generado en `/home/zinko/keystores/offvocal-release.jks` (`CN=gabriel5znk`, alias `offvocal`), `keystore.properties` local (ignorado por Git, `chmod 600`), `keystore.properties.example` y `app/build.gradle.kts` actualizados con soporte para variables de entorno; `app-release.apk` verificado con `apksigner`.
- [x] **Internacionalización inglés/español (app + web):** `values/strings.xml` (EN predeterminado) y `values-es/strings.xml` (ES) con 211 cadenas y 6 plurales, `AppLanguage` + `LocaleHelper` + selector en `SettingsScreen`, localización de servicio/notificaciones y `PlaybackController`, `LocaleHelperTest` y conmutador accesible `EN`/`ES` en `docs/` con detección del idioma del sistema y respaldo a inglés.

- [x] **Release `v0.2.0`:** `versionCode = 2`, `versionName = "0.2.0"`, `changelog/v0.2.0.md` cerrado, `app-release.apk` firmado con `CN=gabriel5znk` y publicado en GitHub Releases; verificado en vivo en GitHub Pages (`86 530 901` bytes).
- [x] **Blindaje de despliegue GitHub Pages:** regla `v*` añadida en `Settings -> Environments -> github-pages`, `pages.yml` endurecido (checkout de `main` en eventos `release`, validación `PK` + tamaño y generación de `apk-meta.json`) y `docs/app.js` actualizado para no servir nunca un APK local desactualizado.
- [x] **Release `v0.2.1` (hotfix):** `versionCode = 3`, `versionName = "0.2.1"`, `changelog/v0.2.1.md` cerrado; corregido crash inmediato al abrir por `LocalActivityResultRegistryOwner` / `LocalOnBackPressedDispatcherOwner` en `MainActivity.kt` y publicado el APK firmado en GitHub Releases.
- [x] **Pulido integral estilo Musicolet #6 (en `unreleased.md`):**
  - Corrección definitiva de portadas y metadatos (`TrackArtworkFetcher` por archivo + `LibraryGroupingHelper` inmune a colisiones de `albumId` + hidratación viva en colas y listas + portada en notificación/MediaSession).
  - Migración Room v1→v2 (`queues.sourceKey`, `favorite_tracks`, `track_stats`).
  - Multicolas automáticas por origen (carpeta, álbum, artista, lista, búsqueda, todas las canciones) con guardado de posición y tope de 20 colas.
  - Drag-and-drop funcional en `QueueScreen` y `PlaylistsScreen`, opción "Poner como siguiente en la cola" y eliminación de duplicados.
  - `PlaylistMembershipDialog` estilo Musicolet (Agregar/Eliminar con checkboxes, estado de pertenencia y creación inline de lista) + `QueuePickerDialog` con creación inline + selección múltiple + compartir + ir a álbum/artista/carpeta.
  - Listas inteligentes ampliadas (Favoritas, Más escuchadas, Reproducidas recientemente, Agregadas recientemente, Todas las canciones).
  - Velocidad de reproducción (`0.5x–2.0x`), bucle A–B, lector de letras locales (`.lrc` sincronizadas + ID3v2 `USLT`), temporizador por canciones y `PlayerScreen` libre de jerga técnica (estabilidad en lenguaje claro y datos técnicos plegados en Ajustes).
  - Pruebas unitarias nuevas (`LibraryGroupingHelperTest`, `LyricsParserTest`, `ShufflePlannerTest`) y paridad EN/ES (`260` cadenas, `9` plurales).
- [x] **Pulido diario, estadísticas/recap y exportación #7 (en `unreleased.md`):**
  - Portada más grande en `PlayerScreen` + visor en pantalla completa con descarga directa a galería (`Pictures/OffVocal`) sin pérdida de calidad.
  - Controles de Tono y Velocidad replegados tras un botón compacto (`Tono / Velocidad`) que muestra valores activos cuando están modificados.
  - Corrección de `shareTracks` (`findActivity()` / `FLAG_ACTIVITY_NEW_TASK` + `ClipData`) para compartir archivos de audio desde el contexto localizado.
  - Selección múltiple por pulsación larga extendida a Carpetas, Álbumes y Artistas además de Canciones.
  - Auditoría y mejora del historial de reproducciones: migración Room v2→v3 (`play_history` con metadatos inmutables, `listenedMs`, `completed`, `separationMode`), umbral anti-saltos de 30 s (50% en pistas cortas), pantalla `StatsScreen` (7d / 30d / año / todo) y exportación en JSON y CSV vía `CreateDocument`.
  - Pruebas `ListeningStatsEngineTest` en verde y paridad EN/ES (`288` cadenas, `13` plurales).
  - Configurado `applicationIdSuffix = ".debug"` y `OffVocal Debug` según `android-build-guard`.
- [x] **Optimización de tamaño y funciones de reproductor completo #8 (en `unreleased.md`):**
  - `abiFilters` (`arm64-v8a`, `armeabi-v7a`) y R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) reduciendo `app-release.apk` a `33.5 MB` (`~22–25 MB` instalados en 64-bit).
  - Importar/exportar listas `.m3u`/`.m3u8` (compatibles con Musicolet) y respaldo/restauración completa en JSON abierto (listas, favoritas, recuentos, historial y ajustes).
  - Botón configurable de karaoke en notificación y pantalla de bloqueo (`PlaybackStateCompat.CustomAction` + `NotificationCompat.Action`).
  - Widget adaptable en pantalla de inicio (`OffVocalWidgetProvider`: diseño compacto `4x1` y expandido `4x2+` con portada, controles y botón karaoke).
  - Recaps por mes pasado y por año en `StatsScreen` con generador de imagen PNG (`1080×1350`) para guardar en galería o compartir vía `FileProvider`.
  - Funciones tipo Musicolet Pro gratuitas: soporte multi-artista inteligente (`ArtistSplitter`), crossfade (2/4/6 s) y nivelación suave de volumen.
  - 25 pruebas unitarias en verde (`BackupAndMultiArtistTest`, `ListeningStatsEngineTest`, etc.) y paridad EN/ES (`321` cadenas, `13` plurales).
- [x] **Compatibilidad con respaldos `.zip`/`.mpl` de Musicolet, rediseño de widget y corrección táctil en colas #9 (en `unreleased.md`):**
  - Importador de respaldos `.zip` y playlists `.mpl` de Musicolet (`MusicoletBackupImporter.kt`): descifrado Blowfish, normalización de rutas SAF/`COL_LOGPATH`, importación de listas, `DB_SONGS_LOG` y estadísticas `PCs_M_YYYY.m`/`PCs_Y_YYYY` con inserción por lotes en Room.
  - Vista previa en pantalla completa en `StatsScreen` para la imagen PNG del resumen mensual/anual antes de elegir Descargar o Compartir.
  - Rediseño integral del widget (`OffVocalWidgetProvider.kt` + `offvocal_widget_info.xml` `minHeight=40dp`): fila única `4x1` estilo cápsula/barra con botón play/pausa sobre portada sin texto recortado, modo `4x2+` limpio, color adaptativo por portada / Oscuro / Claro, opacidad `0%–100%`, esquinas cápsula/redondeadas, botón karaoke opcional y vista previa en tiempo real en `SettingsScreen`.
  - Actividad nativa de configuración del widget (`WidgetConfigActivity` + `android:configure` + `widgetFeatures="reconfigurable"` + `Theme.OffVocalWidgetConfig` sobre el fondo de pantalla real): vista previa en vivo, tema (Claro / Oscuro / Sistema / Adaptativo a portada), transparencia `0%–100%`, forma cápsula/redondeada, y toggles de portada, botón karaoke y favoritas (`ACTION_TOGGLE_FAVORITE`); `SettingsScreen` simplificado con botón directo a esa pantalla.
  - Drag-and-drop definitivamente estabilizado en `QueueScreen` y `PlaylistsScreen` moviendo `pointerInput` al `Box` padre estacionario con `userScrollEnabled = draggedItemId == null` y aislando `combinedClickable` fuera del manejador izquierdo (resuelve la cancelación a <0.5s al cambiar la cadena de modificadores de la fila).
  - 27 pruebas unitarias en verde (incluyendo verificación explícita de modo por defecto `SeparationMode.FULL_MIX` en primera instalación) y paridad EN/ES (`337` cadenas, `13` plurales).
- [x] **Sitio `docs/` actualizado con SEO, GEO, AEO y LLMO #10 (en `unreleased.md`):**
  - Renovados `docs/index.html`, `docs/styles.css` y `docs/app.js` (67 claves EN/ES verificadas) con propuesta completa de reproductor diario + karaoke local, acordeón FAQ nativo y JSON-LD (`WebSite`, `SoftwareApplication`, `FAQPage`).
  - Añadidos `docs/llms.txt`, `docs/llms-full.txt`, `docs/robots.txt` y `docs/sitemap.xml` para indexación por buscadores y agentes de IA en GitHub Pages.

- [x] **Release `v0.3.0` (`versionCode = 4`):** `changelog/v0.3.0.md` cerrado, `README.md` y `docs/` renovados, APK release firmado (`~33.5 MB`) y publicación en GitHub Releases.

## Pendiente para futuros ciclos
- [ ] Prueba en dispositivo físico y preparación de release (`v0.3.0`) cuando el usuario lo indique.
- [ ] Mejoras opcionales futuras: importación/exportación `.m3u` o migración de DSP a C++ (NDK/Oboe) si se requiere en gama baja.

## Problemas conocidos / Riesgos a vigilar
- **Rendimiento CPU / GC en tiempo real:** si en Kotlin puro hay cortes o presión del recolector de basura al correr `Spleeter` + STFT en dispositivos de gama media, considerar migrar el loop de DSP y el ring buffer a C++ (NDK/JNI + Oboe).
- **Compatibilidad NNAPI:** en varios SoCs Android, NNAPI falla o es más lento que CPU/XNNPACK para modelos FP16 con ops de audio; usar CPU/XNNPACK por defecto y tratar NNAPI como experimental.
- **Permisos en Android 13/14+:** probar solicitud en tiempo de ejecución de `READ_MEDIA_AUDIO`, `POST_NOTIFICATIONS` y `foregroundServiceType="mediaPlayback"`.
- **Sincronía seek + buffer:** al adelantar o retroceder la pista, asegurar limpieza atómica de `StemRingBuffer` y reinicio del estado de overlap-add del STFT para evitar chasquidos.
