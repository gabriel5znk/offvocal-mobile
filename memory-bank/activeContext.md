# Active Context: OffVocal Mobile

## Estado actual
- **Release #2 (`v0.2.0`) en cierre y publicación.**
- Repositorio público en GitHub: `https://github.com/gabriel5znk/offvocal-mobile` (remoto SSH `git@github.com:gabriel5znk/offvocal-mobile.git`, rama `main`, tag `v0.2.0`).
- [v0.2.0.md](../changelog/v0.2.0.md) cerrado como archivo inmutable y [unreleased.md](../changelog/unreleased.md) vaciado para el siguiente ciclo.
- **Firma propia de release activa** (`CN=gabriel5znk`, SHA-256 `364d63bc156b093bb4b9fa4dbd6a2dfaa653325aa87f61eeb529fe5da3e6f1f4`) mediante `keystore.properties` (ignorado por Git) y plantilla `keystore.properties.example`.
- **Soporte bilingüe (inglés y español)** activo en la app Android (`res/values/strings.xml` en inglés como respaldo universal, `res/values-es/strings.xml` en español, `AppLanguage` + `LocaleHelper` + selector en `SettingsScreen`) y en GitHub Pages (`docs/` con interruptor `EN`/`ES` y detección automática del navegador).
- GitHub Pages configurado con **GitHub Actions** ([pages.yml](../.github/workflows/pages.yml)) desplegando `docs/` (basado en el sistema **Charlie** de Refero en [DESIGN.md](../docs/DESIGN.md)) más la copia automática de `./app-release.apk`.
- Sitio público: `https://gabriel5znk.github.io/offvocal-mobile/`.
- Skill `gestion-de-releases` instalada en `.agents/skills/gestion-de-releases/`.

## Decisiones activas
- **Java para Gradle:** usar siempre `JAVA_HOME=/opt/jdk-21.0.7+6` en este entorno Linux (evita `SIGSEGV` de OpenJDK 17 Debian).
- **Enfoque de audio:** tiempo semi-real con `MediaExtractor` + `MediaCodec` + `StemRingBuffer` en RAM (hasta 8 s / ~5.6 MB, cero stems en disco).
- **Tensor y mezcla Spleeter FP16:** entrada 4D `[2, 1, 512, 1024]`, ring buffer complejo de 512 frames pre-inicializado, máscara Wiener (`beta = 1.25`), crossfade de 2 frames, preservación sub-graves (`65–95 Hz`) y extensión >11 kHz de platillos estéreo.
- **Aislamiento de recomposición:** nunca recolectar `viewModel.playbackState` en el nivel raíz de `MainActivity`; usar `currentTrackId` / `currentItemId` con `distinctUntilChanged()`.
- **Distribución de APK:** al publicar cualquier nuevo release en GitHub con el asset `app-release.apk`, `pages.yml` se dispara automáticamente y actualiza la descarga directa en GitHub Pages.
- **Nota de subida de assets en Releases:** al subir binarios en GitHub web usar el input `#releases-upload` (no `#fc-release_body`, que solo acepta adjuntos de Markdown).

## Próximos pasos (ciclo v0.2.0)
1. Verificar que el workflow `Deploy GitHub Pages` haya finalizado en verde y probar la descarga directa desde `https://gabriel5znk.github.io/offvocal-mobile/`.
2. Registrar cualquier nuevo cambio del siguiente ciclo exclusivamente en [unreleased.md](../changelog/unreleased.md).
3. Mejoras opcionales futuras: letras locales `.lrc`, drag-and-drop en cola, o migración de DSP a C++ (NDK/Oboe) si se requiere en gama baja.
4. Al publicar el próximo release (ej. `v0.1.1` o `v0.2.0`), subir el nuevo `app-release.apk` firmado con `CN=gabriel5znk` (requerirá desinstalar `v0.1.0` una sola vez en dispositivos donde se instaló la copia con firma debug).
