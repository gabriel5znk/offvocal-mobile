# Project Brief: OffVocal Mobile

## Resumen
**OffVocal Mobile** es un reproductor de música local para Android (Kotlin + Gradle + Jetpack Compose + Material 3) inspirado en la utilidad y flujo de trabajo de **Musicolet**, que integra **separación vocal en tiempo semi-real 100% local** (basada en el motor de [offvocal](../offvocal)) sin almacenar pistas separadas en disco.

## Objetivos principales
1. **Reproductor local completo estilo Musicolet:**
   - Lectura de audio local (MP3 y formatos soportados por Android) mediante `MediaStore` sin duplicar archivos.
   - **Múltiples colas de reproducción independientes** (crear, cambiar, vaciar, renombrar/eliminar colas, recordando pista, posición, estado de shuffle y repeat por cola).
   - **Modo aleatorio real dentro de la cola** (barajado sin repetición prematura) y modos de repetición (desactivado, cola, pista).
   - **Playlists locales persistentes** (crear, renombrar, eliminar, agregar/quitar/reordenar canciones y enviar a una cola).
   - Navegación práctica de biblioteca: **Canciones**, **Carpetas**, **Álbumes**, **Artistas**, **Playlists** y **Búsqueda** instantánea.
2. **Separación vocal en tiempo semi-real sin gasto extra de almacenamiento:**
   - Procesamiento 100% local y privado en el dispositivo.
   - **Cero caché de stems en disco:** los stems (`instrumental` y `vocals`) viven únicamente en un *ring buffer* acotado en memoria RAM. El único almacenamiento persistente adicional es el archivo del modelo ONNX descargado bajo demanda.
   - Lectura adelantada (*lookahead*): al reproducir un archivo local, el decodificador avanza por delante del cursor para suavizar la inferencia y mantener estabilidad.
3. **Controles de karaoke en vivo:**
   - Modos: **Instrumental**, **Vocal Focus** y **Full Mix**.
   - Atenuación vocal: `0%` a `100%` en pasos exactos de `5%`.
   - Transposición de tono (*pitch shift*): `-12` a `+12` semitonos sin alterar la velocidad.
   - Presets de latencia/buffer y degradación automática anti-lag hacia fallback estéreo Mid/Side si el hardware no sostiene tiempo real.

## Alcance inicial (fuera de alcance del MVP)
- No se usa `AudioPlaybackCapture` ni `MediaProjection` para capturar audio de otras apps (limitación de Android sin root: impide silenciar la app original y bloquea apps con DRM/bloqueo de captura).
- No se exportan pistas separadas a disco en el MVP (se mantiene el enfoque de bajo almacenamiento).
- Sin nube, sin telemetría y sin cuentas de usuario.
- Sin letras sincronizadas (`.lrc`) ni ecualizador paramétrico avanzado en la primera versión (evaluables después).

## Criterios de éxito
- El usuario puede usar la app como su reproductor diario de MP3 locales con múltiples colas, shuffle real y playlists persistentes.
- Al activar el modo karaoke/instrumental, el audio se separa en tiempo semi-real usando `Spleeter 2-stems FP16` (o fallback estéreo automático en hardware limitado) sin cortes continuos y sin crear archivos temporales pesados.
- La interfaz es sobria, legible, densa en utilidad y libre de patrones visuales "AI slop".
