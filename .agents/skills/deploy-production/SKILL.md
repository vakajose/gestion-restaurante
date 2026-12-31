---
name: deploy-production
description: >-
  Flujo guiado para promover a Producción mediante Pull Request hacia main (con GitHub MCP/gh CLI)
  y tag SemVer final vX.Y.Z. Usar siempre que el usuario diga "subimos a producción", "despliega a producción",
  "publicar release" o similar.
---

# Despliegue a Producción

Flujo sencillo y seguro para publicar en Producción disparando `.github/workflows/cd-production.yml`.

## Regla de Oro
- **Prohibido** hacer push directo a `main`.
- **NUNCA** ejecutar `git push`, crear/mergear un PR ni pushear el tag final sin pedir y recibir autorización explícita del usuario en cada hito crítico.

## Qué hace el pipeline (`TASK-1123`)

- **No construye ni repite pruebas.** Toma las imágenes `verified-vX.Y.Z-rc.N` del `rc` de la misma versión, las vuelve a escanear con Trivy y las re-etiqueta sin reconstruir (mismo digest).
- Exige que `backend/`, `frontend/`, `backoffice-frontend/` y `docker/` sean idénticos entre ese `rc` y el tag final (los `.md` de `docker/` no cuentan). Si difieren, o Trivy halla una vulnerabilidad nueva, falla y hay que sacar un `rc` nuevo.
- **Redesplegar o volver atrás:** ejecutar `CD Production Release` a mano con `version=vX.Y.Z` ya publicada. No revierte migraciones de base de datos.

## Pasos

1. **Verificar estado y rama de release:**
   - Confirmar `git status` limpio, rama actual (`release/sprint-X`), último commit y último tag (`git tag --sort=-v:refname | head -n 10`).
   - Verificar que haya un `vX.Y.Z-rc.N` de **la misma versión** con `CD Staging` en verde (job `Mark images as verified in staging`), y que no haya cambios posteriores en el código ni en `docker/`: `git diff --stat vX.Y.Z-rc.N HEAD -- backend frontend backoffice-frontend docker`.

2. **Gate pre-tag obligatorio (local):**
   - Ejecutar `./scripts/security/run-security-scan.sh --quick`.
   - Si falla, detenerse e informar antes de continuar.

3. **Pedir autorización para abrir el Pull Request hacia `main`:**
   - Mostrar rama origen (`release/sprint-X`), rama destino (`main`), versión SemVer objetivo (`vX.Y.Z` sin sufijo `-rc`/`-staging`) y resumen de commits.
   - **Esperar confirmación explícita del usuario.**

4. **Push de rama y Pull Request (GitHub MCP / `gh`):**
   - Pushear la rama de release (`git push origin <rama>`).
   - Crear el PR hacia `main` usando las herramientas de GitHub (`gh pr create --base main --head <rama> ...` o el MCP de GitHub si está disponible).
   - Monitorear los checks de CI (`gh pr checks --watch`) y reportar el enlace y estado al usuario.

5. **Merge del PR y Tag SemVer final (con autorización):**
   - Cuando el CI esté en verde, **pedir confirmación** antes de mergear el PR (o esperar a que el usuario lo apruebe/mergee en GitHub).
   - Con el commit ya integrado en `main` (`git checkout main && git pull origin main`), **pedir confirmación** para crear y pushear el tag final `vX.Y.Z` (sin sufijos `-rc`/`-staging`).
   - Recordar que `cd-production.yml` exige aprobación manual en el Environment `production` de GitHub.

6. **Monitoreo hasta publicación:**
   - Seguir el estado de `CD Production Release` (`gh run list` / `gh run watch`) hasta confirmar que el despliegue finalice en verde.
