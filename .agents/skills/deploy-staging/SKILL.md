---
name: deploy-staging
description: >-
  Flujo guiado para desplegar a Staging Nube (GHCR + OCI) mediante tags vX.Y.Z-rc.N o vX.Y.Z-staging.N.
  Usar siempre que el usuario diga "despliega a staging", "subir a staging", "sacar un rc" o similar.
---

# Despliegue a Staging Nube

Flujo sencillo y seguro para publicar en Staging disparando `.github/workflows/cd-staging.yml`.

## Regla de Oro
**NUNCA** ejecutar `git push` (de rama ni de tag) sin pedir y recibir autorización explícita del usuario en el turno actual.

## Pasos

1. **Verificar estado del repositorio:**
   - Revisar `git status`, rama actual (`release/sprint-X` o la rama confirmada), último commit y último tag existente (`git tag --sort=-v:refname | head -n 10`).
   - Confirmar que el árbol de trabajo esté limpio (sin cambios sin commitear).

2. **Gate pre-tag obligatorio (local):**
   - Ejecutar `./scripts/security/run-security-scan.sh --quick`.
   - Si falla, detenerse, informar el error y no crear ni pushear el tag.

3. **Proponer el tag y pedir autorización:**
   - Proponer el siguiente tag siguiendo el patrón de `cd-staging.yml`: `vX.Y.Z-rc.N` o `vX.Y.Z-staging.N` (ej. `v0.6.0-rc.1`).
   - Mostrar al usuario el resumen exacto:
     - Rama y commit SHA que se va a etiquetar.
     - Nombre del tag a crear.
     - Comandos que se ejecutarán (`git tag`, `git push origin <rama>`, `git push origin <tag>`).
   - **Esperar confirmación explícita del usuario.**

4. **Ejecutar push y monitorear:**
   - Tras la aprobación, crear el tag anotado (`git tag -a <tag> -m "staging: <tag>"`), pushear la rama (si hay commits pendientes) y pushear el tag (`git push origin <tag>`).
   - Monitorear el workflow `CD Staging` con el MCP/CLI de GitHub (`gh run list` / `gh run watch`) y reportar al usuario el resultado o cualquier fallo.
