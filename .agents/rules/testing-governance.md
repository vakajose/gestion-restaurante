# Reglas de Gobernanza de Testing Automatizado y Calidad Continua

Normativa técnica obligatoria que rige la estrategia de pruebas, niveles de verificación y certificación continua bajo [ADR-0017](../../docs/adr/0017_multilevel_testing_governance_and_automation_standard.md).

---

## 1. Trofeo de Pruebas y Criterio de Nivelación

Toda nueva funcionalidad o modificación debe someterse a pruebas clasificadas en la **Matriz de los 4 Niveles**. Está prohibido sobrecargar la capa E2E con validaciones de formulario o lógica unitaria que corresponden a niveles inferiores.

```text
          / \
         / E2E \        Nivel 4: Flujos Críticos Cross-Módulo & Dinero (Playwright POM)
        /-------\
       / Integr. \      Nivel 3: Contratos .api, Transacciones, Flyway, Modulith
      /-----------\
     / Componentes \    Nivel 2: Angular Signals / React RTL, UI Kit, A11y
    /---------------\
   /    Dominio      \  Nivel 1: Matemáticas, Arqueo, Precios, Kardex, JWT/Storage
  /-------------------\
```

---

## 2. Definición Estricta de los 4 Niveles de Prueba

### Nivel 1: Pruebas Unitarias de Dominio y Reglas Puras
- **Alcance:** Fórmulas matemáticas, precios, arqueo teórico, valuación Kardex, hashing y validación JWT, utilidades (`csv-exporter.ts`, `formatters.ts`, `runtimeEnv.ts`).
- **Herramientas:** JUnit 5 (`backend/`), Vitest (`frontend/` y `backoffice-frontend/`).
- **Regla:** Sin BD real, sin red, sin mocks pesados ($< 10\text{ ms}$ por prueba).

### Nivel 2: Pruebas de Componentes, Signals y UI Kit
- **Alcance:**
  - **ERP Angular 22 (`frontend/`):** Reactividad (`signal`, `computed`, `effect`), formularios `ReactiveFormsModule` / `FormsModule`, validación en `<app-form-field>`, los primitivos compartidos de `frontend/src/app/shared/components/ui/`, accesibilidad WCAG 2.2 AA.
  - **Backoffice React 19 (`backoffice-frontend/`):** Páginas, rutas protegidas, `ThemeProvider`, primitivas compartidas (`UiPrimitives.test.tsx`) con Vitest + React Testing Library (`jsdom`).
- **Regla:** Mocks ligeros de servicios HTTP (`provideHttpClientTesting()` o stubs Vitest).

### Nivel 3: Pruebas de Integración Modular y Contratos API (`backend/`)
- **Alcance:**
  1. `ApplicationModules.of(RestaurantApplication.class).verify()` (`RestaurantModularityTests`).
  2. Contratos `.api` entre módulos y puertos SPI (`core.entitlements`, `core.storage`).
  3. Transacciones `@Transactional`, `@Version`, migraciones Flyway (`FlywayMigrationTest`).
  4. Seguridad `@PreAuthorize`, aislamiento multi-tenant y respuestas `ProblemDetail` RFC 7807.
- **Herramientas:** Spring Boot Test (`@SpringBootTest`, `@AutoConfigureMockMvc`, perfil `test` H2 modo PostgreSQL).

### Nivel 4: Pruebas End-to-End (E2E) de Jornada Completa (`frontend/e2e/`)
- **Alcance Exclusivo:** Flujos críticos económicos y operativos multi-módulo (turno $\rightarrow$ venta POS $\rightarrow$ gasto $\rightarrow$ autorización $\rightarrow$ arqueo/cierre, resiliencia offline Dexie, catálogo/menús diarios/cupos, regresión Sprint 5/6).
- **Herramientas:** Playwright Test Runner oficial (`@playwright/test`). *(Los scripts legados de CDP `:9222` en `scripts/e2e/` están retirados).*

---

## 2.5 Metodología Operativa: V-Model + `/ub-mode` (Adopción Progresiva)

A partir del **Sprint 9B**, toda nueva funcionalidad o modificación aplica de forma **progresiva (función por función, sin reescribir el legado no tocado)** la disciplina del skill **`/ub-mode`** alineada con el **V-Model** sobre nuestra Pirámide de 4 Niveles:

```text
  Izquierda de la V (Diseño SDD)                 Derecha de la V (Verificación Honesta)
  ──────────────────────────────                 ──────────────────────────────────────
  Requerimiento / Caso de Uso (PB/UC)    ◀───▶   Nivel 4: E2E Playwright POM (Flujos usuario)
     ↘                                                                    ↗
       Arquitectura Modular / .api / BD  ◀───▶   Nivel 3: Integración Modulith / MockMvc / Flyway
          ↘                                                          ↗
            Diseño UI / Stitch / Signals ◀───▶   Nivel 2: Comportamiento Componentes (DOM/Signals)
               ↘                                                ↗
                 Reglas Puras / Dominio  ◀───▶   Nivel 1: TDD Dominio Puro (< 10ms, sin mocks)
                         ↘______________________________↗
                               Código (ub-mode loop)
```

### Reglas Obligatorias de `/ub-mode` Integradas al Stack
1. **First Make it Work (Diseño + TDD Honesto):**
   - Definir primero la forma de los datos y tipos para volver imposibles los estados ilegales (*Foundational Thinking*, *Boundary Discipline*: validar en la entrada, lógica de negocio en funciones puras, operaciones idempotentes).
   - **TDD estricto en cada unidad verificable:** escribir primero la prueba que falla $\rightarrow$ verificar que falla por el motivo esperado $\rightarrow$ implementar el cambio mínimo que la hace pasar.
   - Si una prueba honesta es impráctica en ese nivel, **no escribir una prueba falsa**: moverla al nivel correcto de la V.
2. **Then Make it Right (Comportamiento, Calidad y Refactor):**
   - **Probar Comportamiento, NO Implementación:** invocar el código como lo hace su consumidor real y validar el resultado observable. **Cero pruebas falsas o tautológicas:** si una prueba seguiría pasando cuando la función devolviera vacío o no hiciera nada, debe eliminarse o reescribirse.
   - **Causa Raíz:** reproducir el fallo antes de corregirlo; prohibido parches defensivos que solo oculten el bug.
   - **Complejidad, Duplicación y Mutación:** mantener funciones pequeñas y enfocadas (baja complejidad ciclomática / CRAP < 10), eliminar duplicación relevante y asegurar aserciones fuertes que maten mutaciones (aplicado con criterio manual o herramientas del stack cuando los CLIs `crapper`/`dryer`/`mutator` no estén instalados en PATH).
   - **Refactor Seguro:** fijar comportamiento con tests $\rightarrow$ refactorizar estructura $\rightarrow$ demostrar comportamiento idéntico.
   - **Determinismo Temporal (TZ-Safe):** en pruebas de dominio, integración o componentes que involucren fechas/turnos/vigencias, evitar fechas fijas o comparaciones UTC crudas cuando la lógica usa `branches.timezone`; calcular ventanas relativas a la fecha actual en la zona horaria del negocio.
3. **Follow Practice (Trazabilidad, Registro en `docs/tasks.md` y Commit Atómico Obligatorio):**
   - Esta disciplina aplica **sin excepciones incluso a tareas rápidas, ajustes estéticos con lógica y hotfixes** (prohibido hacer *test-after* cuando el comportamiento es verificable por TDD `Red → Green → Refactor`).
   - Al cerrar cada tarea verificada en verde: registrar/marcar `[x]` en `docs/tasks.md`, catalogar pruebas en `docs/testing/inventario_de_pruebas.md` y ejecutar un **commit local atómico** con *Conventional Commit* que indique *por qué* y *qué cambió*.
   - **Reconciliación obligatoria con `AGENTS.md`:** la regla final de `ub-mode` sobre *push* queda subordinada a `AGENTS.md` §3 — **PROHIBIDO ejecutar `git push` autónomo sin orden directa del usuario**.

---

## 3. Normas Inviolables para E2E (Playwright POM)

1. **Determinismo (Zero Flakiness):** Prohibido usar `page.waitForTimeout()`, `sleep()` o `setTimeout()`. Usar aserciones Web-First (`await expect(locator).toBeVisible()`, `toBeEnabled()`, `toHaveText()`).
2. **Page Object Model (POM) Obligatorio:** Centralizar selectores y acciones en `frontend/e2e/pages/` (`AuthPage`, `PosPage`, `CashControlPage`, `FinancePage`). Prohibido dispersar selectores crudos en `.spec.ts`.
3. **Selectores Semánticos `data-testid`:** Usar atributos `data-testid="..."` en kebab-case para elementos interactivos críticos.
4. **Aislamiento y Limpieza:** Cada `.spec.ts` debe poder ejecutarse de forma independiente sin depender de corridas previas ni guardar capturas en el repositorio.

---

## 4. Política de Catalogación Continua

- Toda tarea técnica (`TASK-xxx`) debe entregar sus pruebas en los niveles aplicables y catalogarlas en [docs/testing/inventario_de_pruebas.md](../../docs/testing/inventario_de_pruebas.md).
- Las regresiones UAT validadas manualmente en `release/sprint-X` se documentan en `docs/testing/casos_uat_y_regresion.md` para su automatización progresiva.

---

## 4.5 Datos de Prueba Locales (`local_data/test-data/` — `TASK-1110`)

- Los datos realistas de prueba multi-sucursal (`powerfit-demo`) y single-sucursal (`casona-demo`) residen **fuera de Git** en `local_data/test-data/` (`00..05*.sql` + `run-all.sh`), sin inflar los seeders funcionales de `scripts/db/`.
- **Antes de ejecutar QA visual, capturas Playwright (ej. Wiki) o validaciones UAT**, cargar `./local_data/test-data/run-all.sh` contra la base local o de `testing-local` para evitar validar sobre BD vacía.
- **Revisión obligatoria tras migraciones Flyway:** cada vez que una nueva migración `V(N+1)` altere tablas o columnas de módulos operativos, verificar y actualizar el script correspondiente en `local_data/test-data/` (manteniéndolo fuera de Git).

---

## 5. Checklist de Certificación Previa a Merge (`develop` / `release/*` / `main`)

Alineado exactamente con [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml):
1. **Backend:** `cd backend && ./mvnw -B clean test spotbugs:check -Psecurity` $\rightarrow$ 100% tests pasando y 0 hallazgos SpotBugs/FindSecBugs.
2. **ERP Frontend:** `cd frontend && npm run lint && npm test -- --watch=false && npm run build` $\rightarrow$ 0 errores ESLint/TS y 100% Vitest verde.
3. **Backoffice React:** `cd backoffice-frontend && npm run lint && npm test -- --run && npm run build` $\rightarrow$ 0 errores ESLint/TS y 100% Vitest/RTL verde.
4. **DevSecOps:** `./scripts/security/run-security-scan.sh --quick` $\rightarrow$ 0 secretos ni fallos de hardening Docker.
5. **E2E Playwright:** `./scripts/run-e2e.sh` (o `cd frontend && npm run test:e2e`) $\rightarrow$ 100% de la suite POM en verde contra entorno activo.
