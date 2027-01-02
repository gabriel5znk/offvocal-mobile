# Tech Context: OffVocal Mobile

## Entorno detectado
- **Sistema operativo:** Linux
- **Java:** Usar `JAVA_HOME=/opt/jdk-21.0.7+6` para Gradle (el OpenJDK `17.0.21.1` de Debian sufrió un `SIGSEGV` nativo en `LinkResolver::runtime_resolve_virtual_method` al ejecutar el daemon).
- **Android SDK:** `/home/zinko/Android/Sdk` (`platforms/android-34`, `platforms/android-35`, `build-tools/34.0.0`, `35.0.0`, `35.0.1`).
- **Directorio del proyecto:** `/home/zinko/publico/offvocal-mobile`
- **Repositorio GitHub:** `https://github.com/gabriel5znk/offvocal-mobile` (SSH: `git@github.com:gabriel5znk/offvocal-mobile.git`, tag actual: `v0.3.0`, `versionCode = 4`)
- **GitHub Pages:** `https://gabriel5znk.github.io/offvocal-mobile/` (desplegado por `.github/workflows/pages.yml` con validación de APK y `apk-meta.json`; etiquetas `v*` habilitadas en el entorno `github-pages`).
- **Firma de release:** keystore PKCS12 local en `/home/zinko/keystores/offvocal-release.jks` (alias `offvocal`, `CN=gabriel5znk`, SHA-256 `364d63bc156b093bb4b9fa4dbd6a2dfaa653325aa87f61eeb529fe5da3e6f1f4`), credenciales locales en `keystore.properties` (ignorado por Git, `chmod 600`) o variables de entorno `OFFVOCAL_KEYSTORE_*` (plantilla en `keystore.properties.example`).

## Stack y dependencias planificadas
- **Lenguaje:** Kotlin (JDK 17 target)
- **Build:** Gradle (Kotlin DSL: `build.gradle.kts`, `settings.gradle.kts`, `libs.versions.toml`) + Gradle Wrapper (`./gradlew`).
- **SDK targets:**
  - `minSdk = 26` (Android 8.0)
  - `targetSdk = 35` / `compileSdk = 35` (se validará contra las plataformas instaladas en `/home/zinko/Android/Sdk` antes de fijar versión exacta).
- **UI:** Jetpack Compose + Material 3 + Navigation Compose + Coil (para carátulas `content://` de álbumes).
- **Persistencia:** Room (SQLite) con KSP + DataStore Preferences (para preferencias globales de audio/karaoke).
- **Asincronía:** Kotlin Coroutines + `StateFlow` + dispatchers dedicados para decodificación, inferencia y salida de audio.
- **IA / Inferencia local:** `com.microsoft.onnxruntime:onnxruntime-android` (iniciando con CPU/XNNPACK; NNAPI como opción experimental por compatibilidad desigual entre SoCs).
- **Audio:**
  - Lectura de biblioteca: `MediaStore.Audio.Media`.
  - Decodificación local: `MediaExtractor` + `MediaCodec` (PCM 16-bit o Float32 estéreo -> resampleo a `44100 Hz`).
  - Salida: `AudioTrack` (streaming PCM baja/media latencia).
  - Servicio en segundo plano: `androidx.media3:media3-session` (o `MediaSessionCompat` + `ForegroundService` con `foregroundServiceType="mediaPlayback"`).
  - **Optimización futura opcional:** mover STFT/iSTFT y `StemRingBuffer` a C++ vía NDK/JNI + Oboe si el profiling en dispositivo real muestra presión de GC o exceso de CPU en Kotlin puro.

## Permisos Android necesarios
- `READ_MEDIA_AUDIO` (Android 13+ / API 33+) y `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`).
- `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (Android 14+ / API 34+).
- `POST_NOTIFICATIONS` (Android 13+ / API 33+, opcional para mostrar controles de notificación).
- `INTERNET` (exclusivamente para descarga bajo demanda del modelo ONNX desde Hugging Face con allow-list de host y verificación SHA-256).
- `WAKE_LOCK` (para reproducción continua con pantalla apagada).

## Restricciones y convenciones
- Regla global: no ejecutar comandos `git` sin autorización explícita; sin emojis en código, UI ni documentación.
- Regla visual: cumplir [SKILL.md](../.agents/skills/evitar-ai-slop-web/SKILL.md) en todas las pantallas de Compose.
- **Internacionalización:** Android string resources con inglés como respaldo universal (`app/src/main/res/values/strings.xml`) y español (`app/src/main/res/values-es/strings.xml`), paridad de `337` cadenas y `13` plurales; `docs/app.js` con diccionario `EN`/`ES` persistido en `localStorage`.
- Referencia del proyecto hermano: `/home/zinko/publico/offvocal`.
- Cambios futuros de código deben registrarse en changelog según `.agents/rules/control-de-versiones-y-changelog.md`.
