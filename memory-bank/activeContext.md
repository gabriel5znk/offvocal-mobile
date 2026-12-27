# Active Context: OffVocal Mobile

## Estado actual
- **Release #3 (`v0.2.1`) en cierre y publicación.**
- Repositorio público en GitHub: `https://github.com/gabriel5znk/offvocal-mobile` (remoto SSH `git@github.com:gabriel5znk/offvocal-mobile.git`, rama `main`, tag `v0.2.1`).
- [v0.2.1.md](../changelog/v0.2.1.md) cerrado como archivo inmutable (`versionCode = 3`, `versionName = "0.2.1"`): corrige el crash al iniciar en `v0.2.0` (`LocalActivityResultRegistryOwner` + `LocalOnBackPressedDispatcherOwner` en `MainActivity`) y consolida el blindaje de `pages.yml` + `apk-meta.json`.
- **Firma propia de release activa** (`CN=gabriel5znk`, SHA-256 `364d63bc156b093bb4b9fa4dbd6a2dfaa653325aa87f61eeb529fe5da3e6f1f4`) mediante `keystore.properties` (ignorado por Git) y plantilla `keystore.properties.example`.
- **Soporte bilingüe (inglés y español)** activo en la app Android (`res/values/strings.xml` en inglés como respaldo universal, `res/values-es/strings.xml` en español, `AppLanguage` + `LocaleHelper` + selector en `SettingsScreen`) y en GitHub Pages (`docs/` con interruptor `EN`/`ES` y detección automática del navegador).
- GitHub Pages desplegado en `https://gabriel5znk.github.io/offvocal-mobile/` sirviendo el APK firmado de `v0.2.0` (`86 530 901` bytes verificados en vivo).
- Endurecimiento de [pages.yml](../.github/workflows/pages.yml) y [app.js](../docs/app.js) listo para subir: `checkout` de `main` en eventos `release`, validación de cabecera `PK` + tamaño, generación de `apk-meta.json` y respaldo automático al binario de GitHub Releases si el APK local de Pages está desactualizado.
- Etiquetas `v*` habilitadas en **Settings → Environments → `github-pages` → Deployment branches and tags**.
- Skill `gestion-de-releases` instalada en `.agents/skills/gestion-de-releases/`.

## Decisiones activas
- **Java para Gradle:** usar siempre `JAVA_HOME=/opt/jdk-21.0.7+6` en este entorno Linux (evita `SIGSEGV` de OpenJDK 17 Debian).
- **Enfoque de audio:** tiempo semi-real con `MediaExtractor` + `MediaCodec` + `StemRingBuffer` en RAM (hasta 8 s / ~5.6 MB, cero stems en disco).
- **Tensor y mezcla Spleeter FP16:** entrada 4D `[2, 1, 512, 1024]`, ring buffer complejo de 512 frames pre-inicializado, máscara Wiener (`beta = 1.25`), crossfade de 2 frames, preservación sub-graves (`65–95 Hz`) y extensión >11 kHz de platillos estéreo.
- **Aislamiento de recomposición:** nunca recolectar `viewModel.playbackState` en el nivel raíz de `MainActivity`; usar `currentTrackId` / `currentItemId` con `distinctUntilChanged()`.
- **Distribución de APK:** al publicar cualquier nuevo release en GitHub con el asset `app-release.apk`, `pages.yml` se dispara automáticamente (etiquetas `v*` permitidas en el entorno `github-pages`), hace checkout de `main`, descarga y valida el APK (`PK` + tamaño) y genera `apk-meta.json`. En el cliente, `docs/app.js` solo enlaza a `./app-release.apk` si coincide en tag y tamaño con el último release publicado; si va por detrás o hay caché obsoleta, redirige directamente al binario del último release.
- **Nota de subida de assets en Releases:** al subir binarios en GitHub web usar el input `#releases-upload` (no `#fc-release_body`, que solo acepta adjuntos de Markdown).

## Próximos pasos (siguiente ciclo)
1. Confirmar el despliegue automático de `pages.yml` con `apk-meta.json` tras el push actual.
2. Registrar cualquier nuevo cambio del siguiente ciclo exclusivamente en [unreleased.md](../changelog/unreleased.md).
3. Mejoras opcionales futuras: letras locales `.lrc`, drag-and-drop en cola, o migración de DSP a C++ (NDK/Oboe) si se requiere en gama baja.
