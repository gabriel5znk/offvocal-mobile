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

## Pendiente para futuros ciclos
- [ ] Mejoras opcionales futuras: letras locales `.lrc`, drag-and-drop en cola, o migración de DSP a C++ (NDK/Oboe) si se requiere.

## Problemas conocidos / Riesgos a vigilar
- **Rendimiento CPU / GC en tiempo real:** si en Kotlin puro hay cortes o presión del recolector de basura al correr `Spleeter` + STFT en dispositivos de gama media, considerar migrar el loop de DSP y el ring buffer a C++ (NDK/JNI + Oboe).
- **Compatibilidad NNAPI:** en varios SoCs Android, NNAPI falla o es más lento que CPU/XNNPACK para modelos FP16 con ops de audio; usar CPU/XNNPACK por defecto y tratar NNAPI como experimental.
- **Permisos en Android 13/14+:** probar solicitud en tiempo de ejecución de `READ_MEDIA_AUDIO`, `POST_NOTIFICATIONS` y `foregroundServiceType="mediaPlayback"`.
- **Sincronía seek + buffer:** al adelantar o retroceder la pista, asegurar limpieza atómica de `StemRingBuffer` y reinicio del estado de overlap-add del STFT para evitar chasquidos.
