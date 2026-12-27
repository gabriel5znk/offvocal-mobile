---
name: "gestion-de-releases"
description: "Gestiona el cierre de una versión (major, minor o patch), genera el archivo inmutable changelog/vX.Y.Z.md a partir de changelog/unreleased.md y el Memory Bank, y actualiza la fuente única de verdad de versión. Usar cuando el usuario pida preparar un release, sacar versión, cerrar versión, bumpear versión o ejecutar /release."
---

# Gestor de Releases y Versionado

## Qué hago
Consolido los cambios acumulados en `changelog/unreleased.md` junto con el contexto del Memory Bank para proponer la siguiente versión semántica (`MAJOR.MINOR.PATCH`), generar el archivo de changelog inmutable de esa versión, actualizar la fuente única de verdad y dejar el buzón limpio para el siguiente ciclo, todo sin usar comandos de `git`.

## Cuándo usarme
- Cuando el usuario indique explícitamente que desea cerrar una versión, hacer un release o usar `/release`.
- Cuando se haya acumulado un bloque de cambios en `changelog/unreleased.md` y se requiera actualizar el `version_id` del proyecto antes de desplegar.

## Instrucciones

### Paso 1: Lectura y diagnóstico (sin escribir aún)
1. Leer la versión actual desde la fuente única de verdad del proyecto (ej. `VERSION`, `package.json` o `pyproject.toml`).
2. Leer el contenido completo de `changelog/unreleased.md` y, si está disponible, el estado actual en el `activeContext` del Memory Bank para validar que no falte ningún cambio importante.
3. Si `changelog/unreleased.md` está vacío, detener el proceso e informar al usuario que no hay cambios pendientes para versionar.
4. Determinar el incremento de versión usando este criterio exacto:
   - **MAJOR** (`X.0.0`): si existe al menos un cambio `[breaking]` (rompe compatibilidad, cambio de API o migración obligatoria).
   - **MINOR** (`0.X.0`): si hay cambios `[feat]` retrocompatibles y ningún `[breaking]`.
   - **PATCH** (`0.0.X`): si solo hay `[fix]`, `[perf]` o `[refactor]` que corrigen o mejoran comportamiento existente.
   - Si solo hay `[docs]` o `[chore]`, preguntar al usuario si desea omitir el release o registrar un `patch` de mantenimiento.

### Paso 2: Propuesta y confirmación del usuario
Presentar al usuario un resumen breve con:
- Versión actual → Nueva versión propuesta (`vX.Y.Z`).
- Justificación en una línea del tipo de bump elegido.
- Borrador agrupado del contenido que irá en `changelog/vX.Y.Z.md` (secciones: *Breaking Changes*, *Features*, *Fixes*, *Otros*).
- **Esperar confirmación explícita del usuario** antes de modificar cualquier archivo.

### Paso 3: Aplicación atómica del release
Una vez confirmado por el usuario:
1. Crear el nuevo archivo inmutable `changelog/vX.Y.Z.md` con la fecha actual y las notas aprobadas.
2. Actualizar **únicamente** la fuente única de verdad con el nuevo `version_id` (`X.Y.Z`).
3. Vaciar `changelog/unreleased.md` dejándolo listo para el siguiente ciclo (conservando solo el encabezado base si lo tuviera).
4. Actualizar el Memory Bank si corresponde registrar la nueva versión activa.
5. Indicar al usuario que los archivos están listos para que él supervise los cambios y ejecute manualmente su `git commit`, `git tag vX.Y.Z` y `git push`.
