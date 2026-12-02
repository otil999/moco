# C2 — Container Diagram

> **Status:** Proposed. See [ADR-001](../decisions/ADR-001-standalone-nushell-module.md),
> [ADR-002](../decisions/ADR-002-external-archiver-integration.md), and
> [ADR-008](../decisions/ADR-008-module-structure.md).

## 1. Purpose

The system is intentionally a **single-container** tool. The container is the
Nushell module that implements the CLI contract. External archivers and the file
system remain outside the system boundary; they are not containers of moco.

Internal decomposition of the module is shown in the [C3 component view](03-component-diagrams.md).

## 2. Container diagram

```mermaid
C4Container
    title Container Diagram — moco Archive Extractor

    Person(operator, "Operator / Automation", "Runs the extractor from a shell, script, or CI job")

    Container_Boundary(mocoBoundary, "moco Archive Extractor") {
        Container(moco, "moco CLI Module", "Nushell 0.117+", "Validates arguments, lists and selects entries, extracts to staging, and commits to the destination")
    }

    System_Ext(sevenzip, "7-Zip CLI", "External archiver for .zip and .7z")
    System_Ext(unrar, "UnRAR CLI", "External archiver for .rar")
    System_Ext(fs, "Local File System", "Archive, staging area, manifest, and destination")

    Rel(operator, moco, "Runs moco extract ...", "CLI")
    Rel(moco, sevenzip, "Lists entries; extracts selected entries", "Child process (argv)")
    Rel(moco, unrar, "Lists entries; extracts selected entries", "Child process (argv)")
    Rel(moco, fs, "Reads archive; writes staging; commits destination", "Filesystem")
    Rel(sevenzip, fs, "Reads archive; writes staging", "Filesystem")
    Rel(unrar, fs, "Reads archive; writes staging", "Filesystem")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

## 3. Container description

| Attribute | Value |
|---|---|
| **Name** | `moco` CLI Module |
| **Responsibility** | Validate the invocation, inspect the archive, select entries, enforce path safety, run the correct archiver, stage the extraction, preflight and commit results, and report a structured outcome. |
| **Technology** | Nushell `0.117.0` or newer; module files; no compiled artifact. |
| **Runtime** | One short-lived `nu` process per invocation, executing the module. |
| **Provided interfaces** | Public Nushell command `moco extract`; structured success record; typed Nushell error with `MOCO-Exxxx` code. |
| **Dependencies** | Nushell runtime; 7-Zip CLI; UnRAR CLI; local file system. |
| **Data ownership** | Owns no persistent data. Owns the lifecycle of the transient manifest, staging directory, and force-mode backup directory. Reads the archive; writes only the destination and transient staging/backup area. |
| **Security responsibilities** | Validate all inputs; quote/argv-safe process invocation; reject unsafe archive entries; prevent writes outside staging/destination; never prompt; never log secrets. |
| **Scaling** | Vertical and per-invocation only. Concurrency is delegated to the caller; no shared state between runs. |

## 4. Communication and integration overview

| From | To | Direction | Protocol / mechanism | Notes |
|---|---|---|---|---|
| Operator / Automation | moco | Request → response | Nushell command invocation. | One archive per call. |
| moco | 7-Zip CLI | Request → response | Child process; argument array; captured stdout/stderr. | No shell interpolation. |
| moco | UnRAR CLI | Request → response | Child process; argument array; captured stdout/stderr. | No shell interpolation. |
| moco | Local file system | Synchronous | Filesystem APIs. | Archive read; staging/manifest write; destination commit. |
| 7-Zip / UnRAR | Local file system | Synchronous | Filesystem. | The archiver writes into the staging directory chosen by moco. |

There are **no** HTTP, message broker, database, or remote-service interactions.

## 5. Data ownership and lifecycle

| Data | Owner | Lifetime | Location |
|---|---|---|---|
| Source archive | Caller | Read-only | Caller-provided path |
| Archive entry list | moco | Per invocation | In memory |
| Selection plan / include manifest | moco | Per invocation | In memory + temporary manifest file |
| Staging directory | moco | Per invocation | Sibling of the destination, same volume |
| Force-mode backup directory | moco | Per invocation (force only) | Sibling of the destination, same volume |
| Destination content | Caller | Persistent | Caller-provided path |

The module must not keep state between invocations. There is no cache, index,
database, or configuration file.

## 6. Security responsibilities at the container boundary

- **Untrusted input:** the archive, its entry names, and its metadata are
  untrusted. Path validation happens before extraction ([ADR-004](../decisions/ADR-004-path-safety.md)).
- **External processes:** archivers are trusted tools operating on untrusted
  data. They are invoked with an argument array, never through a shell.
- **Filesystem containment:** extraction occurs in a staging directory; commit
  moves only validated selected paths ([ADR-006](../decisions/ADR-006-staging-and-commit.md)).
- **No interactive prompts:** empty-password/non-interactive switches are used;
  encrypted archives fail ([ADR-007](../decisions/ADR-007-error-contract.md)).
- **No network:** the module has no network capability or dependency.

## 7. Why there is only one container

Splitting the extractor into multiple deployable containers would add process
boundaries, packaging, and failure modes without a requirement. The selection,
path safety, and staging logic is cohesive and runs in one process. Keeping one
container also makes the tool easy to distribute as a Nushell module and keeps
the external process boundary limited to the archivers.

If future requirements demand a service, a GUI integration, or remote
extraction, that would require a new architecture decision and a revised C2.

## 8. Related decisions

- [ADR-001 — Standalone Nushell module and CLI contract](../decisions/ADR-001-standalone-nushell-module.md)
- [ADR-002 — External archiver integration and format dispatch](../decisions/ADR-002-external-archiver-integration.md)
- [ADR-006 — Staging, commit, and conflict policy](../decisions/ADR-006-staging-and-commit.md)
- [ADR-008 — Module structure and public API](../decisions/ADR-008-module-structure.md)
