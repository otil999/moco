# Deployment Diagram

> **Status:** Proposed. See [ADR-001](../decisions/ADR-001-standalone-nushell-module.md),
> [ADR-002](../decisions/ADR-002-external-archiver-integration.md), and
> [ADR-006](../decisions/ADR-006-staging-and-commit.md).

## 1. Purpose

This view describes the physical/runtime deployment of the extractor. It keeps
logical architecture (C1–C3) separate from runtime placement.

The deployment is intentionally simple:

- One short-lived `nu` process per invocation.
- Short-lived archiver child processes.
- Local disk only.
- No server, daemon, database, message broker, or network dependency.

## 2. Deployment diagram

```mermaid
C4Deployment
    title Deployment Diagram — moco Archive Extractor

    Person(operator, "Operator / Automation", "Shell, script, or CI job")

    Deployment_Node(host, "Operator workstation or CI runner", "Windows 10/11 primary; Linux/macOS supported with external tools") {
        Deployment_Node(nu, "Nushell Runtime", "One nu process per invocation") {
            Container(moco, "moco CLI Module", "Nushell 0.117+", "Orchestrates inspection, selection, extraction, and commit")
        }

        Deployment_Node(tools, "External Archiver Processes", "Short-lived child processes") {
            Container(sevenzip, "7-Zip CLI", "7za / 7z / 7zz", "Lists and extracts .zip/.7z")
            Container(unrar, "UnRAR CLI", "UnRAR / unrar", "Lists and extracts .rar")
        }
    }

    Deployment_Node(disk, "Local File System", "Destination volume") {
        ContainerDb(archive, "Source Archive", "Read-only file", "One archive per invocation")
        ContainerDb(staging, "Staging, Manifest, and Backup", "Transient directory/file", "Sibling of the destination, same volume; backups only in force mode")
        ContainerDb(destination, "Destination", "Persistent directory", "Final extracted content")
    }

    Rel(operator, moco, "Runs moco extract ...", "CLI")
    Rel(moco, sevenzip, "Spawns with argv; captures stdout/stderr", "Child process")
    Rel(moco, unrar, "Spawns with argv; captures stdout/stderr", "Child process")
    Rel(moco, archive, "Reads metadata", "Filesystem")
    Rel(moco, staging, "Creates, writes manifest, removes", "Filesystem")
    Rel(moco, destination, "Preflights and commits", "Filesystem")
    Rel(sevenzip, archive, "Reads", "Filesystem")
    Rel(unrar, archive, "Reads", "Filesystem")
    Rel(sevenzip, staging, "Writes selected entries", "Filesystem")
    Rel(unrar, staging, "Writes selected entries", "Filesystem")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

## 3. Deployment nodes

| Node | Responsibility | Runtime | Notes |
|---|---|---|---|
| Operator workstation / CI runner | Hosts the Nushell process and the archiver processes. | Windows 10/11 (primary); Linux/macOS with external tools. | No privileged access required beyond normal user permissions. |
| Nushell runtime | Executes the module. | `nu` 0.117.0 or newer. | One process per invocation; no persistent state. |
| `moco` CLI Module | Application logic and orchestration. | Nushell module files. | Deployed as source/module files; no compilation step. |
| 7-Zip CLI | Lists and extracts `.zip`/`.7z`. | `7za.exe`, `7z`, or `7zz`. | Windows default: sibling `7za.exe` when present. Non-Windows: explicit path or PATH lookup. |
| UnRAR CLI | Lists and extracts `.rar`. | `UnRAR.exe` or `unrar`. | Windows default: sibling `UnRAR.exe` when present. Non-Windows: explicit path or PATH lookup. |
| Local file system | Stores the archive, staging, manifest, and destination. | OS filesystem. | Staging must be on the same volume as the destination for efficient moves. |

## 4. Runtime dependencies

| Dependency | Required? | Failure behavior |
|---|---|---|
| Nushell 0.117.0+ | Yes | The module cannot run. |
| 7-Zip CLI | Only for `.zip`/`.7z` | `MOCO-E2001`; no extraction. |
| UnRAR CLI | Only for `.rar` | `MOCO-E2001`; no extraction. |
| Writable destination parent | Yes | `MOCO-E1004`; no extraction. |
| Readable archive | Yes | `MOCO-E1003`; no extraction. |
| Free disk space for staging | Yes | `MOCO-E4002` or `MOCO-E5001`; cleanup attempted. |
| Same volume for staging and destination | Yes (deployment constraint) | If not possible, the module must fail rather than silently degrade to a non-atomic cross-volume copy. |

## 5. Platform notes

### Windows (primary)

- The repository contains `7za.exe` (24.09, x86) and `UnRAR.exe` (7.11, x64).
- Default resolution may use those siblings of the module.
- The bundled `7za.exe` does **not** support `.rar`; UnRAR is mandatory for RAR.
- Windows path rules apply: reserved device names, alternate data streams,
  trailing dots/spaces, and case-insensitive collisions are rejected.
- Long paths may fail depending on OS configuration; this is a documented
  limitation, not a silent workaround.

### Linux / macOS

- No Windows binaries are usable.
- `--sevenzip` and `--unrar` must point to platform builds, or the tools must be
  discoverable on `PATH`.
- Case sensitivity follows the destination file system; matching and collision
  checks use that behavior.

## 6. Security boundaries

| Boundary | Location | Control |
|---|---|---|
| Untrusted archive data | Archive file → inspector | Path guard, link rejection, collision checks, encryption detection. |
| External tool execution | `nu` → archiver process | Argv array, no shell, validated executable paths, non-interactive switches. |
| Staging containment | Archiver → staging directory | Only selected entries are passed; staging is separate from the destination. |
| Destination commit | Staging → destination | Conflict preflight; no overwrite without `--force`; containment checks; no deletion of unrelated files. |
| OS permissions | Process → file system | The tool runs with the caller's permissions and never elevates. |

## 7. Operational characteristics

- **Startup:** module load plus one archiver listing process; no warm-up.
- **Concurrency:** independent invocations may run concurrently, but callers are
  responsible for avoiding destination races.
- **State:** no persistent state; staging and manifest are per-invocation.
- **Observability:** structured success record; errors on stderr; verbose
  archiver diagnostics on stderr; no log files.
- **Recovery:** extraction failures remove staging; incomplete commits preserve
  staging and report its path.
- **Distribution:** module files plus optional Windows archiver binaries; no
  installer, service registration, or network access.

## 8. Related decisions

- [ADR-001 — Standalone Nushell module and CLI contract](../decisions/ADR-001-standalone-nushell-module.md)
- [ADR-002 — External archiver integration and format dispatch](../decisions/ADR-002-external-archiver-integration.md)
- [ADR-006 — Staging, commit, and conflict policy](../decisions/ADR-006-staging-and-commit.md)
- [ADR-007 — Non-interactive error contract](../decisions/ADR-007-error-contract.md)
