# CLAUDE.md

> Este archivo solo **apunta** a la fuente de verdad (SSOT) compartida con Antigravity: `AGENTS.md` y `.agents/`. No dupliques reglas aquí; edítalas en su origen.

@AGENTS.md
@.agents/rules/architectural-governance.md
@.agents/rules/multi-agent-squad-protocol.md
@.agents/rules/testing-governance.md
@.agents/rules/design-governance.md

## Equivalencias Claude Code

`AGENTS.md` y `.agents/` usan términos de Antigravity. En Claude Code se traducen así:

| Antigravity | Claude Code |
|---|---|
| `.agents/skills/` | `.claude/skills` (symlink a la misma carpeta) |
| `.agents/agents/<nombre>/agent.md` | `.claude/agents/<nombre>.md` (wrapper que remite al spec) |
| `invoke_subagent` | Herramienta de subagentes (`Agent`) con `backend-engineer`, `frontend-engineer`, `qa-guardian` o `doc-architect` |
| `Workspace: "branch"` / `"share"` | Subagente de `.claude/agents` trabajando en un `git worktree` propio, sobre la rama `feat/<modulo>-<tarea>-<rol>` |
| `/ub-mode`, `/diagram-design` | Skills instaladas a nivel usuario en `~/.claude/skills/` |
| `/plan` | Plan mode |

**Comandos que no existen en Claude Code:**

- `/boost` → subir el nivel de esfuerzo, planificar antes en plan mode y cargar la skill pertinente (`offline-dexie-sync`, `spring-modulith-patterns`).
- `/grill-me` → entrevistar al usuario con preguntas concretas (`AskUserQuestion`), una decisión a la vez, antes de congelar specs.
- `/learn` → si es una regla del proyecto, proponer al usuario el cambio en `AGENTS.md` o `.agents/`; si es una preferencia personal, guardarla en la memoria de Claude (`/memory`).

**Precedencia:** el "Push to the main line" de `ub-mode` queda anulado por `AGENTS.md`: nunca `git push` sin orden explícita del usuario. Además está denegado en `.claude/settings.json`.
