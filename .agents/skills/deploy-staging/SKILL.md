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

## Qué hace el pipeline (`TASK-1123`)

- Cada imagen se identifica por el contenido de su carpeta (`src-<hash>`). Solo se prueban y construyen los módulos que cambiaron o cuya imagen tiene una vulnerabilidad nueva; el resto reutiliza la misma imagen.
- Nada se publica si fallan las pruebas, la auditoría o Trivy.
- Al pasar el healthcheck, las tres imágenes quedan marcadas `verified-<tag>`. **Sin esa marca no se puede publicar en Producción.**
- Staging solo copia sus archivos al servidor y recarga el proxy sin recrearlo. Los cambios de `Caddyfile.cloud` se validan en el pipeline y se aplican al desplegar Producción. Si el fragmento de staging dependiera de un cambio nuevo de `Caddyfile.cloud`, hay que aplicarlo antes a mano en el servidor.
- Para forzar que se prueben y construyan los tres módulos: ejecutar `CD Staging` a mano con `force_rebuild`.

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
