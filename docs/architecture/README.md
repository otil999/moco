# moco Archive Extractor — Architecture

> **Status:** Proposed architecture. No ADR is accepted yet, and no implementation has started.
>
> **Source requirements:** [`docs/project.md`](../project.md)
>
> **Date:** 2026-12-02

## 1. Purpose

`moco` is a standalone command-line archive extractor implemented as a Nushell
module. It extracts `.zip`, `.7z` and `.rar` archives using external archiver
applications, applies an optional archive-internal root folder and an optional
exclude list, and commits the result to a required destination directory using
safe defaults.

This document set is the architecture proposal for that tool. It is deliberately
separate from the existing Kotlin/JavaFX application under `gui/`:

- **Existing system:** `gui/` is the existing moco mod-coordinator GUI. It is
  **out of scope** and must not be changed by this work.
- **Proposed system:** the standalone Nushell extractor described here.
- **Legacy reference:** `gui/src/main/kotlin/hu/otilsoft/moco/Archives.kt` is
  treated as evidence of previous extraction behavior, not as a dependency.

## 2. Scope

### In scope

- Standalone Nushell module with a public `moco extract` command.
- Exactly one archive per invocation.
- Formats: `.zip`, `.7z`, `.rar` (extension-based dispatch).
- External archiver locations supplied by CLI arguments, with documented
  platform defaults.
- Required destination directory.
- Optional archive-internal root folder, stripped on commit.
- Optional comma-separated glob exclude list, relative to the selected root.
- Safe defaults: no overwrite unless `--force`, staging before commit,
  archive-traversal protection, non-interactive execution.
- Deterministic error reporting suitable for automation.

### Out of scope

- Integrating with, replacing, or modifying `gui/`.
- Creating, modifying, repairing, or testing archives.
- Password-protected or header-encrypted archives (v1 fails closed).
- Multi-volume archives (`.part1.rar`, `.001`), self-extracting archives, or
  format detection by magic bytes.
- Deleting unrelated files from the destination.
- Network access, services, databases, or background processes.

## 3. Architecture at a glance

| View | Summary |
|---|---|
| C1 System Context | An operator or automation calls `moco`, which orchestrates the 7-Zip CLI, the UnRAR CLI, and the local file system. |
| C2 Container | A single deployable container: the `moco` Nushell module. External archivers and the file system are outside the boundary. |
| C3 Components | CLI facade, archive inspector, path guard, glob matcher, selection planner, archiver registry, per-format adapters, process runner, staging/commit manager, diagnostics. |
| Dynamic | List → validate → select → extract to staging → conflict check → commit → cleanup. |
| Deployment | `nu` host process plus short-lived archiver processes on an operator workstation or CI runner; local disk only. |

Detailed views:

- [C1 — System Context](c4/01-system-context.md)
- [C2 — Container Diagram](c4/02-container-diagram.md)
- [C3 — Component Diagrams](c4/03-component-diagrams.md)
- [Dynamic Diagrams](c4/04-dynamic-diagrams.md)
- [Deployment Diagram](c4/05-deployment-diagram.md)

## 4. Proposed CLI contract

```text
moco extract <archive> <destination>
    [--root <path>]
    [--exclude <glob>[,<glob>...]]
    [--sevenzip <path>]
    [--unrar <path>]
    [--force]
    [--verbose]
```

Examples:

```nu
# Extract everything from a 7z archive into ./out
moco extract ./mod.7z ./out

# Extract only Data/Textures and Data/Meshes, skipping *.tmp
moco extract ./mod.7z ./out --root Data --exclude "Textures/**/*.tmp,Meshes/**/*.bak"

# Use explicit archiver locations and allow overwriting selected files
moco extract ./mod.rar ./game --sevenzip ./7za.exe --unrar ./UnRAR.exe --force
```

Contract rules:

- `<archive>` and `<destination>` are required positional arguments.
- Exactly one archive is processed per invocation.
- The archive format is selected by the lower-cased file extension:
  `.zip` and `.7z` → 7-Zip; `.rar` → UnRAR.
- `--root` selects a directory inside the archive. Its **contents** are moved
  to the destination; the root directory itself is not preserved.
- `--exclude` is a comma-separated list of glob patterns. Patterns are relative
  to the selected root, or to the archive root when `--root` is omitted.
- Existing destination files are never overwritten unless `--force` is given.
  `--force` does not delete unrelated destination files.
- The command is non-interactive. Encrypted archives fail with an error; they
  never prompt for a password.
- On success the command returns a structured summary record. On failure it
  raises a typed Nushell error with a stable `MOCO-Exxxx` code.
- The Nushell process exits non-zero on any failure; the architecture does not
  define custom OS exit codes (a wrapper may map error codes if needed).

## 5. Key decisions

| ADR | Decision | Status |
|---|---|---|
| [ADR-001](decisions/ADR-001-standalone-nushell-module.md) | Standalone Nushell module with a stable `moco extract` command surface and one archive per invocation. | Proposed |
| [ADR-002](decisions/ADR-002-external-archiver-integration.md) | External archiver adapters: `.rar` → UnRAR, `.zip`/`.7z` → 7-Zip; CLI paths with documented defaults; no shell. | Proposed |
| [ADR-003](decisions/ADR-003-selection-semantics.md) | Root is stripped on commit; excludes are comma-separated globs relative to root, evaluated before extraction. | Proposed |
| [ADR-004](decisions/ADR-004-path-safety.md) | Fail closed on traversal, absolute paths, links, invalid platform names, and duplicate/case-colliding entries. | Proposed |
| [ADR-005](decisions/ADR-005-list-first-extraction.md) | List first, validate and select, then extract selected entries through per-adapter include manifests. | Proposed |
| [ADR-006](decisions/ADR-006-staging-and-commit.md) | Extract to a sibling staging directory; no overwrite without `--force`; clean up on extraction failure. | Proposed |
| [ADR-007](decisions/ADR-007-error-contract.md) | Non-interactive error contract, stable error-code families, no password support in v1. | Proposed |
| [ADR-008](decisions/ADR-008-module-structure.md) | Facade plus internal modules for CLI, selection, path safety, archivers, staging, and diagnostics. | Proposed |

All decisions are **Proposed**. They reflect the answers confirmed on
2026-12-02, but they are not accepted until the architecture review is approved.

## 6. Confirmed requirements and constraints

| ID | Requirement / constraint | Source |
|---|---|---|
| R1 | Extract `.zip`, `.7z`, `.rar`. | `docs/project.md` |
| R2 | Archivers are external applications; locations are CLI arguments. | `docs/project.md` + ADR-002 |
| R3 | Destination directory is required. | `docs/project.md` |
| R4 | Archive-internal root folder is optional. | `docs/project.md` + ADR-003 |
| R5 | Exclude switch skips files/folders under the root. | `docs/project.md` + ADR-003 |
| R6 | Implement in Nushell. | `docs/project.md` + ADR-001 |
| R7 | Ask questions before implementation decisions; record decisions as ADRs. | `docs/project.md` |
| R8 | Exactly one archive per invocation. | Stakeholder decision, 2026-12-02 |
| R9 | Excludes are comma-separated globs. | Stakeholder decision, 2026-12-02 |
| R10 | Safe defaults: no overwrite, staging, traversal protection. | Stakeholder decision, 2026-12-02 |
| R11 | Package as a Nushell module. | Stakeholder decision, 2026-12-02 |
| R12 | The GUI is out of scope. | Stakeholder decision, 2026-12-02 |

## 7. Technology and runtime constraints

- **Language/package:** Nushell module; tested against Nushell `0.117.0`.
- **Archive tools:**
  - 7-Zip `7za.exe` 24.09 (x86) is present in the repository and supports
    `.7z` and `.zip`, but **not** `.rar`.
  - `UnRAR.exe` 7.11 (x64) is present in the repository and supports `.rar`.
- **Runtime:** short-lived `nu` process; no daemon, service, database, or
  network dependency.
- **Data:** reads one archive; writes only the destination and a transient
  staging/manifest (and force-mode backup) area on the same volume as the
  destination.
- **Platforms:** Windows is the primary target because the bundled tools are
  Windows executables. The module must remain portable: on other platforms,
  `--sevenzip`/`--unrar` or PATH-discovered tools are required.

## 8. Implementation boundaries and roadmap

The architecture stops at the component and contract level. The following
phases are a proposed implementation roadmap, **not authorization to start**.

| Phase | Deliverable | Gate |
|---|---|---|
| 0 | Architecture review and ADR approval. | Explicit approval required. |
| 1 | Module skeleton, public `moco extract` signature, error-code helper, CLI validation. | Contract tests. |
| 2 | Path normalization/guard, glob matcher, selection planner, conflict preflight. | Unit tests with table-driven path/glob cases. |
| 3 | Process runner and 7-Zip/UnRAR adapters, including listing parsers and include manifests. | Fixture archives for `.zip`, `.7z`, `.rar`. |
| 4 | Staging manager, commit, cleanup, `--force` semantics. | Integration tests for success, conflict, traversal, failure. |
| 5 | Cross-platform validation, documentation, examples. | Windows + one non-Windows smoke test. |

## 9. Documentation consistency checklist

- [x] C1 contains only users, the system under design, and external systems.
- [x] C2 shows one container and external dependencies, not internal components.
- [x] C3 components match the module boundaries in ADR-008.
- [x] Dynamic diagrams follow the pipeline in ADR-005 and commit policy in ADR-006.
- [x] Every ADR references affected C4 elements.
- [x] The root/exclude rules in C3 match ADR-003.
- [x] The safety rules in C3 and ADR-004 match.
- [x] Error paths in dynamic diagrams match ADR-007.
- [x] No existing `gui/` component is presented as part of the new system.
- [x] All ADR statuses are `Proposed`; no accepted decision has been changed.

## 10. Terminology

| Term | Meaning |
|---|---|
| **Archive entry** | A file, directory, or link record inside an archive. |
| **Root** | Optional directory prefix inside the archive selected by `--root`. |
| **Relative entry path** | Entry path with the selected root removed, using `/` separators. |
| **Selection plan** | The validated, filtered set of entries that will be extracted, plus conflicts and manifest data. |
| **Staging directory** | A temporary directory on the destination volume where extraction happens before commit. |
| **Commit** | Moving selected content from staging into the destination. |
| **Archiver adapter** | Component that translates the common list/extract contract into 7-Zip or UnRAR CLI invocations. |
| **Trust boundary** | A boundary crossed by untrusted archive data or an external process. |

## 11. Review artifacts

- [Architecture risks](architecture-review/risks.md)
- [Open questions](architecture-review/open-questions.md)
