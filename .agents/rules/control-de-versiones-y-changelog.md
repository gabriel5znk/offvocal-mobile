---
trigger: model_decision
description: "Aplicar al finalizar tareas de código, features, correcciones o refactors para registrar cambios en el changelog sin ejecutar comandos de git ni alterar versiones manualmente."
globs: "*"
---

# Control de Versiones y Registro en Changelog

## Contexto
Mantener un registro trazable y consistente de los cambios del proyecto sin depender de comandos de `git` y garantizando una fuente única de verdad para el identificador de versión (`version_id`).

## Directrices
- Al completar una tarea funcional, corrección o mejora relevante, agregar **únicamente** una nueva línea al final de `changelog/unreleased.md` (modo *append-only*).
- Usar siempre el formato estricto de una línea: `- [tipo] Descripción clara del cambio (YYYY-MM-DD)`, donde `[tipo]` sea uno de: `feat`, `fix`, `perf`, `refactor`, `breaking`, `docs`, `chore`.
- Referenciar siempre el identificador de versión desde la fuente única de verdad del proyecto (ej. `package.json`, `pyproject.toml`, `VERSION` o la constante central definida en la configuración).

## Restricciones
- **No** ejecutar comandos de `git` (`git log`, `git diff`, `git commit`, `git push`, `git tag`, etc.) para gestionar versiones o changelogs.
- **No** editar, reordenar ni borrar líneas existentes en `changelog/unreleased.md`.
- **No** modificar ningún archivo histórico inmutable (`changelog/v*.md`).
- **No** incrementar el número de versión ni editar el archivo central de versión durante tareas normales de desarrollo; eso solo se realiza al invocar explícitamente la skill `gestion-de-releases`.
- **No** hardcodear strings de versión en la UI, lógica de negocio o endpoints.
