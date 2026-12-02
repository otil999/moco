# C3 — Component Diagrams

> **Status:** Proposed. See [ADR-008](../decisions/ADR-008-module-structure.md) for the
> module boundaries and [ADR-005](../decisions/ADR-005-list-first-extraction.md) for
> the extraction pipeline.

## 1. Purpose

This view decomposes the single `moco` container into logical components. It
focuses on architectural boundaries, not every Nushell function:

- **Pure components** (path guard, glob matcher) contain no I/O and are easy to
  test.
- **Effectful components** (process runner, staging manager) own external
  interaction.
- **Adapters** isolate archiver-specific command lines and output parsing.
- **The CLI facade** is the only public command surface.

## 2. Component diagram

```mermaid
C4Component
    title Component Diagram — moco CLI Module

    Container_Boundary(moco, "moco CLI Module") {
        Component(cli, "CLI Facade", "Nushell", "Parses and validates arguments, orchestrates the pipeline, maps errors, returns the summary")
        Component(resolver, "Archiver Resolver", "Nushell", "Maps archive extension to adapter and resolves/validates archiver paths")
        Component(inspector, "Archive Inspector", "Nushell", "Lists entries through an adapter and builds normalized entry records")
        Component(pathguard, "Path Guard", "Nushell", "Normalizes and validates entry paths; rejects traversal, links, and collisions")
        Component(globmatcher, "Glob Matcher", "Nushell", "Parses the comma-separated glob list and matches relative paths and ancestors")
        Component(planner, "Selection Planner", "Nushell", "Applies root and excludes; builds the selection plan and include manifest; runs conflict preflight")
        Component(staging, "Staging and Commit Manager", "Nushell", "Creates staging, commits selected content, enforces overwrite policy, cleans up or rolls back")
        Component(runner, "Process Runner", "Nushell", "Starts external tools with an argument array, captures output/exit code, never uses a shell")
        Component(zip, "7-Zip Adapter", "Nushell", "Builds list/extract commands and parses 7-Zip output for .zip/.7z")
        Component(rar, "UnRAR Adapter", "Nushell", "Builds list/extract commands and parses UnRAR output for .rar")
        Component(diag, "Diagnostics and Error Reporter", "Nushell", "Formats stable MOCO-Exxxx errors, verbose logs, and success summaries")
    }

    System_Ext(sevenzip, "7-Zip CLI", "7za/7z/7zz process")
    System_Ext(unrar, "UnRAR CLI", "UnRAR process")
    System_Ext(fs, "Local File System", "Archive, staging, manifest, destination")

    Rel(cli, resolver, "Resolves the adapter for the archive")
    Rel(cli, inspector, "Starts inspection")
    Rel(cli, planner, "Requests selection and preflight")
    Rel(cli, staging, "Requests commit")
    Rel(cli, diag, "Reports outcome")

    Rel(inspector, resolver, "Gets the list adapter")
    Rel(planner, resolver, "Gets the extract adapter")
    Rel(inspector, pathguard, "Validates raw entry paths")
    Rel(planner, pathguard, "Re-validates selected destination paths")
    Rel(planner, globmatcher, "Matches excludes")
    Rel(planner, staging, "Checks destination conflicts")

    Rel(resolver, zip, "Selects for .zip/.7z")
    Rel(resolver, rar, "Selects for .rar")
    Rel(zip, runner, "Builds argv and invokes")
    Rel(rar, runner, "Builds argv and invokes")
    Rel(runner, sevenzip, "Starts and captures")
    Rel(runner, unrar, "Starts and captures")

    Rel(staging, fs, "Creates staging; moves files; removes staging")
    Rel(sevenzip, fs, "Reads archive; writes staging")
    Rel(unrar, fs, "Reads archive; writes staging")

    UpdateLayoutConfig($c4ShapeInRow="4", $c4BoundaryInRow="1")
```

## 3. Component responsibilities

| Component | Responsibility | Provided interface | Dependencies | Boundary / pattern |
|---|---|---|---|---|
| **CLI Facade** | Parse the public signature; validate presence and basic shape of arguments; orchestrate the pipeline in the correct order; convert failures into typed errors; return the summary. | `moco extract` | Resolver, Inspector, Planner, Staging, Diagnostics | Facade; the only public entry point. |
| **Archiver Resolver** | Map the lower-cased archive extension to an adapter; apply CLI path overrides or platform defaults; verify the tool exists and is executable. | `resolve <archive> --sevenzip --unrar` | 7-Zip/UnRAR adapters, Diagnostics | Registry + Strategy. |
| **Archive Inspector** | Ask the selected adapter for the raw entry list; normalize separators and encodings; produce entry records with path, type, and link/encryption metadata. | `inspect <archive>` | Resolver, Path Guard, Diagnostics | Adapter consumer; no destination writes. |
| **Path Guard** | Normalize entry paths; reject empty, absolute, drive/UNC, `..`, NUL/control, invalid Windows names, and link entries; detect duplicate and case-colliding paths; enforce containment. | Pure functions | None (data only) | Pure validation; fail closed. |
| **Glob Matcher** | Parse comma-separated patterns; trim whitespace; support the documented glob subset; match relative entry paths and ancestor directories. | Pure functions | None (data only) | Pure matching; deterministic. |
| **Selection Planner** | Apply the root prefix; compute relative paths; apply excludes; detect empty selections; build the include manifest; request conflict preflight. | `plan <entries> --root --exclude` | Path Guard, Glob Matcher, Staging | Pipeline stage; no extraction. |
| **Staging and Commit Manager** | Create a unique sibling staging directory; verify destination shape; preflight conflicts; commit the selected root contents; enforce `--force`; clean up or roll back. | `prepare`, `commit`, `cleanup` | Diagnostics, filesystem | Transaction script; owns destination mutation. |
| **Process Runner** | Start a tool with an argument array; capture stdout/stderr; return exit code and output; enforce non-interactive behavior; never invoke a shell. | `run <exe> <args...>` | Diagnostics | Infrastructure abstraction; the trust boundary to external tools. |
| **7-Zip Adapter** | Build `7za` list/extract commands; pass UTF-8/list-file switches; parse `-slt` output; detect encryption/links; translate exit codes. | `list`, `build-extract` | Process Runner, Diagnostics | Adapter; tool-specific quirks contained. |
| **UnRAR Adapter** | Build `UnRAR` list/extract commands; pass Unicode/list-file switches; parse listing output; detect links/encryption; translate exit codes. | `list`, `build-extract` | Process Runner, Diagnostics | Adapter; tool-specific quirks contained. |
| **Diagnostics and Error Reporter** | Hold the stable error-code catalog; format messages with context; route verbose output to stderr; redact secrets; produce the success summary. | `error`, `warn`, `verbose`, `summary` | None | Cross-cutting; no feature dependencies. |

## 4. Data contracts

| Data | Produced by | Consumed by | Shape (conceptual) |
|---|---|---|---|
| **Archive descriptor** | CLI Facade | Resolver, Inspector | `{ archive, extension, format, destination, options }` |
| **Raw entry** | Adapter | Inspector | `{ path, isDirectory, isLink, encrypted }` |
| **Normalized entry** | Inspector + Path Guard | Planner | `{ archivePath, relativePath, isDirectory, isLink }` |
| **Selection plan** | Planner | Staging, Adapter | `{ selectedFiles, selectedEmptyDirs, skippedCount, manifestPath, conflicts }` |
| **Extraction result** | Process Runner / Adapter | Staging, CLI | `{ exitCode, stdout, stderr, duration }` |
| **Summary** | CLI Facade | Caller | `{ archive, destination, root, extracted, skipped, overwritten, stagingRemoved }` |

## 5. Dependency rules

1. The CLI Facade may depend on all other components.
2. Internal components must not depend on the CLI Facade.
3. Path Guard and Glob Matcher are pure and must not perform I/O.
4. Adapters must not write to the destination or choose staging paths; they
   receive a staging path from the planner.
5. Only the Staging and Commit Manager mutates the destination.
6. Only the Process Runner starts external processes; adapters must not invoke
   tools directly.
7. Diagnostics may be used everywhere but must not depend on feature
   components.
8. Tool-specific flags, encodings, and output parsing stay inside the
   corresponding adapter.

## 6. Architectural boundaries and patterns

| Boundary / pattern | Application |
|---|---|
| **Facade** | `moco extract` hides the pipeline and is the only stable public API. |
| **Adapter** | 7-Zip and UnRAR are isolated behind a common list/extract contract. |
| **Strategy / Registry** | Format dispatch selects the adapter without conditionals spread through the code. |
| **Pipeline** | Inspect → validate → select → extract → preflight → commit. Each stage has one responsibility. |
| **Value object** | Entry and selection records are normalized before any I/O decision. |
| **Fail fast** | Unsafe paths, invalid patterns, missing tools, and conflicts fail before extraction. |
| **Transaction script** | Staging and commit provide a recoverable boundary around destination writes. |

## 7. Trust boundaries

| Boundary | Crossing | Control |
|---|---|---|
| Archive → moco | Untrusted entry names and metadata. | Path Guard; link rejection; collision checks; encryption detection. |
| moco → archiver process | Arguments and archive path. | Argv array; no shell; validated paths; non-interactive switches. |
| Archiver → staging | Extracted bytes. | Staging is outside the destination; selected entries only. |
| Staging → destination | File moves. | Conflict preflight; no overwrite without `--force`; containment checks. |

## 8. Related decisions

- [ADR-003 — Root and exclude selection semantics](../decisions/ADR-003-selection-semantics.md)
- [ADR-004 — Path safety and traversal protection](../decisions/ADR-004-path-safety.md)
- [ADR-005 — List-first extraction with include manifests](../decisions/ADR-005-list-first-extraction.md)
- [ADR-006 — Staging, commit, and conflict policy](../decisions/ADR-006-staging-and-commit.md)
- [ADR-008 — Module structure and public API](../decisions/ADR-008-module-structure.md)
