---
name: "evitar-ai-slop-web"
description: "Prohíbe patrones visuales, de layout, tipografía, iconografía, copy y datos considerados 'AI slop' al diseñar, generar o revisar interfaces web y de apps Android (Jetpack Compose, XML/Views, Material 3). Úsala cuando se cree, edite o audite UI, landing pages, pantallas móviles o frontend."
---

# Evitar AI Slop en Diseño Web y Android

## Qué hago
Establezco una lista estricta de antipatrones visuales, estructurales, tipográficos y de contenido asociados al diseño genérico generado por IA ("AI slop") que deben evitarse al crear, modificar o revisar interfaces tanto web como de aplicaciones Android.

## Cuándo usarme
- Al diseñar o maquetar landing pages, sitios corporativos, portafolios o aplicaciones web.
- Al diseñar o implementar pantallas, componentes y navegación en apps Android (Jetpack Compose, XML/Views, Material 3).
- Al generar o refactorizar componentes de UI (HTML, CSS, Tailwind, React, Kotlin/Compose, XML, etc.).
- Al auditar o revisar una página web o pantalla Android existente para detectar y eliminar estética genérica o artificial.

## Antipatrones prohibidos

### Layout, Hero y Pantallas de Inicio
- **Full-viewport centred hero / Onboarding genérico:** Sección hero con `min-height: 100vh` (o `100dvh`) o pantalla de bienvenida/inicio en Android (`fillMaxSize()`) con todo el contenido (título, subtítulo, icono grande, CTA) centrado en un solo eje.
- **Dead Center:** Composición en la que todo el contenido de la página o pantalla está centrado (`Alignment.CenterHorizontally` / `text-align: center`), sin ejes alternativos ni alineación a la izquierda/inicio para texto largo o datos.
- **The Three-Card Trick / 3-column feature grid:** Fila de tres tarjetas de características idénticas (icono arriba, título, descripción) —o una secuencia monótona de tarjetas iguales en `LazyColumn`/`Row`— como estructura por defecto para mostrar funcionalidades o métricas.
- **Metronome Sections:** Ritmo vertical uniforme en todas las secciones o bloques (`Spacer(16.dp)` / `padding` idéntico entre todo), sin variación en el espaciado que ayude a jerarquizar y agrupar el contenido.

### Tarjetas y Contenedores
- **Side-stripe card / Side-tab accent border:** Tarjeta con un borde de color grueso (`4px`–`6px` / `4.dp`–`6.dp`) en uno de sus lados, generalmente el izquierdo/inicio.
- **Card-in-card / Box-in-a-Box:** Contenedor con borde o superficie elevada (`Card`, `Surface`, `OutlinedCard`) que a su vez contiene otras tarjetas en su interior, creando anidamiento visual sin una razón semántica clara. En Android, abusar de `Card` para envolver cada elemento de una lista en lugar de usar divisores, espaciado y contraste tipográfico.
- **One Radius to Rule Them All:** Uso del mismo valor de radio (`border-radius` / `RoundedCornerShape`) para todos los elementos: botones, tarjetas, inputs, bottom sheets, modales e imágenes (por ejemplo, `rounded-2xl` / `16px` / `16.dp` en todo).

### Badges, Pills y Etiquetas
- **Pill badge / Capsule badge:** Cualquier etiqueta, estado o chip de texto dentro de un contenedor con forma de cápsula (`border-radius: 9999px`, `rounded-full` o `CircleShape` / `RoundedCornerShape(50)`).
- **Pill-badge soup / Skittles Status:** Inflación de pills o chips (`AssistChip`, `SuggestionChip`, `Badge` en Compose) en la que una tarjeta o pantalla muestra múltiples etiquetas de distintos colores brillantes, haciendo que el color pierda significado.

### Superficies y Efectos
- **Purple-gradient hero / The v0 Gradient:** Fondo de sección hero, cabecera, botón principal o splash en Android con un degradado de morado a azul o rosa (`linear-gradient`, `Brush.linearGradient`).
- **Glassmorphism / Frosted Everything:** Uso indiscriminado de paneles translúcidos con desenfoque de fondo (`backdrop-blur` en web, `Modifier.blur` / `RenderEffect` en Android) o fondos semitransparentes sobre formas borrosas sin una justificación funcional clara.
- **Generic diffuse shadow (`shadow-lg`, elevación plana):** Aplicación de la misma sombra suave y difusa (`shadow-lg` en web, mismo `shadowElevation` o `elevation` en cada `Card`/`Surface` en Android) a todos los contenedores, sin variar la elevación tonal o de sombra según la jerarquía del componente.

### Tipografía
- **The 10px Squint / Sub-legible micro-type:** Etiquetas o textos auxiliares con tamaños de fuente muy pequeños (`9px`–`11px` en web o `< 12.sp` en Android), difíciles de leer, usados para simular jerarquía en lugar de recurrir al peso, opacidad controlada o color.

### Iconografía e Imágenes
- **The Sparkle Tax / AI-cliché iconography:** Uso del icono de destellos (`Sparkles`, `Icons.Default.AutoAwesome`) o de un conjunto de iconos cliché (varita mágica, bot, cerebro, CPU) para etiquetar cualquier función "de IA".
- **The Emoji Reflex:** Uso de emojis (p. ej. destellos o rayos) como si fueran iconos en listas de características, botones, barras de navegación o `BottomNavigation` / `NavigationBar`.
- **Faked testimonials with faked avatars:** Testimonios, reseñas o perfiles con avatares genéricos (como los de DiceBear) y nombres claramente inventados (p. ej. "John D., CEO at Acme").

### Copy y Datos
- **Build the Future of ___:** Titular aspiracional y vago que podría aplicar a cualquier competidor del sector.
- **Lorem Shipsum:** Uso de texto de relleno (`Lorem ipsum`) o marcadores de posición en lugar de contenido real.
- **"Jane Doe" effect:** Nombres, números, canciones, artistas o métricas genéricas o artificialmente perfectas (p. ej. "John Doe", "99.99%", "Acme") en lugar de información específica y realista.

## Criterio de verificación
Antes de dar por terminada una interfaz web o una pantalla Android:
1. Revisar el código y la composición visual contra cada categoría de la lista anterior.
2. Si se detecta alguno de estos patrones, reemplazarlo por una solución con jerarquía, espaciado, radios, elevación, tipografía y contenido reales y diferenciados.
3. En Android, priorizar los componentes y tokens semánticos nativos de Material 3 cuando aporten estructura clara (sin anidar tarjetas innecesariamente ni llenar la pantalla de chips de colores).
4. Si falta contenido real (copy, métricas, datos de prueba o testimonios), solicitarlo al usuario o usar un estado vacío explícito en lugar de inventar placeholders genéricos.
