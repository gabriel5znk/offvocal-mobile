---
name: android-build-guard
description: Verifica la configuración de applicationIdSuffix en debug y la firma real en release antes de ejecutar cualquier compilación de Android con Gradle. Usar siempre antes de correr comandos como assembleDebug, installDebug, assembleRelease, bundleRelease o similares.
---

# Android Build Guard

Ejecuta estas verificaciones **antes** de lanzar cualquier comando de compilación o empaquetado de Gradle (`./gradlew`). No ejecutes el build si una validación crítica falla.

## 1. Detectar el tipo de compilación y el archivo de Gradle

1. Identifica si la tarea solicitada es de tipo **debug** (`assembleDebug`, `installDebug`, `testDebug`, etc.) o **release** (`assembleRelease`, `bundleRelease`, `publish*`, etc.).
2. Ubica el archivo de configuración del módulo principal: `app/build.gradle.kts` (Kotlin DSL) o `app/build.gradle` (Groovy). Si el proyecto es multimódulo, revisa el módulo que aplica el plugin `com.android.application`.

---

## 2. Reglas previas a compilaciones `debug`

Objetivo: permitir instalar y probar versiones en desarrollo junto a la versión de producción sin conflictos de firma.

1. **Verificar `applicationIdSuffix`:**
   - Revisa el bloque `buildTypes { debug { ... } }`.
   - Comprueba si ya existe `applicationIdSuffix = ".debug"` (Kotlin DSL) o `applicationIdSuffix ".debug"` (Groovy).
   - Si ya está configurado, continúa con la compilación.

2. **Chequeo de Firebase antes de modificar:**
   - Si falta `applicationIdSuffix`, busca si existe `app/google-services.json` (o variantes en `app/src/`).
   - Si existe, revisa los `package_name` declarados dentro de `client_info.android_client_info`.
   - Si el paquete terminado en `.debug` **no** está registrado en `google-services.json`, **detente y avisa al usuario** antes de editar `build.gradle`, ya que agregar el sufijo romperá la compilación de Google Services.

3. **Configurar automáticamente (si no hay conflicto):**
   - Agrega dentro de `buildTypes.debug`:
     - `applicationIdSuffix = ".debug"` (o `applicationIdSuffix ".debug"` en Groovy).
     - `versionNameSuffix = "-debug"` (opcional, si no existe).
   - Verifica si ya existe un mecanismo para diferenciar el nombre visible de la app en debug (`resValue` o `manifestPlaceholders`). Si no existe, sugiere agregarlo sin sobreescribir `strings.xml` destructivamente.
   - Informa brevemente el cambio realizado antes de correr Gradle.

---

## 3. Reglas previas a compilaciones `release`

Objetivo: garantizar que ninguna compilación de producción salga sin firmar o firmada con la clave genérica de debug.

1. **Verificar `signingConfig` en `buildTypes.release`:**
   - Confirma que el bloque `release` declara explícitamente un `signingConfig`.
   - **Bloqueo obligatorio:** Rechaza la compilación si `release` usa:
     - `signingConfigs.debug` o `signingConfigs.getByName("debug")`
     - Cualquier ruta que apunte a `debug.keystore`
     - Ningún `signingConfig` (lo que produciría un APK/AAB sin firmar)

2. **Validar la existencia de la clave y credenciales:**
   - Inspecciona el bloque `signingConfigs.release` para ver de dónde lee `storeFile`, `storePassword`, `keyAlias` y `keyPassword` (por ejemplo: `keystore.properties`, `local.properties`, `gradle.properties` o variables de entorno).
   - Comprueba que:
     - El archivo de propiedades o las variables de entorno requeridas existen y no están vacíos.
     - El archivo `.jks` o `.keystore` referenciado por `storeFile` **existe realmente en disco** en la ruta resuelta.

3. **Política de fallo estricto:**
   - Si cualquiera de las comprobaciones anteriores falla, **aborta inmediatamente** sin ejecutar `./gradlew`.
   - Reporta exactamente qué falta (ej. *"Falta `keystore.properties`"*, *"No se encontró el archivo `release.jks` en la ruta indicada"*, *"El bloque `release` apunta a `signingConfigs.debug`"*).
   - Nunca sustituyas una firma de release faltante por la firma de debug para "hacer que compile".

---

## 4. Restricciones de seguridad

- Nunca imprimas en logs ni en respuestas los valores de `storePassword` o `keyPassword`. Solo reporta si están presentes o ausentes.
- Nunca hardcodees contraseñas ni rutas absolutas personales dentro de `build.gradle` / `build.gradle.kts`.
- Si `keystore.properties` o el archivo `.jks`/`.keystore` existen dentro del repositorio, verifica que estén listados en `.gitignore`; si no lo están, advierte al usuario antes de continuar.