# AGENTS.md - Protocolo Operativo Maestro para Antigravity

## 1. Alcance y Stack Real (3 Aplicaciones)
- **Host / OS:** WSL2 sobre Linux Fedora (`dnf`); cliente local `psql` para diagnósticos PostgreSQL.
- **Backend (`backend/`):** Java 25 LTS (Amazon Corretto), Spring Boot 4.1.x, Spring Modulith 2.1.x, PostgreSQL 19, Flyway (consultar última migración en `backend/src/main/resources/db/migration/`), Maven.
- **ERP Multi-Vertical (`frontend/`):** Angular 22 (`provideZonelessChangeDetection()`, `ReactiveFormsModule` / `FormsModule` con Signals, Standalone Components), Design System v3.1 (4 familias / 8 temas `60-30-10`: Tecton, Forest, Océano, Burdeos; SVG offline `<app-icon>`), Dexie.js (`PENDING` | `SYNCED` | `FAILED`).
- **Backoffice SaaS (`backoffice-frontend/`):** React 19 LTS, TypeScript, Vite, React Router, Tailwind CSS 3.4, Lucide React, Vitest + React Testing Library.
- **Aislamiento Multi-Tenant y Plataforma:** Toda entidad operativa exige `tenant_id` (UUID) y `branch_id` (UUID) vía `TenantContextHolder` (JWT). El plano plataforma (`modules.backoffice`) opera segregado por audiencia JWT `platform-backoffice`.

## 2. Reglas Arquitectónicas y Gobernanza Inviolable (SSOT)
> Las especificaciones detalladas, ejemplos y topologías residen en [`.agents/rules/`](.agents/rules/) y [`.agents/skills/`](.agents/skills/) sin duplicación.

1. **Límites Modulares (Spring Modulith & DAL):**
   - La suite debe verificar `ApplicationModules.of(RestaurantApplication.class).verify()`.
   - Prohibido inyectar repositorios de otros módulos o de `core`; consumir exclusivamente interfaces `.api` o eventos.
   - **Hexagonal estricta** (`domain` / `application` / `infrastructure`) en todo código nuevo; el existente se migra gradualmente al trabajar en su módulo, **siempre consultándolo antes con el ingeniero** (§12 de `architectural-governance.md`).
   - En frontend ERP, aislar Dexie.js (`RestaurantPosDb` / `appDb`) tras repositorios DAL.
   - Referencias: [architectural-governance.md](.agents/rules/architectural-governance.md) y [spring-modulith-patterns](.agents/skills/spring-modulith-patterns/SKILL.md).
2. **Eventos Asíncronos Desacoplados:**
   - `modules.pos` publica `OrderPaidEvent` y `OrderCancelledEvent`.
   - `modules.inventory`, `modules.finance` y `modules.backoffice` (`BackofficeTelemetryListener`) los consumen vía `@ApplicationModuleListener` (más `@EventListener` síncrono para tracking ACID de gracia).
3. **Offline-First POS (`ADR-0003`):**
   - Persistir mutaciones localmente en Dexie (`client_transaction_id` idempotente, `syncStatus = 'PENDING'`) antes de invocar la API.
   - Referencia: [offline-dexie-sync](.agents/skills/offline-dexie-sync/SKILL.md).
4. **Fechas y Zonas Horarias (`ADR-0006`):**
   - Fechas calendario puras: `DATE` (PG) / `LocalDate` (Java) / `"YYYY-MM-DD"` (JSON/TS) y `dd/MM/yyyy` (UI).
   - Timestamps transaccionales: `TIMESTAMPTZ` (PG) / `Instant` (Java) / ISO UTC con `Z`; cortes diarios convertidos a `branches.timezone` (default `'America/La_Paz'`).
   - Referencia: [datetime-standard](.agents/skills/datetime-standard/SKILL.md).
5. **SDD-SDLC 4 Fases (`ADR-0007`):**
   - Todo cambio de alcance, modelo de datos o contrato `.api` cumple: Fase 1 (Análisis) $\rightarrow$ Fase 2 (Spec-First) $\rightarrow$ Fase 3 (Construcción) $\rightarrow$ Fase 4 (Sync-Always).
   - Solo *hotfixes* o ajustes triviales usan Fast-Track (Fase 4 obligatoria en el mismo commit).
   - Referencia: [sdd-architecture-diagramming](.agents/skills/sdd-architecture-diagramming/SKILL.md).
6. **Co-Diseño Interactivo Obligatorio en Fases 1 y 2:**
   - Análisis y diseño son sesiones colaborativas (**Proponer $\rightarrow$ Discutir $\rightarrow$ Definir $\rightarrow$ Confirmar**).
   - Prohibido congelar ADRs, diagramas o specs unilateralmente sin validación explícita del usuario (salvo orden directa en el prompt).
7. **Dependencias Externas y Anti-Duplicación Visual:**
   - Investigar librerías maduras vs alternativa propia (impacto en bundle) antes de añadir dependencias.
   - Reutilizar primitivos compartidos en `frontend/src/app/shared/components/ui/` y `backoffice-frontend/src/components/`.
   - **Design System v3 obligatorio en toda la UI** (chips en Topbar, drawer relativo por defecto) y prototipos siempre en el proyecto Stitch `PowerFit Gym POS & Attendance` (o su alternativa autorizada `TectonERP`), salvo indicación explícita del usuario.
   - Referencias: [architectural-governance.md](.agents/rules/architectural-governance.md) y [design-governance.md](.agents/rules/design-governance.md).
8. **Sincronización Autónoma (`doc-architect`) y Diagramas de Manuales (`/diagram-design`):**
   - Al concluir cualquier implementación, actualizar sistemáticamente `docs/tasks.md` (`[x]`), `docs/project/product_backlog/`, `docs/project/sprints/`, diagramas técnicos Mermaid en `docs/project/architecture/`, `docs/sdd/`, `docs/backoffice/`, manuales y `docs/testing/inventario_de_pruebas.md`.
   - **Documentación para Usuario Final (`docs/manuals/` y Wiki In-App `/help/wiki`, `/platform/wiki`):** Organizada por **flujos y módulos de uso** en lenguaje **100% no técnico** (prohibido citar clases, tablas, migraciones, endpoints, DTOs o ADRs), utilizando **`/diagram-design`** (HTML/SVG/PNG editoriales + guía clara paso a paso) y reemplazando progresivamente los Mermaid existentes al actualizar un manual. Se actualiza **solo** cuando nace o cambia un flujo visible para el usuario (nunca por tareas puramente técnicas de infra, caché o estrés). Mermaid permanece únicamente para arquitectura técnica SDD (`docs/project/architecture/`).
   - Referencia: [multi-agent-squad-protocol.md](.agents/rules/multi-agent-squad-protocol.md).
9. **Gobernanza de Testing (`ADR-0017` + V-Model + `/ub-mode`):**
   - Combinar la **Pirámide de 4 Niveles** (Dominio, Componentes, Integración Modulith, E2E Playwright POM en `frontend/e2e/`) con el **V-Model** y el skill **`/ub-mode`** (*First Make it Work $\rightarrow$ Then Make it Right $\rightarrow$ Follow Practice*) de forma obligatoria en cada nueva funcionalidad, modificación, tarea rápida o hotfix.
   - Aplicar **TDD honesto estricto (`Red → Green → Refactor`)**: leer `ub-mode/SKILL.md` antes de modificar código, escribir primero el test que falla por la razón esperada, verificar el fallo en rojo, implementar el cambio mínimo que lo hace pasar y refactorizar. Probar **comportamiento observable** y **prohibir pruebas falsas/tautológicas** (pruebas que pasarían aunque el código devolviera vacío). *(Excepción obligatoria sobre `/ub-mode`: `git push` sigue estrictamente prohibido sin orden explícita del usuario).*
   - Prohibido `waitForTimeout()`/`sleep()` en E2E y cerrar tareas sin catalogar pruebas en [inventario_de_pruebas.md](docs/testing/inventario_de_pruebas.md).
   - Referencia: [testing-governance.md](.agents/rules/testing-governance.md).
10. **Protocolo Obligatorio de Cierre Atómico por Tarea (Incluye Tareas Rápidas y Hotfixes — SIN EXCEPCIONES):**
   - **Nunca saltar este cierre**, incluso cuando el usuario pida una tarea rápida, un ajuste estético, un seeder o un hotfix en medio de la conversación:
     1. **Verificar en verde** todos los quality gates aplicables (`mvn test`/`spotbugs`, `npm run lint`/`test`/`build`).
     2. **Registrar inmediatamente la tarea en `docs/tasks.md`** (creando un nuevo `TASK-XXX` o `BUG-XXX` si surgió ad-hoc y marcándolo `[x]`) y actualizar `docs/testing/inventario_de_pruebas.md` si cambió el conteo o cobertura de pruebas.
     3. **Ejecutar `git commit` local atómico automáticamente al finalizar la tarea** (staging selectivo solo de los archivos de esa tarea, usando *Conventional Commits* e incluyendo el ID `TASK-XXX`/`BUG-XXX`), dejando el árbol de trabajo limpio antes de entregar la respuesta final — manteniendo **estrictamente prohibido `git push`** sin orden directa del usuario.
     4. **Archivado al Cierre de Sprint / Versión Mayor:** Al cerrar un sprint o cortar `vX.Y.0`, archivar inmediatamente `docs/tasks.md` en `docs/project/sprints/sprint_XX_backlog.md`, sincronizar `docs/project/product_backlog/` y reiniciar `docs/tasks.md` limpio para el siguiente sprint (evitando tableros inflados).
11. **Corte de Alcance y Casos No Especificados:**
   - Al detectar un caso que la tarea no define, **marcarlo explícitamente** y presentarlo al usuario con: qué pasa, qué tan crítico es (alto, medio o bajo, y por qué), alternativas y una recomendación.
   - Al menos una alternativa debe ser un **workaround** sin funcionalidad nueva: procedimiento manual, aviso en pantalla, restricción temporal, configuración existente, valor por defecto u otro.
   - **PROHIBIDO** inferir la solución o ampliar la tarea para cubrirlo. Decide el usuario. Si elige una funcionalidad nueva, va como `TASK-XXX` propia, sin retrasar lo ya planificado del sprint.
   - Mientras decide, seguir con el resto de la tarea. Detenerse solo si el caso la bloquea o afecta dinero, seguridad o algo irreversible.
   - Registrar el caso y lo decidido en la especificación o en la tarea de `docs/tasks.md`.

## 3. Git Flow, 4 Ambientes, Worktrees y Quality Gates
- **Ramas y Tags (`ci.yml`, `cd-staging.yml`, `cd-production.yml`):**
  1. **Desarrollo (`dev`):** `feat/<modulo>-<tarea>` $\rightarrow$ PR hacia `develop`. El CI corre en PRs hacia `develop`, `release/**`, `main`, `workflow_dispatch` y como verificación previa de CD Staging (0 ejecuciones automáticas en push directo a `feat/*`, `develop` o `main`).
  2. **Testing Local (`testing-local`):** `release/sprint-X` sobre `docker/docker-compose.testing-local.yml`.
  3. **Staging Nube (`staging`):** Tags `vX.Y.Z-rc.N` o `vX.Y.Z-staging.N` disparan `cd-staging.yml` (prueba y construye solo los módulos que cambiaron, `linux/arm64` + Trivy + GHCR + OCI, y marca las imágenes `verified-<tag>`).
  4. **Producción (`prod`):** PR `release/sprint-X` $\rightarrow$ `main` + tag final `vX.Y.Z` (dispara `cd-production.yml` con aprobación manual). Producción **no reconstruye**: promueve las imágenes `verified` de un `rc` de la misma versión con código y `docker/` idénticos. Prohibido *push* directo a `main`.
- **Congelamiento de Release (`RC Freeze`), Short Releases y Gate Pre-Tag:**
  - Priorizar **releases cortos y funcionales** (*short releases*): al etiquetar `vX.Y.Z-rc.1`, la rama entra en congelamiento funcional — solo entran correcciones P0 de release, CI/CD o seguridad (nuevas features pasan al siguiente sprint).
  - Antes de emitir cualquier tag `-rc.N` o `vX.Y.Z`, ejecutar `./scripts/security/run-security-scan.sh --quick` en local.
  - **Prevención de falsos positivos Gitleaks:** no nombrar constantes no secretas (claves de `localStorage`, preferencias UI, IDs) con sufijos `*_KEY`, `*_SECRET` o `*_TOKEN`; usar `*_STORAGE_ID`, `*_PREF_ID` o `*_NAME`.
- **Anti-Colisión Multi-Agente:**
  - **Flyway dinámico:** Preasignar `V(N+1)` secuencial consultando la última migración en `backend/src/main/resources/db/migration/`; nunca modificar migraciones ya aplicadas.
  - **Worktrees:** Los subagentes de construcción operan en worktrees aislados de Antigravity (`Workspace: "branch"` o `"share"`) acotados a su módulo/app; orquestación y `doc-architect` operan en el workspace principal.
- **Commits Atómicos y `git push`:**
  - **Commit local atómico obligatorio al concluir cada tarea** (incluyendo tareas rápidas y hotfixes), tras actualizar `docs/tasks.md` y pasar los quality gates, usando Conventional Commits (`feat:`, `fix:`, `test:`, `docs:`, `refactor:`).
  - **PROHIBIDO ejecutar `git push` autónomo** sin orden directa y explícita del usuario.
- **Comandos de Calidad Obligatorios (`.github/workflows/ci.yml`):**
  - **Backend:** `cd backend && ./mvnw clean test` (y `./mvnw -B clean test spotbugs:check -Psecurity`)
  - **ERP Frontend:** `cd frontend && npm run lint && npm test -- --watch=false` (y `npm run build`)
  - **Backoffice React:** `cd backoffice-frontend && npm run lint && npm test -- --run && npm run build`
  - **DevSecOps:** `./scripts/security/run-security-scan.sh --quick`
  - **E2E Playwright POM:** `./scripts/run-e2e.sh`
  - **Scripts del pipeline (`scripts/ci/`):** `./scripts/ci/tests/pipeline.test.sh` (y `./scripts/ci/validate-caddy.sh` si cambia el proxy)

## 4. Comandos y Skills Antigravity
- `/plan`: Diseñar y acordar el plan técnico antes de implementar tareas complejas.
- `/grill-me`: Entrevistar al usuario para destrabar reglas de negocio en co-diseño.
- `/ub-mode`: Disciplina obligatoria de implementación progresiva y pruebas honestas (*First Make it Work $\rightarrow$ Then Make it Right $\rightarrow$ Follow Practice*, TDD + V-Model).
- `/diagram-design`: Generación de diagramas editoriales HTML/SVG/PNG para manuales de usuario final (`docs/manuals/`).
- `/boost`: Para concurrencia avanzada, Kardex o sincronización offline Dexie.
- `/learn`: Para persistir preferencias o patrones corregidos por el usuario. Toda regla que el usuario dé a un agente se escribe aquí o en `.agents/`, para que valga para todos.
