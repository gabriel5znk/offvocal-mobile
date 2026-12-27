# Product Context: OffVocal Mobile

## Por qué existe
El usuario escucha su música descargada en formato MP3 desde **Musicolet** y ya cuenta con la extensión de navegador **OffVocal** para atenuar o quitar la voz en tiempo real. Necesita llevar esa misma capacidad de karaoke local a Android, combinándola con la experiencia práctica y directa de un reproductor offline estilo Musicolet, sin duplicar sus archivos ni llenar el almacenamiento del teléfono con copias instrumentales.

## Problemas que resuelve
1. **Evita las restricciones de Android para audio externo:** al ser el propio reproductor de los archivos locales, se elimina por completo el audio original superpuesto, los permisos de captura de pantalla y los bloqueos de DRM.
2. **Ahorra almacenamiento:** en lugar de pre-procesar y guardar gigabytes de stems WAV/FLAC/MP3, procesa en tiempo semi-real usando un buffer circular en RAM. Solo ocupa espacio el modelo ONNX (`~36–40 MB` para `Spleeter 2-stems FP16`).
3. **Mantiene el flujo de Musicolet:** quienes escuchan música offline valoran las carpetas, las múltiples colas independientes (por ejemplo, una cola para escuchar normal, otra para karaoke o una para un álbum) y un shuffle confiable dentro de la cola.

## Flujos de usuario esperados
1. **Explorar biblioteca:** abrir la app y navegar entre `Canciones`, `Carpetas`, `Álbumes`, `Artistas` o `Playlists`, o filtrar con la búsqueda rápida.
2. **Gestionar colas:** enviar una canción, carpeta, álbum o playlist a la cola actual, añadirla como "reproducir siguiente" o crear/cambiar a otra cola independiente sin perder el progreso de la anterior.
3. **Reproducir con controles de karaoke:** desde la pantalla de reproductor (o el mini-player inferior), alternar entre `Full Mix`, `Instrumental` y `Vocal Focus`, ajustar la atenuación de voz (`0%`–`100%` cada `5%`), mover el tono (`-12` a `+12` semitonos) y elegir preset de latencia/buffer.
4. **Descargar el modelo bajo demanda:** si el usuario activa separación IA por primera vez, la app informa el tamaño exacto, descarga el modelo por HTTPS con verificación SHA-256 y lo almacena en `filesDir`. Mientras tanto, el fallback estéreo Mid/Side permite usar la función inmediatamente.
5. **Reproducción en segundo plano:** controles en notificación del sistema y pantalla de bloqueo con `MediaSession`, manteniendo vivo el servicio mientras haya audio activo.
6. **Idioma configurable (inglés / español):** detección automática según el idioma del sistema (inglés por defecto para cualquier idioma distinto del español) con selector en Ajustes de la app y conmutador `EN`/`ES` en GitHub Pages.

## Principios de UX y diseño visual
- Seguir estrictamente las directrices de [SKILL.md](../.agents/skills/evitar-ai-slop-web/SKILL.md) (sin AI slop en Android/Compose).
- Priorizar claridad, contraste, alineación a la izquierda en listas y textos, jerarquía tipográfica real y uso sobrio de Material 3.
- Evitar tarjetas anidadas (`Card` dentro de `Card`), abuso de chips/pills de colores, degradados morados/rosas, sombras idénticas en todo, micro-texto `< 12.sp` e iconos cliché.
- Listas densas pero cómodas de tocar (`>= 48.dp` de altura de contacto) separadas por divisores sutiles y espaciado diferenciado.
